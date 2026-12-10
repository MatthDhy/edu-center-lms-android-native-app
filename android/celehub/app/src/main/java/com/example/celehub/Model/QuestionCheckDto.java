package com.example.celehub.Model;

import java.util.List;

public class QuestionCheckDto {
    private Long questionId;
    private Double earnedPoints;
    private Double maxPoints;
    private Boolean correct;
    private String correctAnswer;
    private List<QuizOptionDto> options;
    private String explanation;
    private boolean locked;

    public Long getQuestionId() { return questionId; }
    public Double getEarnedPoints() { return earnedPoints; }
    public Double getMaxPoints() { return maxPoints; }
    public Boolean getCorrect() { return correct; }
    public String getCorrectAnswer() { return correctAnswer; }
    public List<QuizOptionDto> getOptions() { return options; }
    public String getExplanation() { return explanation; }
    public boolean isLocked() { return locked; }
}
