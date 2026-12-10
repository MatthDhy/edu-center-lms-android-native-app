package com.example.celehub.Model;

public class QuizAttemptSummaryDto {
    private Long attemptId;
    private int attemptNo;
    private Double score;
    private int correctCount;
    private int totalQuestions;
    private String startedAt;
    private String submittedAt;
    private boolean autoSubmitted;
    private boolean reviewAvailable;
    private String reviewAvailableAt;
    private String reviewLockReason;

    public Long getAttemptId() { return attemptId; }
    public int getAttemptNo() { return attemptNo; }
    public Double getScore() { return score; }
    public int getCorrectCount() { return correctCount; }
    public int getTotalQuestions() { return totalQuestions; }
    public String getStartedAt() { return startedAt; }
    public String getSubmittedAt() { return submittedAt; }
    public boolean isAutoSubmitted() { return autoSubmitted; }
    public boolean isReviewAvailable() { return reviewAvailable; }
    public String getReviewAvailableAt() { return reviewAvailableAt; }
    public String getReviewLockReason() { return reviewLockReason; }
}
