package com.example.celehub.Model;

public class CreateLeaveRequest {
    private final Long lessonId;
    private final String reason;
    private final Long makeupLessonId;
    private final String attachmentUrl;

    public CreateLeaveRequest(Long lessonId, String reason, Long makeupLessonId, String attachmentUrl) {
        this.lessonId = lessonId;
        this.reason = reason;
        this.makeupLessonId = makeupLessonId;
        this.attachmentUrl = attachmentUrl;
    }
}
