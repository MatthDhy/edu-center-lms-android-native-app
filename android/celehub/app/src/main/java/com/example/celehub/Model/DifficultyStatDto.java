package com.example.celehub.Model;

public class DifficultyStatDto {
    private String difficulty; // NB | TH | VD | VDC | null
    private int questionCount;
    private long correctCount;
    private long totalCount;
    private Double avgCorrectRate;

    public String getDifficulty() { return difficulty; }
    public int getQuestionCount() { return questionCount; }
    public long getCorrectCount() { return correctCount; }
    public long getTotalCount() { return totalCount; }
    public Double getAvgCorrectRate() { return avgCorrectRate; }
}
