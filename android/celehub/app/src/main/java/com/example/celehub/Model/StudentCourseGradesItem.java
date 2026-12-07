package com.example.celehub.Model;

import java.util.List;

public class StudentCourseGradesItem {
    private Long studentId;
    private String fullName;
    private Double quizAvg;
    private Double assignmentAvg;
    private Double overallAvg;
    private int gradedCount;
    private int totalCount;
    private List<GradeEntry> entries;

    public Long getStudentId() { return studentId; }
    public String getFullName() { return fullName; }
    public Double getQuizAvg() { return quizAvg; }
    public Double getAssignmentAvg() { return assignmentAvg; }
    public Double getOverallAvg() { return overallAvg; }
    public int getGradedCount() { return gradedCount; }
    public int getTotalCount() { return totalCount; }
    public List<GradeEntry> getEntries() { return entries; }
}
