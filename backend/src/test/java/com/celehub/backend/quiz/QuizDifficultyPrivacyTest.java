package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
import com.celehub.backend.quiz.QuizDtos.QuizReviewDto;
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
class QuizDifficultyPrivacyTest {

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
    void start_hidesDifficultyWhenShowDifficultyFalseAndExposesWhenTrue() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);

        Quiz quiz = new Quiz(course, "Đề thi", null, 30, null, LocalDateTime.now().plusHours(1));
        quiz.setPublished(true);
        quiz.setMode(QuizMode.EXAM);
        quiz.setShowDifficultyToStudents(false);
        setId(quiz, 100L);

        Question q = new Question(quiz, QuestionType.SHORT_ANSWER, BigDecimal.ONE, "1+1=?", null, 1, "2");
        q.setDifficulty(QuestionDifficulty.VDC);
        setId(q, 200L);

        when(quizRepository.findDetail(100L)).thenReturn(Optional.of(quiz));
        when(enrollmentRepository.existsByCourseIdAndStudentIdAndStatus(3L, 10L, Enrollment.ACTIVE)).thenReturn(true);
        when(enrollmentRepository.lockActive(3L, 10L)).thenReturn(Optional.of(mock(Enrollment.class)));
        when(attemptRepository.findActiveByQuizAndStudent(100L, 10L)).thenReturn(Optional.empty());
        when(attemptRepository.findByQuizAndStudentOrderByAttemptNoDesc(100L, 10L)).thenReturn(List.of());
        when(attemptRepository.findMaxAttemptNo(100L, 10L)).thenReturn(0);
        when(questionRepository.countByQuizId(100L)).thenReturn(1L);
        when(userRepository.getReferenceById(10L)).thenReturn(new User());
        when(attemptRepository.save(any(QuizAttempt.class))).thenAnswer(inv -> {
            QuizAttempt a = inv.getArgument(0);
            setId(a, 500L);
            return a;
        });
        when(questionRepository.findByQuizWithOptions(100L)).thenReturn(List.of(q));
        when(answerRepository.findByAttemptId(500L)).thenReturn(List.of());

        QuizSessionDto hiddenSession = quizService.start(student, 100L);
        assertNull(hiddenSession.questions().get(0).difficulty());

        quiz.setShowDifficultyToStudents(true);
        QuizSessionDto visibleSession = quizService.start(student, 100L);
        assertEquals(QuestionDifficulty.VDC, visibleSession.questions().get(0).difficulty());
    }

    @Test
    void review_hidesDifficultyForStudentWhenFalseButShowsToTeacher() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);

        Quiz quiz = new Quiz(course, "Đề thi", null, 30, null, null);
        quiz.setMode(QuizMode.EXAM);
        quiz.setRevealPolicy(RevealPolicy.AFTER_SUBMIT);
        quiz.setShowDifficultyToStudents(false);
        setId(quiz, 101L);

        User u = new User();
        u.setId(10L);
        QuizAttempt attempt = new QuizAttempt(quiz, u, LocalDateTime.now().minusMinutes(5), LocalDateTime.now().plusMinutes(25));
        attempt.finish(BigDecimal.TEN, LocalDateTime.now(), false);
        setId(attempt, 501L);

        Question q = new Question(quiz, QuestionType.SHORT_ANSWER, BigDecimal.TEN, "1+1=?", null, 1, "2");
        q.setDifficulty(QuestionDifficulty.TH);
        setId(q, 201L);

        when(attemptRepository.findDetail(501L)).thenReturn(Optional.of(attempt));
        when(questionRepository.findByQuizWithOptions(101L)).thenReturn(List.of(q));
        when(answerRepository.findByAttemptId(501L)).thenReturn(List.of());

        QuizReviewDto studentRev = quizService.review(student, 501L);
        assertNull(studentRev.questions().get(0).difficulty());
        assertEquals(3L, studentRev.courseId());

        QuizReviewDto teacherRev = quizService.review(teacher, 501L);
        assertEquals(QuestionDifficulty.TH, teacherRev.questions().get(0).difficulty());
    }

    @Test
    void update_changingShowDifficultyOnExamWithAttempts_throwsConflict() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);
        Quiz exam = new Quiz(course, "Đề KT", null, 30, null, null);
        exam.setMode(QuizMode.EXAM);
        exam.setShowDifficultyToStudents(false);
        setId(exam, 102L);

        when(quizRepository.findDetail(102L)).thenReturn(Optional.of(exam));
        when(attemptRepository.countByQuizId(102L)).thenReturn(1L);

        AppException ex = assertThrows(AppException.class,
                () -> quizService.update(teacher, 102L, new UpdateQuizRequest(
                        null, null, null, null, null, null, null, null, null, null, null, true, null)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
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
