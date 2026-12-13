package com.example.celehub.Model;

import java.util.List;

public class CreateQuizRequest {
    private String title;
    private String description;
    private Integer durationMinutes;
    private String startTime;
    private String endTime;
    private ScoringConfig scoringConfig;
    private String gradeLevel;
    private String subject;
    private List<QuizQuestionInput> questions;
    private String mode;
    private String revealPolicy;
    private String revealAt;
    private Boolean showDifficultyToStudents;
    private QuizBlueprintDto blueprint;
    private Boolean shuffleEnabled;

    public CreateQuizRequest(String title, String description, Integer durationMinutes,
                             String startTime, String endTime, ScoringConfig scoringConfig,
                             String gradeLevel, String subject, List<QuizQuestionInput> questions) {
        this(title, description, durationMinutes, startTime, endTime, scoringConfig, gradeLevel, subject, questions,
                null, null, null);
    }

    public CreateQuizRequest(String title, String description, Integer durationMinutes,
                             String startTime, String endTime, ScoringConfig scoringConfig,
                             String gradeLevel, String subject, List<QuizQuestionInput> questions,
                             String mode, String revealPolicy, String revealAt) {
        this.title = title;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.startTime = startTime;
        this.endTime = endTime;
        this.scoringConfig = scoringConfig;
        this.gradeLevel = gradeLevel;
        this.subject = subject;
        this.questions = questions;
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
