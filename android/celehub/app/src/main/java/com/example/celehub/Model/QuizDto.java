package com.example.celehub.Model;

public class QuizDto {
    private Long id;
    private Long courseId;
    private String courseName;
    private String title;
    private String description;
    private Integer durationMinutes;
    private String startTime;
    private String endTime;
    private boolean published;
    private long questionCount;
    private ScoringConfig scoringConfig;
    private String gradeLevel;
    private String subject;
    private boolean template;
    private String createdAt;

    public Long getId() { return id; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public String getStartTime() { return startTime; }
    public String getEndTime() { return endTime; }
    public boolean isPublished() { return published; }
    public long getQuestionCount() { return questionCount; }
    public ScoringConfig getScoringConfig() { return scoringConfig; }
    public String getGradeLevel() { return gradeLevel; }
    public String getSubject() { return subject; }
    public boolean isTemplate() { return template; }
    public String getCreatedAt() { return createdAt; }
}
