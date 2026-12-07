package com.example.celehub.Model;

public class QuizOptionInput {
    private String label;
    private String content;
    private boolean correct;
    private String imageUrl;
    private Integer imageWidth;
    private Integer imageHeight;
    private String pendingImage;

    public QuizOptionInput() { }

    public QuizOptionInput(String label, String content, boolean correct,
                           String imageUrl, Integer imageWidth, Integer imageHeight, String pendingImage) {
        this.label = label;
        this.content = content;
        this.correct = correct;
        this.imageUrl = imageUrl;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.pendingImage = pendingImage;
    }

    public static QuizOptionInput fromDto(QuizOptionDto d) {
        return new QuizOptionInput(d.getLabel(), d.getContent(), d.isCorrect(),
                d.getImageUrl(), d.getImageWidth(), d.getImageHeight(), d.getPendingImage());
    }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public boolean isCorrect() { return correct; }
    public void setCorrect(boolean correct) { this.correct = correct; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Integer getImageWidth() { return imageWidth; }
    public void setImageWidth(Integer imageWidth) { this.imageWidth = imageWidth; }
    public Integer getImageHeight() { return imageHeight; }
    public void setImageHeight(Integer imageHeight) { this.imageHeight = imageHeight; }
    public String getPendingImage() { return pendingImage; }
    public void setPendingImage(String pendingImage) { this.pendingImage = pendingImage; }
}
