package com.example.celehub.Model;

public class GradeEntry {
    private Long refId;
    private String title;
    private Double score;
    private double maxScore;
    private String date;
    private String type;   // QUIZ | ESSAY
    private String status; // GRADED | PENDING | NOT_SUBMITTED
    private String feedback;

    public Long getRefId() { return refId; }
    public String getTitle() { return title; }
    public Double getScore() { return score; }
    public double getMaxScore() { return maxScore; }
    public String getDate() { return date; }
    public String getType() { return type; }
    public String getStatus() { return status; }
    public String getFeedback() { return feedback; }
}
