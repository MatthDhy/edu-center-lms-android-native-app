package com.example.celehub.Model;

public class AttendanceSessionItem {
    private Long id;
    private Long courseId;
    private String courseName;
    private Long lessonId;
    private String pinCode;
    private String qrPayload;
    private int qrExpiresInSeconds;
    private String startTime;
    private String expiresAt;
    private boolean open;
    private long studentCount;

    public Long getId() { return id; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public Long getLessonId() { return lessonId; }
    public String getPinCode() { return pinCode; }
    public String getQrPayload() { return qrPayload; }
    public int getQrExpiresInSeconds() { return qrExpiresInSeconds; }
    public String getStartTime() { return startTime; }
    public String getExpiresAt() { return expiresAt; }
    public boolean isOpen() { return open; }
    public long getStudentCount() { return studentCount; }
}
