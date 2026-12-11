package com.celehub.backend.notification;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.celehub.backend.push.PushService;

/**
 * - Mỗi 15 phút: quét 2 cửa sổ không chồng lấn 24h (3h, 24h] và 3h (0, 3h] cho Bài tập tự luận (!locked)
 *   và Quiz (EXAM, published, !template).
 * - 07:30 mỗi ngày: giảng viên còn bài nộp chưa chấm -> 1 thông báo tổng hợp/ngày.
 * reminder_log (UNIQUE) + INSERT ... ON CONFLICT DO NOTHING đảm bảo không gửi trùng.
 */
@Service
public class ReminderService {
    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public static final String KIND_ASSIGNMENT_24H = "ASSIGNMENT_DUE_24H";
    public static final String KIND_ASSIGNMENT_3H = "ASSIGNMENT_DUE_3H";
    public static final String KIND_QUIZ_24H = "QUIZ_DUE_24H";
    public static final String KIND_QUIZ_3H = "QUIZ_DUE_3H";

    private final JdbcTemplate jdbc;
    private final NotificationService notificationService;

    public ReminderService(JdbcTemplate jdbc, NotificationService notificationService) {
        this.jdbc = jdbc;
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "0 */15 * * * *", zone = "Asia/Ho_Chi_Minh")
    public void remindDueSoon() {
        remindDueSoon(LocalDateTime.now());
    }

    public void remindDueSoon(LocalDateTime now) {
        LocalDateTime plus3h = now.plusHours(3);
        LocalDateTime plus24h = now.plusHours(24);

        int sent = 0;
        // 1. Mốc 3h (0, 3h] - URGENT
        sent += sendAssignmentReminders(now, plus3h, now, KIND_ASSIGNMENT_3H, NotificationPriority.URGENT, true);
        sent += sendQuizReminders(now, plus3h, now, KIND_QUIZ_3H, NotificationPriority.URGENT, true);

        // 2. Mốc 24h (3h, 24h] - WARNING (loại trừ cửa sổ 3h để bài hạn ngắn không bị bắn 2 thông báo cùng lúc)
        sent += sendAssignmentReminders(plus3h, plus24h, now, KIND_ASSIGNMENT_24H, NotificationPriority.WARNING, false);
        sent += sendQuizReminders(plus3h, plus24h, now, KIND_QUIZ_24H, NotificationPriority.WARNING, false);

        if (sent > 0) log.info("Đã nhắc {} lượt học viên sắp đến hạn nộp bài / kiểm tra", sent);
    }

    private int sendAssignmentReminders(LocalDateTime windowStart, LocalDateTime windowEnd, LocalDateTime now,
                                        String kind, NotificationPriority priority, boolean urgent3h) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.id AS ref_id, a.course_id, a.title, a.deadline, c.course_name, e.student_id
                FROM assignments a
                JOIN courses c ON c.id = a.course_id
                JOIN enrollments e ON e.course_id = c.id AND e.status = 'ACTIVE'
                WHERE a.locked = FALSE
                  AND c.status = 'ACTIVE'
                  AND a.deadline IS NOT NULL
                  AND a.deadline > ? AND a.deadline <= ?
                  AND NOT EXISTS (SELECT 1 FROM submissions s
                                  WHERE s.assignment_id = a.id AND s.student_id = e.student_id)
                """, Timestamp.valueOf(windowStart), Timestamp.valueOf(windowEnd));

        int sent = 0;
        for (Map<String, Object> r : rows) {
            try {
                long refId = ((Number) r.get("ref_id")).longValue();
                long courseId = ((Number) r.get("course_id")).longValue();
                long sid = ((Number) r.get("student_id")).longValue();
                if (!claim(kind, refId, sid)) continue;

                String titleText = String.valueOf(r.get("title"));
                String courseName = String.valueOf(r.get("course_name"));
                LocalDateTime dl = ((Timestamp) r.get("deadline")).toLocalDateTime();

                String notifTitle;
                String notifContent;
                if (urgent3h) {
                    notifTitle = "Chỉ còn dưới 3 giờ để nộp bài";
                    notifContent = titleText + " (" + courseName + ") sẽ đóng lúc " + dl.format(TIME_FMT)
                            + ". Nộp sớm để yên tâm hơn nhé!";
                } else {
                    long hoursLeft = Math.max(1L, Math.round(Duration.between(now, dl).toMinutes() / 60.0));
                    notifTitle = "Nhắc nhẹ: sắp đến hạn nộp bài";
                    notifContent = titleText + " (" + courseName + ") còn khoảng " + hoursLeft
                            + " giờ nữa đến hạn (" + dl.format(FMT) + "). Bạn tranh thủ hoàn thành nhé!";
                }

                notificationService.create(sid, notifTitle, notifContent, courseId, "ASSIGNMENT", refId,
                        priority, PushService.REMINDERS_CHANNEL);
                sent++;
            } catch (Exception e) {
                log.warn("Nhắc hạn nộp bài tập lỗi: {}", e.getMessage());
            }
        }
        return sent;
    }

    private int sendQuizReminders(LocalDateTime windowStart, LocalDateTime windowEnd, LocalDateTime now,
                                  String kind, NotificationPriority priority, boolean urgent3h) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT q.id AS ref_id, q.course_id, q.title, q.end_time AS deadline, c.course_name, e.student_id
                FROM quizzes q
                JOIN courses c ON c.id = q.course_id
                JOIN enrollments e ON e.course_id = c.id AND e.status = 'ACTIVE'
                WHERE q.is_template = FALSE
                  AND q.is_published = TRUE
                  AND q.mode = 'EXAM'
                  AND c.status = 'ACTIVE'
                  AND (q.start_time IS NULL OR q.start_time <= ?)
                  AND q.end_time IS NOT NULL
                  AND q.end_time > ? AND q.end_time <= ?
                  AND NOT EXISTS (SELECT 1 FROM quiz_attempts qa
                                  WHERE qa.quiz_id = q.id AND qa.student_id = e.student_id AND qa.submitted_at IS NOT NULL)
                """, Timestamp.valueOf(now), Timestamp.valueOf(windowStart), Timestamp.valueOf(windowEnd));

        int sent = 0;
        for (Map<String, Object> r : rows) {
            try {
                long refId = ((Number) r.get("ref_id")).longValue();
                long courseId = ((Number) r.get("course_id")).longValue();
                long sid = ((Number) r.get("student_id")).longValue();
                if (!claim(kind, refId, sid)) continue;

                String titleText = String.valueOf(r.get("title"));
                String courseName = String.valueOf(r.get("course_name"));
                LocalDateTime dl = ((Timestamp) r.get("deadline")).toLocalDateTime();

                String notifTitle;
                String notifContent;
                if (urgent3h) {
                    notifTitle = "Sắp hết thời gian mở đề Quiz";
                    notifContent = "Quiz \"" + titleText + "\" (" + courseName + ") sẽ đóng lúc "
                            + dl.format(TIME_FMT) + ". Vào làm ngay kẻo lỡ nhé!";
                } else {
                    notifTitle = "Nhắc nhẹ: bài kiểm tra sắp đóng";
                    notifContent = "Quiz \"" + titleText + "\" (" + courseName + ") đóng lúc "
                            + dl.format(FMT) + ". Bạn nhớ dành thời gian làm bài nhé!";
                }

                notificationService.create(sid, notifTitle, notifContent, courseId, "QUIZ", refId,
                        priority, PushService.REMINDERS_CHANNEL);
                sent++;
            } catch (Exception e) {
                log.warn("Nhắc hạn Quiz lỗi: {}", e.getMessage());
            }
        }
        return sent;
    }

    @Scheduled(cron = "0 30 7 * * *", zone = "Asia/Ho_Chi_Minh")
    public void remindGrading() {
        long today = LocalDate.now().toEpochDay();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT c.teacher_id, COUNT(*) AS n
                FROM submissions s
                JOIN assignments a ON a.id = s.assignment_id
                JOIN courses c ON c.id = a.course_id
                WHERE s.score IS NULL AND a.graded = TRUE
                GROUP BY c.teacher_id
                """);
        for (Map<String, Object> r : rows) {
            try {
                long tid = ((Number) r.get("teacher_id")).longValue();
                long n = ((Number) r.get("n")).longValue();
                if (!claim("GRADING_DIGEST", today, tid)) continue;
                notificationService.create(tid, "Bài nộp chờ chấm", "Bạn còn " + n + " bài nộp chưa chấm điểm");
            } catch (Exception e) {
                log.warn("Nhắc chấm bài lỗi: {}", e.getMessage());
            }
        }
    }

    /** true nếu lần đầu ghi nhận (được phép gửi). */
    private boolean claim(String kind, long refId, long userId) {
        return jdbc.update("""
                INSERT INTO reminder_log(kind, ref_id, user_id) VALUES (?, ?, ?)
                ON CONFLICT (kind, ref_id, user_id) DO NOTHING""", kind, refId, userId) == 1;
    }
}
