package com.celehub.backend.quiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "question_options")
public class QuestionOption {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(length = 500)
    private String content;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    @Column(length = 5)
    private String label;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "image_width")
    private Integer imageWidth;

    @Column(name = "image_height")
    private Integer imageHeight;

    @Column(name = "pending_image", length = 255)
    private String pendingImage;

    protected QuestionOption() {}

    public QuestionOption(Question question, String content, boolean correct) {
        this.question = question;
        this.content = content;
        this.correct = correct;
    }

    public QuestionOption(Question question, String label, String content, boolean correct) {
        this(question, content, correct);
        this.label = label;
    }

    public void setImage(String imageUrl, Integer imageWidth, Integer imageHeight, String pendingImage) {
        this.imageUrl = imageUrl;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.pendingImage = pendingImage;
    }

    public void resolveImage(String imageUrl, int imageWidth, int imageHeight) {
        this.imageUrl = imageUrl;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.pendingImage = null;
    }

    public Long getId() { return id; }
    public Question getQuestion() { return question; }
    public String getContent() { return content; }
    public boolean isCorrect() { return correct; }
    public String getLabel() { return label; }
    public String getImageUrl() { return imageUrl; }
    public Integer getImageWidth() { return imageWidth; }
    public Integer getImageHeight() { return imageHeight; }
    public String getPendingImage() { return pendingImage; }
}
