package com.celehub.backend.task;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
import com.celehub.backend.quiz.QuizAttempt;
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
        Map<Long, Long> totals = new HashMap<>();
        List<TeacherTaskDto> out = new ArrayList<>();

        for (Assignment a : assignmentRepository.findForTeacher(me.id(), cid)) {
            Long cId = a.getCourse().getId();
            long total = totals.computeIfAbsent(cId, id -> enrollmentRepository.countByCourseIdAndStatus(id, Enrollment.ACTIVE));
            out.add(new TeacherTaskDto("ESSAY", a.getId(), cId, a.getCourse().getCourseName(), a.getTitle(),
                    a.getDeadline(), a.isGraded(), true, submissionRepository.countByAssignmentId(a.getId()),
                    submissionRepository.countGraded(a.getId()), total, null, a.getCreatedAt(),
                    a.isAllowLate(), a.isLocked(), null));
        }
        for (Quiz q : quizRepository.findForTeacher(me.id(), cid)) {
            Long cId = q.getCourse().getId();
            long total = totals.computeIfAbsent(cId, id -> enrollmentRepository.countByCourseIdAndStatus(id, Enrollment.ACTIVE));
            Map<Long, QuizAttempt> latestSubmitted = latestSubmittedByStudent(attemptRepository.findByQuiz(q.getId()));
            long done = latestSubmitted.size();
            Double avg = latestSubmitted.values().stream()
                    .filter(a -> a.getScore() != null)
                    .mapToDouble(a -> a.getScore().doubleValue())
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

    private static Map<Long, QuizAttempt> latestSubmittedByStudent(List<QuizAttempt> attempts) {
        Map<Long, QuizAttempt> latest = new HashMap<>();
        for (QuizAttempt a : attempts) {
            if (a.getSubmittedAt() == null) continue;
            Long sid = a.getStudent().getId();
            QuizAttempt cur = latest.get(sid);
            if (cur == null || a.getAttemptNo() > cur.getAttemptNo()) {
                latest.put(sid, a);
            }
        }
        return latest;
    }

    private static String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()) return "created_desc";
        String s = sort.trim().toLowerCase();
        if (!Set.of("created_desc", "deadline_asc", "pending_desc").contains(s)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Tham số sort không hợp lệ");
        }
        return s;
    }
}
