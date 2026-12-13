package com.celehub.backend.grades;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseService;
import com.celehub.backend.security.AuthUser;

/**
 * Bảng điểm học viên & bảng điểm theo lớp cho giảng viên:
 * - Cột Bài tập: trung bình các bài tập đã được chấm (quy về thang 10).
 * - Cột Quiz: trung bình các bài quiz đã nộp (thang 10).
 * - Cột Trung bình: trung bình của 2 cột trên (chỉ có 1 cột thì lấy cột đó; bài chưa chấm KHÔNG tính là 0).
 */
@Service
@Transactional(readOnly = true)
public class GradesService {
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    public record Entry(
            Long refId,
            String title,
            Double score,
            double maxScore,
            LocalDateTime date,
            String type,
            String status,
            String feedback) {}

    public record Monthly(String month, Double quizAvg, Double assignmentAvg, double avg) {}

    public record CourseGrades(
            Long courseId,
            String courseName,
            List<Entry> quizzes,
            List<Entry> assignments,
            List<Monthly> monthly,
            Double quizAvg,
            Double assignmentAvg,
            Double overallAvg,
            int gradedCount,
            int totalCount) {}

    public record StudentCourseGrades(
            Long studentId,
            String fullName,
            Double quizAvg,
            Double assignmentAvg,
            Double overallAvg,
            int gradedCount,
            int totalCount,
            List<Entry> entries) {}

    public record ClassGrades(
            Long courseId,
            String courseName,
            Double classAvg,
            int gradedStudents,
            Double maxAvg,
            List<StudentCourseGrades> students) {}

    private final JdbcTemplate jdbc;
    private final CourseService courseService;

    public GradesService(JdbcTemplate jdbc, CourseService courseService) {
        this.jdbc = jdbc;
        this.courseService = courseService;
    }

    public List<CourseGrades> mine(Long studentId, Long courseId) {
        List<Object[]> courses = jdbc.query("""
                SELECT c.id, c.course_name FROM courses c JOIN enrollments e ON e.course_id = c.id
                WHERE e.student_id = ? AND e.status = 'ACTIVE' AND (? = 0 OR c.id = ?) ORDER BY c.id DESC""",
                (rs, i) -> new Object[]{rs.getLong(1), rs.getString(2)}, studentId, courseId == null ? 0L : courseId,
                courseId == null ? 0L : courseId);
        List<CourseGrades> out = new ArrayList<>();
        for (Object[] c : courses) {
            out.add(buildCourseGrades(studentId, (Long) c[0], (String) c[1]));
        }
        return out;
    }

    public ClassGrades classGrades(AuthUser me, Long courseId) {
        Course course = courseService.requireAccess(me, courseId);
        List<Object[]> enrolled = jdbc.query("""
                SELECT u.id, u.full_name
                FROM enrollments e
                JOIN users u ON u.id = e.student_id
                WHERE e.course_id = ? AND e.status = 'ACTIVE'
                ORDER BY u.full_name""",
                (rs, i) -> new Object[]{rs.getLong(1), rs.getString(2)}, courseId);

        // Batch query cho cả lớp (tránh N+1 query theo từng học viên)
        Map<Long, List<Entry>> quizzesByStudent = new HashMap<>();
        jdbc.query("""
                SELECT qa.student_id, qa.id, q.title, qa.score, qa.submitted_at
                FROM quiz_attempts qa
                JOIN quizzes q ON q.id = qa.quiz_id
                WHERE q.course_id = ? AND q.is_template = FALSE
                  AND q.mode = 'EXAM'
                  AND qa.submitted_at IS NOT NULL AND qa.score IS NOT NULL
                ORDER BY qa.submitted_at DESC""",
                rs -> {
                    long sid = rs.getLong(1);
                    Entry entry = new Entry(
                            rs.getLong(2),
                            rs.getString(3),
                            rs.getDouble(4),
                            10.0,
                            rs.getTimestamp(5).toLocalDateTime(),
                            "QUIZ",
                            "GRADED",
                            null);
                    quizzesByStudent.computeIfAbsent(sid, k -> new ArrayList<>()).add(entry);
                },
                courseId);

        record AssignmentRow(Long id, String title, double maxScore, LocalDateTime defaultDt) {}
        List<AssignmentRow> gradedAssignments = jdbc.query("""
                SELECT a.id, a.title, a.max_score, COALESCE(a.deadline, a.created_at)
                FROM assignments a
                WHERE a.course_id = ? AND a.graded = TRUE
                ORDER BY a.created_at DESC, a.id DESC""",
                (rs, i) -> new AssignmentRow(
                        rs.getLong(1),
                        rs.getString(2),
                        rs.getDouble(3),
                        rs.getTimestamp(4) == null ? null : rs.getTimestamp(4).toLocalDateTime()),
                courseId);

        record SubmissionRow(Long subId, Double score, LocalDateTime dt, String feedback) {}
        Map<Long, Map<Long, SubmissionRow>> subsByStudent = new HashMap<>();
        if (!gradedAssignments.isEmpty()) {
            jdbc.query("""
                    SELECT s.student_id, s.assignment_id, s.id, s.score,
                           COALESCE(s.graded_at, s.submitted_at, a.deadline, a.created_at) AS dt,
                           s.feedback
                    FROM submissions s
                    JOIN assignments a ON a.id = s.assignment_id
                    WHERE a.course_id = ? AND a.graded = TRUE""",
                    rs -> {
                        long sid = rs.getLong(1);
                        long aid = rs.getLong(2);
                        Number scoreNum = (Number) rs.getObject(4);
                        Double scoreVal = scoreNum == null ? null : scoreNum.doubleValue();
                        LocalDateTime dt = rs.getTimestamp(5) == null ? null : rs.getTimestamp(5).toLocalDateTime();
                        subsByStudent.computeIfAbsent(sid, k -> new HashMap<>())
                                .put(aid, new SubmissionRow(rs.getLong(3), scoreVal, dt, rs.getString(6)));
                    },
                    courseId);
        }

        List<StudentCourseGrades> students = new ArrayList<>();
        List<Double> avgs = new ArrayList<>();
        double max = 0;
        boolean hasMax = false;
        for (Object[] row : enrolled) {
            long sid = (Long) row[0];
            String fullName = (String) row[1];
            List<Entry> quizzes = quizzesByStudent.getOrDefault(sid, List.of());
            Map<Long, SubmissionRow> studentSubs = subsByStudent.getOrDefault(sid, Map.of());
            List<Entry> assignments = new ArrayList<>(gradedAssignments.size());
            for (AssignmentRow ar : gradedAssignments) {
                SubmissionRow sr = studentSubs.get(ar.id());
                Long subId = sr == null ? null : sr.subId();
                Double scoreVal = sr == null ? null : sr.score();
                LocalDateTime dt = sr != null && sr.dt() != null ? sr.dt() : ar.defaultDt();
                String feedback = sr == null ? null : sr.feedback();
                String status = scoreVal != null ? "GRADED" : (subId != null ? "PENDING" : "NOT_SUBMITTED");
                assignments.add(new Entry(subId, ar.title(), scoreVal, ar.maxScore(), dt, "ESSAY", status, feedback));
            }
            assignments.sort(Comparator.comparing(Entry::date, Comparator.nullsLast(Comparator.reverseOrder())));

            Double qAvg = avgEntries(quizzes);
            Double aAvg = avgEntries(assignments);
            Double overall = combineOverall(qAvg, aAvg);
            int gradedCount = (int) (quizzes.stream().filter(e -> e.score() != null).count()
                    + assignments.stream().filter(e -> e.score() != null).count());
            int totalCount = quizzes.size() + assignments.size();

            List<Entry> all = new ArrayList<>(quizzes);
            all.addAll(assignments);
            students.add(new StudentCourseGrades(
                    sid, fullName, qAvg, aAvg, overall, gradedCount, totalCount, all));
            if (overall != null) {
                avgs.add(overall);
                if (!hasMax || overall > max) {
                    max = overall;
                    hasMax = true;
                }
            }
        }
        Double classAvg = avgs.isEmpty() ? null : round(avgs.stream().mapToDouble(Double::doubleValue).average().orElse(0));
        return new ClassGrades(courseId, course.getCourseName(), classAvg, avgs.size(), hasMax ? max : null, students);
    }

    private CourseGrades buildCourseGrades(long studentId, long cid, String courseName) {
        List<Entry> quizzes = jdbc.query("""
                SELECT qa.id, q.title, qa.score, qa.submitted_at
                FROM quiz_attempts qa
                JOIN quizzes q ON q.id = qa.quiz_id
                WHERE qa.student_id = ? AND q.course_id = ? AND q.is_template = FALSE
                  AND q.mode = 'EXAM'
                  AND qa.submitted_at IS NOT NULL AND qa.score IS NOT NULL
                ORDER BY qa.submitted_at DESC""",
                (rs, i) -> new Entry(
                        rs.getLong(1),
                        rs.getString(2),
                        rs.getDouble(3),
                        10.0,
                        rs.getTimestamp(4).toLocalDateTime(),
                        "QUIZ",
                        "GRADED",
                        null),
                studentId, cid);

        List<Entry> assignments = jdbc.query("""
                SELECT s.id, a.title, s.score, a.max_score, COALESCE(s.graded_at, s.submitted_at, a.deadline) AS dt,
                       s.feedback
                FROM assignments a
                LEFT JOIN submissions s ON s.assignment_id = a.id AND s.student_id = ?
                WHERE a.course_id = ? AND a.graded = TRUE
                ORDER BY COALESCE(s.graded_at, s.submitted_at, a.created_at) DESC""",
                (rs, i) -> {
                    Long subId = (Long) rs.getObject(1);
                    Number scoreNum = (Number) rs.getObject(3);
                    Double scoreVal = scoreNum == null ? null : scoreNum.doubleValue();
                    double maxScore = rs.getDouble(4);
                    LocalDateTime dt = rs.getTimestamp(5) == null ? null : rs.getTimestamp(5).toLocalDateTime();
                    String feedback = rs.getString(6);
                    String status = scoreVal != null ? "GRADED" : (subId != null ? "PENDING" : "NOT_SUBMITTED");
                    return new Entry(subId, rs.getString(2), scoreVal, maxScore, dt, "ESSAY", status, feedback);
                },
                studentId, cid);

        Double qAvg = avgEntries(quizzes);
        Double aAvg = avgEntries(assignments);
        Double overall = combineOverall(qAvg, aAvg);
        int gradedCount = (int) (quizzes.stream().filter(e -> e.score() != null).count()
                + assignments.stream().filter(e -> e.score() != null).count());
        int totalCount = quizzes.size() + assignments.size();

        return new CourseGrades(cid, courseName, quizzes, assignments, monthly(quizzes, assignments),
                qAvg, aAvg, overall, gradedCount, totalCount);
    }

    private static double norm(Entry e) {
        if (e.score() == null || e.maxScore() <= 0) return 0;
        return e.score() * 10.0 / e.maxScore();
    }

    private static Double avgEntries(List<Entry> list) {
        List<Double> vals = list.stream().filter(e -> e.score() != null).map(GradesService::norm).toList();
        return avg(vals);
    }

    private static Double combineOverall(Double quizAvg, Double assignmentAvg) {
        if (quizAvg != null && assignmentAvg != null) return round((quizAvg + assignmentAvg) / 2.0);
        return quizAvg != null ? quizAvg : assignmentAvg;
    }

    private static List<Monthly> monthly(List<Entry> q, List<Entry> a) {
        Map<String, List<Double>> qm = new TreeMap<>();
        Map<String, List<Double>> am = new TreeMap<>();
        q.stream().filter(e -> e.score() != null && e.date() != null)
                .forEach(e -> qm.computeIfAbsent(e.date().format(MONTH), k -> new ArrayList<>()).add(norm(e)));
        a.stream().filter(e -> e.score() != null && e.date() != null)
                .forEach(e -> am.computeIfAbsent(e.date().format(MONTH), k -> new ArrayList<>()).add(norm(e)));
        TreeMap<String, Boolean> months = new TreeMap<>();
        qm.keySet().forEach(k -> months.put(k, true));
        am.keySet().forEach(k -> months.put(k, true));
        List<Monthly> out = new ArrayList<>();
        for (String m : months.keySet()) {
            Double qAvg = avg(qm.getOrDefault(m, List.of()));
            Double aAvg = avg(am.getOrDefault(m, List.of()));
            Double combined = combineOverall(qAvg, aAvg);
            out.add(new Monthly(m, qAvg, aAvg, combined == null ? 0.0 : combined));
        }
        return out;
    }

    private static Double avg(List<Double> l) {
        return l.isEmpty() ? null : round(l.stream().mapToDouble(Double::doubleValue).average().orElse(0));
    }

    private static double round(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return 0.0;
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
