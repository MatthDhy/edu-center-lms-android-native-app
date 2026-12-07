package com.example.celehub.Model;

public class QuizOptionDto {
    private Long id;
    private String label;
    private String content;
    private boolean correct;
    private String imageUrl;
    private Integer imageWidth;
    private Integer imageHeight;
    private String pendingImage;

    public Long getId() { return id; }
    public String getLabel() { return label; }
    public String getContent() { return content; }
    public boolean isCorrect() { return correct; }
    public String getImageUrl() { return imageUrl; }
    public Integer getImageWidth() { return imageWidth; }
    public Integer getImageHeight() { return imageHeight; }
    public String getPendingImage() { return pendingImage; }
}
