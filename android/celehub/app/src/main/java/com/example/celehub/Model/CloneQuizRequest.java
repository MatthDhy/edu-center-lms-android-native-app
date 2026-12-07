package com.example.celehub.Model;

public class CloneQuizRequest {
    private Long courseId;
    private String title;

    public CloneQuizRequest(Long courseId, String title) {
        this.courseId = courseId;
        this.title = title;
    }
}
