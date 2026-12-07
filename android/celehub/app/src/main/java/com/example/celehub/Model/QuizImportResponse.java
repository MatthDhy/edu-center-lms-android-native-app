package com.example.celehub.Model;

import java.util.List;

public class QuizImportResponse {
    private QuizDto quiz;
    private List<String> warnings;
    private List<String> missingImages;

    public QuizDto getQuiz() { return quiz; }
    public List<String> getWarnings() { return warnings; }
    public List<String> getMissingImages() { return missingImages; }
}
