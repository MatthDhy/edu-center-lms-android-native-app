package com.celehub.backend.storage;

import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.celehub.backend.common.AppException;

/** Kiểm tra tệp upload: đuôi file nằm trong danh sách cho phép + dung lượng + magic bytes đầu file. */
public final class UploadValidator {
    public static final Set<String> DOCUMENTS = Set.of(
            "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "txt", "zip", "png", "jpg", "jpeg", "webp");
    public static final Set<String> SUBMISSIONS = Set.of(
            "pdf", "doc", "docx", "png", "jpg", "jpeg", "webp", "heic");
    public static final Set<String> IMAGES = Set.of("png", "jpg", "jpeg", "webp");
    public static final Set<String> EXCEL = Set.of("xlsx");

    private UploadValidator() {}

    public static void require(MultipartFile file, Set<String> allowed, long maxBytes, String what) {
        if (file == null || file.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Vui lòng chọn tệp " + what);
        }
        if (file.getSize() > maxBytes) {
            throw new AppException(HttpStatus.PAYLOAD_TOO_LARGE, "Tệp " + what + " vượt quá " + (maxBytes / 1024 / 1024) + "MB");
        }
        String ext = StringUtils.getFilenameExtension(file.getOriginalFilename());
        String lowerExt = ext == null ? null : ext.toLowerCase();
        if (lowerExt == null || !allowed.contains(lowerExt)) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Định dạng tệp không được hỗ trợ (cho phép: " + String.join(", ", new TreeSet<>(allowed)) + ")");
        }
        byte[] head = readHead(file, 512);
        if (!matchesMagicBytes(lowerExt, head)) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Nội dung tệp không khớp với định dạng ." + lowerExt);
        }
    }

    private static byte[] readHead(MultipartFile file, int maxLen) {
        try (InputStream is = file.getInputStream()) {
            return is.readNBytes(maxLen);
        } catch (IOException ex) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể đọc nội dung tệp tải lên");
        }
    }

    static boolean matchesMagicBytes(String ext, byte[] b) {
        if (b == null || b.length == 0) return false;
        return switch (ext) {
            case "pdf" -> startsWith(b, 0x25, 0x50, 0x44, 0x46, 0x2D); // %PDF-
            case "docx", "xlsx", "pptx", "zip" ->
                    startsWith(b, 0x50, 0x4B, 0x03, 0x04) || startsWith(b, 0x50, 0x4B, 0x05, 0x06);
            case "doc", "xls", "ppt" ->
                    startsWith(b, 0xD0, 0xCF, 0x11, 0xE0) || startsWith(b, 0x50, 0x4B, 0x03, 0x04);
            case "png" -> startsWith(b, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            case "jpg", "jpeg" -> startsWith(b, 0xFF, 0xD8, 0xFF);
            case "webp" -> b.length >= 12
                    && startsWith(b, 0x52, 0x49, 0x46, 0x46)
                    && (b[8] & 0xFF) == 0x57 && (b[9] & 0xFF) == 0x45 && (b[10] & 0xFF) == 0x42 && (b[11] & 0xFF) == 0x50;
            case "heic" -> b.length >= 12
                    && (b[4] & 0xFF) == 0x66 && (b[5] & 0xFF) == 0x74 && (b[6] & 0xFF) == 0x79 && (b[7] & 0xFF) == 0x70;
            case "txt", "tex" -> {
                for (byte value : b) {
                    if (value == 0x00) yield false;
                }
                yield true;
            }
            default -> true;
        };
    }

    private static boolean startsWith(byte[] b, int... sig) {
        if (b.length < sig.length) return false;
        for (int i = 0; i < sig.length; i++) {
            if ((b[i] & 0xFF) != sig[i]) return false;
        }
        return true;
    }
}
