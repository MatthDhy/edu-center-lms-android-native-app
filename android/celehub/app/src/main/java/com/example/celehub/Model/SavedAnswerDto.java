package com.example.celehub.Model;

import java.util.Map;

public class SavedAnswerDto {
    private Long selectedOptionId;
    private Map<Long, Boolean> tfChoices;
    private String answerText;

    public Long getSelectedOptionId() { return selectedOptionId; }
    public Map<Long, Boolean> getTfChoices() { return tfChoices; }
    public String getAnswerText() { return answerText; }
}
