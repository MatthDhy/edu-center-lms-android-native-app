package com.celehub.backend.quiz;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class QuizScoring {
    private QuizScoring() {}

    public record QuestionOutcome(
            BigDecimal earnedPoints,
            BigDecimal maxPoints,
            boolean fullyCorrect,
            Boolean correctFlag) {}

    public record GradeResult(
            int correctCount,
            int totalQuestions,
            BigDecimal earnedPoints,
            BigDecimal maxPoints,
            BigDecimal score,
            Map<Long, QuestionOutcome> outcomes) {}

    public static BigDecimal questionMaxPoints(Question q, ScoringConfig config) {
        ScoringConfig cfg = config == null ? ScoringConfig.defaults() : config.withDefaults();
        if (q.getPoints() != null && q.getPoints().signum() > 0) {
            return q.getPoints();
        }
        QuestionType type = q.getType() == null ? QuestionType.MCQ : q.getType();
        return switch (type) {
            case MCQ -> cfg.mcqPoints();
            case TRUE_FALSE -> cfg.trueFalsePoints();
            case SHORT_ANSWER -> cfg.shortAnswerPoints();
        };
    }

    public static GradeResult grade(List<Question> questions, List<StudentAnswer> answers, ScoringConfig config) {
        ScoringConfig cfg = config == null ? ScoringConfig.defaults() : config.withDefaults();
        Map<Long, List<StudentAnswer>> byQuestion = new HashMap<>();
        if (answers != null) {
            for (StudentAnswer sa : answers) {
                byQuestion.computeIfAbsent(sa.getQuestionId(), k -> new java.util.ArrayList<>()).add(sa);
            }
        }

        Map<Long, QuestionOutcome> outcomes = new LinkedHashMap<>();
        int correctCount = 0;
        BigDecimal totalEarned = BigDecimal.ZERO;
        BigDecimal totalMax = BigDecimal.ZERO;

        for (Question q : questions) {
            BigDecimal qMax = questionMaxPoints(q, cfg);
            QuestionOutcome outcome = scoreQuestion(q, byQuestion.getOrDefault(q.getId(), List.of()), qMax, cfg);
            if (q.getId() != null) {
                outcomes.put(q.getId(), outcome);
            }
            if (outcome.fullyCorrect()) {
                correctCount++;
            }
            totalEarned = totalEarned.add(outcome.earnedPoints());
            totalMax = totalMax.add(qMax);
        }

        BigDecimal finalScore;
        if (questions.isEmpty() || totalMax.compareTo(BigDecimal.ZERO) <= 0) {
            finalScore = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else if (cfg.normalizeToTen() && totalMax.compareTo(BigDecimal.TEN) != 0) {
            finalScore = totalEarned.multiply(BigDecimal.TEN).divide(totalMax, 2, RoundingMode.HALF_UP);
        } else {
            finalScore = totalEarned.setScale(2, RoundingMode.HALF_UP);
        }

        return new GradeResult(correctCount, questions.size(),
                totalEarned.setScale(2, RoundingMode.HALF_UP),
                totalMax.setScale(2, RoundingMode.HALF_UP),
                finalScore, outcomes);
    }

    public static QuestionOutcome scoreQuestion(Question q, List<StudentAnswer> qAnswers,
                                                BigDecimal qMax, ScoringConfig cfg) {
        QuestionType type = q.getType() == null ? QuestionType.MCQ : q.getType();
        return switch (type) {
            case MCQ -> {
                Long selectedOptionId = qAnswers.stream()
                        .filter(sa -> sa.getOptionId() == null && sa.getSelectedOptionId() != null)
                        .map(StudentAnswer::getSelectedOptionId)
                        .findFirst().orElse(null);
                if (selectedOptionId == null) {
                    yield new QuestionOutcome(BigDecimal.ZERO, qMax, false, null);
                }
                boolean ok = q.getOptions().stream()
                        .anyMatch(o -> o.getId().equals(selectedOptionId) && o.isCorrect());
                yield new QuestionOutcome(ok ? qMax : BigDecimal.ZERO, qMax, ok, ok);
            }
            case TRUE_FALSE -> {
                Map<Long, Boolean> choices = new HashMap<>();
                for (StudentAnswer sa : qAnswers) {
                    if (sa.getOptionId() != null && sa.getBoolValue() != null) {
                        choices.put(sa.getOptionId(), sa.getBoolValue());
                    }
                }
                if (choices.isEmpty()) {
                    yield new QuestionOutcome(BigDecimal.ZERO, qMax, false, null);
                }
                int matched = 0;
                for (QuestionOption opt : q.getOptions()) {
                    Boolean bv = choices.get(opt.getId());
                    if (bv != null && bv.equals(opt.isCorrect())) {
                        matched++;
                    }
                }
                List<BigDecimal> partial = cfg.tfPartial();
                BigDecimal mult = matched == 0
                        ? BigDecimal.ZERO
                        : partial.get(Math.min(matched, partial.size()) - 1);
                BigDecimal earned = qMax.multiply(mult);
                boolean full = !q.getOptions().isEmpty() && matched == q.getOptions().size();
                yield new QuestionOutcome(earned, qMax, full, full);
            }
            case SHORT_ANSWER -> {
                String answerText = qAnswers.stream()
                        .filter(sa -> sa.getOptionId() == null && sa.getAnswerText() != null && !sa.getAnswerText().isBlank())
                        .map(StudentAnswer::getAnswerText)
                        .findFirst().orElse(null);
                if (answerText == null) {
                    yield new QuestionOutcome(BigDecimal.ZERO, qMax, false, null);
                }
                boolean ok = ShortAnswerNormalizer.matches(answerText, q.getCorrectAnswer());
                yield new QuestionOutcome(ok ? qMax : BigDecimal.ZERO, qMax, ok, ok);
            }
        };
    }
}
