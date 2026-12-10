package com.example.celehub.Model;

import com.example.celehub.Util.HomeFormat;

import java.util.Date;

/**
 * Bài tập / Quiz (khớp AssignmentDto của backend).
 * Học viên: status = PENDING | OVERDUE | SUBMITTED | GRADED, mySubmission có giá trị nếu đã nộp.
 * Giảng viên: status = null, ba số đếm có giá trị.
 */
public class AssignmentItem {
    private Long id;
    private String type;          // "ESSAY" | "QUIZ"
    private Long courseId;
    private String courseName;
    private String title;
    private String description;
    private String attachmentUrl;
    private String deadline;      // ISO
    private Double maxScore;
    private String createdAt;
    private Long minutesLeft;     // âm nghĩa là đã quá hạn
    private String status;
    private SubmissionItem mySubmission;
    private Long submittedCount;
    private Long gradedCount;
    private Long totalStudents;
    private boolean graded;
    private String quizStatus;    // NOT_STARTED | IN_PROGRESS | SUBMITTED | MISSED
    private Double quizScore;
    private Integer exitCount;
    private Integer durationMinutes;
    private Long attemptId;
    private boolean allowLate = true;
    private boolean locked;
    private Boolean canSubmit;
    private String closedReason;
    private String quizMode;        // PRACTICE | EXAM
    private Integer attemptCount;
    private Double bestScore;
    private String urgencyLevel;    // NORMAL | SOON | URGENT | OVERDUE | CLOSED

    public Long getId() { return id; }
    public String getType() { return type; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getAttachmentUrl() { return attachmentUrl; }
    public String getDeadline() { return deadline; }
    public Double getMaxScore() { return maxScore; }
    public String getCreatedAt() { return createdAt; }
    public Long getMinutesLeft() { return minutesLeft; }
    public String getStatus() { return status; }
    public SubmissionItem getMySubmission() { return mySubmission; }
    public Long getSubmittedCount() { return submittedCount; }
    public Long getGradedCount() { return gradedCount; }
    public Long getTotalStudents() { return totalStudents; }
    public boolean isGradedAssignment() { return graded; }
    public String getQuizStatus() { return quizStatus; }
    public Double getQuizScore() { return quizScore; }
    public Integer getExitCount() { return exitCount; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public Long getAttemptId() { return attemptId; }
    public boolean isAllowLate() { return allowLate; }
    public boolean isLocked() { return locked; }
    public Boolean getCanSubmit() { return canSubmit; }
    public String getClosedReason() { return closedReason; }
    public String getQuizMode() { return quizMode; }
    public boolean isPracticeQuiz() { return "PRACTICE".equalsIgnoreCase(quizMode); }
    public Integer getAttemptCount() { return attemptCount; }
    public Double getBestScore() { return bestScore; }
    public String getUrgencyLevel() { return urgencyLevel; }

    /** Điểm tối đa, mặc định 10 nếu bài không đặt. */
    public double getMaxScoreOrDefault() { return maxScore != null ? maxScore : 10.0; }

    public boolean isPending() { return "PENDING".equals(status); }
    public boolean isOverdue() { return "OVERDUE".equals(status); }
    public boolean isStatusClosed() { return "CLOSED".equals(status); }
    public boolean isSubmitted() { return "SUBMITTED".equals(status); }
    public boolean isGraded() { return "GRADED".equals(status); }
    public boolean isQuiz() { return "QUIZ".equals(type); }

    /** Đã quá hạn nộp (không đồng nghĩa bị khóa). */
    public boolean isPastDeadline() { return minutesLeft != null && minutesLeft < 0; }

    /** Quyền nộp/sửa/xóa do server trả về (fallback an toàn nếu field null). */
    public boolean canSubmitNow() {
        if (canSubmit != null) return canSubmit;
        return !isGraded() && !isLocked() && !isStatusClosed();
    }

    /** Tạo AssignmentItem từ TeacherTaskItem (GET /api/teacher/tasks). */
    public static AssignmentItem fromTeacherTask(TeacherTaskItem t) {
        AssignmentItem a = new AssignmentItem();
        a.id = t.getId();
        a.type = t.getType();
        a.courseId = t.getCourseId();
        a.courseName = t.getCourseName();
        a.title = t.getTitle();
        a.deadline = t.getDeadline();
        a.createdAt = t.getCreatedAt();
        a.graded = t.isGraded();
        a.submittedCount = t.getSubmittedCount();
        a.gradedCount = t.getGradedCount();
        a.totalStudents = t.getTotalStudents();
        a.allowLate = t.isAllowLate();
        a.locked = t.isLocked();
        a.quizMode = t.getQuizMode();
        Date d = HomeFormat.parse(t.getDeadline());
        if (d != null) {
            long diffMs = d.getTime() - System.currentTimeMillis();
            a.minutesLeft = diffMs < 0 ? Math.min(-1L, diffMs / 60000L) : diffMs / 60000L;
        }
        return a;
    }
}
