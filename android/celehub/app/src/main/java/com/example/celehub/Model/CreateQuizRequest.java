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

    public CreateQuizRequest(String title, String description, Integer durationMinutes,
                             String startTime, String endTime, ScoringConfig scoringConfig,
                             String gradeLevel, String subject, List<QuizQuestionInput> questions) {
        this.title = title;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.startTime = startTime;
        this.endTime = endTime;
        this.scoringConfig = scoringConfig;
        this.gradeLevel = gradeLevel;
        this.subject = subject;
        this.questions = questions;
    }
}
