package com.celehub.backend.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import com.celehub.backend.assignment.AssignmentRepository;
import com.celehub.backend.assignment.SubmissionRepository;
import com.celehub.backend.attendance.AttendanceRecordRepository;
import com.celehub.backend.attendance.AttendanceSessionRepository;
import com.celehub.backend.config.AppProperties;
import com.celehub.backend.course.CourseRepository;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.course.LessonRepository;
import com.celehub.backend.course.MaterialRepository;
import com.celehub.backend.leave.LeaveRequestRepository;
import com.celehub.backend.notification.BroadcastLogRepository;
import com.celehub.backend.notification.NotificationRepository;
import com.celehub.backend.quiz.Question;
import com.celehub.backend.quiz.QuestionOption;
import com.celehub.backend.quiz.QuestionRepository;
import com.celehub.backend.quiz.QuestionType;
import com.celehub.backend.quiz.Quiz;
import com.celehub.backend.quiz.QuizAttempt;
import com.celehub.backend.quiz.QuizAttemptCheckRepository;
import com.celehub.backend.quiz.QuizAttemptRepository;
import com.celehub.backend.quiz.QuizMode;
import com.celehub.backend.quiz.QuizRepository;
import com.celehub.backend.quiz.QuizScoring;
import com.celehub.backend.quiz.QuizShareRepository;
import com.celehub.backend.quiz.ScoringConfig;
import com.celehub.backend.quiz.StudentAnswer;
import com.celehub.backend.quiz.StudentAnswerRepository;
import com.celehub.backend.seed.DemoDataSeeder.SeedOptionSpec;
import com.celehub.backend.seed.DemoDataSeeder.SeedQuestionSpec;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.topic.TopicImportService;
import com.celehub.backend.topic.TopicRepository;
import com.celehub.backend.tuition.BankUnmatchedTransactionRepository;
import com.celehub.backend.tuition.TuitionBillRepository;
import com.celehub.backend.tuition.TuitionPaymentRepository;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;

class DemoDataSeederTest {

    @Test
    void run_skipsSeedWhenCoursesAlreadyExist() {
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        when(txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

        CourseRepository courseRepository = mock(CourseRepository.class);
        when(courseRepository.count()).thenReturn(2L);

        TopicImportService topicImportService = mock(TopicImportService.class);
        UserRepository userRepository = mock(UserRepository.class);

        @SuppressWarnings("unchecked")
        ObjectProvider<StorageService> storageProvider = mock(ObjectProvider.class);

        DemoDataSeeder seeder = new DemoDataSeeder(
                mock(ApplicationContext.class),
                txManager,
                userRepository,
                mock(PasswordEncoder.class),
                new AppProperties(
                        new AppProperties.Jwt("secret-123456789012345678901234567890", 60),
                        new AppProperties.Storage("local", "uploads", "http://localhost:8080"),
                        new AppProperties.Bootstrap("admin@celehub.edu.vn", "Admin@123"),
                        new AppProperties.Mail(false, "no-reply@celehub.edu.vn"),
                        new AppProperties.Supabase("", "", "celehub")),
                topicImportService,
                mock(TopicRepository.class),
                courseRepository,
                mock(EnrollmentRepository.class),
                mock(LessonRepository.class),
                mock(MaterialRepository.class),
                mock(AssignmentRepository.class),
                mock(SubmissionRepository.class),
                mock(QuizRepository.class),
                mock(QuestionRepository.class),
                mock(QuizAttemptRepository.class),
                mock(StudentAnswerRepository.class),
                mock(QuizAttemptCheckRepository.class),
                mock(QuizShareRepository.class),
                mock(AttendanceSessionRepository.class),
                mock(AttendanceRecordRepository.class),
                mock(LeaveRequestRepository.class),
                mock(TuitionBillRepository.class),
                mock(TuitionPaymentRepository.class),
                mock(BankUnmatchedTransactionRepository.class),
                mock(NotificationRepository.class),
                mock(BroadcastLogRepository.class),
                mock(JdbcTemplate.class),
                storageProvider,
                false);

        seeder.run();

        verify(topicImportService, never()).importSeedMath();
        verify(userRepository, never()).save(any());
        verify(txManager).commit(any(TransactionStatus.class));
    }

    @Test
    void standardMath12Questions_areMathematicallyConsistentAndScoreTenOutOfTen() {
        List<SeedQuestionSpec> specs = DemoDataSeeder.buildStandardMath12QuestionSpecs();
        assertEquals(8, specs.size());

        // Câu 7: v(t) = -3t^2 + 18t + 12 = -3(t-3)^2 + 39 => max = 39 tại t = 3
        assertEquals("39", specs.get(6).correctAnswer());
        // Câu 8: F(x) = x^4 - x^2 + x + C, F(1) = 5 => C = 4 => F(2) = 16 - 4 + 2 + 4 = 18
        assertEquals("18", specs.get(7).correctAnswer());

        Quiz quiz = mock(Quiz.class);
        AtomicLong qIdSeq = new AtomicLong(1);
        AtomicLong optIdSeq = new AtomicLong(100);
        List<Question> questions = new ArrayList<>();
        List<StudentAnswer> perfectAnswers = new ArrayList<>();

        for (int i = 0; i < specs.size(); i++) {
            SeedQuestionSpec spec = specs.get(i);
            Question q = new Question(quiz, spec.type(), null, spec.content(), spec.explanation(), i + 1, spec.correctAnswer());
            ReflectionTestUtils.setField(q, "id", qIdSeq.getAndIncrement());

            if (spec.type() == QuestionType.MCQ) {
                assertEquals(4, spec.options().size());
                long correctCount = spec.options().stream().filter(SeedOptionSpec::correct).count();
                assertEquals(1, correctCount);
                for (SeedOptionSpec os : spec.options()) {
                    QuestionOption opt = new QuestionOption(q, os.label(), os.content(), os.correct());
                    ReflectionTestUtils.setField(opt, "id", optIdSeq.getAndIncrement());
                    q.addOption(opt);
                    if (os.correct()) {
                        perfectAnswers.add(new StudentAnswer(1L, q.getId(), opt.getId()));
                    }
                }
            } else if (spec.type() == QuestionType.TRUE_FALSE) {
                assertEquals(4, spec.options().size());
                for (SeedOptionSpec os : spec.options()) {
                    QuestionOption opt = new QuestionOption(q, os.label(), os.content(), os.correct());
                    ReflectionTestUtils.setField(opt, "id", optIdSeq.getAndIncrement());
                    q.addOption(opt);
                    perfectAnswers.add(StudentAnswer.forTrueFalse(1L, q.getId(), opt.getId(), os.correct()));
                }
            } else {
                assertFalse(spec.correctAnswer() == null || spec.correctAnswer().isBlank());
                assertTrue(spec.options().isEmpty());
                perfectAnswers.add(StudentAnswer.forShortAnswer(1L, q.getId(), spec.correctAnswer()));
            }
            questions.add(q);
        }

        QuizScoring.GradeResult result = QuizScoring.grade(questions, perfectAnswers, ScoringConfig.defaults());
        assertEquals(8, result.correctCount());
        assertEquals(new BigDecimal("10.00"), result.score());
    }

    @Test
    void createScoredAttempt_populatesSubmittedAtAndScoreBeforeSaveAndFlush() {
        QuizAttemptRepository attemptRepository = mock(QuizAttemptRepository.class);
        StudentAnswerRepository answerRepository = mock(StudentAnswerRepository.class);
        when(attemptRepository.saveAndFlush(any(QuizAttempt.class))).thenAnswer(inv -> {
            QuizAttempt a = inv.getArgument(0);
            assertNotNull(a.getSubmittedAt(), "Phải set submittedAt trước khi saveAndFlush để tránh vi phạm uq_qa_active_single");
            assertNotNull(a.getScore(), "Phải tính và set score trước khi saveAndFlush");
            assertEquals(QuizMode.PRACTICE, a.getModeSnapshot());
            assertEquals(2, a.getAttemptNo());
            ReflectionTestUtils.setField(a, "id", 99L);
            return a;
        });

        @SuppressWarnings("unchecked")
        ObjectProvider<StorageService> storageProvider = mock(ObjectProvider.class);
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        DemoDataSeeder seeder = new DemoDataSeeder(
                mock(ApplicationContext.class), txManager, mock(UserRepository.class), mock(PasswordEncoder.class),
                new AppProperties(
                        new AppProperties.Jwt("secret-123456789012345678901234567890", 60),
                        new AppProperties.Storage("local", "uploads", "http://localhost:8080"),
                        new AppProperties.Bootstrap("admin@celehub.edu.vn", "Admin@123"),
                        new AppProperties.Mail(false, "no-reply@celehub.edu.vn"),
                        new AppProperties.Supabase("", "", "celehub")),
                mock(TopicImportService.class), mock(TopicRepository.class), mock(CourseRepository.class),
                mock(EnrollmentRepository.class), mock(LessonRepository.class), mock(MaterialRepository.class),
                mock(AssignmentRepository.class), mock(SubmissionRepository.class), mock(QuizRepository.class),
                mock(QuestionRepository.class), attemptRepository, answerRepository,
                mock(QuizAttemptCheckRepository.class), mock(QuizShareRepository.class),
                mock(AttendanceSessionRepository.class), mock(AttendanceRecordRepository.class),
                mock(LeaveRequestRepository.class), mock(TuitionBillRepository.class),
                mock(TuitionPaymentRepository.class), mock(BankUnmatchedTransactionRepository.class),
                mock(NotificationRepository.class), mock(BroadcastLogRepository.class),
                mock(JdbcTemplate.class), storageProvider, false);

        Quiz quiz = new Quiz(null, "Test Quiz", null, null, null, null);
        quiz.setMode(QuizMode.PRACTICE);
        quiz.setScoringConfig(ScoringConfig.defaults());
        Question q = new Question(quiz, QuestionType.SHORT_ANSWER, null, "1+1=?", "2", 1, "2");
        ReflectionTestUtils.setField(q, "id", 10L);

        LocalDateTime started = LocalDateTime.of(2026, 12, 10, 10, 0);
        LocalDateTime submitted = LocalDateTime.of(2026, 12, 10, 10, 15);
        seeder.createScoredAttempt(quiz, List.of(q), new User(), 2, started, submitted, null, true, 1);

        verify(attemptRepository, never()).save(any());
        ArgumentCaptor<QuizAttempt> captor = ArgumentCaptor.forClass(QuizAttempt.class);
        verify(attemptRepository).saveAndFlush(captor.capture());
        assertEquals(submitted, captor.getValue().getSubmittedAt());
        assertEquals(new BigDecimal("10.00"), captor.getValue().getScore());
        verify(answerRepository).save(any(StudentAnswer.class));
    }
}
