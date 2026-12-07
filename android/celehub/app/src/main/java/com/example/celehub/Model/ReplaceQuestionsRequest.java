package com.example.celehub.Model;

import java.util.List;

public class ReplaceQuestionsRequest {
    private List<QuizQuestionInput> questions;

    public ReplaceQuestionsRequest(List<QuizQuestionInput> questions) {
        this.questions = questions;
    }
}
