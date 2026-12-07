package com.example.celehub.Model;

public class LeaveSuggestionItem {
    private Long lessonId;
    private Long courseId;
    private String courseName;
    private String teacherName;
    private String room;
    private String startTime;
    private String endTime;

    public Long getLessonId() { return lessonId; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getTeacherName() { return teacherName; }
    public String getRoom() { return room; }
    public String getStartTime() { return startTime; }
    public String getEndTime() { return endTime; }
}
