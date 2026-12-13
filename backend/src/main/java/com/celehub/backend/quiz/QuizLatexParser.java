package com.celehub.backend.quiz;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.celehub.backend.common.AppException;
import com.celehub.backend.quiz.QuizDtos.QuizOptionInput;
import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;
import com.celehub.backend.storage.UploadValidator;

/**
 * Parser đề thi LaTeX chuẩn {@code ex_test} (.tex):
 * hỗ trợ {@code \begin{ex}...\end{ex}}, {@code \choice}, {@code \choiceTF},
 * {@code \shortans{...}}, {@code \True}, {@code \loigiai{...}},
 * {@code \immini{...}{...}} và {@code \includegraphics[...]{...}}.
 */
@Service
public class QuizLatexParser implements QuizFileParser {
    private static final int MAX_QUESTIONS = 200;
    private static final String[] MCQ_LABELS = {"A", "B", "C", "D", "E", "F"};
    private static final String[] TF_LABELS = {"a", "b", "c", "d"};

    private static final Pattern EX_BLOCK = Pattern.compile(
            "\\\\begin\\{ex\\}(?:\\[[^\\]]*\\])?(.*?)\\\\end\\{ex\\}", Pattern.DOTALL);
    private static final Pattern INCLUDE_GRAPHICS = Pattern.compile(
            "\\\\includegraphics(?:\\[[^\\]]*\\])?\\{([^}]*)\\}");
    private static final Pattern TRUE_CMD = Pattern.compile("\\\\True\\b");

    private final TikzRenderService tikzRenderService;

    public QuizLatexParser() {
        this.tikzRenderService = null;
    }

    @Autowired
    public QuizLatexParser(TikzRenderService tikzRenderService) {
        this.tikzRenderService = tikzRenderService;
    }

    @Override
    public boolean supports(String ext) {
        return "tex".equalsIgnoreCase(ext);
    }

    @Override
    public byte[] template() {
        String content = """
                % =====================================================================
                % MẪU ĐỀ QUIZ LATEX (ex_test) — CELEHUB (3 PHẦN THPT)
                % =====================================================================
                % Hướng dẫn:
                %  - Mỗi câu đặt trong \\begin{ex} ... \\end{ex}
                %  - Dạng 1 (Trắc nghiệm 1 đáp án): dùng \\choice{A}{B}{C}{D} và đánh dấu \\True ở đáp án đúng
                %  - Dạng 2 (Đúng/Sai 4 ý): dùng \\choiceTF{a}{b}{c}{d} và đánh dấu \\True ở các ý đúng
                %  - Dạng 3 (Trả lời ngắn): dùng \\shortans{đáp án}
                %  - Lời giải (tùy chọn): \\loigiai{...}
                %  - Độ khó & chủ đề (tùy chọn): \\level{NB|TH|VD|VDC}, \\topic{ten_hoac_ma_bai}
                %  - Ảnh (tùy chọn): \\includegraphics{ten_anh.png} (upload ảnh/ZIP ở Bước 2)
                % =====================================================================

                % PHẦN I: Trắc nghiệm nhiều phương án lựa chọn
                \\begin{ex}
                  Cho hàm số $y = \\dfrac{x + 1}{x - 1}$. Tiệm cận đứng của đồ thị hàm số là đường thẳng:
                  \\choice
                    {$x = -1$}
                    {\\True $x = 1$}
                    {$y = 1$}
                    {$y = -1$}
                  \\loigiai{Mẫu số $x - 1 = 0 \\Leftrightarrow x = 1$, tử số tại $x = 1$ bằng $2 \\neq 0$ nên tiệm cận đứng là $x = 1$.}
                \\end{ex}

                % PHẦN II: Trắc nghiệm đúng sai (4 ý a, b, c, d)
                \\begin{ex}
                  Cho phương trình $x^2 - 5x + 6 = 0$. Xét tính đúng sai của các mệnh đề sau:
                  \\choiceTF
                    {\\True Phương trình có hai nghiệm phân biệt}
                    {Tổng hai nghiệm bằng $-5$}
                    {\\True Tích hai nghiệm bằng $6$}
                    {Số $x = 1$ là một nghiệm của phương trình}
                  \\loigiai{Phương trình có hai nghiệm $x = 2$ và $x = 3$, nên tổng bằng $5$ và tích bằng $6$.}
                \\end{ex}

                % PHẦN III: Trắc nghiệm trả lời ngắn
                \\begin{ex}
                  Giá trị lớn nhất của biểu thức $P = 2{,}5 - (x - 1)^2$ bằng bao nhiêu?
                  \\shortans{2,5}
                  \\loigiai{Vì $(x - 1)^2 \\ge 0$ với mọi $x \\in \\mathbb{R}$ nên $P \\le 2{,}5$, dấu bằng xảy ra tại $x = 1$.}
                \\end{ex}
                """;
        return content.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public QuizParseResult parse(InputStream in, String filename) {
        String raw;
        try {
            raw = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không đọc được tệp LaTeX (.tex)");
        }

        String cleaned = stripLatexComments(raw);
        Matcher m = EX_BLOCK.matcher(cleaned);

        List<QuizQuestionInput> questions = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<String> missingImages = new LinkedHashSet<>();

        int qIndex = 0;
        while (m.find()) {
            qIndex++;
            if (questions.size() >= MAX_QUESTIONS) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Tối đa " + MAX_QUESTIONS + " câu mỗi đề");
            }
            String block = m.group(1);
            questions.add(parseExBlock(qIndex, block, warnings, missingImages));
        }

        if (questions.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Không tìm thấy câu hỏi nào dạng \\begin{ex}...\\end{ex} trong tệp .tex");
        }
        return new QuizParseResult(questions, warnings, new ArrayList<>(missingImages));
    }

    private QuizQuestionInput parseExBlock(int qIndex, String block,
                                           List<String> warnings, Set<String> missingImages) {
        // 1. Tách \loigiai{...}, \level{...}, \topic{...} nếu có
        CmdExtract loigiai = extractCommandWithSingleArg(block, "\\loigiai");
        String bodyWithoutSolution = loigiai.remaining();

        CmdExtract levelExtract = extractCommandWithSingleArg(bodyWithoutSolution, "\\level");
        QuestionDifficulty difficulty = null;
        if (levelExtract.arg() != null && !levelExtract.arg().isBlank()) {
            String lv = levelExtract.arg().trim().toUpperCase(Locale.ROOT);
            try {
                difficulty = QuestionDifficulty.valueOf(lv);
            } catch (IllegalArgumentException e) {
                throw new AppException(HttpStatus.BAD_REQUEST,
                        "Câu " + qIndex + ": \\level chỉ nhận NB, TH, VD hoặc VDC");
            }
        }
        CmdExtract topicExtract = extractCommandWithSingleArg(levelExtract.remaining(), "\\topic");
        String topic = topicExtract.arg() == null || topicExtract.arg().isBlank() ? null : topicExtract.arg().trim();
        bodyWithoutSolution = topicExtract.remaining();
        String explanation = null;
        if (loigiai.arg() != null) {
            ImageExtract solImg = extractImages(loigiai.arg(), qIndex, warnings, missingImages);
            if (solImg.firstImage() != null) {
                warnings.add("Câu " + qIndex + ": ảnh trong \\loigiai{} (" + solImg.firstImage() + ") chưa hỗ trợ đính kèm riêng.");
            }
            String solText = QuizTableFormatter.convertLatexTabulars(TikzRenderService.stripTikzBlocks(solImg.text()));
            explanation = normalizeLatex(solText);
            if (explanation.isEmpty()) explanation = null;
        }

        // 2. Mở gói \immini{...}{...} nếu có (câu hỏi nằm ở arg1, hình nằm ở arg2)
        String unwrapped = unwrapImmini(bodyWithoutSolution);

        // 3. Tìm command phân loại: \choiceTF, \choice, hoặc \shortans
        int idxChoiceTf = findCommandIndex(unwrapped, "\\choiceTF");
        int idxChoice = findCommandIndex(unwrapped, "\\choice");
        int idxShort = findCommandIndex(unwrapped, "\\shortans");

        QuestionType type;
        String stemRaw;
        List<String> optionArgs = List.of();
        String shortAnswerRaw = null;

        if (idxChoiceTf >= 0) {
            type = QuestionType.TRUE_FALSE;
            stemRaw = unwrapped.substring(0, idxChoiceTf);
            ArgsExtract args = readConsecutiveBraceArgs(unwrapped, idxChoiceTf + "\\choiceTF".length(), 4);
            optionArgs = args.args();
            if (optionArgs.size() != 4) {
                throw new AppException(HttpStatus.BAD_REQUEST,
                        "Câu " + qIndex + ": \\choiceTF phải có đúng 4 ý {a}{b}{c}{d}");
            }
        } else if (idxChoice >= 0) {
            type = QuestionType.MCQ;
            stemRaw = unwrapped.substring(0, idxChoice);
            ArgsExtract args = readConsecutiveBraceArgs(unwrapped, idxChoice + "\\choice".length(), 6);
            optionArgs = args.args();
            if (optionArgs.size() < 2 || optionArgs.size() > 6) {
                throw new AppException(HttpStatus.BAD_REQUEST,
                        "Câu " + qIndex + ": \\choice phải có từ 2 đến 6 phương án");
            }
        } else if (idxShort >= 0) {
            type = QuestionType.SHORT_ANSWER;
            stemRaw = unwrapped.substring(0, idxShort);
            int shortPos = skipOptionalBracket(unwrapped, idxShort + "\\shortans".length());
            ArgsExtract args = readConsecutiveBraceArgs(unwrapped, shortPos, 1);
            if (args.args().isEmpty()) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + qIndex + ": \\shortans thiếu giá trị đáp án");
            }
            shortAnswerRaw = args.args().get(0);
        } else {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Câu " + qIndex + ": không tìm thấy \\choice, \\choiceTF hoặc \\shortans");
        }

        // 4. Tách ảnh, bảng tabular, TikZ & chuẩn hóa LaTeX phần đề
        ImageExtract stemImg = extractImages(stemRaw, qIndex, warnings, missingImages);
        String stemWithTables = QuizTableFormatter.convertLatexTabulars(stemImg.text());
        String tikzUrl = null;
        Integer tikzWidth = null;
        Integer tikzHeight = null;
        String tikzPending = null;
        if (tikzRenderService != null) {
            TikzRenderService.TikzExtractionResult tikzRes = tikzRenderService.extractAndRender(
                    stemWithTables, qIndex, warnings, missingImages, stemImg.firstImage() != null);
            stemWithTables = tikzRes.cleanedText();
            tikzUrl = tikzRes.imageUrl();
            tikzWidth = tikzRes.imageWidth();
            tikzHeight = tikzRes.imageHeight();
            tikzPending = tikzRes.pendingImage();
        } else if (stemWithTables.contains("\\begin{tikzpicture}")) {
            stemWithTables = TikzRenderService.stripTikzBlocks(stemWithTables);
            if (stemImg.firstImage() == null) {
                tikzPending = "tikz_cau_" + qIndex + ".png";
                missingImages.add(tikzPending);
                warnings.add("Câu " + qIndex + ": mã TikZ đã được tách và chờ ảnh thay thế \"" + tikzPending + "\".");
            }
        }
        String content = normalizeLatex(stemWithTables);
        String stemPending = stemImg.firstImage() != null ? stemImg.firstImage() : tikzPending;
        if (content.isEmpty() && tikzUrl == null && stemPending == null) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + qIndex + ": nội dung câu hỏi bị trống");
        }
        if (content.isEmpty()) {
            content = "Quan sát hình bên dưới:";
        }

        // 5. Xây dựng options hoặc correctAnswer
        List<QuizOptionInput> options = new ArrayList<>();
        String correctAnswer = null;

        if (type == QuestionType.MCQ) {
            int trueCount = 0;
            for (int i = 0; i < optionArgs.size(); i++) {
                String rawOpt = optionArgs.get(i);
                boolean isTrue = TRUE_CMD.matcher(rawOpt).find();
                if (isTrue) trueCount++;
                String noTrue = TRUE_CMD.matcher(rawOpt).replaceAll("");
                ImageExtract optImg = extractImages(noTrue, qIndex, warnings, missingImages);
                String optContent = normalizeLatex(optImg.text());
                if (optContent.isEmpty() && optImg.firstImage() == null) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + qIndex + ": có phương án bị trống");
                }
                if (optContent.length() > 500) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + qIndex + ": phương án vượt quá 500 ký tự");
                }
                options.add(new QuizOptionInput(
                        MCQ_LABELS[i],
                        optContent.isEmpty() ? null : optContent,
                        isTrue,
                        null, null, null,
                        optImg.firstImage()));
            }
            if (trueCount != 1) {
                throw new AppException(HttpStatus.BAD_REQUEST,
                        "Câu " + qIndex + ": \\choice phải có đúng 1 phương án chứa \\True (tìm thấy " + trueCount + ")");
            }
        } else if (type == QuestionType.TRUE_FALSE) {
            for (int i = 0; i < 4; i++) {
                String rawOpt = optionArgs.get(i);
                boolean isTrue = TRUE_CMD.matcher(rawOpt).find();
                String noTrue = TRUE_CMD.matcher(rawOpt).replaceAll("");
                ImageExtract optImg = extractImages(noTrue, qIndex, warnings, missingImages);
                String optContent = normalizeLatex(optImg.text());
                if (optContent.isEmpty() && optImg.firstImage() == null) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + qIndex + ": có ý Đúng/Sai bị trống");
                }
                if (optContent.length() > 500) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + qIndex + ": ý Đúng/Sai vượt quá 500 ký tự");
                }
                options.add(new QuizOptionInput(
                        TF_LABELS[i],
                        optContent.isEmpty() ? null : optContent,
                        isTrue,
                        null, null, null,
                        optImg.firstImage()));
            }
        } else {
            correctAnswer = normalizeShortAnswer(shortAnswerRaw);
            if (correctAnswer.isEmpty()) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + qIndex + ": \\shortans bị trống");
            }
            if (correctAnswer.length() > 200) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Câu " + qIndex + ": \\shortans tối đa 200 ký tự");
            }
        }

        return new QuizQuestionInput(
                type,
                null,
                content,
                explanation,
                tikzUrl, tikzWidth, tikzHeight,
                tikzUrl != null ? null : stemPending,
                correctAnswer,
                options,
                difficulty,
                null,
                topic,
                null);
    }

    private static String stripLatexComments(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        String[] lines = raw.split("\\R", -1);
        for (int li = 0; li < lines.length; li++) {
            String line = lines[li];
            boolean escaped = false;
            int commentAt = -1;
            for (int i = 0; i < line.length(); i++) {
                char ch = line.charAt(i);
                if (ch == '\\') {
                    escaped = !escaped;
                } else {
                    if (ch == '%' && !escaped) {
                        commentAt = i;
                        break;
                    }
                    escaped = false;
                }
            }
            sb.append(commentAt >= 0 ? line.substring(0, commentAt) : line);
            if (li < lines.length - 1) sb.append('\n');
        }
        return sb.toString();
    }

    private static String unwrapImmini(String text) {
        String cur = text;
        while (true) {
            int idx = findCommandIndex(cur, "\\immini");
            if (idx < 0) break;
            int pos = skipOptionalBracket(cur, idx + "\\immini".length());
            ArgsExtract args = readConsecutiveBraceArgs(cur, pos, 2);
            if (args.args().size() < 2) break;
            String replacement = args.args().get(0) + "\n" + args.args().get(1);
            cur = cur.substring(0, idx) + replacement + cur.substring(args.endIndex());
        }
        return cur;
    }

    private static CmdExtract extractCommandWithSingleArg(String text, String cmd) {
        int idx = findCommandIndex(text, cmd);
        if (idx < 0) return new CmdExtract(text, null);
        int pos = skipOptionalBracket(text, idx + cmd.length());
        ArgsExtract args = readConsecutiveBraceArgs(text, pos, 1);
        if (args.args().isEmpty()) return new CmdExtract(text, null);
        String remaining = (text.substring(0, idx) + text.substring(args.endIndex())).trim();
        return new CmdExtract(remaining, args.args().get(0));
    }

    private static ImageExtract extractImages(String text, int qIndex, List<String> warnings, Set<String> missingImages) {
        Matcher m = INCLUDE_GRAPHICS.matcher(text);
        StringBuffer sb = new StringBuffer();
        String first = null;
        while (m.find()) {
            String rawPath = m.group(1).trim().replace('\\', '/');
            int slash = rawPath.lastIndexOf('/');
            String base = slash >= 0 ? rawPath.substring(slash + 1).trim() : rawPath;
            if (!base.isEmpty()) {
                String ext = StringUtils.getFilenameExtension(base);
                if (ext == null || !UploadValidator.IMAGES.contains(ext.toLowerCase(Locale.ROOT))) {
                    warnings.add("Câu " + qIndex + ": ảnh \"" + base + "\" không phải png/jpg/jpeg/webp, cần gắn lại ảnh PNG nếu cần.");
                } else {
                    if (first == null) {
                        first = base;
                    } else if (!first.equalsIgnoreCase(base)) {
                        warnings.add("Câu " + qIndex + ": chỉ hỗ trợ 1 ảnh chính trên mỗi câu/đáp án (đã bỏ qua \"" + base + "\").");
                    }
                    missingImages.add(base);
                }
            }
            m.appendReplacement(sb, "");
        }
        m.appendTail(sb);
        return new ImageExtract(sb.toString(), first);
    }

    private static String normalizeLatex(String raw) {
        if (raw == null) return "";
        String s = raw
                .replace("\\dfrac", "\\frac")
                .replace("\\tfrac", "\\frac")
                .replace("\\noindent", "")
                .replace("\\allowbreak", "");
        s = replaceBranchMacro(s, "\\hoac", "\\left[\\begin{array}{l}", "\\end{array}\\right.");
        s = replaceBranchMacro(s, "\\heva", "\\left\\{\\begin{array}{l}", "\\end{array}\\right.");
        s = s.replaceAll("[ \\t]+", " ");
        s = s.replaceAll("\\s*\\n\\s*", "\n").trim();
        while (s.endsWith("\\\\")) {
            s = s.substring(0, s.length() - 2).trim();
        }
        return s;
    }

    private static String replaceBranchMacro(String text, String cmd, String open, String close) {
        String cur = text;
        while (true) {
            int idx = findCommandIndex(cur, cmd);
            if (idx < 0) break;
            ArgsExtract args = readConsecutiveBraceArgs(cur, idx + cmd.length(), 1);
            if (args.args().isEmpty()) break;
            String inner = args.args().get(0).trim();
            cur = cur.substring(0, idx) + open + " " + inner + " " + close + cur.substring(args.endIndex());
        }
        return cur;
    }

    private static String normalizeShortAnswer(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.startsWith("$") && s.endsWith("$") && s.length() >= 2) {
            s = s.substring(1, s.length() - 1).trim();
        }
        return s;
    }

    private static int findCommandIndex(String text, String cmd) {
        int from = 0;
        while (from < text.length()) {
            int idx = text.indexOf(cmd, from);
            if (idx < 0) return -1;
            int after = idx + cmd.length();
            if (after >= text.length() || !Character.isLetter(text.charAt(after))) {
                return idx;
            }
            from = after;
        }
        return -1;
    }

    private static int skipOptionalBracket(String text, int start) {
        int i = skipWs(text, start);
        if (i < text.length() && text.charAt(i) == '[') {
            int depth = 1;
            i++;
            while (i < text.length() && depth > 0) {
                char c = text.charAt(i++);
                if (c == '[') depth++;
                else if (c == ']') depth--;
            }
        }
        return i;
    }

    private static ArgsExtract readConsecutiveBraceArgs(String text, int start, int maxArgs) {
        List<String> args = new ArrayList<>();
        int pos = start;
        while (args.size() < maxArgs) {
            int p = skipWs(text, pos);
            if (p >= text.length() || text.charAt(p) != '{') {
                break;
            }
            int depth = 1;
            int contentStart = p + 1;
            int i = contentStart;
            boolean escaped = false;
            while (i < text.length() && depth > 0) {
                char c = text.charAt(i);
                if (c == '\\') {
                    escaped = !escaped;
                } else {
                    if (!escaped) {
                        if (c == '{') depth++;
                        else if (c == '}') depth--;
                    }
                    escaped = false;
                }
                i++;
            }
            if (depth != 0) {
                break;
            }
            args.add(text.substring(contentStart, i - 1));
            pos = i;
        }
        return new ArgsExtract(args, pos);
    }

    private static int skipWs(String text, int i) {
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return i;
    }

    private record CmdExtract(String remaining, String arg) {}
    private record ImageExtract(String text, String firstImage) {}
    private record ArgsExtract(List<String> args, int endIndex) {}
}
