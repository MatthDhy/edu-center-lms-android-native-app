package com.example.celehub.Model;

public class UpdateQuizRequest {
    private String title;
    private String description;
    private Integer durationMinutes;
    private String startTime;
    private String endTime;
    private ScoringConfig scoringConfig;
    private String gradeLevel;
    private String subject;
    private String mode;
    private String revealPolicy;
    private String revealAt;
    private Boolean showDifficultyToStudents;
    private QuizBlueprintDto blueprint;
    private Boolean shuffleEnabled;

    public UpdateQuizRequest(String title, String description, Integer durationMinutes,
                             String startTime, String endTime, ScoringConfig scoringConfig,
                             String gradeLevel, String subject) {
        this(title, description, durationMinutes, startTime, endTime, scoringConfig, gradeLevel, subject,
                null, null, null);
    }

    public UpdateQuizRequest(String title, String description, Integer durationMinutes,
                             String startTime, String endTime, ScoringConfig scoringConfig,
                             String gradeLevel, String subject,
                             String mode, String revealPolicy, String revealAt) {
        this.title = title;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.startTime = startTime;
        this.endTime = endTime;
        this.scoringConfig = scoringConfig;
        this.gradeLevel = gradeLevel;
        this.subject = subject;
        this.mode = mode;
        this.revealPolicy = revealPolicy;
        this.revealAt = revealAt;
    }

    public void setShowDifficultyToStudents(Boolean showDifficultyToStudents) {
        this.showDifficultyToStudents = showDifficultyToStudents;
    }

    public void setBlueprint(QuizBlueprintDto blueprint) {
        this.blueprint = blueprint;
    }

    public void setShuffleEnabled(Boolean shuffleEnabled) {
        this.shuffleEnabled = shuffleEnabled;
    }
}
