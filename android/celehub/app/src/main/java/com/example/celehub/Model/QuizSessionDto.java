package com.example.celehub.Model;

import java.util.List;
import java.util.Map;

public class QuizSessionDto {
    private boolean finished;
    private boolean autoSubmitted;
    private Long attemptId;
    private Long quizId;
    private Long courseId;
    private String title;
    private Integer durationMinutes;
    private long remainingSeconds;
    private int exitCount;
    private int maxExits;
    private String endsAt;
    private List<QuizQuestionDto> questions;
    private Map<Long, SavedAnswerDto> answers;
    private Double score;
    private Integer correctCount;
    private Integer totalQuestions;
    private String mode; // PRACTICE | EXAM
    private int attemptNo;
    private boolean showDifficultyToStudents;
    private Map<Long, QuestionCheckDto> checkedQuestions;

    public boolean isFinished() { return finished; }
    public boolean isAutoSubmitted() { return autoSubmitted; }
    public Long getAttemptId() { return attemptId; }
    public Long getQuizId() { return quizId; }
    public Long getCourseId() { return courseId; }
    public String getTitle() { return title; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public long getRemainingSeconds() { return remainingSeconds; }
    public int getExitCount() { return exitCount; }
    public int getMaxExits() { return maxExits; }
    public String getEndsAt() { return endsAt; }
    public List<QuizQuestionDto> getQuestions() { return questions; }
    public Map<Long, SavedAnswerDto> getAnswers() { return answers; }
    public Double getScore() { return score; }
    public Integer getCorrectCount() { return correctCount; }
    public Integer getTotalQuestions() { return totalQuestions; }
    public String getMode() { return mode; }
    public boolean isPractice() { return "PRACTICE".equalsIgnoreCase(mode); }
    public int getAttemptNo() { return attemptNo; }
    public boolean isShowDifficultyToStudents() { return showDifficultyToStudents; }
    public Map<Long, QuestionCheckDto> getCheckedQuestions() { return checkedQuestions; }
}
