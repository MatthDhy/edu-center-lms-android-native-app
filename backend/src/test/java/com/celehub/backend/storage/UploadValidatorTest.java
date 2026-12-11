package com.celehub.backend.storage;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import com.celehub.backend.common.AppException;

class UploadValidatorTest {

    @Test
    void require_rejectsFakePdfWithHtmlContent() {
        MockMultipartFile fakePdf = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf", "<html><script>alert(1)</script></html>".getBytes());

        AppException ex = assertThrows(AppException.class,
                () -> UploadValidator.require(fakePdf, UploadValidator.DOCUMENTS, 5_000_000L, "tài liệu"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void require_acceptsValidMagicBytesForPdfPngXlsx() {
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", "%PDF-1.7\n...".getBytes());
        MockMultipartFile png = new MockMultipartFile(
                "file", "img.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00});
        MockMultipartFile xlsx = new MockMultipartFile(
                "file", "quiz.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                new byte[]{0x50, 0x4B, 0x03, 0x04, 0x14, 0x00});

        assertDoesNotThrow(() -> UploadValidator.require(pdf, UploadValidator.DOCUMENTS, 5_000_000L, "tài liệu"));
        assertDoesNotThrow(() -> UploadValidator.require(png, UploadValidator.IMAGES, 5_000_000L, "ảnh"));
        assertDoesNotThrow(() -> UploadValidator.require(xlsx, UploadValidator.EXCEL, 5_000_000L, "excel"));
    }
}
