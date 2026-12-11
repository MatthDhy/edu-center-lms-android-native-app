package com.celehub.backend.grades;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;

import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.grades.GradesService.ClassGrades;
import com.celehub.backend.grades.GradesService.CourseGrades;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.user.Role;

@ExtendWith(MockitoExtension.class)
class GradesServiceQuizModeTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private CourseService courseService;

    @Test
    @SuppressWarnings("unchecked")
    void mine_and_classGrades_filterOnlyExamModeInSql() {
        GradesService service = new GradesService(jdbc, courseService);
        LocalDateTime now = LocalDateTime.now();

        when(jdbc.query(anyString(), any(RowMapper.class), eq(10L), eq(0L), eq(0L)))
                .thenReturn(List.<Object[]>of(new Object[]{3L, "Toán 12A"}));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(10L), eq(3L)))
                .thenReturn(List.of(new GradesService.Entry(1L, "Đề EXAM", 8.0, 10.0, now, "QUIZ", "GRADED", null)))
                .thenReturn(List.of());

        List<CourseGrades> res = service.mine(10L, null);
        assertEquals(1, res.size());
        assertEquals(8.0, res.get(0).quizAvg());

        Course c = mock(Course.class);
        when(c.getCourseName()).thenReturn("Toán 12A");
        AuthUser teacher = new AuthUser(2L, "gv@celehub.vn", Role.TEACHER);
        when(courseService.requireAccess(teacher, 3L)).thenReturn(c);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(3L)))
                .thenReturn(List.<Object[]>of(new Object[]{10L, "An"}))
                .thenReturn(List.of());

        ClassGrades cg = service.classGrades(teacher, 3L);
        assertEquals(1, cg.students().size());

        ArgumentCaptor<String> mapperSql = ArgumentCaptor.forClass(String.class);
        verify(jdbc, org.mockito.Mockito.atLeast(2)).query(mapperSql.capture(), any(RowMapper.class), eq(10L), eq(3L));
        boolean hasExamFilterMine = mapperSql.getAllValues().stream()
                .anyMatch(sql -> sql.contains("quiz_attempts") && sql.contains("q.mode = 'EXAM'"));
        assertEquals(true, hasExamFilterMine);

        ArgumentCaptor<String> batchSql = ArgumentCaptor.forClass(String.class);
        verify(jdbc).query(batchSql.capture(), any(RowCallbackHandler.class), eq(3L));
        assertEquals(true, batchSql.getValue().contains("q.mode = 'EXAM'"));
    }
}
