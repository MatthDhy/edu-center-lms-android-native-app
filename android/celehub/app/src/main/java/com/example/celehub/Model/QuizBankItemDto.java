package com.example.celehub.Model;

import java.util.List;

public class QuizBankItemDto {
    private Long id;
    private String title;
    private String description;
    private Integer durationMinutes;
    private long questionCount;
    private ScoringConfig scoringConfig;
    private String gradeLevel;
    private String subject;
    private Long createdById;
    private String createdByName;
    private List<SharedTeacherDto> sharedWith;
    private String createdAt;

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public long getQuestionCount() { return questionCount; }
    public ScoringConfig getScoringConfig() { return scoringConfig; }
    public String getGradeLevel() { return gradeLevel; }
    public String getSubject() { return subject; }
    public Long getCreatedById() { return createdById; }
    public String getCreatedByName() { return createdByName; }
    public List<SharedTeacherDto> getSharedWith() { return sharedWith; }
    public String getCreatedAt() { return createdAt; }

    public static class SharedTeacherDto {
        private Long teacherId;
        private String fullName;
        private String email;
        private String grantedAt;

        public Long getTeacherId() { return teacherId; }
        public String getFullName() { return fullName; }
        public String getEmail() { return email; }
        public String getGrantedAt() { return grantedAt; }
    }
}
