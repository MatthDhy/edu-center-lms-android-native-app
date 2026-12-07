package com.example.celehub.Model;

import java.util.List;

public class ClassGradesResponse {
    private Long courseId;
    private String courseName;
    private Double classAvg;
    private int gradedStudents;
    private Double maxAvg;
    private List<StudentCourseGradesItem> students;

    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public Double getClassAvg() { return classAvg; }
    public int getGradedStudents() { return gradedStudents; }
    public Double getMaxAvg() { return maxAvg; }
    public List<StudentCourseGradesItem> getStudents() { return students; }
}
