package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import javax.imageio.ImageIO;

import org.apache.poi.common.usermodel.PictureType;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.xmlbeans.XmlCursor;
import org.junit.jupiter.api.Test;

import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;

class QuizWordParserTest {

    @Test
    void parse_3PartsWith2x2TableEmbeddedPngAndWmfOmmlWarnings() throws Exception {
        ImageProcessor imageProcessor = new ImageProcessor();
        StorageService storageService = mock(StorageService.class);
        when(storageService.uploadBytes(any(), eq("image/png"), eq("png"), eq("quiz/word-import"), any()))
                .thenReturn("https://cdn.example/quiz/word-import/img1.png");

        QuizWordParser parser = new QuizWordParser(imageProcessor, storageService);

        byte[] docx = buildSampleDocx();
        QuizParseResult res = parser.parse(new ByteArrayInputStream(docx), "de_thpt.docx");

        assertTrue(parser.supports("docx"));
        assertFalse(parser.supports("tex"));
        assertEquals(3, res.questions().size());

        // Phần I: MCQ với bảng 2x2 + ảnh PNG nhúng + tô đỏ gạch chân đáp án B
        QuizQuestionInput q1 = res.questions().get(0);
        assertEquals(QuestionType.MCQ, q1.type());
        assertEquals("https://cdn.example/quiz/word-import/img1.png", q1.imageUrl());
        assertEquals(320, q1.imageWidth());
        assertEquals(120, q1.imageHeight());
        assertEquals(4, q1.options().size());
        assertFalse(q1.options().get(0).correct());
        assertTrue(q1.options().get(1).correct());
        assertEquals("Nghiệm là B.", q1.explanation());

        // Phần II: TRUE_FALSE
        QuizQuestionInput q2 = res.questions().get(1);
        assertEquals(QuestionType.TRUE_FALSE, q2.type());
        assertEquals(4, q2.options().size());
        assertTrue(q2.options().get(0).correct());
        assertFalse(q2.options().get(1).correct());
        assertTrue(q2.options().get(2).correct());
        assertFalse(q2.options().get(3).correct());

        // Phần III: SHORT_ANSWER với OMML + WMF -> cảnh báo + missingImages
        QuizQuestionInput q3 = res.questions().get(2);
        assertEquals(QuestionType.SHORT_ANSWER, q3.type());
        assertEquals("-1,5", q3.correctAnswer());
        assertNotNull(q3.pendingImage());
        assertFalse(res.missingImages().isEmpty());
        assertTrue(res.warnings().stream().anyMatch(w -> w.contains("WMF/EMF")));
        assertTrue(res.warnings().stream().anyMatch(w -> w.contains("OMML")));
    }

    @Test
    void template_generatesValidDocxThatParsesCleanlyAcross3Types() {
        ImageProcessor imageProcessor = new ImageProcessor();
        StorageService storageService = mock(StorageService.class);
        QuizWordParser parser = new QuizWordParser(imageProcessor, storageService);

        byte[] docx = parser.template();
        assertTrue(docx != null && docx.length > 0);

        QuizParseResult res = parser.parse(new ByteArrayInputStream(docx), "quiz_template.docx");
        assertEquals(3, res.questions().size());
        assertEquals(QuestionType.MCQ, res.questions().get(0).type());
        assertEquals(QuestionType.TRUE_FALSE, res.questions().get(1).type());
        assertEquals(QuestionType.SHORT_ANSWER, res.questions().get(2).type());
        assertTrue(res.warnings().isEmpty());
        assertTrue(res.missingImages().isEmpty());
    }

    private static byte[] buildSampleDocx() throws Exception {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // PHẦN I
            doc.createParagraph().createRun().setText("PHẦN I. Câu trắc nghiệm nhiều phương án lựa chọn");
            XWPFParagraph q1p = doc.createParagraph();
            q1p.createRun().setText("Câu 1: Quan sát đồ thị dưới đây, giá trị cực đại là:");
            ByteArrayOutputStream pngBaos = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(320, 120, BufferedImage.TYPE_INT_ARGB), "png", pngBaos);
            XWPFRun picRun = q1p.createRun();
            picRun.addPicture(new ByteArrayInputStream(pngBaos.toByteArray()),
                    PictureType.PNG, "graph.png", Units.toEMU(160), Units.toEMU(60));

            // Bảng 2x2 ngay sau Câu 1 (kiểm tra thứ tự getBodyElements)
            XWPFTable tbl = doc.createTable(2, 2);
            tbl.getRow(0).getCell(0).setText("A. 1");
            XWPFParagraph bCellP = tbl.getRow(0).getCell(1).getParagraphs().get(0);
            XWPFRun bRun = bCellP.createRun();
            bRun.setText("B. 2");
            bRun.setUnderline(UnderlinePatterns.SINGLE);
            bRun.setColor("FF0000");
            tbl.getRow(1).getCell(0).setText("C. 3");
            tbl.getRow(1).getCell(1).setText("D. 4");

            doc.createParagraph().createRun().setText("Lời giải: Nghiệm là B.");

            // PHẦN II
            doc.createParagraph().createRun().setText("PHẦN II. Câu trắc nghiệm đúng sai");
            doc.createParagraph().createRun().setText("Câu 2: Xét tính đúng sai của các khẳng định sau:");
            doc.createParagraph().createRun().setText("a) 1 + 1 = 2");
            doc.createParagraph().createRun().setText("b) 2 + 2 = 5");
            doc.createParagraph().createRun().setText("c) 3 + 3 = 6");
            doc.createParagraph().createRun().setText("d) 4 + 4 = 9");
            doc.createParagraph().createRun().setText("Đáp án: Đ,S,Đ,S");

            // PHẦN III (chứa OMML + WMF)
            doc.createParagraph().createRun().setText("PHẦN III. Câu trắc nghiệm trả lời ngắn");
            XWPFParagraph q3p = doc.createParagraph();
            q3p.createRun().setText("Câu 3: Tìm giá trị nhỏ nhất của hàm số.");
            // Chèn thẻ m:oMath mô phỏng công thức OMML
            try (XmlCursor cursor = q3p.getCTP().newCursor()) {
                cursor.toEndToken();
                cursor.beginElement("oMath", "http://schemas.openxmlformats.org/officeDocument/2006/math");
                cursor.insertChars("x^2");
            }
            // Chèn ảnh WMF giả lập MathType
            XWPFRun wmfRun = q3p.createRun();
            wmfRun.addPicture(new ByteArrayInputStream(new byte[]{1, 2, 3, 4}),
                    PictureType.WMF, "eq1.wmf", Units.toEMU(50), Units.toEMU(20));
            doc.createParagraph().createRun().setText("Đáp án: -1,5");

            doc.write(out);
            return out.toByteArray();
        }
    }
}
