package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.course.Enrollment;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuizDtos.DifficultyStatDto;
import com.celehub.backend.quiz.QuizDtos.QuizResultsDto;
import com.celehub.backend.quiz.QuizDtos.QuizReviewDto;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.topic.Topic;
import com.celehub.backend.topic.TopicLevel;
import com.celehub.backend.topic.TopicService;
import com.celehub.backend.topic.TopicStatus;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class QuizDifficultyStatsTest {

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
        QuizLatexParser latexParser = new QuizLatexParser();
        quizService = new QuizService(
                quizRepository, questionRepository, optionRepository, attemptRepository,
                attemptCheckRepository, answerRepository, shareRepository, enrollmentRepository, userRepository,
                courseService, notificationService, excelParser, List.of(excelParser, latexParser),
                imageProcessor, storageService, topicService);
    }

    @Test
    void results_computesDifficultyStatsOnLatestAttemptPerStudent() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);
        when(course.getCourseName()).thenReturn("Toán 12A");

        Quiz quiz = new Quiz(course, "Ôn tập", null, null, null, null);
        quiz.setMode(QuizMode.PRACTICE);
        setId(quiz, 10L);

        Question q1 = new Question(quiz, QuestionType.SHORT_ANSWER, BigDecimal.ONE, "Q1", null, 1, "5");
        q1.setDifficulty(QuestionDifficulty.NB);
        setId(q1, 101L);

        Question q2 = new Question(quiz, QuestionType.SHORT_ANSWER, BigDecimal.ONE, "Q2", null, 2, "10");
        q2.setDifficulty(QuestionDifficulty.VD);
        setId(q2, 102L);

        User student = new User();
        student.setId(20L);
        student.setFullName("Nguyễn Văn A");
        student.setEmail("a@celehub.vn");

        // HV làm 2 lượt PRACTICE: lượt 1 sai hết, lượt 2 đúng Q1 sai Q2 -> chỉ lấy lượt 2
        QuizAttempt a1 = new QuizAttempt(quiz, student, LocalDateTime.now().minusHours(2), null, QuizMode.PRACTICE, 1);
        a1.finish(BigDecimal.ZERO, LocalDateTime.now().minusHours(1), false);
        setId(a1, 1001L);

        QuizAttempt a2 = new QuizAttempt(quiz, student, LocalDateTime.now().minusMinutes(30), null, QuizMode.PRACTICE, 2);
        a2.finish(new BigDecimal("5.00"), LocalDateTime.now().minusMinutes(20), false);
        setId(a2, 1002L);

        when(quizRepository.findDetail(10L)).thenReturn(Optional.of(quiz));
        when(enrollmentRepository.findActiveByCourse(3L)).thenReturn(List.of(new Enrollment(course, student)));
        when(attemptRepository.findByQuiz(10L)).thenReturn(List.of(a1, a2));
        when(questionRepository.findByQuizWithOptions(10L)).thenReturn(List.of(q1, q2));
        when(answerRepository.findByAttemptIdIn(List.of(1002L))).thenReturn(List.of(
                StudentAnswer.forShortAnswer(1002L, 101L, "5"),
                StudentAnswer.forShortAnswer(1002L, 102L, "99")
        ));

        QuizResultsDto res = quizService.results(teacher, 10L);
        assertEquals(2, res.difficultyStats().size());

        DifficultyStatDto nb = res.difficultyStats().get(0);
        assertEquals(QuestionDifficulty.NB, nb.difficulty());
        assertEquals(1, nb.questionCount());
        assertEquals(1L, nb.correctCount());
        assertEquals(100.0, nb.avgCorrectRate());

        DifficultyStatDto vd = res.difficultyStats().get(1);
        assertEquals(QuestionDifficulty.VD, vd.difficulty());
        assertEquals(0L, vd.correctCount());
        assertEquals(0.0, vd.avgCorrectRate());
    }

    @Test
    void review_hidesDifficultyStatsWhenShowDifficultyFalseForStudent() {
        AuthUser student = new AuthUser(20L, "a@celehub.vn", Role.STUDENT);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);

        Quiz quiz = new Quiz(course, "Kiểm tra", null, 30, null, LocalDateTime.now().minusMinutes(1));
        quiz.setMode(QuizMode.EXAM);
        quiz.setShowDifficultyToStudents(false);
        setId(quiz, 11L);

        Question q1 = new Question(quiz, QuestionType.SHORT_ANSWER, BigDecimal.ONE, "Q1", null, 1, "5");
        q1.setDifficulty(QuestionDifficulty.TH);
        setId(q1, 101L);

        User u = new User();
        u.setId(20L);
        QuizAttempt a = new QuizAttempt(quiz, u, LocalDateTime.now().minusMinutes(20), LocalDateTime.now().minusMinutes(2), QuizMode.EXAM, 1);
        a.finish(BigDecimal.TEN, LocalDateTime.now().minusMinutes(2), false);
        setId(a, 1005L);

        when(attemptRepository.findDetail(1005L)).thenReturn(Optional.of(a));
        when(questionRepository.findByQuizWithOptions(11L)).thenReturn(List.of(q1));
        when(answerRepository.findByAttemptId(1005L)).thenReturn(List.of(
                StudentAnswer.forShortAnswer(1005L, 101L, "5")
        ));

        QuizReviewDto hiddenReview = quizService.review(student, 1005L);
        assertTrue(hiddenReview.difficultyStats().isEmpty());

        quiz.setShowDifficultyToStudents(true);
        QuizReviewDto shownReview = quizService.review(student, 1005L);
        assertEquals(1, shownReview.difficultyStats().size());
        assertEquals(100.0, shownReview.difficultyStats().get(0).avgCorrectRate());
    }

    @Test
    void importFile_appliesC0DefaultTopicAndInheritPreviousTopic() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mock(Course.class);
        when(course.getId()).thenReturn(3L);
        when(course.getCourseName()).thenReturn("Toán 12A");

        Topic bai1 = new Topic(null, TopicLevel.LESSON, "TOAN_12_C1_B1", "Bài 1", "bai 1", 1, TopicStatus.APPROVED, null);
        setId(bai1, 100L);
        Topic bai2 = new Topic(null, TopicLevel.LESSON, "TOAN_12_C1_B2", "Bài 2", "bai 2", 2, TopicStatus.APPROVED, null);
        setId(bai2, 200L);

        String tex = """
                \\begin{ex}
                Câu 1 không tag chủ đề.
                \\choice{\\True A}{B}{C}{D}
                \\end{ex}
                \\begin{ex}
                \\topic{TOAN_12_C1_B2}
                Câu 2 có tag Bài 2.
                \\choice{\\True A}{B}{C}{D}
                \\end{ex}
                \\begin{ex}
                Câu 3 trống sẽ kế thừa Bài 2.
                \\choice{\\True A}{B}{C}{D}
                \\end{ex}
                """;
        MockMultipartFile file = new MockMultipartFile("file", "de.tex", "text/plain", tex.getBytes(StandardCharsets.UTF_8));

        when(courseService.requireTeacherOf(teacher, 3L)).thenReturn(course);
        when(topicService.validateAssignableTopic(teacher, course, 100L)).thenReturn(bai1);
        when(topicService.validateAssignableTopic(teacher, course, 200L)).thenReturn(bai2);
        when(topicService.resolveForImport(teacher, course, "TOAN_12_C1_B2")).thenReturn(bai2);
        when(userRepository.getReferenceById(2L)).thenReturn(new User());
        when(quizRepository.save(any(Quiz.class))).thenAnswer(inv -> {
            Quiz q = inv.getArgument(0);
            setId(q, 55L);
            return q;
        });

        quizService.importFile(teacher, 3L, "Đề C0", null, 45, null, null, QuizMode.EXAM, 100L, true, file);

        ArgumentCaptor<Question> cap = ArgumentCaptor.forClass(Question.class);
        org.mockito.Mockito.verify(questionRepository, org.mockito.Mockito.times(3)).save(cap.capture());
        List<Question> saved = cap.getAllValues();
        assertEquals(bai1, saved.get(0).getTopic()); // dùng defaultTopicId = 100
        assertEquals(bai2, saved.get(1).getTopic()); // dùng tag TOAN_12_C1_B2 = 200
        assertEquals(bai2, saved.get(2).getTopic()); // kế thừa câu 2 = 200
        assertNull(saved.get(0).getDifficulty());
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
