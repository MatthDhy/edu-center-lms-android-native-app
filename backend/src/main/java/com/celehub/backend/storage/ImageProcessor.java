package com.celehub.backend.storage;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.celehub.backend.common.AppException;

import net.coobird.thumbnailator.Thumbnails;

@Service
public class ImageProcessor {
    public static final long MAX_PIXELS = 25_000_000L;
    private static final float JPEG_QUALITY = 0.85f;

    public enum ImageProfile {
        NOTIFICATION(2048, 2048, false),
        QUIZ(1600, 2400, false),
        AVATAR(512, 512, true);

        private final int maxWidth;
        private final int maxHeight;
        private final boolean cropSquare;

        ImageProfile(int maxWidth, int maxHeight, boolean cropSquare) {
            this.maxWidth = maxWidth;
            this.maxHeight = maxHeight;
            this.cropSquare = cropSquare;
        }

        public int maxWidth() { return maxWidth; }
        public int maxHeight() { return maxHeight; }
        public boolean cropSquare() { return cropSquare; }
    }

    public record ProcessedImage(byte[] data, String contentType, String ext, int width, int height) {}

    public ProcessedImage process(MultipartFile file, ImageProfile profile) {
        if (file == null || file.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Vui lòng chọn ảnh");
        }
        try {
            return process(file.getBytes(), profile);
        } catch (IOException e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
        }
    }

    public ProcessedImage process(byte[] rawBytes, ImageProfile profile) {
        if (rawBytes == null || rawBytes.length == 0) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
        }
        if (profile == null) {
            throw new IllegalArgumentException("profile must not be null");
        }

        ImageMeta meta = readMetadata(rawBytes);
        if ((long) meta.width() * meta.height() > MAX_PIXELS) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh có độ phân giải quá lớn (tối đa 25MP)");
        }

        BufferedImage decoded;
        try {
            decoded = Thumbnails.of(new ByteArrayInputStream(rawBytes))
                    .scale(1.0)
                    .asBufferedImage();
        } catch (Exception e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
        }

        if (decoded == null || decoded.getWidth() <= 0 || decoded.getHeight() <= 0) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
        }

        BufferedImage output = resizeOrCrop(decoded, profile);

        boolean isPng = "png".equalsIgnoreCase(meta.formatName());
        boolean isWebp = "webp".equalsIgnoreCase(meta.formatName());
        boolean hasAlpha = hasTransparency(output);
        boolean keepPng = (profile == ImageProfile.QUIZ)
                ? (isPng || (isWebp && hasAlpha))
                : hasAlpha;

        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            if (keepPng) {
                if (!ImageIO.write(output, "png", baos)) {
                    throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể xử lý ảnh PNG");
                }
                return new ProcessedImage(baos.toByteArray(), "image/png", "png",
                        output.getWidth(), output.getHeight());
            } else {
                BufferedImage rgb = toOpaqueRgb(output);
                Thumbnails.of(rgb)
                        .scale(1.0)
                        .outputQuality(JPEG_QUALITY)
                        .outputFormat("jpg")
                        .toOutputStream(baos);
                return new ProcessedImage(baos.toByteArray(), "image/jpeg", "jpg",
                        rgb.getWidth(), rgb.getHeight());
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
        }
    }

    private static ImageMeta readMetadata(byte[] rawBytes) {
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(rawBytes))) {
            if (iis == null) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                String formatName = reader.getFormatName();
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0) {
                    throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
                }
                return new ImageMeta(formatName, width, height);
            } finally {
                reader.dispose();
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
        }
    }

    private static BufferedImage resizeOrCrop(BufferedImage img, ImageProfile profile) {
        int w = img.getWidth();
        int h = img.getHeight();
        if (profile.cropSquare()) {
            int side = Math.min(w, h);
            BufferedImage square = (w == h) ? img : img.getSubimage((w - side) / 2, (h - side) / 2, side, side);
            if (side <= profile.maxWidth()) {
                return square;
            }
            try {
                return Thumbnails.of(square)
                        .size(profile.maxWidth(), profile.maxHeight())
                        .keepAspectRatio(false)
                        .asBufferedImage();
            } catch (IOException e) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
            }
        }

        if (w <= profile.maxWidth() && h <= profile.maxHeight()) {
            return img;
        }
        try {
            return Thumbnails.of(img)
                    .size(profile.maxWidth(), profile.maxHeight())
                    .keepAspectRatio(true)
                    .asBufferedImage();
        } catch (IOException e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ hoặc bị hỏng");
        }
    }

    private static boolean hasTransparency(BufferedImage img) {
        if (!img.getColorModel().hasAlpha()) {
            return false;
        }
        int w = img.getWidth();
        int h = img.getHeight();
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            img.getRGB(0, y, w, 1, row, 0, w);
            for (int px : row) {
                if ((px >>> 24) < 0xFF) {
                    return true;
                }
            }
        }
        return false;
    }

    private static BufferedImage toOpaqueRgb(BufferedImage src) {
        if (src.getType() == BufferedImage.TYPE_INT_RGB && !src.getColorModel().hasAlpha()) {
            return src;
        }
        BufferedImage rgb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(src, 0, 0, null);
        } finally {
            g.dispose();
        }
        return rgb;
    }

    private record ImageMeta(String formatName, int width, int height) {}
}
