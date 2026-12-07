package com.example.celehub.Model;

public class CreateSessionRequest {
    private final Long courseId;
    private final Long lessonId;
    private final Integer durationMinutes;

    public CreateSessionRequest(Long courseId, Long lessonId, Integer durationMinutes) {
        this.courseId = courseId;
        this.lessonId = lessonId;
        this.durationMinutes = durationMinutes;
    }
}
