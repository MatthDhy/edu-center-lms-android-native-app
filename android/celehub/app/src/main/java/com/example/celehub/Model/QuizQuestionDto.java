package com.example.celehub.Model;

import java.util.List;
import java.util.Map;

public class QuizQuestionDto {
    private Long id;
    private int orderIndex;
    private String type; // MCQ | TRUE_FALSE | SHORT_ANSWER
    private Double points;
    private String content;
    private String explanation;
    private String imageUrl;
    private Integer imageWidth;
    private Integer imageHeight;
    private String pendingImage;
    private String correctAnswer;
    private String difficulty; // NB | TH | VD | VDC
    private Long topicId;
    private String topicName;
    private String topicPath;
    private String knowledgeNote;
    private List<QuizOptionDto> options;

    // Cho ReviewQuestionDto
    private Long selectedOptionId;
    private Map<Long, Boolean> tfChoices;
    private String answerText;
    private Double earnedPoints;
    private Boolean correct;

    public Long getId() { return id; }
    public int getOrderIndex() { return orderIndex; }
    public String getType() { return type; }
    public Double getPoints() { return points; }
    public String getContent() { return content; }
    public String getExplanation() { return explanation; }
    public String getImageUrl() { return imageUrl; }
    public Integer getImageWidth() { return imageWidth; }
    public Integer getImageHeight() { return imageHeight; }
    public String getPendingImage() { return pendingImage; }
    public String getCorrectAnswer() { return correctAnswer; }
    public String getDifficulty() { return difficulty; }
    public Long getTopicId() { return topicId; }
    public String getTopicName() { return topicName; }
    public String getTopicPath() { return topicPath; }
    public String getKnowledgeNote() { return knowledgeNote; }
    public List<QuizOptionDto> getOptions() { return options; }

    public Long getSelectedOptionId() { return selectedOptionId; }
    public Map<Long, Boolean> getTfChoices() { return tfChoices; }
    public String getAnswerText() { return answerText; }
    public Double getEarnedPoints() { return earnedPoints; }
    public Boolean getCorrect() { return correct; }
}
