package com.example.celehub.Model;

/** Body của POST /api/quiz-attempts/{id}/check. */
public class CheckQuestionRequest {
    private final Long questionId;

    public CheckQuestionRequest(Long questionId) {
        this.questionId = questionId;
    }

    public Long getQuestionId() { return questionId; }
}
