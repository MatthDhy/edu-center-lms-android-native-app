package com.example.celehub.Model;

public class AnswerRequest {
    private final Long questionId;
    private final Long optionId;
    private final Boolean boolValue;
    private final String answerText;
    public Boolean getBoolValue() { return boolValue; }
    public String getAnswerText() { return answerText; }

    public AnswerRequest(Long questionId, Long optionId, Boolean boolValue, String answerText) {
        this.questionId = questionId;
        this.optionId = optionId;
        this.boolValue = boolValue;
        this.answerText = answerText;
    }

    public Long getQuestionId() { return questionId; }
    public Long getOptionId() { return optionId; }
}
