package com.example.celehub.Model;

public class LiveStudentItem {
    private Long studentId;
    private String fullName;
    private String avatarUrl;
    private String status;      // PRESENT | LATE | EXCUSED | ABSENT
    private String method;      // QR | PIN | MANUAL
    private String checkInTime;

    public Long getStudentId() { return studentId; }
    public String getFullName() { return fullName; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getStatus() { return status; }
    public String getMethod() { return method; }
    public String getCheckInTime() { return checkInTime; }
}
