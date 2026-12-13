package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.quiz.QuizBankDtos.CloneQuizRequest;
import com.celehub.backend.quiz.QuizBankDtos.QuizBankItemDto;
import com.celehub.backend.quiz.QuizBankDtos.SaveToBankRequest;
import com.celehub.backend.quiz.QuizBankDtos.SharedTeacherDto;
import com.celehub.backend.quiz.QuizDtos.QuizDto;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.topic.Topic;
import com.celehub.backend.topic.TopicLevel;
import com.celehub.backend.topic.TopicStatus;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class QuizBankServiceTest {

    @Mock private QuizRepository quizRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private QuizShareRepository shareRepository;
    @Mock private UserRepository userRepository;
    @Mock private CourseService courseService;

    private QuizBankService bankService;

    @BeforeEach
    void setUp() {
        bankService = new QuizBankService(
                quizRepository, questionRepository, shareRepository, userRepository, courseService);
    }

    @Test
    void saveToBank_createsTemplateWithNullCourseAndCopiesImages() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        User gv = new User();
        gv.setId(2L);
        gv.setFullName("Thầy A");
        gv.setRole(Role.TEACHER);

        Course srcCourse = new Course(gv, "Toán 12A", null, BigDecimal.ZERO, 30);
        Quiz src = new Quiz(srcCourse, "Đề số 1", "Mô tả", 45, null, null);
        src.setCreatedBy(gv);
        src.setMode(QuizMode.PRACTICE);
        src.setShowDifficultyToStudents(true);
        src.setShuffleEnabled(true);
        QuizBlueprint bp = new QuizBlueprint(
                Map.of(QuestionDifficulty.NB, 2, QuestionDifficulty.VD, 1),
                List.of(new QuizBlueprint.TopicBlueprintItem(88L, 3)));
        src.setBlueprint(bp);
        setId(src, 10L);

        Topic topic = new Topic(null, TopicLevel.LESSON, "T1", "Bài 1", "bai 1", 1, TopicStatus.APPROVED, gv);
        setId(topic, 88L);

        Question sq = new Question(src, QuestionType.MCQ, new BigDecimal("0.25"), "1+1?", null, 1, null);
        sq.setImage("https://cdn/q1.png", 400, 200, null);
        sq.setDifficulty(QuestionDifficulty.VD);
        sq.setTopic(topic);
        sq.setKnowledgeNote("Cộng cơ bản");
        QuestionOption so = new QuestionOption(sq, "A", "2", true);
        so.setImage("https://cdn/a.png", 120, 60, null);
        sq.addOption(so);

        when(quizRepository.findDetail(10L)).thenReturn(Optional.of(src));
        when(userRepository.findById(2L)).thenReturn(Optional.of(gv));
        List<Quiz> savedQuizzes = new ArrayList<>();
        when(quizRepository.save(any(Quiz.class))).thenAnswer(inv -> {
            Quiz q = inv.getArgument(0);
            setId(q, 20L);
            savedQuizzes.add(q);
            return q;
        });
        when(questionRepository.findByQuizWithOptions(10L)).thenReturn(List.of(sq));

        QuizBankItemDto item = bankService.saveToBank(teacher, 10L, new SaveToBankRequest("Lớp 12", "Toán"));

        assertEquals(20L, item.id());
        assertEquals("Lớp 12", item.gradeLevel());
        assertEquals("Toán", item.subject());
        assertEquals(1L, item.questionCount());

        Quiz savedTpl = savedQuizzes.get(0);
        assertEquals(QuizMode.PRACTICE, savedTpl.getMode());
        assertTrue(savedTpl.isShowDifficultyToStudents());
        assertTrue(savedTpl.isShuffleEnabled());
        assertNotNull(savedTpl.getBlueprint());
        assertNotSame(bp, savedTpl.getBlueprint());
        assertEquals(bp.counts(), savedTpl.getBlueprint().counts());
        assertEquals(bp.byTopic(), savedTpl.getBlueprint().byTopic());

        ArgumentCaptor<Question> qCaptor = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).save(qCaptor.capture());
        assertEquals(QuestionDifficulty.VD, qCaptor.getValue().getDifficulty());
        assertEquals(topic, qCaptor.getValue().getTopic());
        assertEquals("Cộng cơ bản", qCaptor.getValue().getKnowledgeNote());
    }

    @Test
    void cloneToCourse_sharedTemplate_clonesQuestionsAndPreservesImages() {
        AuthUser teacher = new AuthUser(3L, "gv2@celehub.vn", Role.TEACHER);
        User admin = new User();
        admin.setId(1L);
        admin.setRole(Role.ADMIN);

        Quiz tpl = new Quiz(null, "Đề mẫu Sở", "Mô tả", 50, null, null);
        tpl.setCreatedBy(admin);
        tpl.setTemplate(true);
        tpl.setGradeLevel("Lớp 12");
        tpl.setSubject("Toán");
        tpl.setMode(QuizMode.EXAM);
        tpl.setShowDifficultyToStudents(true);
        tpl.setShuffleEnabled(true);
        QuizBlueprint bp = new QuizBlueprint(
                Map.of(QuestionDifficulty.NB, 1, QuestionDifficulty.TH, 2),
                List.of(new QuizBlueprint.TopicBlueprintItem(77L, 3)));
        tpl.setBlueprint(bp);
        setId(tpl, 30L);

        Topic topic = new Topic(null, TopicLevel.CHAPTER, "C1", "Chương I", "chuong i", 1, TopicStatus.APPROVED, admin);
        setId(topic, 77L);

        Question sq = new Question(tpl, QuestionType.SHORT_ANSWER, new BigDecimal("0.5"), "2+2=?", null, 1, "4");
        sq.setImage("https://cdn/shared.png", 500, 250, null);
        sq.setDifficulty(QuestionDifficulty.TH);
        sq.setTopic(topic);
        sq.setKnowledgeNote("Phép cộng");

        User gv2 = new User();
        gv2.setId(3L);
        gv2.setRole(Role.TEACHER);
        Course target = new Course(gv2, "Toán 12B", null, BigDecimal.ZERO, 30);
        setId(target, 9L);

        when(quizRepository.findDetail(30L)).thenReturn(Optional.of(tpl));
        when(shareRepository.existsByQuizIdAndTeacherId(30L, 3L)).thenReturn(true);
        when(courseService.requireTeacherOf(teacher, 9L)).thenReturn(target);
        when(userRepository.getReferenceById(3L)).thenReturn(gv2);
        when(quizRepository.save(any(Quiz.class))).thenAnswer(inv -> {
            Quiz q = inv.getArgument(0);
            setId(q, 40L);
            return q;
        });
        when(questionRepository.findByQuizWithOptions(30L)).thenReturn(List.of(sq));

        QuizDto cloned = bankService.cloneToCourse(teacher, 30L, new CloneQuizRequest(9L, "Đề 12B"));

        assertEquals(40L, cloned.id());
        assertEquals(9L, cloned.courseId());
        assertEquals("Đề 12B", cloned.title());
        assertFalse(cloned.published());
        assertFalse(cloned.template());
        assertNull(cloned.startTime());
        assertEquals(1L, cloned.questionCount());
        assertTrue(Boolean.TRUE.equals(cloned.showDifficultyToStudents()));
        assertTrue(Boolean.TRUE.equals(cloned.shuffleEnabled()));
        assertNotNull(cloned.blueprint());
        assertNotSame(bp, cloned.blueprint());
        assertEquals(bp.counts(), cloned.blueprint().counts());
        assertEquals(bp.byTopic(), cloned.blueprint().byTopic());

        ArgumentCaptor<Question> qCaptor = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).save(qCaptor.capture());
        assertEquals(QuestionDifficulty.TH, qCaptor.getValue().getDifficulty());
        assertEquals(topic, qCaptor.getValue().getTopic());
        assertEquals("Phép cộng", qCaptor.getValue().getKnowledgeNote());
    }

    @Test
    void cloneToCourse_notShared_throwsForbidden() {
        AuthUser stranger = new AuthUser(99L, "other@celehub.vn", Role.TEACHER);
        User admin = new User();
        admin.setId(1L);
        Quiz tpl = new Quiz(null, "Đề bí mật", null, 30, null, null);
        tpl.setCreatedBy(admin);
        tpl.setTemplate(true);
        setId(tpl, 31L);

        when(quizRepository.findDetail(31L)).thenReturn(Optional.of(tpl));
        when(shareRepository.existsByQuizIdAndTeacherId(31L, 99L)).thenReturn(false);

        AppException ex = assertThrows(AppException.class,
                () -> bankService.cloneToCourse(stranger, 31L, new CloneQuizRequest(9L, null)));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void shareWithTeachers_adminGrantsAndRevokes() {
        AuthUser admin = new AuthUser(1L, "admin@celehub.vn", Role.ADMIN);
        Quiz tpl = new Quiz(null, "Đề chung", null, 45, null, null);
        tpl.setTemplate(true);
        setId(tpl, 50L);

        User t1 = new User();
        t1.setId(7L);
        t1.setFullName("Cô B");
        t1.setEmail("b@celehub.vn");
        t1.setRole(Role.TEACHER);

        User adminUser = new User();
        adminUser.setId(1L);

        when(quizRepository.findDetail(50L)).thenReturn(Optional.of(tpl));
        when(userRepository.getReferenceById(1L)).thenReturn(adminUser);
        when(userRepository.findById(7L)).thenReturn(Optional.of(t1));
        when(shareRepository.existsByQuizIdAndTeacherId(50L, 7L)).thenReturn(false);
        QuizShare savedShare = new QuizShare(tpl, t1, adminUser);
        when(shareRepository.findByQuizIdWithTeacher(50L)).thenReturn(List.of(savedShare));

        List<SharedTeacherDto> shares = bankService.shareWithTeachers(admin, 50L, List.of(7L));
        assertEquals(1, shares.size());
        assertEquals(7L, shares.get(0).teacherId());
        verify(shareRepository).save(any(QuizShare.class));

        when(shareRepository.findByQuizIdAndTeacherId(50L, 7L)).thenReturn(Optional.of(savedShare));
        bankService.revokeShare(50L, 7L);
        verify(shareRepository).delete(savedShare);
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
