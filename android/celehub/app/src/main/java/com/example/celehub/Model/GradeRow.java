package com.example.celehub.Model;

/** Một bài nộp kèm thông tin bài tập, dùng cho danh sách chấm bài. */
public class GradeRow {
    private final SubmissionItem submission;
    private final Long assignmentId;
    private final String assignmentTitle;
    private final String courseName;
    private final double maxScore;
    private final boolean gradedAssignment;

    public GradeRow(SubmissionItem submission, String assignmentTitle, String courseName, double maxScore) {
        this(submission, submission != null ? submission.getAssignmentId() : null,
                assignmentTitle, courseName, maxScore, true);
    }

    public GradeRow(SubmissionItem submission, Long assignmentId, String assignmentTitle,
                    String courseName, double maxScore, boolean gradedAssignment) {
        this.submission = submission;
        this.assignmentId = assignmentId != null ? assignmentId
                : (submission != null ? submission.getAssignmentId() : null);
        this.assignmentTitle = assignmentTitle;
        this.courseName = courseName;
        this.maxScore = maxScore;
        this.gradedAssignment = gradedAssignment;
    }

    public SubmissionItem getSubmission() { return submission; }
    public Long getAssignmentId() { return assignmentId; }
    public String getAssignmentTitle() { return assignmentTitle; }
    public String getCourseName() { return courseName; }
    public double getMaxScore() { return maxScore; }
    public boolean isGradedAssignment() { return gradedAssignment; }

    public boolean isGraded() { return submission != null && submission.getScore() != null; }
}