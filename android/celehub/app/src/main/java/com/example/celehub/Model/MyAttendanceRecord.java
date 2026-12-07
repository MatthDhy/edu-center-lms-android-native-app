package com.example.celehub.Model;

public class MyAttendanceRecord {
    private Long sessionId;
    private String startTime;
    private String status;      // PRESENT | LATE | EXCUSED | ABSENT
    private String method;      // QR | PIN | MANUAL

    public Long getSessionId() { return sessionId; }
    public String getStartTime() { return startTime; }
    public String getStatus() { return status; }
    public String getMethod() { return method; }
}
