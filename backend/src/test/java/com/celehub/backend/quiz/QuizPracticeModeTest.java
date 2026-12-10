package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.course.Enrollment;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuizDtos.AnswerRequest;
import com.celehub.backend.quiz.QuizDtos.CheckQuestionRequest;
import com.celehub.backend.quiz.QuizDtos.QuestionCheckDto;
import com.celehub.backend.quiz.QuizDtos.QuizDto;
import com.celehub.backend.quiz.QuizDtos.QuizSessionDto;
import com.celehub.backend.quiz.QuizDtos.UpdateQuizRequest;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.topic.TopicService;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class QuizPracticeModeTest {

    @Mock private QuizRepository quizRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private QuestionOptionRepository optionRepository;
    @Mock private QuizAttemptRepository attemptRepository;
    @Mock private QuizAttemptCheckRepository attemptCheckRepository;
    @Mock private StudentAnswerRepository answerRepository;
    @Mock private QuizShareRepository shareRepository;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private CourseService courseService;
    @Mock private NotificationService notificationService;
    @Mock private ImageProcessor imageProcessor;
    @Mock private StorageService storageService;
    @Mock private TopicService topicService;

    private QuizService quizService;

    @BeforeEach
    void setUp() {
        QuizExcelParser excelParser = new QuizExcelParser();
        quizService = new QuizService(
                quizRepository, questionRepository, optionRepository, attemptRepository,
                attemptCheckRepository, answerRepository, shareRepository, enrollmentRepository, userRepository,
                courseService, notificationService, excelParser, List.of(excelParser), imageProcessor, storageService,
                topicService);
    }

    @Test
    void practice_allowsUnlimitedAttemptsWithoutExitPenaltyAndNullDuration() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Course course = mockCourse(3L, "Toán 12A");
        Quiz practice = new Quiz(course, "Ôn tập hàm số", null, null, null, null);
        practice.setPublished(true);
        practice.setMode(QuizMode.PRACTICE);
        practice.setRevealPolicy(RevealPolicy.AFTER_SUBMIT);
        setId(practice, 100L);

        Question q = new Question(practice, QuestionType.SHORT_ANSWER, new BigDecimal("10"), "1+1=?", "2", 1, "2");
        setId(q, 200L);

        when(quizRepository.findDetail(100L)).thenReturn(Optional.of(practice));
        when(enrollmentRepository.existsByCourseIdAndStudentIdAndStatus(3L, 10L, Enrollment.ACTIVE)).thenReturn(true);
        when(enrollmentRepository.lockActive(3L, 10L)).thenReturn(Optional.of(mock(Enrollment.class)));
        when(attemptRepository.findActiveByQuizAndStudent(100L, 10L)).thenReturn(Optional.empty());
        when(questionRepository.countByQuizId(100L)).thenReturn(1L);
        when(attemptRepository.findMaxAttemptNo(100L, 10L)).thenReturn(1);
        when(userRepository.getReferenceById(10L)).thenReturn(new User());
        when(attemptRepository.save(any(QuizAttempt.class))).thenAnswer(inv -> {
            QuizAttempt a = inv.getArgument(0);
            setId(a, 502L);
            return a;
        });
        when(questionRepository.findByQuizWithOptions(100L)).thenReturn(List.of(q));
        when(answerRepository.findByAttemptId(502L)).thenReturn(List.of());
        when(attemptCheckRepository.findByAttemptId(502L)).thenReturn(List.of());

        QuizSessionDto session = quizService.start(student, 100L);

        assertEquals(QuizMode.PRACTICE, session.mode());
        assertEquals(2, session.attemptNo());
        assertEquals(-1L, session.remainingSeconds());
        assertNull(session.endsAt());
        assertEquals(0, session.maxExits());
    }

    @Test
    void checkQuestion_onPracticeGradesAndLocksQuestionAgainstSaveAnswer() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Course course = mockCourse(3L, "Toán 12A");
        Quiz practice = new Quiz(course, "Ôn tập", null, null, null, null);
        practice.setMode(QuizMode.PRACTICE);
        setId(practice, 101L);

        User u = new User();
        u.setId(10L);
        QuizAttempt attempt = new QuizAttempt(practice, u, LocalDateTime.now().minusMinutes(1), null, QuizMode.PRACTICE, 1);
        setId(attempt, 600L);

        Question q = new Question(practice, QuestionType.MCQ, new BigDecimal("1.0"), "2+2=?", "Bằng 4", 1, null);
        setId(q, 201L);
        QuestionOption optA = new QuestionOption(q, "A", "4", true);
        setId(optA, 301L);
        QuestionOption optB = new QuestionOption(q, "B", "5", false);
        setId(optB, 302L);
        q.addOption(optA);
        q.addOption(optB);

        when(attemptRepository.lockById(600L)).thenReturn(Optional.of(attempt));
        when(questionRepository.findByIdWithOptions(201L)).thenReturn(Optional.of(q));
        when(attemptCheckRepository.existsByAttemptIdAndQuestionId(600L, 201L)).thenReturn(false, true);
        when(answerRepository.findByAttemptId(600L)).thenReturn(List.of(new StudentAnswer(600L, 201L, 301L)));

        QuestionCheckDto check = quizService.checkQuestion(student, 600L, new CheckQuestionRequest(201L));
        assertTrue(check.correct());
        assertTrue(check.locked());
        assertEquals("Bằng 4", check.explanation());
        verify(attemptCheckRepository).save(any(QuizAttemptCheck.class));

        AppException saveEx = assertThrows(AppException.class,
                () -> quizService.saveAnswer(student, 600L, new AnswerRequest(201L, 302L, null, null)));
        assertEquals(HttpStatus.CONFLICT, saveEx.getStatus());
        assertTrue(saveEx.getMessage().contains("khóa"));
    }

    @Test
    void checkQuestion_onExam_throwsConflict() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Quiz exam = new Quiz(mock(Course.class), "Kiểm tra", null, 45, null, null);
        exam.setMode(QuizMode.EXAM);
        User u = new User();
        u.setId(10L);
        QuizAttempt attempt = new QuizAttempt(exam, u, LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(30), QuizMode.EXAM, 1);

        when(attemptRepository.lockById(601L)).thenReturn(Optional.of(attempt));

        AppException ex = assertThrows(AppException.class,
                () -> quizService.checkQuestion(student, 601L, new CheckQuestionRequest(1L)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void publish_practiceWithoutDurationOrEndTime_succeedsWithoutNpe() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mockCourse(3L, "Toán 12A");
        Quiz practice = new Quiz(course, "Đề tự luyện", null, null, null, null);
        practice.setMode(QuizMode.PRACTICE);
        practice.setRevealPolicy(RevealPolicy.AFTER_SUBMIT);
        setId(practice, 102L);

        when(quizRepository.findDetail(102L)).thenReturn(Optional.of(practice));
        when(questionRepository.countByQuizId(102L)).thenReturn(5L);
        when(questionRepository.findByQuizWithOptions(102L)).thenReturn(List.of());
        when(enrollmentRepository.findActiveStudentIds(3L)).thenReturn(List.of(10L));

        QuizDto published = quizService.publish(teacher, 102L);

        assertTrue(published.published());
        assertEquals(QuizMode.PRACTICE, published.mode());
        verify(notificationService).createForUsers(
                eq(List.of(10L)),
                contains("Bài ôn tập mới"),
                contains("không giới hạn"),
                eq(3L),
                eq("QUIZ"),
                eq(102L));
    }

    @Test
    void update_changingModeWhenAttemptsExist_throwsConflict() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mockCourse(3L, "Toán 12A");
        Quiz quiz = new Quiz(course, "Đề 1", null, 30, null, null);
        quiz.setMode(QuizMode.EXAM);
        setId(quiz, 103L);

        when(quizRepository.findDetail(103L)).thenReturn(Optional.of(quiz));
        when(attemptRepository.countByQuizId(103L)).thenReturn(1L);

        AppException ex = assertThrows(AppException.class,
                () -> quizService.update(teacher, 103L, new UpdateQuizRequest(
                        null, null, null, null, null, null, null, null, QuizMode.PRACTICE, null, null, null, null)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    private static Course mockCourse(Long id, String name) {
        Course c = mock(Course.class);
        org.mockito.Mockito.lenient().when(c.getId()).thenReturn(id);
        org.mockito.Mockito.lenient().when(c.getCourseName()).thenReturn(name);
        return c;
    }

    private static void setId(Object entity, Long id) {
        try {
            var f = entity.getClass().getDeclaredField("id");
            f.setAccessible(true);
            f.set(entity, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
