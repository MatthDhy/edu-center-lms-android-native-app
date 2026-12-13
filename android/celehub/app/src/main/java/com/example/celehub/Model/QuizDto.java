package com.example.celehub.Model;

public class QuizDto {
    private Long id;
    private Long courseId;
    private String courseName;
    private String title;
    private String description;
    private Integer durationMinutes;
    private String startTime;
    private String endTime;
    private boolean published;
    private long questionCount;
    private ScoringConfig scoringConfig;
    private String gradeLevel;
    private String subject;
    private boolean template;
    private String createdAt;
    private String mode;              // PRACTICE | EXAM
    private String revealPolicy;      // AFTER_SUBMIT | AFTER_END | AT_TIME | MANUAL
    private String revealAt;
    private boolean answersReleased;
    private boolean reviewAvailable;
    private String reviewAvailableAt;
    private String reviewLockReason;
    private boolean showDifficultyToStudents;
    private QuizBlueprintDto blueprint;
    private boolean shuffleEnabled;
    private long attemptCount;

    public Long getId() { return id; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public String getStartTime() { return startTime; }
    public String getEndTime() { return endTime; }
    public boolean isPublished() { return published; }
    public long getQuestionCount() { return questionCount; }
    public ScoringConfig getScoringConfig() { return scoringConfig; }
    public String getGradeLevel() { return gradeLevel; }
    public String getSubject() { return subject; }
    public boolean isTemplate() { return template; }
    public String getCreatedAt() { return createdAt; }
    public String getMode() { return mode; }
    public boolean isPractice() { return "PRACTICE".equalsIgnoreCase(mode); }
    public String getRevealPolicy() { return revealPolicy; }
    public String getRevealAt() { return revealAt; }
    public boolean isAnswersReleased() { return answersReleased; }
    public boolean isReviewAvailable() { return reviewAvailable; }
    public String getReviewAvailableAt() { return reviewAvailableAt; }
    public String getReviewLockReason() { return reviewLockReason; }
    public boolean isShowDifficultyToStudents() { return showDifficultyToStudents; }
    public QuizBlueprintDto getBlueprint() { return blueprint; }
    public boolean isShuffleEnabled() { return shuffleEnabled; }
    public long getAttemptCount() { return attemptCount; }
}
