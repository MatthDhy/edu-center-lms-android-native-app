package com.example.celehub.Model;

import java.util.List;

public class QuizReviewDto {
    private QuizResultDto summary;
    private Long courseId;
    private String title;
    private int exitCount;
    private List<QuizQuestionDto> questions;
    private List<DifficultyStatDto> difficultyStats;

    public QuizResultDto getSummary() { return summary; }
    public Long getCourseId() { return courseId; }
    public String getTitle() { return title; }
    public int getExitCount() { return exitCount; }
    public List<QuizQuestionDto> getQuestions() { return questions; }
    public List<DifficultyStatDto> getDifficultyStats() { return difficultyStats; }
}
