package com.celehub.backend.topic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.CourseRepository;
import com.celehub.backend.course.MaterialRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuestionRepository;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.topic.TopicDtos.ApproveTopicRequest;
import com.celehub.backend.topic.TopicDtos.CreateTopicRequest;
import com.celehub.backend.topic.TopicDtos.MergeTopicRequest;
import com.celehub.backend.topic.TopicDtos.ProposeLessonRequest;
import com.celehub.backend.topic.TopicDtos.RejectTopicRequest;
import com.celehub.backend.topic.TopicDtos.TopicNodeDto;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class TopicServiceTest {

    @Mock private TopicRepository topicRepository;
    @Mock private CourseRepository courseRepository;
    @Mock private MaterialRepository materialRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;

    private TopicService topicService;

    @BeforeEach
    void setUp() {
        topicService = new TopicService(
                topicRepository, courseRepository, materialRepository, questionRepository, userRepository, notificationService);
    }

    @Test
    void normalizer_stripsVietnameseAccentsAndHandlesStrokeD() {
        assertEquals("bai 1: tinh don dieu & cuc tri",
                TopicNormalizer.normalize("  Bài   1:   Tính đơn điệu & Cực trị  "));
        assertEquals("duong thang va mat phang",
                TopicNormalizer.normalize("Đường thẳng VÀ mặt phẳng"));
    }

    @Test
    void proposeLesson_byTeacherUnderApprovedChapter_createsPendingAndBlocksDuplicate409() {
        AuthUser gv1 = new AuthUser(2L, "gv1@celehub.vn", Role.TEACHER);
        Topic chapter = new Topic(null, TopicLevel.CHAPTER, "TOAN_12_C1",
                "Chương I. Ứng dụng đạo hàm", "chuong i. ung dung dao ham", 1, TopicStatus.APPROVED, null);
        setId(chapter, 10L);

        User gv1User = new User();
        gv1User.setId(2L);

        when(topicRepository.findDetail(10L)).thenReturn(Optional.of(chapter));
        when(topicRepository.findApprovedSibling(10L, "bai 1b. cuc tri mo rong")).thenReturn(Optional.empty());
        when(topicRepository.findPendingByOwnerSibling(10L, 2L, "bai 1b. cuc tri mo rong")).thenReturn(Optional.empty());
        when(topicRepository.findMaxOrderIndex(10L)).thenReturn(3);
        when(userRepository.getReferenceById(2L)).thenReturn(gv1User);
        when(topicRepository.save(any(Topic.class))).thenAnswer(inv -> {
            Topic t = inv.getArgument(0);
            setId(t, 99L);
            return t;
        });

        TopicNodeDto created = topicService.proposeLesson(gv1, new ProposeLessonRequest(10L, "Bài 1B. Cực trị mở rộng"));
        assertEquals(99L, created.id());
        assertEquals(TopicStatus.PENDING, created.status());
        assertEquals(TopicLevel.LESSON, created.level());
        assertEquals(4, created.orderIndex());

        Topic existingApproved = new Topic(chapter, TopicLevel.LESSON, "B1",
                "Bài 1. Tính đơn điệu", "bai 1. tinh don dieu", 1, TopicStatus.APPROVED, null);
        setId(existingApproved, 11L);
        when(topicRepository.findApprovedSibling(10L, "bai 1. tinh don dieu"))
                .thenReturn(Optional.of(existingApproved));

        AppException dupEx = assertThrows(AppException.class,
                () -> topicService.proposeLesson(gv1, new ProposeLessonRequest(10L, "  bài 1. Tính ĐƠN điệu  ")));
        assertEquals(HttpStatus.CONFLICT, dupEx.getStatus());
        assertTrue(dupEx.getMessage().contains("đã tồn tại"));
    }

    @Test
    void visibilityMapper_hidesOtherTeachersPendingTopicAsUncategorized() {
        User gv1 = new User();
        gv1.setId(2L);
        Topic chapter = new Topic(null, TopicLevel.CHAPTER, "C1", "Chương I", "chuong i", 1, TopicStatus.APPROVED, null);
        setId(chapter, 10L);
        Topic pending = new Topic(chapter, TopicLevel.LESSON, null, "Bài đề xuất riêng", "bai de xuat rieng",
                2, TopicStatus.PENDING, gv1);
        setId(pending, 55L);

        AuthUser owner = new AuthUser(2L, "gv1@celehub.vn", Role.TEACHER);
        AuthUser otherTeacher = new AuthUser(3L, "gv2@celehub.vn", Role.TEACHER);
        AuthUser admin = new AuthUser(1L, "admin@celehub.vn", Role.ADMIN);

        assertTrue(TopicVisibilityMapper.isVisible(pending, owner));
        assertEquals("Chương I › Bài đề xuất riêng", TopicVisibilityMapper.visibleTopicPath(pending, owner));

        assertTrue(TopicVisibilityMapper.isVisible(pending, admin));

        assertFalse(TopicVisibilityMapper.isVisible(pending, otherTeacher));
        assertNull(TopicVisibilityMapper.visibleTopicId(pending, otherTeacher));
        assertNull(TopicVisibilityMapper.visibleTopicPath(pending, otherTeacher));
        assertEquals("Chưa phân loại", TopicVisibilityMapper.visibleTopicNameOrPlaceholder(pending, otherTeacher));
    }

    @Test
    void delete_topicWithReferences_throwsConflict409() {
        Topic grade = new Topic(null, TopicLevel.GRADE, "TOAN_12", "Lớp 12", "lop 12", 1, TopicStatus.APPROVED, null);
        setId(grade, 5L);

        when(topicRepository.findDetail(5L)).thenReturn(Optional.of(grade));
        when(topicRepository.countByParentIdAndMergedIntoIsNull(5L)).thenReturn(2L);
        when(courseRepository.countByCurriculumRootId(5L)).thenReturn(1L);
        when(materialRepository.countByTopicId(5L)).thenReturn(0L);
        when(questionRepository.countByTopicId(5L)).thenReturn(3L);

        AppException ex = assertThrows(AppException.class, () -> topicService.delete(5L));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertTrue(ex.getMessage().contains("2 mục con"));
        assertTrue(ex.getMessage().contains("1 khóa học"));
        assertTrue(ex.getMessage().contains("3 câu hỏi"));
        verify(topicRepository, never()).delete(any());
    }

    @Test
    void create_wrongParentLevel_throwsBadRequest() {
        AuthUser admin = new AuthUser(1L, "admin@celehub.vn", Role.ADMIN);
        Topic subject = new Topic(null, TopicLevel.SUBJECT, "TOAN", "Toán", "toan", 1, TopicStatus.APPROVED, null);
        setId(subject, 1L);
        when(topicRepository.findDetail(1L)).thenReturn(Optional.of(subject));

        AppException ex = assertThrows(AppException.class,
                () -> topicService.create(admin, new CreateTopicRequest(1L, TopicLevel.LESSON, null, "Bài 1", 1)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void approve_pendingLesson_setsApprovedAndNotifiesOwner() {
        User gv = new User();
        gv.setId(2L);
        Topic chapter = new Topic(null, TopicLevel.CHAPTER, "C1", "Chương I", "chuong i", 1, TopicStatus.APPROVED, null);
        setId(chapter, 10L);
        Topic pending = new Topic(chapter, TopicLevel.LESSON, null, "Bài mới", "bai moi", 5, TopicStatus.PENDING, gv);
        setId(pending, 50L);

        when(topicRepository.findDetail(50L)).thenReturn(Optional.of(pending));
        when(topicRepository.findApprovedSibling(10L, "bai moi chuan")).thenReturn(Optional.empty());
        when(topicRepository.save(any(Topic.class))).thenAnswer(inv -> inv.getArgument(0));

        TopicNodeDto dto = topicService.approve(50L, new ApproveTopicRequest("Bài mới chuẩn", 3));
        assertEquals(TopicStatus.APPROVED, dto.status());
        assertEquals("Bài mới chuẩn", dto.name());
        assertEquals(3, dto.orderIndex());
        verify(notificationService).createGeneral(eq(2L), any(), any());
    }

    @Test
    void merge_pendingIntoApproved_reassignsBothQuestionsAndMaterialsInOneTxAndNotifies() {
        User gv = new User();
        gv.setId(2L);
        Topic chapter = new Topic(null, TopicLevel.CHAPTER, "C1", "Chương I", "chuong i", 1, TopicStatus.APPROVED, null);
        setId(chapter, 10L);
        Topic source = new Topic(chapter, TopicLevel.LESSON, null, "Bài đề xuất", "bai de xuat", 4, TopicStatus.PENDING, gv);
        setId(source, 51L);
        Topic target = new Topic(chapter, TopicLevel.LESSON, "C1_B1", "Bài 1. Chuẩn", "bai 1. chuan", 1, TopicStatus.APPROVED, null);
        setId(target, 11L);

        when(topicRepository.findDetail(51L)).thenReturn(Optional.of(source));
        when(topicRepository.findDetail(11L)).thenReturn(Optional.of(target));

        topicService.merge(51L, new MergeTopicRequest(11L));

        verify(questionRepository).reassignTopic(51L, target);
        verify(materialRepository).reassignTopic(51L, target);
        assertEquals(target, source.getMergedInto());
        verify(topicRepository).save(source);
        verify(notificationService).createGeneral(eq(2L), any(), any());
    }

    @Test
    void reject_pendingLesson_clearsBothTablesDeletesAndNotifies() {
        User gv = new User();
        gv.setId(2L);
        Topic chapter = new Topic(null, TopicLevel.CHAPTER, "C1", "Chương I", "chuong i", 1, TopicStatus.APPROVED, null);
        setId(chapter, 10L);
        Topic source = new Topic(chapter, TopicLevel.LESSON, null, "Bài trùng", "bai trung", 4, TopicStatus.PENDING, gv);
        setId(source, 52L);

        when(topicRepository.findDetail(52L)).thenReturn(Optional.of(source));

        topicService.reject(52L, new RejectTopicRequest("Trùng nội dung với Bài 2"));

        verify(questionRepository).clearTopic(52L);
        verify(materialRepository).clearTopic(52L);
        verify(topicRepository).delete(source);
        verify(notificationService).createGeneral(eq(2L), any(), org.mockito.ArgumentMatchers.contains("Trùng nội dung với Bài 2"));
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
