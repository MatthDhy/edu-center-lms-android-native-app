package com.example.celehub.Model;

public class LeaveRequestItem {
    private Long id;
    private Long studentId;
    private String studentName;
    private Long lessonId;
    private Long courseId;
    private String courseName;
    private String lessonStart;
    private String lessonEnd;
    private String room;
    private Long makeupLessonId;
    private String makeupCourseName;
    private String makeupStart;
    private String makeupEnd;
    private String makeupRoom;
    private String reason;
    private String attachmentUrl;
    private String status; // PENDING | APPROVED | REJECTED
    private String rejectReason;
    private String createdAt;

    public Long getId() { return id; }
    public Long getStudentId() { return studentId; }
    public String getStudentName() { return studentName; }
    public Long getLessonId() { return lessonId; }
    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public String getLessonStart() { return lessonStart; }
    public String getLessonEnd() { return lessonEnd; }
    public String getRoom() { return room; }
    public Long getMakeupLessonId() { return makeupLessonId; }
    public String getMakeupCourseName() { return makeupCourseName; }
    public String getMakeupStart() { return makeupStart; }
    public String getMakeupEnd() { return makeupEnd; }
    public String getMakeupRoom() { return makeupRoom; }
    public String getReason() { return reason; }
    public String getAttachmentUrl() { return attachmentUrl; }
    public String getStatus() { return status; }
    public String getRejectReason() { return rejectReason; }
    public String getCreatedAt() { return createdAt; }
}
