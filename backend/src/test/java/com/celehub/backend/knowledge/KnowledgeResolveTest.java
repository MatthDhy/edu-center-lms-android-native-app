package com.celehub.backend.knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
import com.celehub.backend.course.Material;
import com.celehub.backend.course.MaterialRepository;
import com.celehub.backend.knowledge.KnowledgeDtos.KnowledgeResolveDto;
import com.celehub.backend.quiz.Question;
import com.celehub.backend.quiz.QuestionRepository;
import com.celehub.backend.quiz.QuestionType;
import com.celehub.backend.quiz.Quiz;
import com.celehub.backend.quiz.QuizAttempt;
import com.celehub.backend.quiz.QuizAttemptCheckRepository;
import com.celehub.backend.quiz.QuizAttemptRepository;
import com.celehub.backend.quiz.QuizMode;
import com.celehub.backend.quiz.RevealPolicy;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.topic.Topic;
import com.celehub.backend.topic.TopicLevel;
import com.celehub.backend.topic.TopicStatus;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;

@ExtendWith(MockitoExtension.class)
class KnowledgeResolveTest {

    @Mock private CourseService courseService;
    @Mock private QuestionRepository questionRepository;
    @Mock private QuizAttemptRepository attemptRepository;
    @Mock private QuizAttemptCheckRepository attemptCheckRepository;
    @Mock private MaterialRepository materialRepository;

    private KnowledgeService knowledgeService;

    @BeforeEach
    void setUp() {
        knowledgeService = new KnowledgeService(
                courseService, questionRepository, attemptRepository, attemptCheckRepository, materialRepository);
    }

    @Test
    void resolve_fallsBackToParentChapterWhenLessonHasNoMaterials() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Course course = mockCourse(5L, "Toán 12A");

        Topic chapter = new Topic(null, TopicLevel.CHAPTER, "C1", "Chương I. Đạo hàm", "chuong i", 1, TopicStatus.APPROVED, null);
        setId(chapter, 20L);
        Topic lesson = new Topic(chapter, TopicLevel.LESSON, "B2", "Bài 2. Cực trị", "bai 2", 2, TopicStatus.APPROVED, null);
        setId(lesson, 21L);

        Quiz practice = new Quiz(course, "Ôn tập", null, null, null, null);
        practice.setMode(QuizMode.PRACTICE);
        setId(practice, 100L);

        Question q = new Question(practice, QuestionType.MCQ, null, "Tìm cực trị", null, 1, null);
        q.setTopic(lesson);
        q.setKnowledgeNote("Nhớ xét đổi dấu $f'(x)$");
        setId(q, 200L);

        User u = new User();
        u.setId(10L);
        QuizAttempt activeAttempt = new QuizAttempt(practice, u, LocalDateTime.now().minusMinutes(2), null, QuizMode.PRACTICE, 1);
        setId(activeAttempt, 300L);

        Material chapterMat = new Material(course, null, "Chuyên đề Chương I", "Tổng hợp", "https://cdn/c1.pdf");
        chapterMat.setPageHint("xem trang 15");
        setId(chapterMat, 400L);

        when(questionRepository.findForKnowledge(200L)).thenReturn(Optional.of(q));
        when(attemptRepository.findByQuizAndStudentOrderByAttemptNoDesc(100L, 10L)).thenReturn(List.of(activeAttempt));
        when(attemptCheckRepository.existsByAttemptIdAndQuestionId(300L, 200L)).thenReturn(true);
        when(materialRepository.findByCourseIdAndTopicId(5L, 21L)).thenReturn(List.of());
        when(materialRepository.findByCourseIdAndTopicId(5L, 20L)).thenReturn(List.of(chapterMat));

        KnowledgeResolveDto res = knowledgeService.resolve(student, 200L, 5L);

        assertEquals("Nhớ xét đổi dấu $f'(x)$", res.knowledgeNote());
        assertEquals("Chương I. Đạo hàm › Bài 2. Cực trị", res.topicPath());
        assertTrue(res.fallbackToChapter());
        assertNull(res.emptyReason());
        assertEquals(1, res.materials().size());
        assertEquals("CHAPTER", res.materials().get(0).matchedLevel());
        assertEquals("xem trang 15", res.materials().get(0).pageHint());
    }

    @Test
    void resolve_returnsEmptyReasonWhenNeitherLessonNorChapterHasMaterials() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mockCourse(5L, "Toán 12A");
        Topic chapter = new Topic(null, TopicLevel.CHAPTER, "C1", "Chương I", "chuong i", 1, TopicStatus.APPROVED, null);
        setId(chapter, 20L);
        Topic lesson = new Topic(chapter, TopicLevel.LESSON, "B1", "Bài 1", "bai 1", 1, TopicStatus.APPROVED, null);
        setId(lesson, 21L);

        Quiz exam = new Quiz(course, "KT", null, 30, null, null);
        setId(exam, 101L);
        Question q = new Question(exam, QuestionType.SHORT_ANSWER, null, "Câu 1", null, 1, "5");
        q.setTopic(lesson);
        q.setKnowledgeNote("Ghi chú riêng");
        setId(q, 201L);

        when(questionRepository.findForKnowledge(201L)).thenReturn(Optional.of(q));
        when(materialRepository.findByCourseIdAndTopicId(5L, 21L)).thenReturn(List.of());
        when(materialRepository.findByCourseIdAndTopicId(5L, 20L)).thenReturn(List.of());

        KnowledgeResolveDto res = knowledgeService.resolve(teacher, 201L, 5L);

        assertFalse(res.fallbackToChapter());
        assertEquals("Ghi chú riêng", res.knowledgeNote());
        assertEquals("Lớp chưa có tài liệu cho bài này", res.emptyReason());
        assertTrue(res.materials().isEmpty());
    }

    @Test
    void resolve_blocksStudentBeforeExamRevealAndUncheckedPractice() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Course course = mockCourse(5L, "Toán 12A");

        Quiz exam = new Quiz(course, "Thi", null, 45, null, LocalDateTime.now().plusHours(2));
        exam.setMode(QuizMode.EXAM);
        exam.setRevealPolicy(RevealPolicy.AFTER_END);
        setId(exam, 102L);
        Question qExam = new Question(exam, QuestionType.SHORT_ANSWER, null, "Câu 1", null, 1, "1");
        setId(qExam, 202L);

        User u = new User();
        u.setId(10L);
        QuizAttempt submittedExam = new QuizAttempt(exam, u, LocalDateTime.now().minusMinutes(10), LocalDateTime.now().plusHours(1));
        submittedExam.finish(java.math.BigDecimal.TEN, LocalDateTime.now().minusMinutes(1), false);
        setId(submittedExam, 302L);

        when(questionRepository.findForKnowledge(202L)).thenReturn(Optional.of(qExam));
        when(attemptRepository.findByQuizAndStudentOrderByAttemptNoDesc(102L, 10L)).thenReturn(List.of(submittedExam));

        AppException examEx = assertThrows(AppException.class, () -> knowledgeService.resolve(student, 202L, 5L));
        assertEquals(HttpStatus.CONFLICT, examEx.getStatus());

        Quiz practice = new Quiz(course, "Ôn", null, null, null, null);
        practice.setMode(QuizMode.PRACTICE);
        setId(practice, 103L);
        Question qPrac = new Question(practice, QuestionType.SHORT_ANSWER, null, "Câu 1", null, 1, "1");
        setId(qPrac, 203L);
        QuizAttempt activePrac = new QuizAttempt(practice, u, LocalDateTime.now(), null, QuizMode.PRACTICE, 1);
        setId(activePrac, 303L);

        when(questionRepository.findForKnowledge(203L)).thenReturn(Optional.of(qPrac));
        when(attemptRepository.findByQuizAndStudentOrderByAttemptNoDesc(103L, 10L)).thenReturn(List.of(activePrac));
        when(attemptCheckRepository.existsByAttemptIdAndQuestionId(303L, 203L)).thenReturn(false);

        AppException pracEx = assertThrows(AppException.class, () -> knowledgeService.resolve(student, 203L, 5L));
        assertEquals(HttpStatus.CONFLICT, pracEx.getStatus());
    }

    @Test
    void resolve_hidesOtherTeachersPendingTopicButKeepsKnowledgeNote() {
        AuthUser otherTeacher = new AuthUser(3L, "gv2@celehub.vn", Role.TEACHER);
        User gv1 = new User();
        gv1.setId(2L);
        Topic pending = new Topic(null, TopicLevel.LESSON, null, "Bài riêng của GV1", "bai rieng",
                1, TopicStatus.PENDING, gv1);
        setId(pending, 77L);

        Course course = mockCourse(5L, "Toán 12A");
        Quiz quiz = new Quiz(course, "Đề clone", null, 30, null, null);
        setId(quiz, 104L);
        Question q = new Question(quiz, QuestionType.SHORT_ANSWER, null, "Câu 1", null, 1, "2");
        q.setTopic(pending);
        q.setKnowledgeNote("Ghi chú luôn hiển thị");
        setId(q, 204L);

        when(questionRepository.findForKnowledge(204L)).thenReturn(Optional.of(q));

        KnowledgeResolveDto res = knowledgeService.resolve(otherTeacher, 204L, 5L);

        assertEquals("Ghi chú luôn hiển thị", res.knowledgeNote());
        assertNull(res.topicId());
        assertNull(res.topicPath());
        assertTrue(res.materials().isEmpty());
        assertEquals("Câu hỏi chưa được phân loại vào bài học", res.emptyReason());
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
