package com.example.celehub.Model;

public class UpdateRecordRequest {
    private final Long sessionId;
    private final Long studentId;
    private final String status;

    public UpdateRecordRequest(Long sessionId, Long studentId, String status) {
        this.sessionId = sessionId;
        this.studentId = studentId;
        this.status = status;
    }
}
