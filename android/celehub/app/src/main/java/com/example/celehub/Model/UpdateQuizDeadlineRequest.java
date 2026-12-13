package com.example.celehub.Model;

public class UpdateQuizDeadlineRequest {
    private final String endTime;

    public UpdateQuizDeadlineRequest(String endTime) {
        this.endTime = endTime;
    }

    public String getEndTime() {
        return endTime;
    }
}
