package com.celehub.backend.task;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.celehub.backend.assignment.Assignment;
import com.celehub.backend.assignment.AssignmentRepository;
import com.celehub.backend.assignment.SubmissionRepository;
import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Enrollment;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.quiz.Quiz;
import com.celehub.backend.quiz.QuizAttemptRepository;
import com.celehub.backend.quiz.QuizMode;
import com.celehub.backend.quiz.QuizRepository;
import com.celehub.backend.security.AuthUser;

@Service
public class TeacherTaskService {
    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final QuizRepository quizRepository;
    private final QuizAttemptRepository attemptRepository;
    private final EnrollmentRepository enrollmentRepository;

    public TeacherTaskService(AssignmentRepository assignmentRepository, SubmissionRepository submissionRepository,
                              QuizRepository quizRepository, QuizAttemptRepository attemptRepository,
                              EnrollmentRepository enrollmentRepository) {
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.quizRepository = quizRepository;
        this.attemptRepository = attemptRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    /** courseId = null: mọi lớp của giảng viên. Hỗ trợ sort = created_desc | deadline_asc | pending_desc. */
    @Transactional(readOnly = true)
    public List<TeacherTaskDto> list(AuthUser me, Long courseId, String sort) {
        String s = normalizeSort(sort);
        long cid = courseId == null ? 0L : courseId;
        List<Assignment> assignments = assignmentRepository.findForTeacher(me.id(), cid);
        List<Quiz> quizzes = quizRepository.findForTeacher(me.id(), cid);

        Set<Long> courseIds = new HashSet<>();
        List<Long> assignmentIds = new ArrayList<>(assignments.size());
        for (Assignment a : assignments) {
            courseIds.add(a.getCourse().getId());
            assignmentIds.add(a.getId());
        }
        List<Long> quizIds = new ArrayList<>(quizzes.size());
        for (Quiz q : quizzes) {
            courseIds.add(q.getCourse().getId());
            quizIds.add(q.getId());
        }

        Map<Long, Long> totals = new HashMap<>();
        if (!courseIds.isEmpty()) {
            for (Object[] row : enrollmentRepository.countByCourseIdsAndStatus(courseIds, Enrollment.ACTIVE)) {
                totals.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
            }
        }

        Map<Long, long[]> subStats = new HashMap<>();
        if (!assignmentIds.isEmpty()) {
            for (Object[] row : submissionRepository.countStatsByAssignmentIds(assignmentIds)) {
                subStats.put(((Number) row[0]).longValue(),
                        new long[]{((Number) row[1]).longValue(), ((Number) row[2]).longValue()});
            }
        }

        // Mỗi học viên giữ 1 lượt nộp mới nhất (attemptNo lớn nhất) trên từng quiz
        Map<Long, Map<Long, AttemptSummary>> quizLatest = new HashMap<>();
        if (!quizIds.isEmpty()) {
            for (Object[] row : attemptRepository.findSubmittedSummaryByQuizIds(quizIds)) {
                long qid = ((Number) row[0]).longValue();
                long sid = ((Number) row[1]).longValue();
                int attemptNo = ((Number) row[2]).intValue();
                BigDecimal score = (BigDecimal) row[3];
                Map<Long, AttemptSummary> byStudent = quizLatest.computeIfAbsent(qid, k -> new HashMap<>());
                AttemptSummary cur = byStudent.get(sid);
                if (cur == null || attemptNo > cur.attemptNo) {
                    byStudent.put(sid, new AttemptSummary(attemptNo, score));
                }
            }
        }

        List<TeacherTaskDto> out = new ArrayList<>(assignments.size() + quizzes.size());
        for (Assignment a : assignments) {
            Long cId = a.getCourse().getId();
            long total = totals.getOrDefault(cId, 0L);
            long[] st = subStats.getOrDefault(a.getId(), new long[]{0L, 0L});
            out.add(new TeacherTaskDto("ESSAY", a.getId(), cId, a.getCourse().getCourseName(), a.getTitle(),
                    a.getDeadline(), a.isGraded(), true, st[0], st[1], total, null, a.getCreatedAt(),
                    a.isAllowLate(), a.isLocked(), null));
        }
        for (Quiz q : quizzes) {
            Long cId = q.getCourse().getId();
            long total = totals.getOrDefault(cId, 0L);
            Map<Long, AttemptSummary> latestSubmitted = quizLatest.getOrDefault(q.getId(), Map.of());
            long done = latestSubmitted.size();
            Double avg = latestSubmitted.values().stream()
                    .filter(a -> a.score != null)
                    .mapToDouble(a -> a.score.doubleValue())
                    .average()
                    .stream()
                    .boxed()
                    .findFirst()
                    .orElse(null);
            boolean isExam = q.getMode() == null || q.getMode() == QuizMode.EXAM;
            out.add(new TeacherTaskDto("QUIZ", q.getId(), cId, q.getCourse().getCourseName(), q.getTitle(),
                    q.getEndTime(), isExam, q.isPublished(), done, done, total,
                    avg == null ? null : Math.round(avg * 100) / 100.0, q.getCreatedAt(),
                    false, false, q.getMode() == null ? QuizMode.EXAM : q.getMode()));
        }

        LocalDateTime now = LocalDateTime.now();
        Comparator<TeacherTaskDto> byDeadlineAsc = Comparator
                .comparing(TeacherTaskDto::deadline, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(TeacherTaskDto::createdAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(TeacherTaskDto::id, Comparator.nullsLast(Comparator.reverseOrder()));
        Comparator<TeacherTaskDto> byDeadlineDesc = Comparator
                .comparing(TeacherTaskDto::deadline, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(TeacherTaskDto::id, Comparator.nullsLast(Comparator.reverseOrder()));
        Comparator<TeacherTaskDto> byCreatedDesc = Comparator
                .comparing(TeacherTaskDto::createdAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(TeacherTaskDto::id, Comparator.nullsLast(Comparator.reverseOrder()));

        Comparator<TeacherTaskDto> comp = switch (s) {
            case "deadline_asc" -> Comparator
                    .comparing((TeacherTaskDto d) -> !d.locked() && d.deadline() != null && d.deadline().isAfter(now) ? 0 : 1)
                    .thenComparing((a, b) -> {
                        boolean aOpen = !a.locked() && a.deadline() != null && a.deadline().isAfter(now);
                        boolean bOpen = !b.locked() && b.deadline() != null && b.deadline().isAfter(now);
                        if (aOpen && bOpen) return byDeadlineAsc.compare(a, b);
                        return byDeadlineDesc.compare(a, b);
                    });
            case "pending_desc" -> Comparator
                    .comparingLong((TeacherTaskDto d) -> d.graded() ? Math.max(0L, d.submittedCount() - d.gradedCount()) : 0L)
                    .reversed()
                    .thenComparing(byDeadlineAsc);
            default -> byCreatedDesc;
        };
        out.sort(comp);
        return out;
    }

    private record AttemptSummary(int attemptNo, BigDecimal score) {}

    private static String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()) return "created_desc";
        String s = sort.trim().toLowerCase();
        if (!Set.of("created_desc", "deadline_asc", "pending_desc").contains(s)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Tham số sort không hợp lệ");
        }
        return s;
    }
}
