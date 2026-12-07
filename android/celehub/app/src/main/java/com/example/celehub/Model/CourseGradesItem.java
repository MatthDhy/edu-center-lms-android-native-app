package com.example.celehub.Model;

import java.util.List;

public class CourseGradesItem {
    private Long courseId;
    private String courseName;
    private List<GradeEntry> quizzes;
    private List<GradeEntry> assignments;
    private Double quizAvg;
    private Double assignmentAvg;
    private Double overallAvg;
    private int gradedCount;
    private int totalCount;

    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public List<GradeEntry> getQuizzes() { return quizzes; }
    public List<GradeEntry> getAssignments() { return assignments; }
    public Double getQuizAvg() { return quizAvg; }
    public Double getAssignmentAvg() { return assignmentAvg; }
    public Double getOverallAvg() { return overallAvg; }
    public int getGradedCount() { return gradedCount; }
    public int getTotalCount() { return totalCount; }
}
