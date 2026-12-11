package com.celehub.backend.assignment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
import org.springframework.mock.web.MockMultipartFile;

import com.celehub.backend.assignment.dto.AssignmentDto;
import com.celehub.backend.assignment.dto.UpdateAssignmentRequest;
import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.course.Enrollment;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.Quiz;
import com.celehub.backend.quiz.QuizAttemptRepository;
import com.celehub.backend.quiz.QuizRepository;
import com.celehub.backend.quiz.QuizService;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.task.TeacherTaskDto;
import com.celehub.backend.task.TeacherTaskService;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AssignmentLockAndSortTest {

    @Mock private AssignmentRepository assignmentRepository;
    @Mock private SubmissionRepository submissionRepository;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private CourseService courseService;
    @Mock private StorageService storageService;
    @Mock private NotificationService notificationService;
    @Mock private QuizService quizService;
    @Mock private QuizRepository quizRepository;
    @Mock private QuizAttemptRepository attemptRepository;

    private AssignmentService assignmentService;
    private TeacherTaskService teacherTaskService;

    @BeforeEach
    void setUp() {
        assignmentService = new AssignmentService(
                assignmentRepository, submissionRepository, enrollmentRepository, userRepository,
                courseService, storageService, notificationService, quizService);
        teacherTaskService = new TeacherTaskService(
                assignmentRepository, submissionRepository, quizRepository, attemptRepository, enrollmentRepository);
    }

    @Test
    void submit_lockedBeforeDeadline_throws409WithoutUploading() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Course course = mockCourse(3L, "Toán 12A");
        Assignment a = new Assignment(course, "Bài 1", null, LocalDateTime.now().plusDays(2), BigDecimal.TEN, true);
        a.setLocked(true);
        setId(a, 50L);

        when(assignmentRepository.findDetail(50L)).thenReturn(Optional.of(a));
        when(enrollmentRepository.existsByCourseIdAndStudentIdAndStatus(3L, 10L, Enrollment.ACTIVE)).thenReturn(true);
        when(submissionRepository.findByAssignmentIdAndStudentId(50L, 10L)).thenReturn(Optional.empty());

        MockMultipartFile file = new MockMultipartFile("file", "bailam.pdf", "application/pdf", new byte[]{1, 2, 3});
        AppException ex = assertThrows(AppException.class, () -> assignmentService.submit(student, 50L, file));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertTrue(ex.getMessage().contains("khóa"));
        verify(storageService, never()).upload(any(), any());
    }

    @Test
    void submitAndDelete_overdueWithAllowLateFalse_throws409WithoutStorageCall() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Course course = mockCourse(3L, "Toán 12A");
        Assignment a = new Assignment(course, "Bài 2", null, LocalDateTime.now().minusHours(1), BigDecimal.TEN, true);
        a.setAllowLate(false);
        setId(a, 51L);

        User stu = mock(User.class);
        Submission existing = new Submission(a, stu, "https://cdn/old.pdf", LocalDateTime.now().minusHours(2), false);

        when(assignmentRepository.findDetail(51L)).thenReturn(Optional.of(a));
        when(enrollmentRepository.existsByCourseIdAndStudentIdAndStatus(3L, 10L, Enrollment.ACTIVE)).thenReturn(true);
        when(submissionRepository.findByAssignmentIdAndStudentId(51L, 10L)).thenReturn(Optional.of(existing));

        MockMultipartFile file = new MockMultipartFile("file", "new.pdf", "application/pdf", new byte[]{1, 2, 3});
        AppException submitEx = assertThrows(AppException.class, () -> assignmentService.submit(student, 51L, file));
        assertEquals(HttpStatus.CONFLICT, submitEx.getStatus());
        verify(storageService, never()).upload(any(), any());

        AppException delEx = assertThrows(AppException.class, () -> assignmentService.deleteMySubmission(student, 51L));
        assertEquals(HttpStatus.CONFLICT, delEx.getStatus());
        verify(submissionRepository, never()).delete(any());
        verify(storageService, never()).delete(any());
    }

    @Test
    void update_togglingLocked_sendsClassNotification() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mockCourse(3L, "Toán 12A");
        Assignment a = new Assignment(course, "Bài 3", null, LocalDateTime.now().plusDays(1), BigDecimal.TEN, true);
        setId(a, 52L);

        when(assignmentRepository.findDetail(52L)).thenReturn(Optional.of(a));
        when(enrollmentRepository.findActiveStudentIds(3L)).thenReturn(List.of(10L, 11L));
        when(enrollmentRepository.countByCourseIdAndStatus(3L, Enrollment.ACTIVE)).thenReturn(2L);

        AssignmentDto updated = assignmentService.update(teacher, 52L,
                new UpdateAssignmentRequest(null, null, null, null, null, true));

        assertTrue(updated.locked());
        verify(notificationService).createForUsers(
                eq(List.of(10L, 11L)),
                contains("Đã khóa nộp bài"),
                contains("Toán 12A"),
                eq(3L),
                eq("ASSIGNMENT"),
                eq(52L));
    }

    @Test
    void mine_distinguishesClosedVsOverdueAndSortsByCreatedDesc() {
        AuthUser student = new AuthUser(10L, "hv@celehub.vn", Role.STUDENT);
        Course course = mockCourse(3L, "Toán 12A");
        LocalDateTime now = LocalDateTime.now();

        Assignment overdueOpen = new Assignment(course, "Quá hạn nộp được", null, now.minusHours(3), BigDecimal.TEN, true);
        setId(overdueOpen, 1L);
        setCreatedAt(overdueOpen, now.minusDays(3));

        Assignment overdueClosed = new Assignment(course, "Quá hạn đã đóng", null, now.minusHours(2), BigDecimal.TEN, true);
        overdueClosed.setAllowLate(false);
        setId(overdueClosed, 2L);
        setCreatedAt(overdueClosed, now.minusDays(1));

        when(assignmentRepository.findAllForStudent(10L, 0L)).thenReturn(List.of(overdueOpen, overdueClosed));
        when(submissionRepository.findByStudentAndAssignmentIds(eq(10L), anyList())).thenReturn(List.of());

        List<AssignmentDto> defaultSort = assignmentService.mine(student, null, null, "ESSAY", null);
        assertEquals(2, defaultSort.size());
        assertEquals("OVERDUE", defaultSort.get(0).status());
        assertTrue(defaultSort.get(0).canSubmit());
        assertEquals("CLOSED", defaultSort.get(1).status());
        assertFalse(defaultSort.get(1).canSubmit());

        List<AssignmentDto> createdDesc = assignmentService.mine(student, null, null, "ESSAY", "created_desc");
        assertEquals(2L, createdDesc.get(0).id());
        assertEquals(1L, createdDesc.get(1).id());

        assertThrows(AppException.class, () -> assignmentService.mine(student, null, null, "ESSAY", "invalid_sort"));
    }

    @Test
    void teacherTasks_sortsByPendingDesc() {
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        Course course = mockCourse(3L, "Toán 12A");
        LocalDateTime now = LocalDateTime.now();

        Assignment aFew = new Assignment(course, "Ít chờ", null, now.plusDays(1), BigDecimal.TEN, true);
        setId(aFew, 11L);
        Assignment aMany = new Assignment(course, "Nhiều chờ", null, now.plusDays(3), BigDecimal.TEN, true);
        setId(aMany, 12L);

        when(assignmentRepository.findForTeacher(2L, 0L)).thenReturn(List.of(aFew, aMany));
        when(quizRepository.findForTeacher(2L, 0L)).thenReturn(List.of());
        when(enrollmentRepository.countByCourseIdsAndStatus(any(), eq(Enrollment.ACTIVE)))
                .thenReturn(List.<Object[]>of(new Object[]{3L, 10L}));
        when(submissionRepository.countStatsByAssignmentIds(any()))
                .thenReturn(List.<Object[]>of(
                        new Object[]{11L, 2L, 1L},  // pending = 1
                        new Object[]{12L, 6L, 1L}   // pending = 5
                ));

        List<TeacherTaskDto> sorted = teacherTaskService.list(teacher, null, "pending_desc");
        assertEquals(12L, sorted.get(0).id());
        assertEquals(11L, sorted.get(1).id());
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

    private static void setCreatedAt(Assignment a, LocalDateTime at) {
        try {
            var f = Assignment.class.getDeclaredField("createdAt");
            f.setAccessible(true);
            f.set(a, at);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
