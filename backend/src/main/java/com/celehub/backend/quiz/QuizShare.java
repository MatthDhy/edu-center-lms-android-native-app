package com.celehub.backend.quiz;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.celehub.backend.user.User;

@Entity
@Table(name = "quiz_shares")
public class QuizShare {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private User teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "granted_by")
    private User grantedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected QuizShare() {}

    public QuizShare(Quiz quiz, User teacher, User grantedBy) {
        this.quiz = quiz;
        this.teacher = teacher;
        this.grantedBy = grantedBy;
    }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    public User getTeacher() { return teacher; }
    public User getGrantedBy() { return grantedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
