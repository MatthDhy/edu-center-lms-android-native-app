package com.example.celehub.Model;

import java.util.List;

public class QuizResultsDto {
    private QuizDto quiz;
    private int totalStudents;
    private int submittedCount;
    private int inProgressCount;
    private Double avgScore;
    private Double maxScore;
    private Double minScore;
    private List<Integer> histogram;
    private List<StudentResultDto> students;
    private List<QuestionStatDto> questionStats;
    private List<DifficultyStatDto> difficultyStats;

    public QuizDto getQuiz() { return quiz; }
    public int getTotalStudents() { return totalStudents; }
    public int getSubmittedCount() { return submittedCount; }
    public int getInProgressCount() { return inProgressCount; }
    public Double getAvgScore() { return avgScore; }
    public Double getMaxScore() { return maxScore; }
    public Double getMinScore() { return minScore; }
    public List<Integer> getHistogram() { return histogram; }
    public List<StudentResultDto> getStudents() { return students; }
    public List<QuestionStatDto> getQuestionStats() { return questionStats; }
    public List<DifficultyStatDto> getDifficultyStats() { return difficultyStats; }

    public static class StudentResultDto {
        private Long studentId;
        private Long attemptId;
        private String fullName;
        private String email;
        private String status; // NOT_STARTED | IN_PROGRESS | SUBMITTED
        private Double score;
        private int exitCount;
        private boolean autoSubmitted;
        private String startedAt;
        private String submittedAt;
        private Long durationSeconds;
        private int attemptCount;
        private Double bestScore;

        public Long getStudentId() { return studentId; }
        public Long getAttemptId() { return attemptId; }
        public String getFullName() { return fullName; }
        public String getEmail() { return email; }
        public String getStatus() { return status; }
        public Double getScore() { return score; }
        public int getExitCount() { return exitCount; }
        public boolean isAutoSubmitted() { return autoSubmitted; }
        public String getStartedAt() { return startedAt; }
        public String getSubmittedAt() { return submittedAt; }
        public Long getDurationSeconds() { return durationSeconds; }
        public int getAttemptCount() { return attemptCount; }
        public Double getBestScore() { return bestScore; }
    }

    public static class OptionStatDto {
        private Long optionId;
        private String label;
        private long answeredCount;
        private long correctCount;
        private Double correctRate;

        public Long getOptionId() { return optionId; }
        public String getLabel() { return label; }
        public long getAnsweredCount() { return answeredCount; }
        public long getCorrectCount() { return correctCount; }
        public Double getCorrectRate() { return correctRate; }
    }

    public static class QuestionStatDto {
        private Long questionId;
        private int orderIndex;
        private String type;
        private String content;
        private long answeredCount;
        private long correctCount;
        private Double correctRate;
        private List<OptionStatDto> optionStats;

        public Long getQuestionId() { return questionId; }
        public int getOrderIndex() { return orderIndex; }
        public String getType() { return type; }
        public String getContent() { return content; }
        public long getAnsweredCount() { return answeredCount; }
        public long getCorrectCount() { return correctCount; }
        public Double getCorrectRate() { return correctRate; }
        public List<OptionStatDto> getOptionStats() { return optionStats; }
    }
}
