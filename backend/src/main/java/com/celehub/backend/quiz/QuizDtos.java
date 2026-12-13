package com.celehub.backend.quiz;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Toàn bộ request/response của Quiz v3. JSON camelCase. */
public final class QuizDtos {
    private QuizDtos() {}

    // ---------- request (giảng viên) ----------
    public record QuizOptionInput(
            String label,
            String content,
            boolean correct,
            String imageUrl,
            Integer imageWidth,
            Integer imageHeight,
            String pendingImage) {}

    public record QuizQuestionInput(
            QuestionType type,
            BigDecimal points,
            @NotBlank(message = "Nội dung câu hỏi không được để trống") String content,
            String explanation,
            String imageUrl,
            Integer imageWidth,
            Integer imageHeight,
            String pendingImage,
            String correctAnswer,
            List<@Valid QuizOptionInput> options,
            QuestionDifficulty difficulty,
            Long topicId,
            String topic,
            String knowledgeNote) {}

    public record CreateQuizRequest(
            @NotBlank(message = "Tên đề không được để trống") @Size(max = 200, message = "Tên đề tối đa 200 ký tự") String title,
            @Size(max = 5000, message = "Mô tả tối đa 5000 ký tự") String description,
            @Min(value = 1, message = "Thời gian làm bài tối thiểu 1 phút")
            @Max(value = 600, message = "Thời gian làm bài tối đa 600 phút") Integer durationMinutes,
            LocalDateTime startTime,
            LocalDateTime endTime,
            ScoringConfig scoringConfig,
            String gradeLevel,
            String subject,
            List<@Valid QuizQuestionInput> questions,
            QuizMode mode,
            RevealPolicy revealPolicy,
            LocalDateTime revealAt,
            Boolean showDifficultyToStudents,
            QuizBlueprint blueprint,
            Boolean shuffleEnabled) {
        public CreateQuizRequest(String title, String description, Integer durationMinutes,
                                 LocalDateTime startTime, LocalDateTime endTime,
                                 ScoringConfig scoringConfig, String gradeLevel, String subject,
                                 List<QuizQuestionInput> questions, QuizMode mode,
                                 RevealPolicy revealPolicy, LocalDateTime revealAt,
                                 Boolean showDifficultyToStudents, QuizBlueprint blueprint) {
            this(title, description, durationMinutes, startTime, endTime, scoringConfig,
                    gradeLevel, subject, questions, mode, revealPolicy, revealAt,
                    showDifficultyToStudents, blueprint, null);
        }
    }

    /** Trường nào null thì giữ nguyên. */
    public record UpdateQuizRequest(
            @Size(max = 200, message = "Tên đề tối đa 200 ký tự") String title,
            @Size(max = 5000, message = "Mô tả tối đa 5000 ký tự") String description,
            @Min(value = 1, message = "Thời gian làm bài tối thiểu 1 phút")
            @Max(value = 600, message = "Thời gian làm bài tối đa 600 phút") Integer durationMinutes,
            LocalDateTime startTime,
            LocalDateTime endTime,
            ScoringConfig scoringConfig,
            String gradeLevel,
            String subject,
            QuizMode mode,
            RevealPolicy revealPolicy,
            LocalDateTime revealAt,
            Boolean showDifficultyToStudents,
            QuizBlueprint blueprint,
            Boolean shuffleEnabled) {
        public UpdateQuizRequest(String title, String description, Integer durationMinutes,
                                 LocalDateTime startTime, LocalDateTime endTime,
                                 ScoringConfig scoringConfig, String gradeLevel, String subject,
                                 QuizMode mode, RevealPolicy revealPolicy, LocalDateTime revealAt,
                                 Boolean showDifficultyToStudents, QuizBlueprint blueprint) {
            this(title, description, durationMinutes, startTime, endTime, scoringConfig,
                    gradeLevel, subject, mode, revealPolicy, revealAt,
                    showDifficultyToStudents, blueprint, null);
        }
    }

    public record ReplaceQuestionsRequest(@NotNull(message = "Thiếu danh sách câu hỏi") List<@Valid QuizQuestionInput> questions) {}

    public record UpdateQuizDeadlineRequest(LocalDateTime endTime) {}

    // ---------- request (học viên) ----------
    /**
     * MCQ: optionId (null = bỏ chọn).
     * TRUE_FALSE: optionId + boolValue (null = bỏ chọn ý).
     * SHORT_ANSWER: answerText (null/blank = xóa).
     */
    public record AnswerRequest(
            @NotNull(message = "Thiếu questionId") Long questionId,
            Long optionId,
            Boolean boolValue,
            String answerText) {}

    public record CheckQuestionRequest(@NotNull(message = "Thiếu questionId") Long questionId) {}

    // ---------- response chung ----------
    public record QuizDto(
            Long id,
            Long courseId,
            String courseName,
            String title,
            String description,
            Integer durationMinutes,
            LocalDateTime startTime,
            LocalDateTime endTime,
            boolean published,
            long questionCount,
            ScoringConfig scoringConfig,
            String gradeLevel,
            String subject,
            boolean template,
            LocalDateTime createdAt,
            QuizMode mode,
            RevealPolicy revealPolicy,
            LocalDateTime revealAt,
            boolean answersReleased,
            boolean reviewAvailable,
            LocalDateTime reviewAvailableAt,
            String reviewLockReason,
            boolean showDifficultyToStudents,
            QuizBlueprint blueprint,
            boolean shuffleEnabled) {}

    // ---------- upload ảnh & import ----------
    public record UploadedImageDto(String url, int width, int height) {}

    public record QuizImportResponse(QuizDto quiz, List<String> warnings, List<String> missingImages) {}

    public record BatchImagesUploadResponse(int matched, List<String> unmatchedUploaded, List<String> stillMissing) {}

    // ---------- giảng viên: xem trước (có đáp án đúng) ----------
    public record OptionDto(
            Long id,
            String label,
            String content,
            boolean correct,
            String imageUrl,
            Integer imageWidth,
            Integer imageHeight,
            String pendingImage) {}

    public record QuestionDto(
            Long id,
            int orderIndex,
            QuestionType type,
            BigDecimal points,
            String content,
            String explanation,
            String imageUrl,
            Integer imageWidth,
            Integer imageHeight,
            String pendingImage,
            String correctAnswer,
            List<OptionDto> options,
            QuestionDifficulty difficulty,
            Long topicId,
            String topicName,
            String topicPath,
            String knowledgeNote) {}

    public record QuizDetailDto(QuizDto quiz, List<QuestionDto> questions) {}

    // ---------- giảng viên: kết quả ----------
    /** status: NOT_STARTED | IN_PROGRESS | SUBMITTED */
    public record StudentResultDto(Long studentId, Long attemptId, String fullName, String email, String status,
                                   BigDecimal score, int exitCount, boolean autoSubmitted, LocalDateTime startedAt,
                                   LocalDateTime submittedAt, Long durationSeconds,
                                   int attemptCount, BigDecimal bestScore) {}

    public record OptionStatDto(Long optionId, String label, long answeredCount, long correctCount, Double correctRate) {}

    /** correctRate: % học viên đã nộp trả lời đúng câu này (bỏ trống tính là sai); null nếu chưa ai nộp. */
    public record QuestionStatDto(
            Long questionId,
            int orderIndex,
            QuestionType type,
            String content,
            long answeredCount,
            long correctCount,
            Double correctRate,
            List<OptionStatDto> optionStats) {}

    public record DifficultyStatDto(
            QuestionDifficulty difficulty,
            int questionCount,
            long correctCount,
            long totalCount,
            Double avgCorrectRate) {}

    /** histogram: 10 phần tử, [0] = điểm [0,1), ..., [9] = điểm [9,10]. */
    public record QuizResultsDto(QuizDto quiz, int totalStudents, int submittedCount, int inProgressCount,
                                 BigDecimal avgScore, BigDecimal maxScore, BigDecimal minScore,
                                 List<Integer> histogram, List<StudentResultDto> students,
                                 List<QuestionStatDto> questionStats,
                                 List<DifficultyStatDto> difficultyStats) {}

    // ---------- học viên: làm bài ----------
    /** KHÔNG bao gồm correct để tránh lộ đáp án khi đang làm bài. */
    public record PublicOptionDto(
            Long id,
            String label,
            String content,
            String imageUrl,
            Integer imageWidth,
            Integer imageHeight) {}

    /** KHÔNG bao gồm correctAnswer hay explanation để tránh lộ đáp án khi đang làm bài. */
    public record StudentQuestionDto(
            Long id,
            int orderIndex,
            QuestionType type,
            BigDecimal points,
            String content,
            String imageUrl,
            Integer imageWidth,
            Integer imageHeight,
            List<PublicOptionDto> options,
            QuestionDifficulty difficulty) {}

    public record SavedAnswerDto(Long selectedOptionId, Map<Long, Boolean> tfChoices, String answerText) {}

    public record QuestionCheckDto(
            Long questionId,
            BigDecimal earnedPoints,
            BigDecimal maxPoints,
            Boolean correct,
            String correctAnswer,
            List<OptionDto> options,
            String explanation,
            boolean locked) {}

    public record QuizAttemptSummaryDto(
            Long attemptId,
            int attemptNo,
            BigDecimal score,
            int correctCount,
            int totalQuestions,
            LocalDateTime startedAt,
            LocalDateTime submittedAt,
            boolean autoSubmitted,
            boolean reviewAvailable,
            LocalDateTime reviewAvailableAt,
            String reviewLockReason) {}

    /**
     * Trả về từ POST /api/quizzes/{id}/start.
     * finished = false: đang làm → có questions, answers (questionId → SavedAnswerDto), remainingSeconds, exitCount.
     * finished = true : bài đã được tự nộp (hết giờ / quá số lần thoát) → có score, correctCount, totalQuestions.
     */
    public record QuizSessionDto(
            boolean finished,
            boolean autoSubmitted,
            Long attemptId,
            Long quizId,
            Long courseId,
            String title,
            Integer durationMinutes,
            long remainingSeconds,
            int exitCount,
            int maxExits,
            LocalDateTime endsAt,
            List<StudentQuestionDto> questions,
            Map<Long, SavedAnswerDto> answers,
            BigDecimal score,
            Integer correctCount,
            Integer totalQuestions,
            QuizMode mode,
            int attemptNo,
            boolean showDifficultyToStudents,
            Map<Long, QuestionCheckDto> checkedQuestions) {}

    public record QuizResultDto(Long attemptId, Long quizId, BigDecimal score, int correctCount, int totalQuestions,
                                boolean autoSubmitted, LocalDateTime submittedAt,
                                QuizMode mode, int attemptNo,
                                boolean reviewAvailable, LocalDateTime reviewAvailableAt, String reviewLockReason) {}

    /** correct: true/false, null nếu bỏ trống. */
    public record ReviewQuestionDto(
            Long id,
            int orderIndex,
            QuestionType type,
            BigDecimal points,
            String content,
            String explanation,
            String imageUrl,
            Integer imageWidth,
            Integer imageHeight,
            String pendingImage,
            String correctAnswer,
            List<OptionDto> options,
            Long selectedOptionId,
            Map<Long, Boolean> tfChoices,
            String answerText,
            BigDecimal earnedPoints,
            Boolean correct,
            QuestionDifficulty difficulty,
            Long topicId,
            String topicName,
            String topicPath,
            String knowledgeNote) {}

    public record QuizReviewDto(QuizResultDto summary, Long courseId, String title, int exitCount,
                                List<ReviewQuestionDto> questions,
                                List<DifficultyStatDto> difficultyStats) {}
}
