package com.celehub.backend.assignment.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.celehub.backend.quiz.QuizMode;

/**
 * type = "ESSAY" (bài tập) hoặc "QUIZ" (khi GET /api/assignments/mine?type=ALL|QUIZ).
 * Học viên: status = PENDING | OVERDUE | CLOSED | SUBMITTED | GRADED, mySubmission có giá trị nếu đã nộp,
 *           submittedCount/gradedCount/totalStudents = null.
 * Giảng viên / admin: status = null, mySubmission = null, 3 số đếm có giá trị.
 * minutesLeft âm nghĩa là đã quá hạn.
 * graded = bài có chấm điểm tay (essay) hoặc EXAM (quiz).
 * allowLate / locked / canSubmit / closedReason: server là nguồn chân lý duy nhất cho quyền nộp.
 * Chỉ dành cho QUIZ (essay: null): quizStatus = NOT_STARTED | IN_PROGRESS | SUBMITTED | MISSED,
 *   quizMode (PRACTICE | EXAM), attemptCount, bestScore, quizScore, exitCount, durationMinutes, attemptId.
 */
public record AssignmentDto(
        Long id,
        String type,
        Long courseId,
        String courseName,
        String title,
        String description,
        String attachmentUrl,
        LocalDateTime deadline,
        BigDecimal maxScore,
        LocalDateTime createdAt,
        Long minutesLeft,
        String status,
        SubmissionDto mySubmission,
        Long submittedCount,
        Long gradedCount,
        Long totalStudents,
        boolean graded,
        String quizStatus,
        BigDecimal quizScore,
        Integer exitCount,
        Integer durationMinutes,
        Long attemptId,
        boolean allowLate,
        boolean locked,
        Boolean canSubmit,
        String closedReason,
        QuizMode quizMode,
        Integer attemptCount,
        BigDecimal bestScore,
        String urgencyLevel) {}
