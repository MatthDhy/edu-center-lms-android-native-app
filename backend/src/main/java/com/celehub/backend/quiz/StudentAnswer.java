package com.celehub.backend.quiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Đáp án đã chọn, lưu tự động mỗi lần học viên chọn (upsert theo attempt + question). */
@Entity
@Table(name = "student_answers")
public class StudentAnswer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attempt_id", nullable = false)
    private Long attemptId;

    @Column(name = "question_id", nullable = false)
    private Long questionId;

    @Column(name = "selected_option_id")
    private Long selectedOptionId;

    @Column(name = "option_id")
    private Long optionId;

    @Column(name = "answer_text", length = 20)
    private String answerText;

    @Column(name = "bool_value")
    private Boolean boolValue;

    protected StudentAnswer() {}

    public StudentAnswer(Long attemptId, Long questionId, Long selectedOptionId) {
        this.attemptId = attemptId;
        this.questionId = questionId;
        this.selectedOptionId = selectedOptionId;
    }

    public static StudentAnswer forTrueFalse(Long attemptId, Long questionId, Long optionId, Boolean boolValue) {
        StudentAnswer sa = new StudentAnswer(attemptId, questionId, null);
        sa.optionId = optionId;
        sa.boolValue = boolValue;
        return sa;
    }

    public static StudentAnswer forShortAnswer(Long attemptId, Long questionId, String answerText) {
        StudentAnswer sa = new StudentAnswer(attemptId, questionId, null);
        sa.answerText = answerText;
        return sa;
    }

    public Long getId() { return id; }
    public Long getAttemptId() { return attemptId; }
    public Long getQuestionId() { return questionId; }
    public Long getSelectedOptionId() { return selectedOptionId; }
    public void setSelectedOptionId(Long id) { this.selectedOptionId = id; }
    public Long getOptionId() { return optionId; }
    public void setOptionId(Long optionId) { this.optionId = optionId; }
    public String getAnswerText() { return answerText; }
    public void setAnswerText(String answerText) { this.answerText = answerText; }
    public Boolean getBoolValue() { return boolValue; }
    public void setBoolValue(Boolean boolValue) { this.boolValue = boolValue; }
}
