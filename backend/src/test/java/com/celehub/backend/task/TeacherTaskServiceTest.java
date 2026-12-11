package com.celehub.backend.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.celehub.backend.assignment.Assignment;
import com.celehub.backend.assignment.AssignmentRepository;
import com.celehub.backend.assignment.SubmissionRepository;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.Enrollment;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.quiz.Quiz;
import com.celehub.backend.quiz.QuizAttemptRepository;
import com.celehub.backend.quiz.QuizMode;
import com.celehub.backend.quiz.QuizRepository;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.user.Role;

@ExtendWith(MockitoExtension.class)
class TeacherTaskServiceTest {

    @Mock private AssignmentRepository assignmentRepository;
    @Mock private SubmissionRepository submissionRepository;
    @Mock private QuizRepository quizRepository;
    @Mock private QuizAttemptRepository attemptRepository;
    @Mock private EnrollmentRepository enrollmentRepository;

    @Test
    void list_usesBatchQueriesAndKeepsLatestQuizAttemptPerStudent() {
        TeacherTaskService service = new TeacherTaskService(
                assignmentRepository, submissionRepository, quizRepository, attemptRepository, enrollmentRepository);

        Course c = mock(Course.class);
        when(c.getId()).thenReturn(1L);
        when(c.getCourseName()).thenReturn("Toán 12");

        Assignment a = mock(Assignment.class);
        when(a.getId()).thenReturn(10L);
        when(a.getCourse()).thenReturn(c);
        when(a.getTitle()).thenReturn("BT 1");
        when(a.isGraded()).thenReturn(true);
        when(a.getCreatedAt()).thenReturn(LocalDateTime.now());

        Quiz q = mock(Quiz.class);
        when(q.getId()).thenReturn(20L);
        when(q.getCourse()).thenReturn(c);
        when(q.getTitle()).thenReturn("Quiz 1");
        when(q.getMode()).thenReturn(QuizMode.PRACTICE);
        when(q.isPublished()).thenReturn(true);
        when(q.getCreatedAt()).thenReturn(LocalDateTime.now().plusMinutes(1));

        when(assignmentRepository.findForTeacher(5L, 0L)).thenReturn(List.of(a));
        when(quizRepository.findForTeacher(5L, 0L)).thenReturn(List.of(q));
        when(enrollmentRepository.countByCourseIdsAndStatus(any(), any()))
                .thenReturn(List.<Object[]>of(new Object[]{1L, 12L}));
        when(submissionRepository.countStatsByAssignmentIds(any()))
                .thenReturn(List.<Object[]>of(new Object[]{10L, 5L, 3L}));
        // HV 100 làm 2 lượt (lượt 1: 4.0, lượt 2: 9.0) -> chỉ lấy lượt 2 (9.0)
        when(attemptRepository.findSubmittedSummaryByQuizIds(any()))
                .thenReturn(List.<Object[]>of(
                        new Object[]{20L, 100L, 1, BigDecimal.valueOf(4.0)},
                        new Object[]{20L, 100L, 2, BigDecimal.valueOf(9.0)}));

        List<TeacherTaskDto> res = service.list(new AuthUser(5L, "gv@celehub.vn", Role.TEACHER), null, "created_desc");
        assertEquals(2, res.size());
        TeacherTaskDto quizDto = res.get(0);
        assertEquals(1L, quizDto.submittedCount());
        assertEquals(9.0, quizDto.avgScore());
        TeacherTaskDto assignDto = res.get(1);
        assertEquals(5L, assignDto.submittedCount());
        assertEquals(3L, assignDto.gradedCount());
        assertEquals(12L, assignDto.totalStudents());

        verify(attemptRepository, never()).findByQuiz(anyLong());
        verify(submissionRepository, never()).countByAssignmentId(anyLong());
    }
}
