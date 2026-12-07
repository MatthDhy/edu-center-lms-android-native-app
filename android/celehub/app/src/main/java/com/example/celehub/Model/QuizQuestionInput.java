package com.example.celehub.Model;

import java.util.ArrayList;
import java.util.List;

public class QuizQuestionInput {
    private String type; // MCQ | TRUE_FALSE | SHORT_ANSWER
    private Double points;
    private String content;
    private String explanation;
    private String imageUrl;
    private Integer imageWidth;
    private Integer imageHeight;
    private String pendingImage;
    private String correctAnswer;
    private List<QuizOptionInput> options = new ArrayList<>();

    public QuizQuestionInput() { }

    public static QuizQuestionInput fromDto(QuizQuestionDto d) {
        QuizQuestionInput q = new QuizQuestionInput();
        q.setType(d.getType());
        q.setPoints(d.getPoints());
        q.setContent(d.getContent());
        q.setExplanation(d.getExplanation());
        q.setImageUrl(d.getImageUrl());
        q.setImageWidth(d.getImageWidth());
        q.setImageHeight(d.getImageHeight());
        q.setPendingImage(d.getPendingImage());
        q.setCorrectAnswer(d.getCorrectAnswer());
        List<QuizOptionInput> opts = new ArrayList<>();
        if (d.getOptions() != null) {
            for (QuizOptionDto o : d.getOptions()) opts.add(QuizOptionInput.fromDto(o));
        }
        q.setOptions(opts);
        return q;
    }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Double getPoints() { return points; }
    public void setPoints(Double points) { this.points = points; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Integer getImageWidth() { return imageWidth; }
    public void setImageWidth(Integer imageWidth) { this.imageWidth = imageWidth; }
    public Integer getImageHeight() { return imageHeight; }
    public void setImageHeight(Integer imageHeight) { this.imageHeight = imageHeight; }
    public String getPendingImage() { return pendingImage; }
    public void setPendingImage(String pendingImage) { this.pendingImage = pendingImage; }
    public String getCorrectAnswer() { return correctAnswer; }
    public void setCorrectAnswer(String correctAnswer) { this.correctAnswer = correctAnswer; }
    public List<QuizOptionInput> getOptions() { return options; }
    public void setOptions(List<QuizOptionInput> options) { this.options = options != null ? options : new ArrayList<>(); }
}
