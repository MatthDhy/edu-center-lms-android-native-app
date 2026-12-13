package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.junit.jupiter.api.Test;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuizDtos.QuizDto;
import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;
import com.celehub.backend.quiz.QuizDtos.UpdateQuizDeadlineRequest;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.topic.TopicService;
import com.celehub.backend.user.Role;

class QuizImportEnhancedTest {

    @Test
    void wordParser_convertsDataTableToMarkdownTable() throws Exception {
        ImageProcessor imageProcessor = new ImageProcessor();
        StorageService storageService = mock(StorageService.class);
        QuizWordParser parser = new QuizWordParser(imageProcessor, storageService);

        byte[] docx;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.createParagraph().createRun().setText("PHẦN I. Câu trắc nghiệm");
            doc.createParagraph().createRun().setText("Câu 1: Mẫu số liệu ghép nhóm được cho trong bảng sau:");
            XWPFTable tbl = doc.createTable(2, 4);
            String[] r0 = {"Nhóm", "[5; 6)", "[6; 7)", "[7; 8)"};
            String[] r1 = {"Tần số", "10", "14", "19"};
            for (int c = 0; c < 4; c++) {
                tbl.getRow(0).getCell(c).setText(r0[c]);
                tbl.getRow(1).getCell(c).setText(r1[c]);
            }
            doc.createParagraph().createRun().setText("Tổng số phần tử của mẫu là:");
            doc.createParagraph().createRun().setText("A. 43");
            doc.createParagraph().createRun().setText("B. 30");
            doc.createParagraph().createRun().setText("C. 24");
            doc.createParagraph().createRun().setText("D. 19");
            doc.createParagraph().createRun().setText("Đáp án: A");
            doc.write(out);
            docx = out.toByteArray();
        }

        QuizParseResult res = parser.parse(new ByteArrayInputStream(docx), "table.docx");
        assertEquals(1, res.questions().size());
        String content = res.questions().get(0).content();
        assertTrue(content.contains("| Nhóm | [5; 6) | [6; 7) | [7; 8) |"), content);
        assertTrue(content.contains("| --- | --- | --- | --- |"), content);
        assertTrue(content.contains("| Tần số | 10 | 14 | 19 |"), content);
        assertTrue(content.contains("Tổng số phần tử của mẫu là:"));
    }

    @Test
    void latexParser_convertsTabularAndRendersTikz() {
        TikzRenderService tikz = mock(TikzRenderService.class);
        when(tikz.extractAndRender(anyString(), eq(1), any(), any(), anyBoolean()))
                .thenReturn(new TikzRenderService.TikzExtractionResult(
                        "Cho hàm số $y=f(x)$ có đồ thị như hình:",
                        "https://cdn.example/quiz/tikz/q1.png",
                        600,
                        420,
                        null));
        when(tikz.extractAndRender(anyString(), eq(2), any(), any(), anyBoolean()))
                .thenAnswer(inv -> new TikzRenderService.TikzExtractionResult(inv.getArgument(0), null, null, null, null));

        QuizLatexParser parser = new QuizLatexParser(tikz);
        String tex = """
                \\begin{ex}
                  Cho hàm số $y=f(x)$ có đồ thị như hình:
                  \\begin{tikzpicture}
                    \\draw (0,0) -- (1,1);
                  \\end{tikzpicture}
                  \\choice
                    {\\True $1$}
                    {$2$}
                    {$3$}
                    {$4$}
                \\end{ex}
                \\begin{ex}
                  Thống kê bảng sau:
                  \\begin{tabular}{|l|c|c|}
                    \\hline
                    \\textbf{Lương} & $[10;15)$ & $[15;20)$ \\\\
                    \\hline
                    \\textbf{Số người} & $15$ & $18$ \\\\
                    \\hline
                  \\end{tabular}
                  \\shortans{33}
                \\end{ex}
                """;

        QuizParseResult res = parser.parse(new ByteArrayInputStream(tex.getBytes(StandardCharsets.UTF_8)), "de.tex");
        assertEquals(2, res.questions().size());

        QuizQuestionInput q1 = res.questions().get(0);
        assertEquals("https://cdn.example/quiz/tikz/q1.png", q1.imageUrl());
        assertEquals(600, q1.imageWidth());
        assertNull(q1.pendingImage());
        assertFalse(q1.content().contains("\\begin{tikzpicture}"));

        QuizQuestionInput q2 = res.questions().get(1);
        assertTrue(q2.content().contains("| Lương | $[10;15)$ | $[15;20)$ |"), q2.content());
        assertTrue(q2.content().contains("| Số người | $15$ | $18$ |"), q2.content());
        assertFalse(q2.content().contains("\\begin{tabular}"));
    }

    @Test
    void excelParser_convertsPipeTablesAndHandlesTikzFallback() throws Exception {
        ImageProcessor ip = new ImageProcessor();
        StorageService ss = mock(StorageService.class);
        TikzRenderService tikzDisabled = new TikzRenderService(ip, ss, false);
        QuizExcelParser parser = new QuizExcelParser(tikzDisabled);

        byte[] xlsx;
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sh = wb.createSheet("quiz");
            Row h = sh.createRow(0);
            for (int c = 0; c < QuizExcelParser.HEADER_14.length; c++) {
                h.createCell(c).setCellValue(QuizExcelParser.HEADER_14[c]);
            }
            Row r1 = sh.createRow(1);
            r1.createCell(0).setCellValue("MCQ");
            r1.createCell(1).setCellValue(
                    "Mẫu số liệu:\nQuãng đường: $[2;3)$ | $[3;4)$\nSố ngày: $3$ | $6$\nTính tổng:");
            r1.createCell(3).setCellValue("9");
            r1.createCell(5).setCellValue("6");
            r1.createCell(11).setCellValue("A");

            Row r2 = sh.createRow(2);
            r2.createCell(0).setCellValue("MCQ");
            r2.createCell(1).setCellValue("Đồ thị hàm số:\n\\begin{tikzpicture}\n\\draw (0,0)--(1,1);\n\\end{tikzpicture}");
            r2.createCell(3).setCellValue("A");
            r2.createCell(5).setCellValue("B");
            r2.createCell(11).setCellValue("B");

            wb.write(out);
            xlsx = out.toByteArray();
        }

        QuizParseResult res = parser.parse(new ByteArrayInputStream(xlsx), "de1.xlsx");
        assertEquals(2, res.questions().size());
        assertTrue(res.questions().get(0).content().contains("| Quãng đường | $[2;3)$ | $[3;4)$ |"));
        assertTrue(res.questions().get(0).content().contains("| --- | --- | --- |"));
        assertTrue(res.questions().get(0).content().contains("| Số ngày | $3$ | $6$ |"));

        assertFalse(res.questions().get(1).content().contains("\\begin{tikzpicture}"));
        assertEquals("tikz_cau_2.png", res.questions().get(1).pendingImage());
        assertTrue(res.missingImages().contains("tikz_cau_2.png"));
        assertFalse(res.warnings().isEmpty());
    }

    @Test
    void tableFormatter_escapesAbsoluteBarsInsideMathCells() {
        String md = QuizTableFormatter.toMarkdownTable(List.of(
                List.of("Giá trị", "$|x|$"),
                List.of("Số lượng", "$5$")));
        assertTrue(md.contains("$\\|x\\|$"), md);
    }

    @Test
    void updateDeadline_allowsPublishedQuizWithAttemptsAndValidatesWindow() throws Exception {
        QuizRepository quizRepository = mock(QuizRepository.class);
        QuestionRepository questionRepository = mock(QuestionRepository.class);
        QuestionOptionRepository optionRepository = mock(QuestionOptionRepository.class);
        QuizAttemptRepository attemptRepository = mock(QuizAttemptRepository.class);
        QuizAttemptCheckRepository checkRepository = mock(QuizAttemptCheckRepository.class);
        StudentAnswerRepository answerRepository = mock(StudentAnswerRepository.class);
        QuizShareRepository shareRepository = mock(QuizShareRepository.class);
        EnrollmentRepository enrollmentRepository = mock(EnrollmentRepository.class);
        com.celehub.backend.user.UserRepository userRepository = mock(com.celehub.backend.user.UserRepository.class);
        CourseService courseService = mock(CourseService.class);
        NotificationService notificationService = mock(NotificationService.class);
        ImageProcessor imageProcessor = mock(ImageProcessor.class);
        StorageService storageService = mock(StorageService.class);
        TopicService topicService = mock(TopicService.class);
        QuizExcelParser excelParser = new QuizExcelParser();

        QuizService quizService = new QuizService(
                quizRepository, questionRepository, optionRepository, attemptRepository, checkRepository,
                answerRepository, shareRepository, enrollmentRepository, userRepository, courseService,
                notificationService, excelParser, List.of(excelParser), imageProcessor, storageService, topicService);

        AuthUser teacher = new AuthUser(5L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(1L);
        when(course.getCourseName()).thenReturn("Toán 12");

        LocalDateTime start = LocalDateTime.of(2026, 12, 10, 8, 0);
        Quiz quiz = new Quiz(course, "Đề kiểm tra", null, 45, start, LocalDateTime.of(2026, 12, 12, 23, 59));
        quiz.setPublished(true);
        Field f = Quiz.class.getDeclaredField("id");
        f.setAccessible(true);
        f.set(quiz, 77L);

        when(quizRepository.findDetail(77L)).thenReturn(Optional.of(quiz));
        when(questionRepository.countByQuizId(77L)).thenReturn(22L);

        LocalDateTime extended = LocalDateTime.of(2026, 12, 20, 23, 59);
        QuizDto updated = quizService.updateDeadline(teacher, 77L, new UpdateQuizDeadlineRequest(extended));
        assertEquals(extended, updated.endTime());

        // Bỏ hạn nộp (null) vẫn hợp lệ
        QuizDto cleared = quizService.updateDeadline(teacher, 77L, new UpdateQuizDeadlineRequest(null));
        assertNull(cleared.endTime());

        // endTime <= startTime -> 400 Bad Request
        assertThrows(AppException.class, () ->
                quizService.updateDeadline(teacher, 77L, new UpdateQuizDeadlineRequest(start.minusHours(1))));
    }
}
