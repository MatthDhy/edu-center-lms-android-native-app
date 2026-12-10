package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.celehub.backend.common.AppException;
import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;

class QuizParsersV3Test {

    private final QuizExcelParser excelParser = new QuizExcelParser();
    private final QuizLatexParser latexParser = new QuizLatexParser();
    private final QuizWordParser wordParser = new QuizWordParser(mock(ImageProcessor.class), mock(StorageService.class));

    @Test
    void excelParser_supportsLegacy14ColumnsAndNew16Columns() throws Exception {
        // 14-column legacy file
        String[] h14 = {
                "type", "question_text", "question_image",
                "option_a", "option_a_image", "option_b", "option_b_image",
                "option_c", "option_c_image", "option_d", "option_d_image",
                "correct_answer", "points", "explanation"
        };
        byte[] legacyBytes = buildExcel(h14, new String[]{
                "MCQ", "1+1=?", "", "2", "", "3", "", "4", "", "5", "", "A", "0.25", "Đơn giản"
        });
        QuizParseResult legacyRes = excelParser.parse(new ByteArrayInputStream(legacyBytes), "legacy.xlsx");
        assertEquals(1, legacyRes.questions().size());
        assertNull(legacyRes.questions().get(0).difficulty());
        assertNull(legacyRes.questions().get(0).topic());

        // 16-column v3 file
        byte[] v3Bytes = buildExcel(QuizExcelParser.HEADER_16, new String[]{
                "SHORT_ANSWER", "2+2=?", "", "", "", "", "", "", "", "", "", "4", "0.5", "Cộng", "vd", "TOAN_12_C1_B1"
        });
        QuizParseResult v3Res = excelParser.parse(new ByteArrayInputStream(v3Bytes), "v3.xlsx");
        QuizQuestionInput q = v3Res.questions().get(0);
        assertEquals(QuestionDifficulty.VD, q.difficulty());
        assertEquals("TOAN_12_C1_B1", q.topic());

        // Invalid difficulty
        byte[] badBytes = buildExcel(QuizExcelParser.HEADER_16, new String[]{
                "SHORT_ANSWER", "2+2=?", "", "", "", "", "", "", "", "", "", "4", "0.5", "Cộng", "SIEU_KHO", ""
        });
        AppException ex = assertThrows(AppException.class,
                () -> excelParser.parse(new ByteArrayInputStream(badBytes), "bad.xlsx"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertTrue(ex.getMessage().contains("NB, TH, VD hoặc VDC"));
    }

    @Test
    void latexParser_parsesLevelAndTopicWithBackwardCompatibility() {
        String tex = """
                \\begin{ex}
                  \\level{VD}
                  \\topic{Bài 1. Tính đơn điệu}
                  Hàm số $y = x^3 - 3x$ đồng biến trên khoảng nào?
                  \\choice
                    {\\True $(1; +\\infty)$}
                    {$(-1; 1)$}
                  \\loigiai{Tính đạo hàm $y' = 3x^2 - 3$.}
                \\end{ex}
                \\begin{ex}
                  Câu cũ không có level và topic?
                  \\shortans{5}
                \\end{ex}
                """;
        QuizParseResult res = latexParser.parse(new ByteArrayInputStream(tex.getBytes(StandardCharsets.UTF_8)), "de.tex");
        assertEquals(2, res.questions().size());
        assertEquals(QuestionDifficulty.VD, res.questions().get(0).difficulty());
        assertEquals("Bài 1. Tính đơn điệu", res.questions().get(0).topic());
        assertTrue(res.questions().get(0).content().contains("đồng biến"));
        assertNull(res.questions().get(1).difficulty());
        assertNull(res.questions().get(1).topic());
    }

    @Test
    void wordParser_parsesDifficultyTagAndTopicLineWithBackwardCompatibility() throws Exception {
        byte[] docxBytes;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.createParagraph().createRun().setText("PHẦN I. Trắc nghiệm");
            doc.createParagraph().createRun().setText("Câu 1: [VD] Tính đạo hàm của $y = x^2$?");
            doc.createParagraph().createRun().setText("Chủ đề: TOAN_12_C1_B1");
            doc.createParagraph().createRun().setText("A. 2x");
            doc.createParagraph().createRun().setText("B. x");
            doc.createParagraph().createRun().setText("Đáp án: A");
            doc.createParagraph().createRun().setText("Câu 2: Câu cũ không gắn độ khó?");
            doc.createParagraph().createRun().setText("A. Đúng");
            doc.createParagraph().createRun().setText("B. Sai");
            doc.createParagraph().createRun().setText("Đáp án: A");
            doc.write(out);
            docxBytes = out.toByteArray();
        }

        QuizParseResult res = wordParser.parse(new ByteArrayInputStream(docxBytes), "de.docx");
        assertEquals(2, res.questions().size());
        assertEquals(QuestionDifficulty.VD, res.questions().get(0).difficulty());
        assertEquals("TOAN_12_C1_B1", res.questions().get(0).topic());
        assertEquals("Tính đạo hàm của $y = x^2$?", res.questions().get(0).content());
        assertNull(res.questions().get(1).difficulty());
        assertNull(res.questions().get(1).topic());
    }

    private static byte[] buildExcel(String[] headers, String[] rowValues) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sh = wb.createSheet("quiz");
            Row h = sh.createRow(0);
            for (int i = 0; i < headers.length; i++) h.createCell(i).setCellValue(headers[i]);
            Row r = sh.createRow(1);
            for (int i = 0; i < rowValues.length; i++) r.createCell(i).setCellValue(rowValues[i]);
            wb.write(out);
            return out.toByteArray();
        }
    }
}
