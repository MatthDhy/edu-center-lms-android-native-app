package com.celehub.backend.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.celehub.backend.common.AppException;
import com.celehub.backend.storage.ImageProcessor.ImageProfile;
import com.celehub.backend.storage.ImageProcessor.ProcessedImage;

class ImageProcessorTest {

    private final ImageProcessor processor = new ImageProcessor();

    @Test
    void quiz_smallPng_notUpscaledAndKeepsPng() throws Exception {
        byte[] input = encode(new BufferedImage(300, 60, BufferedImage.TYPE_INT_RGB), "png");

        ProcessedImage out = processor.process(input, ImageProfile.QUIZ);

        assertEquals("image/png", out.contentType());
        assertEquals("png", out.ext());
        assertEquals(300, out.width());
        assertEquals(60, out.height());
    }

    @Test
    void notification_opaquePng_convertsToJpeg() throws Exception {
        BufferedImage img = new BufferedImage(800, 600, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, 800, 600);
        g.dispose();
        byte[] input = encode(img, "png");

        ProcessedImage out = processor.process(input, ImageProfile.NOTIFICATION);

        assertEquals("image/jpeg", out.contentType());
        assertEquals("jpg", out.ext());
        assertEquals(800, out.width());
        assertEquals(600, out.height());
    }

    @Test
    void notification_transparentPng_keepsPng() throws Exception {
        BufferedImage img = new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB);
        // mặc định toàn bộ pixel có alpha = 0 (transparent)
        byte[] input = encode(img, "png");

        ProcessedImage out = processor.process(input, ImageProfile.NOTIFICATION);

        assertEquals("image/png", out.contentType());
        assertEquals("png", out.ext());
        assertEquals(400, out.width());
        assertEquals(200, out.height());
    }

    @Test
    void notification_largeImage_resizesProportionallyToMax2048() throws Exception {
        BufferedImage img = new BufferedImage(3000, 1500, BufferedImage.TYPE_INT_RGB);
        byte[] input = encode(img, "jpg");

        ProcessedImage out = processor.process(input, ImageProfile.NOTIFICATION);

        assertEquals("image/jpeg", out.contentType());
        assertTrue(out.width() <= 2048);
        assertTrue(out.height() <= 2048);
        assertEquals(2048, out.width());
        assertEquals(1024, out.height());
    }

    @Test
    void avatar_rectangularOpaque_cropsSquareAndScalesTo512Jpeg() throws Exception {
        BufferedImage img = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        byte[] input = encode(img, "png");

        ProcessedImage out = processor.process(input, ImageProfile.AVATAR);

        assertEquals("image/jpeg", out.contentType());
        assertEquals(512, out.width());
        assertEquals(512, out.height());
    }

    @Test
    void over25Megapixels_throwsBadRequestBeforeFullDecode() throws Exception {
        BufferedImage huge = new BufferedImage(5001, 5001, BufferedImage.TYPE_BYTE_BINARY);
        byte[] input = encode(huge, "png");

        AppException ex = assertThrows(AppException.class,
                () -> processor.process(input, ImageProfile.NOTIFICATION));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertTrue(ex.getMessage().contains("25MP"));
    }

    @Test
    void corruptBytes_throwsBadRequest() {
        byte[] corrupt = "not-an-image-at-all".getBytes(StandardCharsets.UTF_8);

        AppException ex = assertThrows(AppException.class,
                () -> processor.process(corrupt, ImageProfile.NOTIFICATION));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    private static byte[] encode(BufferedImage img, String format) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(img, format, baos));
        return baos.toByteArray();
    }
}
