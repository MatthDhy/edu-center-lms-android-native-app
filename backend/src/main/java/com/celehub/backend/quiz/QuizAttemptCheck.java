package com.celehub.backend.quiz;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

@Entity
@Table(name = "quiz_attempt_checks")
@IdClass(QuizAttemptCheck.CheckId.class)
public class QuizAttemptCheck {
    @Id
    @Column(name = "attempt_id", nullable = false)
    private Long attemptId;

    @Id
    @Column(name = "question_id", nullable = false)
    private Long questionId;

    @Column(name = "checked_at", nullable = false)
    private LocalDateTime checkedAt = LocalDateTime.now();

    protected QuizAttemptCheck() {}

    public QuizAttemptCheck(Long attemptId, Long questionId, LocalDateTime checkedAt) {
        this.attemptId = attemptId;
        this.questionId = questionId;
        this.checkedAt = checkedAt == null ? LocalDateTime.now() : checkedAt;
    }

    public Long getAttemptId() { return attemptId; }
    public Long getQuestionId() { return questionId; }
    public LocalDateTime getCheckedAt() { return checkedAt; }

    public static class CheckId implements Serializable {
        private Long attemptId;
        private Long questionId;

        public CheckId() {}

        public CheckId(Long attemptId, Long questionId) {
            this.attemptId = attemptId;
            this.questionId = questionId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof CheckId that)) return false;
            return Objects.equals(attemptId, that.attemptId) && Objects.equals(questionId, that.questionId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(attemptId, questionId);
        }
    }
}
