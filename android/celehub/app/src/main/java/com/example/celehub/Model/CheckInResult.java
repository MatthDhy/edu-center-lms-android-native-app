package com.example.celehub.Model;

public class CheckInResult {
    private Long sessionId;
    private Long courseId;
    private String courseName;
    private String status;
    private String checkInTime;

    public Long getSessionId() { return sessionId; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getStatus() { return status; }
    public String getCheckInTime() { return checkInTime; }
}
