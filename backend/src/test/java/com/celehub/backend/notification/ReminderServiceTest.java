package com.celehub.backend.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import com.celehub.backend.push.PushService;

@ExtendWith(MockitoExtension.class)
class ReminderServiceTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private NotificationService notificationService;

    private ReminderService reminderService;

    @BeforeEach
    void setUp() {
        reminderService = new ReminderService(jdbc, notificationService);
    }

    @Test
    void remindDueSoon_splits24hAnd3hWindowsWithoutOverlapAndSendsWithCourseRefAndChannel() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 10, 10, 0, 0);
        Timestamp tsNow = Timestamp.valueOf(now);
        Timestamp ts3h = Timestamp.valueOf(now.plusHours(3));
        Timestamp ts24h = Timestamp.valueOf(now.plusHours(24));

        // 1. Bài tập trong cửa sổ 3h (còn 2h) -> chỉ gửi URGENT 3h
        when(jdbc.queryForList(contains("FROM assignments a"), eq(tsNow), eq(ts3h))).thenReturn(List.of(
                Map.of("ref_id", 101L, "course_id", 10L, "title", "BT Tích phân",
                        "deadline", Timestamp.valueOf(now.plusHours(2)), "course_name", "Toán 12A", "student_id", 501L)
        ));
        // Quiz cửa sổ 3h rỗng
        when(jdbc.queryForList(contains("FROM quizzes q"), eq(tsNow), eq(tsNow), eq(ts3h))).thenReturn(List.of());

        // 2. Bài tập cửa sổ 24h (3h, 24h] rỗng; Quiz EXAM trong cửa sổ (3h, 24h] còn 10h
        when(jdbc.queryForList(contains("FROM assignments a"), eq(ts3h), eq(ts24h))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM quizzes q"), eq(tsNow), eq(ts3h), eq(ts24h))).thenReturn(List.of(
                Map.of("ref_id", 202L, "course_id", 10L, "title", "Kiểm tra Chương I",
                        "deadline", Timestamp.valueOf(now.plusHours(10)), "course_name", "Toán 12A", "student_id", 502L)
        ));

        when(jdbc.update(contains("INSERT INTO reminder_log"), eq("ASSIGNMENT_DUE_3H"), eq(101L), eq(501L))).thenReturn(1);
        when(jdbc.update(contains("INSERT INTO reminder_log"), eq("QUIZ_DUE_24H"), eq(202L), eq(502L))).thenReturn(1);

        reminderService.remindDueSoon(now);

        verify(notificationService).create(
                eq(501L), anyString(), contains("BT Tích phân"),
                eq(10L), eq("ASSIGNMENT"), eq(101L),
                eq(NotificationPriority.URGENT), eq(PushService.REMINDERS_CHANNEL));
        verify(notificationService).create(
                eq(502L), anyString(), contains("Kiểm tra Chương I"),
                eq(10L), eq("QUIZ"), eq(202L),
                eq(NotificationPriority.WARNING), eq(PushService.REMINDERS_CHANNEL));

        verify(jdbc).queryForList(contains("a.locked = FALSE"), eq(tsNow), eq(ts3h));
        verify(jdbc).queryForList(contains("q.mode = 'EXAM'"), eq(tsNow), eq(ts3h), eq(ts24h));
    }

    @Test
    void remindDueSoon_skipsWhenClaimAlreadyExists() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 10, 10, 0, 0);
        Timestamp tsNow = Timestamp.valueOf(now);
        Timestamp ts3h = Timestamp.valueOf(now.plusHours(3));
        Timestamp ts24h = Timestamp.valueOf(now.plusHours(24));

        when(jdbc.queryForList(contains("FROM assignments a"), eq(tsNow), eq(ts3h))).thenReturn(List.of(
                Map.of("ref_id", 101L, "course_id", 10L, "title", "BT1",
                        "deadline", Timestamp.valueOf(now.plusHours(1)), "course_name", "Lớp A", "student_id", 501L)
        ));
        when(jdbc.queryForList(contains("FROM quizzes q"), eq(tsNow), eq(tsNow), eq(ts3h))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM assignments a"), eq(ts3h), eq(ts24h))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM quizzes q"), eq(tsNow), eq(ts3h), eq(ts24h))).thenReturn(List.of());

        when(jdbc.update(contains("INSERT INTO reminder_log"), eq("ASSIGNMENT_DUE_3H"), eq(101L), eq(501L))).thenReturn(0);

        reminderService.remindDueSoon(now);

        verify(notificationService, never()).create(any(), any(), any(), any(), any(), any(), any(), any());
    }
}
