package com.celehub.backend.quiz;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

import com.celehub.backend.course.Course;
import com.celehub.backend.user.User;

@Entity
@Table(name = "quizzes")
public class Quiz {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(nullable = false, length = 200)
    private String title;

    private String description;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "is_published", nullable = false)
    private boolean published;

    @Column(name = "grade_level", length = 30)
    private String gradeLevel;

    @Column(length = 80)
    private String subject;

    @Column(name = "is_template", nullable = false)
    private boolean template;

    @Column(name = "source_quiz_id")
    private Long sourceQuizId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "scoring_config", columnDefinition = "jsonb", nullable = false)
    private ScoringConfig scoringConfig = ScoringConfig.defaults();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuizMode mode = QuizMode.EXAM;

    @Enumerated(EnumType.STRING)
    @Column(name = "reveal_policy", nullable = false, length = 20)
    private RevealPolicy revealPolicy = RevealPolicy.AFTER_END;

    @Column(name = "reveal_at")
    private LocalDateTime revealAt;

    @Column(name = "answers_released", nullable = false)
    private boolean answersReleased = false;

    @Column(name = "answers_released_at")
    private LocalDateTime answersReleasedAt;

    @Column(name = "show_difficulty_to_students", nullable = false)
    private boolean showDifficultyToStudents = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private QuizBlueprint blueprint;

    @Column(name = "shuffle_enabled", nullable = false)
    private boolean shuffleEnabled = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Quiz() {}

    public Quiz(Course course, String title, String description, Integer durationMinutes,
                LocalDateTime startTime, LocalDateTime endTime) {
        this.course = course;
        this.title = title;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public Long getId() { return id; }
    public Course getCourse() { return course; }
    public void setCourse(Course course) { this.course = course; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
    public boolean isPublished() { return published; }
    public void setPublished(boolean published) { this.published = published; }
    public String getGradeLevel() { return gradeLevel; }
    public void setGradeLevel(String gradeLevel) { this.gradeLevel = gradeLevel; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public boolean isTemplate() { return template; }
    public void setTemplate(boolean template) { this.template = template; }
    public Long getSourceQuizId() { return sourceQuizId; }
    public void setSourceQuizId(Long sourceQuizId) { this.sourceQuizId = sourceQuizId; }
    public ScoringConfig getScoringConfig() { return scoringConfig == null ? ScoringConfig.defaults() : scoringConfig; }
    public void setScoringConfig(ScoringConfig scoringConfig) {
        this.scoringConfig = scoringConfig == null ? ScoringConfig.defaults() : scoringConfig.withDefaults();
    }
    public QuizMode getMode() { return mode == null ? QuizMode.EXAM : mode; }
    public void setMode(QuizMode mode) { this.mode = mode == null ? QuizMode.EXAM : mode; }
    public RevealPolicy getRevealPolicy() { return revealPolicy == null ? RevealPolicy.AFTER_END : revealPolicy; }
    public void setRevealPolicy(RevealPolicy revealPolicy) {
        this.revealPolicy = revealPolicy == null ? RevealPolicy.AFTER_END : revealPolicy;
    }
    public LocalDateTime getRevealAt() { return revealAt; }
    public void setRevealAt(LocalDateTime revealAt) { this.revealAt = revealAt; }
    public boolean isAnswersReleased() { return answersReleased; }
    public void setAnswersReleased(boolean answersReleased) { this.answersReleased = answersReleased; }
    public LocalDateTime getAnswersReleasedAt() { return answersReleasedAt; }
    public void setAnswersReleasedAt(LocalDateTime answersReleasedAt) { this.answersReleasedAt = answersReleasedAt; }
    public boolean isShowDifficultyToStudents() { return showDifficultyToStudents; }
    public void setShowDifficultyToStudents(boolean showDifficultyToStudents) {
        this.showDifficultyToStudents = showDifficultyToStudents;
    }
    public QuizBlueprint getBlueprint() { return blueprint; }
    public void setBlueprint(QuizBlueprint blueprint) { this.blueprint = blueprint; }
    public boolean isShuffleEnabled() { return shuffleEnabled; }
    public void setShuffleEnabled(boolean shuffleEnabled) { this.shuffleEnabled = shuffleEnabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
