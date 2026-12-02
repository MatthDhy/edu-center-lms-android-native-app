package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.course.Enrollment;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuizDtos.BatchImagesUploadResponse;
import com.celehub.backend.quiz.QuizDtos.QuizOptionInput;
import com.celehub.backend.quiz.QuizDtos.QuizQuestionInput;
import com.celehub.backend.quiz.QuizDtos.QuizSessionDto;
import com.celehub.backend.quiz.QuizDtos.UploadedImageDto;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

@ExtendWith(MockitoExtension.class)
class QuizServiceContractTest {

    @Mock private QuizRepository quizRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private QuestionOptionRepository optionRepository;
    @Mock private QuizAttemptRepository attemptRepository;
    @Mock private StudentAnswerRepository answerRepository;
    @Mock private QuizShareRepository shareRepository;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private CourseService courseService;
    @Mock private NotificationService notificationService;
    @Mock private ImageProcessor imageProcessor;
    @Mock private StorageService storageService;

    private QuizService quizService;
    private QuizExcelParser excelParser;

    @BeforeEach
    void setUp() {
        excelParser = new QuizExcelParser();
        quizService = new QuizService(
                quizRepository, questionRepository, optionRepository, attemptRepository,
                answerRepository, shareRepository, enrollmentRepository, userRepository, courseService,
                notificationService, excelParser, List.of(excelParser), imageProcessor, storageService);
    }

    @Test
    void start_doesNotLeakCorrectAnswerOrIsCorrectInJson() throws Exception {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);

        Quiz quiz = new Quiz(course, "Đề thi thử", null, 30,
                LocalDateTime.now().minusMinutes(5), LocalDateTime.now().plusHours(1));
        quiz.setPublished(true);
        setId(quiz, 100L);

        Question qMcq = new Question(quiz, QuestionType.MCQ, new BigDecimal("0.25"), "1+1=?", "Giải thích bí mật", 1, null);
        setId(qMcq, 201L);
        QuestionOption o1 = new QuestionOption(qMcq, "A", "2", true);
        setId(o1, 301L);
        QuestionOption o2 = new QuestionOption(qMcq, "B", "3", false);
        setId(o2, 302L);
        qMcq.addOption(o1);
        qMcq.addOption(o2);

        Question qSa = new Question(quiz, QuestionType.SHORT_ANSWER, new BigDecimal("0.5"), "2+2=?", "Bí mật", 2, "4");
        setId(qSa, 202L);

        when(quizRepository.findDetail(100L)).thenReturn(Optional.of(quiz));
        when(enrollmentRepository.existsByCourseIdAndStudentIdAndStatus(3L, 10L, Enrollment.ACTIVE)).thenReturn(true);
        when(attemptRepository.lockByQuizAndStudent(100L, 10L)).thenReturn(Optional.empty());
        when(questionRepository.countByQuizId(100L)).thenReturn(2L);
        when(userRepository.getReferenceById(10L)).thenReturn(new User());
        when(attemptRepository.save(any(QuizAttempt.class))).thenAnswer(inv -> {
            QuizAttempt a = inv.getArgument(0);
            setId(a, 500L);
            return a;
        });
        when(questionRepository.findByQuizWithOptions(100L)).thenReturn(List.of(qMcq, qSa));
        when(answerRepository.findByAttemptId(500L)).thenReturn(List.of());

        QuizSessionDto session = quizService.start(student, 100L);

        assertFalse(session.finished());
        assertEquals(2, session.questions().size());
        ObjectMapper om = new ObjectMapper().registerModule(new JavaTimeModule());
        String json = om.writeValueAsString(session.questions());
        assertFalse(json.contains("correctAnswer"));
        assertFalse(json.contains("\"correct\""));
        assertFalse(json.contains("Giải thích bí mật"));
    }

    @Test
    void replaceQuestions_preservesImageUrlWidthHeightOnQuestionAndOptions() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);
        Quiz quiz = new Quiz(course, "Đề 1", null, 45, null, null);
        setId(quiz, 77L);

        when(quizRepository.findDetail(77L)).thenReturn(Optional.of(quiz));
        when(attemptRepository.countByQuizId(77L)).thenReturn(0L);
        when(questionRepository.findByQuizWithOptions(77L)).thenReturn(List.of());

        List<QuizQuestionInput> inputs = List.of(new QuizQuestionInput(
                QuestionType.MCQ,
                new BigDecimal("0.25"),
                "Câu có ảnh đã upload",
                null,
                "https://cdn.example/quiz/77/q1.png", 640, 320, null,
                null,
                List.of(
                        new QuizOptionInput("A", "Đáp án A", true, "https://cdn.example/quiz/77/a.png", 200, 80, null),
                        new QuizOptionInput("B", "Đáp án B", false, null, null, null, null)
                )));

        quizService.replaceQuestions(teacher, 77L, inputs);

        ArgumentCaptor<Question> captor = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).save(captor.capture());
        Question saved = captor.getValue();
        assertEquals("https://cdn.example/quiz/77/q1.png", saved.getImageUrl());
        assertEquals(640, saved.getImageWidth());
        assertEquals(320, saved.getImageHeight());
        assertNull(saved.getPendingImage());

        QuestionOption savedOptA = saved.getOptions().get(0);
        assertEquals("https://cdn.example/quiz/77/a.png", savedOptA.getImageUrl());
        assertEquals(200, savedOptA.getImageWidth());
        assertEquals(80, savedOptA.getImageHeight());
    }

    @Test
    void publish_withPendingImage_throwsConflictListingMissingFilenames() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);
        Quiz quiz = new Quiz(course, "Đề thiếu ảnh", null, 30, null, LocalDateTime.now().plusDays(1));
        setId(quiz, 88L);

        Question q = new Question(quiz, QuestionType.MCQ, null, "Câu 1", null, 1, null);
        q.setImage(null, null, null, "hinh_cau1.png");

        when(quizRepository.findDetail(88L)).thenReturn(Optional.of(quiz));
        when(questionRepository.countByQuizId(88L)).thenReturn(1L);
        when(questionRepository.findByQuizWithOptions(88L)).thenReturn(List.of(q));

        AppException ex = assertThrows(AppException.class, () -> quizService.publish(teacher, 88L));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertTrue(ex.getMessage().contains("hinh_cau1.png"));
    }

    @Test
    void uploadSingleImage_returnsUrlWidthHeight() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);
        Quiz quiz = new Quiz(course, "Đề ảnh lẻ", null, 30, null, null);
        setId(quiz, 91L);

        MockMultipartFile file = new MockMultipartFile("file", "formula.png", "image/png", new byte[]{1, 2, 3});
        when(quizRepository.findDetail(91L)).thenReturn(Optional.of(quiz));
        when(imageProcessor.process(file, ImageProcessor.ImageProfile.QUIZ))
                .thenReturn(new ImageProcessor.ProcessedImage(new byte[]{9, 9}, "image/png", "png", 320, 96));
        when(storageService.uploadBytes(any(), eq("image/png"), eq("png"), eq("quiz/91"), eq("formula.png")))
                .thenReturn("https://cdn.example/quiz/91/abc.png");

        UploadedImageDto dto = quizService.uploadSingleImage(teacher, 91L, file);

        assertEquals("https://cdn.example/quiz/91/abc.png", dto.url());
        assertEquals(320, dto.width());
        assertEquals(96, dto.height());
    }

    @Test
    void uploadBatchImages_zipMatchesCaseInsensitiveAndClearsPendingImage() throws Exception {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);
        Quiz quiz = new Quiz(course, "Đề ZIP", null, 30, null, null);
        setId(quiz, 92L);

        Question q = new Question(quiz, QuestionType.SHORT_ANSWER, null, "Câu 1", null, 1, "5");
        q.setImage(null, null, null, "Hinh1.png");
        Question q2 = new Question(quiz, QuestionType.SHORT_ANSWER, null, "Câu 2", null, 2, "6");
        q2.setImage(null, null, null, "thieu.png");

        when(quizRepository.findDetail(92L)).thenReturn(Optional.of(quiz));
        when(questionRepository.findByQuizWithOptions(92L)).thenReturn(List.of(q, q2));
        when(imageProcessor.process(any(byte[].class), eq(ImageProcessor.ImageProfile.QUIZ)))
                .thenReturn(new ImageProcessor.ProcessedImage(new byte[]{5, 6}, "image/png", "png", 400, 200));
        when(storageService.uploadBytes(any(), eq("image/png"), eq("png"), eq("quiz/92"), eq("hinh1.png")))
                .thenReturn("https://cdn.example/quiz/92/h1.png");

        ByteArrayOutputStream zipBaos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(zipBaos)) {
            zos.putNextEntry(new ZipEntry("images/hinh1.png"));
            zos.write(new byte[]{1, 2, 3});
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("extra.jpg"));
            zos.write(new byte[]{4, 5, 6});
            zos.closeEntry();
        }
        MockMultipartFile zipFile = new MockMultipartFile("zip", "bundle.zip", "application/zip", zipBaos.toByteArray());

        BatchImagesUploadResponse res = quizService.uploadBatchImages(teacher, 92L, null, zipFile);

        assertEquals(1, res.matched());
        assertEquals(List.of("extra.jpg"), res.unmatchedUploaded());
        assertEquals(List.of("thieu.png"), res.stillMissing());
        assertEquals("https://cdn.example/quiz/92/h1.png", q.getImageUrl());
        assertEquals(400, q.getImageWidth());
        assertEquals(200, q.getImageHeight());
        assertNull(q.getPendingImage());
        verify(questionRepository).saveAll(anyList());
    }

    @Test
    void delete_doesNotDeleteStorageFiles() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);
        Quiz quiz = new Quiz(course, "Đề xóa", null, 30, null, null);
        setId(quiz, 95L);

        when(quizRepository.findDetail(95L)).thenReturn(Optional.of(quiz));
        when(attemptRepository.countByQuizId(95L)).thenReturn(0L);

        quizService.delete(teacher, 95L);

        verify(quizRepository).delete(quiz);
        verify(storageService, never()).delete(any());
    }

    private static void setId(Object entity, Long id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
