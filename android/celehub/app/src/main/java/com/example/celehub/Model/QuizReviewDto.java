package com.example.celehub.Model;

import java.util.List;

public class QuizReviewDto {
    private QuizResultDto summary;
    private String title;
    private int exitCount;
    private List<QuizQuestionDto> questions;

    public QuizResultDto getSummary() { return summary; }
    public String getTitle() { return title; }
    public int getExitCount() { return exitCount; }
    public List<QuizQuestionDto> getQuestions() { return questions; }
}
