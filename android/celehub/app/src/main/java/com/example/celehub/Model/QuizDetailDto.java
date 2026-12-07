package com.example.celehub.Model;

import java.util.List;

public class QuizDetailDto {
    private QuizDto quiz;
    private List<QuizQuestionDto> questions;

    public QuizDto getQuiz() { return quiz; }
    public List<QuizQuestionDto> getQuestions() { return questions; }
}
