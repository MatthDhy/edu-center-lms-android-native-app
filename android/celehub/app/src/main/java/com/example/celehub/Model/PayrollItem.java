package com.example.celehub.Model;

public class PayrollItem {
    private Long id;
    private Long teacherId;
    private String teacherName;
    private Long lessonId;
    private Long courseId;
    private String courseName;
    private String description;
    private String workDate;
    private double hours;
    private long rate;
    private long amount;

    public Long getId() { return id; }
    public Long getTeacherId() { return teacherId; }
    public String getTeacherName() { return teacherName; }
    public Long getLessonId() { return lessonId; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getDescription() { return description; }
    public String getWorkDate() { return workDate; }
    public double getHours() { return hours; }
    public long getRate() { return rate; }
    public long getAmount() { return amount; }
}
