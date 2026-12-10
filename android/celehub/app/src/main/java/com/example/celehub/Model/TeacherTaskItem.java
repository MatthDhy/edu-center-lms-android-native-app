package com.example.celehub.Model;

/** Một dòng của tab Bài tập (giảng viên) từ GET /api/teacher/tasks. type = ESSAY | QUIZ. */
public class TeacherTaskItem {
    private String type;
    private Long id;
    private Long courseId;
    private String courseName;
    private String title;
    private String deadline;
    private boolean graded;
    private boolean published;
    private long submittedCount;
    private long gradedCount;
    private long totalStudents;
    private Double avgScore;
    private String createdAt;
    private boolean allowLate = true;
    private boolean locked;
    private String quizMode;

    public String getType() { return type; }
    public Long getId() { return id; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getTitle() { return title; }
    public String getDeadline() { return deadline; }
    public boolean isGraded() { return graded; }
    public boolean isPublished() { return published; }
    public long getSubmittedCount() { return submittedCount; }
    public long getGradedCount() { return gradedCount; }
    public long getTotalStudents() { return totalStudents; }
    public Double getAvgScore() { return avgScore; }
    public String getCreatedAt() { return createdAt; }
    public boolean isAllowLate() { return allowLate; }
    public boolean isLocked() { return locked; }
    public String getQuizMode() { return quizMode; }
    public boolean isPracticeQuiz() { return "PRACTICE".equalsIgnoreCase(quizMode); }

    public boolean isEssay() { return "ESSAY".equals(type); }
    public boolean isQuiz() { return "QUIZ".equals(type); }
}
