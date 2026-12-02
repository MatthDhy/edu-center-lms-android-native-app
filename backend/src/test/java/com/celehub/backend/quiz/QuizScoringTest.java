package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

class QuizScoringTest {

    @Test
    void trueFalse_partialScoring_01_025_05_10_andBlankNotCounted() {
        Question tf = mockTrueFalseQuestion(100L, new BigDecimal("1.0"),
                new long[]{1L, 2L, 3L, 4L},
                new boolean[]{true, false, true, false});
        ScoringConfig noNorm = new ScoringConfig(
                new BigDecimal("0.25"), new BigDecimal("1.0"), new BigDecimal("0.5"),
                List.of(new BigDecimal("0.1"), new BigDecimal("0.25"), new BigDecimal("0.5"), new BigDecimal("1.0")),
                false);

        // 1 đúng, 3 bỏ trống -> 0.1
        assertEquals(new BigDecimal("0.10"), QuizScoring.grade(List.of(tf), List.of(
                StudentAnswer.forTrueFalse(1L, 100L, 1L, true)), noNorm).score());

        // 2 đúng, 2 sai -> 0.25
        assertEquals(new BigDecimal("0.25"), QuizScoring.grade(List.of(tf), List.of(
                StudentAnswer.forTrueFalse(1L, 100L, 1L, true),
                StudentAnswer.forTrueFalse(1L, 100L, 2L, false),
                StudentAnswer.forTrueFalse(1L, 100L, 3L, false),
                StudentAnswer.forTrueFalse(1L, 100L, 4L, true)), noNorm).score());

        // 3 đúng, 1 bỏ trống -> 0.50 (ý bỏ trống KHÔNG được tính đúng dù opt.isCorrect == false)
        assertEquals(new BigDecimal("0.50"), QuizScoring.grade(List.of(tf), List.of(
                StudentAnswer.forTrueFalse(1L, 100L, 1L, true),
                StudentAnswer.forTrueFalse(1L, 100L, 2L, false),
                StudentAnswer.forTrueFalse(1L, 100L, 3L, true)), noNorm).score());

        // 4/4 đúng -> 1.00
        QuizScoring.GradeResult full = QuizScoring.grade(List.of(tf), List.of(
                StudentAnswer.forTrueFalse(1L, 100L, 1L, true),
                StudentAnswer.forTrueFalse(1L, 100L, 2L, false),
                StudentAnswer.forTrueFalse(1L, 100L, 3L, true),
                StudentAnswer.forTrueFalse(1L, 100L, 4L, false)), noNorm);
        assertEquals(new BigDecimal("1.00"), full.score());
        assertEquals(1, full.correctCount());
    }

    @Test
    void normalizeToTen_scalesMaxPointsDifferentFromTen() {
        Question mcq1 = mockMcqQuestion(1L, new BigDecimal("2.0"), 11L, 12L);
        Question sa1 = mockShortAnswerQuestion(2L, new BigDecimal("2.0"), "-1.5");
        // Tổng max = 4.0; học viên đúng 1 MCQ (2.0) và 1 SA (2.0) -> 4/4 * 10 = 10.00; đúng riêng SA -> 2/4 * 10 = 5.00
        ScoringConfig cfg = new ScoringConfig(
                new BigDecimal("0.25"), new BigDecimal("1.0"), new BigDecimal("0.5"),
                List.of(new BigDecimal("0.1"), new BigDecimal("0.25"), new BigDecimal("0.5"), new BigDecimal("1.0")),
                true);

        QuizScoring.GradeResult half = QuizScoring.grade(
                List.of(mcq1, sa1),
                List.of(StudentAnswer.forShortAnswer(1L, 2L, "-1,5")),
                cfg);

        assertEquals(new BigDecimal("5.00"), half.score());
        assertEquals(1, half.correctCount());
        assertEquals(2, half.totalQuestions());
    }

    private static Question mockMcqQuestion(Long id, BigDecimal points, long correctOptId, long wrongOptId) {
        QuestionOption o1 = mock(QuestionOption.class);
        when(o1.getId()).thenReturn(correctOptId);
        when(o1.isCorrect()).thenReturn(true);
        QuestionOption o2 = mock(QuestionOption.class);
        when(o2.getId()).thenReturn(wrongOptId);
        when(o2.isCorrect()).thenReturn(false);

        Question q = mock(Question.class);
        when(q.getId()).thenReturn(id);
        when(q.getType()).thenReturn(QuestionType.MCQ);
        when(q.getPoints()).thenReturn(points);
        when(q.getOptions()).thenReturn(List.of(o1, o2));
        return q;
    }

    private static Question mockTrueFalseQuestion(Long id, BigDecimal points, long[] optIds, boolean[] truths) {
        List<QuestionOption> opts = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            QuestionOption o = mock(QuestionOption.class);
            when(o.getId()).thenReturn(optIds[i]);
            when(o.isCorrect()).thenReturn(truths[i]);
            opts.add(o);
        }
        Question q = mock(Question.class);
        when(q.getId()).thenReturn(id);
        when(q.getType()).thenReturn(QuestionType.TRUE_FALSE);
        when(q.getPoints()).thenReturn(points);
        when(q.getOptions()).thenReturn(opts);
        return q;
    }

    private static Question mockShortAnswerQuestion(Long id, BigDecimal points, String correctAnswer) {
        Question q = mock(Question.class);
        when(q.getId()).thenReturn(id);
        when(q.getType()).thenReturn(QuestionType.SHORT_ANSWER);
        when(q.getPoints()).thenReturn(points);
        when(q.getCorrectAnswer()).thenReturn(correctAnswer);
        return q;
    }
}
