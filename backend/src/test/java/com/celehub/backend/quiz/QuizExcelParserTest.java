package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.celehub.backend.common.AppException;
import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;

class QuizExcelParserTest {

    private final QuizExcelParser parser = new QuizExcelParser();

    @Test
    void template_producesValid14ColWorkbookThatParsesCleanly() {
        byte[] xlsx = parser.template();
        QuizParseResult parsed = parser.parse(new ByteArrayInputStream(xlsx), "quiz_template.xlsx");

        assertEquals(3, parsed.questions().size());
        assertEquals(QuestionType.MCQ, parsed.questions().get(0).type());
        assertEquals(QuestionType.TRUE_FALSE, parsed.questions().get(1).type());
        assertEquals(QuestionType.SHORT_ANSWER, parsed.questions().get(2).type());
        assertTrue(parsed.missingImages().isEmpty());
    }

    @Test
    void parse_14ColsWithAll3TypesAndPendingImages_returnsQuestionsAndMissingImages() throws Exception {
        byte[] xlsx = buildWorkbook(new String[][]{
                {"MCQ", "Câu 1 có hình", "folder/hinh1.png",
                        "A1", "", "B1", "opt_b.jpg", "C1", "", "D1", "",
                        "B", "0.25", "Giải thích 1"},
                {"TRUE_FALSE", "Câu 2 Đ/S", "",
                        "Ý a", "", "Ý b", "", "Ý c", "", "Ý d", "hinh_d.webp",
                        "Đ,S,Đ,S", "1.0", ""},
                {"SHORT_ANSWER", "Câu 3 điền số", "hinh3.png",
                        "", "", "", "", "", "", "", "",
                        "-1,5|-1.5", "0.5", "Giải thích 3"}
        });

        QuizParseResult res = parser.parse(new ByteArrayInputStream(xlsx), "de_thpt.xlsx");

        assertEquals(3, res.questions().size());
        QuizQuestionInput q1 = res.questions().get(0);
        assertEquals("hinh1.png", q1.pendingImage());
        assertEquals(4, q1.options().size());
        assertTrue(q1.options().get(1).correct());
        assertEquals("opt_b.jpg", q1.options().get(1).pendingImage());

        QuizQuestionInput q2 = res.questions().get(1);
        assertEquals(QuestionType.TRUE_FALSE, q2.type());
        assertEquals("a", q2.options().get(0).label());
        assertTrue(q2.options().get(0).correct());
        assertEquals(false, q2.options().get(1).correct());
        assertEquals("hinh_d.webp", q2.options().get(3).pendingImage());

        QuizQuestionInput q3 = res.questions().get(2);
        assertEquals(QuestionType.SHORT_ANSWER, q3.type());
        assertEquals("-1,5|-1.5", q3.correctAnswer());
        assertEquals(new BigDecimal("0.5"), q3.points());
        assertEquals("hinh3.png", q3.pendingImage());

        assertEquals(List.of("hinh1.png", "opt_b.jpg", "hinh_d.webp", "hinh3.png"), res.missingImages());
    }

    @Test
    void parse_invalidTrueFalseAnswer_throwsBadRequest() throws Exception {
        byte[] xlsx = buildWorkbook(new String[][]{
                {"TRUE_FALSE", "Câu Đ/S thiếu ý", "",
                        "Ý a", "", "Ý b", "", "Ý c", "", "Ý d", "",
                        "Đ,S,Đ", "1.0", ""}
        });

        AppException ex = assertThrows(AppException.class,
                () -> parser.parse(new ByteArrayInputStream(xlsx), "bad.xlsx"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    private static byte[] buildWorkbook(String[][] rows) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sh = wb.createSheet("quiz");
            Row header = sh.createRow(0);
            for (int c = 0; c < QuizExcelParser.HEADER_14.length; c++) {
                header.createCell(c).setCellValue(QuizExcelParser.HEADER_14[c]);
            }
            for (int r = 0; r < rows.length; r++) {
                Row row = sh.createRow(r + 1);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }
}
