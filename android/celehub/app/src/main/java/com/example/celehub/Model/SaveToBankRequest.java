package com.example.celehub.Model;

public class SaveToBankRequest {
    private String gradeLevel;
    private String subject;

    public SaveToBankRequest(String gradeLevel, String subject) {
        this.gradeLevel = gradeLevel;
        this.subject = subject;
    }
}
