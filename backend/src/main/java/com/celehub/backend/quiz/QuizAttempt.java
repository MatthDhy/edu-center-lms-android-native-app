package com.celehub.backend.quiz;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
import jakarta.persistence.Table;

import com.celehub.backend.user.User;

/** EXAM: tối đa 1 attempt cho mỗi (quiz_id, student_id); PRACTICE: nhiều attempt theo attempt_no. */
@Entity
@Table(name = "quiz_attempts")
public class QuizAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    private BigDecimal score;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /** Hạn chót do SERVER tính: min(started_at + thời lượng, quizzes.end_time). */
    @Column(name = "ends_at")
    private LocalDateTime endsAt;

    @Column(name = "exit_count", nullable = false)
    private int exitCount;

    @Column(name = "auto_submitted", nullable = false)
    private boolean autoSubmitted;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode_snapshot", nullable = false, length = 20)
    private QuizMode modeSnapshot = QuizMode.EXAM;

    @Column(name = "attempt_no", nullable = false)
    private int attemptNo = 1;

    protected QuizAttempt() {}

    public QuizAttempt(Quiz quiz, User student, LocalDateTime startedAt, LocalDateTime endsAt) {
        this(quiz, student, startedAt, endsAt,
                quiz != null && quiz.getMode() != null ? quiz.getMode() : QuizMode.EXAM, 1);
    }

    public QuizAttempt(Quiz quiz, User student, LocalDateTime startedAt, LocalDateTime endsAt,
                       QuizMode modeSnapshot, int attemptNo) {
        this.quiz = quiz;
        this.student = student;
        this.startedAt = startedAt;
        this.endsAt = endsAt;
        this.modeSnapshot = modeSnapshot == null ? QuizMode.EXAM : modeSnapshot;
        this.attemptNo = Math.max(1, attemptNo);
    }

    public void incrementExit() { this.exitCount++; }

    public void finish(BigDecimal score, LocalDateTime at, boolean auto) {
        this.score = score;
        this.submittedAt = at;
        this.autoSubmitted = auto;
    }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    public User getStudent() { return student; }
    public BigDecimal getScore() { return score; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public LocalDateTime getEndsAt() { return endsAt; }
    public int getExitCount() { return exitCount; }
    public boolean isAutoSubmitted() { return autoSubmitted; }
    public QuizMode getModeSnapshot() { return modeSnapshot == null ? QuizMode.EXAM : modeSnapshot; }
    public int getAttemptNo() { return attemptNo; }
}
