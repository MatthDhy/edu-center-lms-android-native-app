package com.celehub.backend.quiz;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;

/**
 * Biên dịch các đoạn đồ họa LaTeX {@code \begin{tikzpicture}...\end{tikzpicture}}
 * (bao gồm bảng biến thiên {@code tkz-tab}) sang ảnh PNG bằng {@code pdflatex} + {@code pdftoppm},
 * sau đó tối ưu qua {@link ImageProcessor} và lưu bằng {@link StorageService}.
 * Nếu máy chủ chưa cài TeX Live / MiKTeX hoặc đoạn TikZ lỗi cú pháp, tự động fallback an toàn
 * sang {@code pendingImage} để giảng viên bổ sung ảnh thủ công.
 */
@Service
public class TikzRenderService {

    private static final Logger log = LoggerFactory.getLogger(TikzRenderService.class);

    private static final Pattern TIKZ_BLOCK = Pattern.compile(
            "(?:\\\\begin\\{center\\}\\s*)?(\\\\begin\\{tikzpicture\\}.*?\\\\end\\{tikzpicture\\})(?:\\s*\\\\end\\{center\\})?",
            Pattern.DOTALL);

    private static final long PDFLATEX_TIMEOUT_SEC = 18;
    private static final long PDFTOPPM_TIMEOUT_SEC = 10;

    private final ImageProcessor imageProcessor;
    private final StorageService storageService;
    private final boolean enabled;
    private volatile Boolean toolsAvailable;

    public TikzRenderService(
            ImageProcessor imageProcessor,
            StorageService storageService,
            @Value("${app.tikz.enabled:true}") boolean enabled) {
        this.imageProcessor = imageProcessor;
        this.storageService = storageService;
        this.enabled = enabled;
    }

    public record RenderedTikz(String url, int width, int height) {}

    public record TikzExtractionResult(
            String cleanedText,
            String imageUrl,
            Integer imageWidth,
            Integer imageHeight,
            String pendingImage) {}

    /**
     * Tách toàn bộ khối TikZ khỏi văn bản câu hỏi.
     * - Khối đầu tiên sẽ được biên dịch sang ảnh (nếu câu chưa có ảnh chính).
     * - Nếu không thể biên dịch (thiếu TeX trên VPS hoặc lỗi cú pháp), gắn pendingImage để GV upload ảnh thay thế.
     */
    public TikzExtractionResult extractAndRender(String text,
                                                 int qIndex,
                                                 List<String> warnings,
                                                 Set<String> missingImages,
                                                 boolean alreadyHasImage) {
        if (text == null || !text.contains("\\begin{tikzpicture}")) {
            return new TikzExtractionResult(text, null, null, null, null);
        }

        Matcher m = TIKZ_BLOCK.matcher(text);
        List<String> blocks = new ArrayList<>();
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            blocks.add(m.group(1));
            m.appendReplacement(sb, "");
        }
        m.appendTail(sb);

        if (blocks.isEmpty()) {
            return new TikzExtractionResult(text, null, null, null, null);
        }

        String cleaned = sb.toString().replaceAll("\\n{3,}", "\n\n").trim();
        if (blocks.size() > 1 && warnings != null) {
            warnings.add("Câu " + qIndex + ": có " + blocks.size()
                    + " hình TikZ nhưng mỗi câu chỉ hỗ trợ 1 ảnh chính (đã giữ hình đầu tiên).");
        }

        if (alreadyHasImage) {
            return new TikzExtractionResult(cleaned, null, null, null, null);
        }

        Optional<RenderedTikz> rendered = renderToStoredImage(blocks.get(0), "tikz_cau_" + qIndex);
        if (rendered.isPresent()) {
            RenderedTikz img = rendered.get();
            return new TikzExtractionResult(cleaned, img.url(), img.width(), img.height(), null);
        }

        String fallbackName = "tikz_cau_" + qIndex + ".png";
        if (missingImages != null) {
            missingImages.add(fallbackName);
        }
        if (warnings != null) {
            String reason = isToolsAvailable()
                    ? "không biên dịch được mã TikZ"
                    : "máy chủ chưa cài pdflatex/pdftoppm";
            warnings.add("Câu " + qIndex + ": " + reason + " — đã tách mã TikZ và chờ ảnh thay thế \""
                    + fallbackName + "\".");
        }
        return new TikzExtractionResult(cleaned, null, null, null, fallbackName);
    }

    /** Xóa các khối TikZ khỏi lời giải hoặc đoạn phụ (không gắn ảnh riêng). */
    public static String stripTikzBlocks(String text) {
        if (text == null || !text.contains("\\begin{tikzpicture}")) return text;
        return TIKZ_BLOCK.matcher(text).replaceAll("").replaceAll("\\n{3,}", "\n\n").trim();
    }

    public Optional<RenderedTikz> renderToStoredImage(String tikzBlock, String baseName) {
        if (tikzBlock == null || tikzBlock.isBlank() || !isToolsAvailable()) {
            return Optional.empty();
        }
        byte[] pngBytes = compileTikzToPng(tikzBlock);
        if (pngBytes == null || pngBytes.length == 0) {
            return Optional.empty();
        }
        try {
            ImageProcessor.ProcessedImage processed = imageProcessor.process(pngBytes, ImageProcessor.ImageProfile.QUIZ);
            String url = storageService.uploadBytes(
                    processed.data(),
                    processed.contentType(),
                    processed.ext(),
                    "quiz/tikz",
                    baseName + "." + processed.ext());
            return Optional.of(new RenderedTikz(url, processed.width(), processed.height()));
        } catch (RuntimeException e) {
            log.warn("Không thể xử lý/upload ảnh TikZ {}: {}", baseName, e.getMessage());
            return Optional.empty();
        }
    }

    boolean isToolsAvailable() {
        if (!enabled) return false;
        Boolean cached = toolsAvailable;
        if (cached != null) return cached;
        synchronized (this) {
            if (toolsAvailable != null) return toolsAvailable;
            boolean ok = checkCommand("pdflatex", "--version") && checkCommand("pdftoppm", "-v");
            toolsAvailable = ok;
            if (!ok) {
                log.info("TikzRenderService: không tìm thấy pdflatex/pdftoppm trên PATH, dùng fallback pendingImage.");
            }
            return ok;
        }
    }

    private byte[] compileTikzToPng(String tikzBlock) {
        Path workDir = null;
        try {
            workDir = Files.createTempDirectory("celehub-tikz-");
            boolean compiled = runPdflatex(workDir, buildLatexDocument(tikzBlock, true));
            if (!compiled) {
                // Fallback bỏ T5/vietnamese nếu máy chủ thiếu gói tiếng Việt
                cleanBuildArtifacts(workDir);
                compiled = runPdflatex(workDir, buildLatexDocument(tikzBlock, false));
            }
            Path pdfPath = workDir.resolve("figure.pdf");
            if (!compiled || !Files.exists(pdfPath)) {
                return null;
            }

            ProcessBuilder ppmPb = new ProcessBuilder(
                    "pdftoppm", "-png", "-r", "300", "-singlefile", "figure.pdf", "figure");
            ppmPb.directory(workDir.toFile());
            ppmPb.redirectErrorStream(true);
            Process ppmProc = ppmPb.start();
            drainQuietly(ppmProc);
            if (!ppmProc.waitFor(PDFTOPPM_TIMEOUT_SEC, TimeUnit.SECONDS)) {
                ppmProc.destroyForcibly();
                return null;
            }
            Path pngPath = workDir.resolve("figure.png");
            if (ppmProc.exitValue() != 0 || !Files.exists(pngPath)) {
                return null;
            }
            return Files.readAllBytes(pngPath);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException e) {
            log.warn("Lỗi I/O khi biên dịch TikZ: {}", e.getMessage());
            return null;
        } finally {
            deleteDirQuietly(workDir);
        }
    }

    private boolean runPdflatex(Path workDir, String texContent) throws IOException, InterruptedException {
        Path texFile = workDir.resolve("figure.tex");
        Files.writeString(texFile, texContent, StandardCharsets.UTF_8);

        ProcessBuilder pb = new ProcessBuilder(
                "pdflatex",
                "-no-shell-escape",
                "-interaction=nonstopmode",
                "-halt-on-error",
                "figure.tex");
        pb.directory(workDir.toFile());
        pb.redirectErrorStream(true);
        Process proc = pb.start();
        String output = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!proc.waitFor(PDFLATEX_TIMEOUT_SEC, TimeUnit.SECONDS)) {
            proc.destroyForcibly();
            log.warn("pdflatex timeout sau {}s", PDFLATEX_TIMEOUT_SEC);
            return false;
        }
        if (proc.exitValue() != 0) {
            log.debug("pdflatex thất bại (exit={}): {}", proc.exitValue(),
                    output.length() > 400 ? output.substring(output.length() - 400) : output);
            return false;
        }
        return true;
    }

    private static String buildLatexDocument(String tikzBlock, boolean withVietnamese) {
        StringBuilder sb = new StringBuilder();
        sb.append("\\documentclass[border=4pt]{standalone}\n");
        sb.append("\\usepackage[utf8]{inputenc}\n");
        if (withVietnamese) {
            sb.append("\\usepackage[T5]{fontenc}\n");
            sb.append("\\usepackage[vietnamese]{babel}\n");
        }
        sb.append("\\usepackage{amsmath,amssymb,tikz,tkz-tab}\n");
        sb.append("\\usetikzlibrary{arrows,arrows.meta,calc,intersections,patterns,angles,quotes,positioning}\n");
        sb.append("\\begin{document}\n");
        sb.append(tikzBlock).append('\n');
        sb.append("\\end{document}\n");
        return sb.toString();
    }

    private static boolean checkCommand(String... cmd) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            drainQuietly(p);
            boolean done = p.waitFor(5, TimeUnit.SECONDS);
            if (!done) {
                p.destroyForcibly();
                return false;
            }
            return p.exitValue() == 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (IOException e) {
            return false;
        }
    }

    private static void drainQuietly(Process p) {
        try {
            p.getInputStream().readAllBytes();
        } catch (IOException ignored) { }
    }

    private static void cleanBuildArtifacts(Path dir) {
        for (String name : List.of("figure.aux", "figure.log", "figure.pdf", "figure.tex")) {
            try {
                Files.deleteIfExists(dir.resolve(name));
            } catch (IOException ignored) { }
        }
    }

    private static void deleteDirQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) { }
            });
        } catch (IOException ignored) { }
    }
}
