package com.celehub.backend.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.celehub.backend.assignment.AssignmentRepository;
import com.celehub.backend.attendance.AttendanceSessionRepository;
import com.celehub.backend.common.AppException;
import com.celehub.backend.leave.LeaveRequestRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuizRepository;
import com.celehub.backend.topic.TopicService;
import com.celehub.backend.tuition.TuitionBillRepository;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class CourseDeleteGuardTest {

    @Mock private CourseRepository courseRepository;
    @Mock private UserRepository userRepository;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private LessonRepository lessonRepository;
    @Mock private MaterialRepository materialRepository;
    @Mock private AssignmentRepository assignmentRepository;
    @Mock private QuizRepository quizRepository;
    @Mock private TuitionBillRepository tuitionBillRepository;
    @Mock private AttendanceSessionRepository attendanceSessionRepository;
    @Mock private LeaveRequestRepository leaveRequestRepository;
    @Mock private NotificationService notificationService;
    @Mock private TopicService topicService;

    private CourseService courseService;

    @BeforeEach
    void setUp() {
        courseService = new CourseService(
                courseRepository, userRepository, enrollmentRepository, lessonRepository,
                materialRepository, assignmentRepository, quizRepository, tuitionBillRepository,
                attendanceSessionRepository, leaveRequestRepository, notificationService, topicService);
    }

    @Test
    void delete_courseWithData_throwsConflictAndDoesNotDelete() {
        User teacher = new User();
        teacher.setId(2L);
        Course course = new Course(teacher, "Vật lý 11", null, BigDecimal.valueOf(500_000), 12);

        when(courseRepository.findWithTeacher(5L)).thenReturn(Optional.of(course));
        when(lessonRepository.countByCourseId(5L)).thenReturn(3L);
        when(enrollmentRepository.countByCourseId(5L)).thenReturn(10L);
        when(materialRepository.countByCourseId(5L)).thenReturn(0L);
        when(assignmentRepository.countByCourseId(5L)).thenReturn(1L);
        when(quizRepository.countByCourseId(5L)).thenReturn(0L);
        when(tuitionBillRepository.countByCourseId(5L)).thenReturn(0L);
        when(attendanceSessionRepository.countByCourseId(5L)).thenReturn(0L);
        when(leaveRequestRepository.countByCourseId(5L)).thenReturn(0L);

        AppException ex = assertThrows(AppException.class, () -> courseService.delete(5L));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertTrue(ex.getMessage().contains("3 buổi học"));
        assertTrue(ex.getMessage().contains("10 học viên"));
        assertTrue(ex.getMessage().contains("1 bài tập"));
        assertTrue(ex.getMessage().contains("CLOSED"));
        verify(courseRepository, never()).delete(course);
    }

    @Test
    void delete_emptyCourse_deletesSuccessfully() {
        User teacher = new User();
        teacher.setId(2L);
        Course course = new Course(teacher, "Hóa 10", null, BigDecimal.ZERO, 10);

        when(courseRepository.findWithTeacher(6L)).thenReturn(Optional.of(course));
        when(lessonRepository.countByCourseId(6L)).thenReturn(0L);
        when(enrollmentRepository.countByCourseId(6L)).thenReturn(0L);
        when(materialRepository.countByCourseId(6L)).thenReturn(0L);
        when(assignmentRepository.countByCourseId(6L)).thenReturn(0L);
        when(quizRepository.countByCourseId(6L)).thenReturn(0L);
        when(tuitionBillRepository.countByCourseId(6L)).thenReturn(0L);
        when(attendanceSessionRepository.countByCourseId(6L)).thenReturn(0L);
        when(leaveRequestRepository.countByCourseId(6L)).thenReturn(0L);

        courseService.delete(6L);

        verify(courseRepository).delete(course);
    }
}
