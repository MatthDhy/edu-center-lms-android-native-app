package com.celehub.backend.quiz;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "questions")
public class Question {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuestionType type = QuestionType.MCQ;

    @Column(precision = 5, scale = 2)
    private BigDecimal points;

    @Column(nullable = false)
    private String content;

    private String explanation;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "image_width")
    private Integer imageWidth;

    @Column(name = "image_height")
    private Integer imageHeight;

    @Column(name = "pending_image", length = 255)
    private String pendingImage;

    @Column(name = "correct_answer", length = 200)
    private String correctAnswer;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<QuestionOption> options = new ArrayList<>();

    protected Question() {}

    public Question(Quiz quiz, String content, String explanation, int orderIndex) {
        this.quiz = quiz;
        this.content = content;
        this.explanation = explanation;
        this.orderIndex = orderIndex;
    }

    public Question(Quiz quiz, QuestionType type, BigDecimal points, String content, String explanation,
                    int orderIndex, String correctAnswer) {
        this(quiz, content, explanation, orderIndex);
        this.type = type == null ? QuestionType.MCQ : type;
        this.points = points;
        this.correctAnswer = correctAnswer;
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

    public void addOption(QuestionOption o) { options.add(o); }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    public QuestionType getType() { return type; }
    public BigDecimal getPoints() { return points; }
    public String getContent() { return content; }
    public String getExplanation() { return explanation; }
    public int getOrderIndex() { return orderIndex; }
    public String getImageUrl() { return imageUrl; }
    public Integer getImageWidth() { return imageWidth; }
    public Integer getImageHeight() { return imageHeight; }
    public String getPendingImage() { return pendingImage; }
    public String getCorrectAnswer() { return correctAnswer; }
    public List<QuestionOption> getOptions() { return options; }
}
