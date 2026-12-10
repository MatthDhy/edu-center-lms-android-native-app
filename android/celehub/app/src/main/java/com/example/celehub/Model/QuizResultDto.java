package com.example.celehub.Model;

public class QuizResultDto {
    private Long attemptId;
    private Long quizId;
    private Double score;
    private int correctCount;
    private int totalQuestions;
    private boolean autoSubmitted;
    private String submittedAt;
    private String mode;
    private int attemptNo;
    private boolean reviewAvailable;
    private String reviewAvailableAt;
    private String reviewLockReason;

    public Long getAttemptId() { return attemptId; }
    public Long getQuizId() { return quizId; }
    public Double getScore() { return score; }
    public int getCorrectCount() { return correctCount; }
    public int getTotalQuestions() { return totalQuestions; }
    public boolean isAutoSubmitted() { return autoSubmitted; }
    public String getSubmittedAt() { return submittedAt; }
    public String getMode() { return mode; }
    public boolean isPractice() { return "PRACTICE".equalsIgnoreCase(mode); }
    public int getAttemptNo() { return attemptNo; }
    public boolean isReviewAvailable() { return reviewAvailable; }
    public String getReviewAvailableAt() { return reviewAvailableAt; }
    public String getReviewLockReason() { return reviewLockReason; }
}
