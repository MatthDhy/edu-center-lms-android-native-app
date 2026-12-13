package com.celehub.backend.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class QuizShuffleTest {

    @Test
    void orderForAttempt_whenDisabled_preservesExactOrderAndLabels() throws Exception {
        List<Question> qs = sampleQuestions();
        List<QuizShuffle.ShuffledQuestion> ordered = QuizShuffle.orderForAttempt(qs, 10L, 100L, false);

        assertEquals(qs.size(), ordered.size());
        for (int i = 0; i < qs.size(); i++) {
            assertEquals(qs.get(i).getId(), ordered.get(i).question().getId());
            assertEquals(i + 1, ordered.get(i).displayOrderIndex());
        }
        assertEquals(List.of("A", "B", "C", "D"),
                ordered.get(0).options().stream().map(QuizShuffle.ShuffledOption::displayLabel).toList());
    }

    @Test
    void orderForAttempt_whenEnabled_shufflesWithinSectionsAndMcqOptionsDeterministically() throws Exception {
        List<Question> qs = sampleQuestions();

        List<QuizShuffle.ShuffledQuestion> a1First = QuizShuffle.orderForAttempt(qs, 10L, 101L, true);
        List<QuizShuffle.ShuffledQuestion> a1Resume = QuizShuffle.orderForAttempt(qs, 10L, 101L, true);

        // Cùng attemptId -> thứ tự câu & đáp án giống nhau 100%
        assertEquals(
                a1First.stream().map(sq -> sq.question().getId()).toList(),
                a1Resume.stream().map(sq -> sq.question().getId()).toList());
        assertEquals(
                a1First.get(0).options().stream().map(so -> so.option().getId()).toList(),
                a1Resume.get(0).options().stream().map(so -> so.option().getId()).toList());

        // Giữ nguyên phân tách 3 phần: 4 câu MCQ -> 3 câu TRUE_FALSE -> 3 câu SHORT_ANSWER
        for (int i = 0; i < 4; i++) assertEquals(QuestionType.MCQ, a1First.get(i).question().getType());
        for (int i = 4; i < 7; i++) assertEquals(QuestionType.TRUE_FALSE, a1First.get(i).question().getType());
        for (int i = 7; i < 10; i++) assertEquals(QuestionType.SHORT_ANSWER, a1First.get(i).question().getType());

        // Đánh lại orderIndex 1..10
        for (int i = 0; i < a1First.size(); i++) {
            assertEquals(i + 1, a1First.get(i).displayOrderIndex());
        }

        // Nhãn A, B, C, D được gán lại theo vị trí mới trong từng câu MCQ nhưng vẫn bảo toàn optionId & đúng/sai
        for (int i = 0; i < 4; i++) {
            QuizShuffle.ShuffledQuestion mcq = a1First.get(i);
            assertEquals(List.of("A", "B", "C", "D"),
                    mcq.options().stream().map(QuizShuffle.ShuffledOption::displayLabel).toList());
            assertEquals(1, mcq.options().stream().filter(so -> so.option().isCorrect()).count());
        }

        // TRUE_FALSE giữ nguyên thứ tự a, b, c, d trong từng câu
        for (int i = 4; i < 7; i++) {
            assertEquals(List.of("a", "b", "c", "d"),
                    a1First.get(i).options().stream().map(QuizShuffle.ShuffledOption::displayLabel).toList());
        }

        // Nhiều attempt khác nhau sẽ sinh ra thứ tự khác nhau
        Set<List<Long>> distinctOrders = new HashSet<>();
        for (long aid = 200L; aid < 210L; aid++) {
            distinctOrders.add(QuizShuffle.orderForAttempt(qs, 10L, aid, true).stream()
                    .map(sq -> sq.question().getId()).toList());
        }
        assertTrue(distinctOrders.size() > 1);

        // Chấm điểm theo optionId vẫn chính xác 100% dù thứ tự đã xáo
        Question firstMcq = a1First.get(0).question();
        QuestionOption correctOpt = a1First.get(0).options().stream()
                .map(QuizShuffle.ShuffledOption::option)
                .filter(QuestionOption::isCorrect)
                .findFirst().orElseThrow();
        StudentAnswer picked = new StudentAnswer(101L, firstMcq.getId(), correctOpt.getId());
        QuizScoring.QuestionOutcome outcome = QuizScoring.scoreQuestion(
                firstMcq, List.of(picked), new BigDecimal("0.25"), ScoringConfig.defaults());
        assertEquals(Boolean.TRUE, outcome.correctFlag());
        assertFalse(outcome.earnedPoints().signum() == 0);
    }

    private static List<Question> sampleQuestions() throws Exception {
        Quiz quiz = mock(Quiz.class);
        List<Question> list = new ArrayList<>();
        long qid = 1L;
        long oid = 100L;

        // 4 câu MCQ
        for (int i = 1; i <= 4; i++) {
            Question q = new Question(quiz, QuestionType.MCQ, new BigDecimal("0.25"), "MCQ " + i, null, i, null);
            setId(q, qid++);
            String[] labels = {"A", "B", "C", "D"};
            for (int k = 0; k < 4; k++) {
                QuestionOption opt = new QuestionOption(q, labels[k], "Đáp án " + labels[k], k == 0);
                setId(opt, oid++);
                q.getOptions().add(opt);
            }
            list.add(q);
        }
        // 3 câu TRUE_FALSE
        for (int i = 5; i <= 7; i++) {
            Question q = new Question(quiz, QuestionType.TRUE_FALSE, new BigDecimal("1.00"), "TF " + i, null, i, null);
            setId(q, qid++);
            String[] labels = {"a", "b", "c", "d"};
            for (int k = 0; k < 4; k++) {
                QuestionOption opt = new QuestionOption(q, labels[k], "Ý " + labels[k], k % 2 == 0);
                setId(opt, oid++);
                q.getOptions().add(opt);
            }
            list.add(q);
        }
        // 3 câu SHORT_ANSWER
        for (int i = 8; i <= 10; i++) {
            Question q = new Question(quiz, QuestionType.SHORT_ANSWER, new BigDecimal("0.50"), "SA " + i, null, i, "42");
            setId(q, qid++);
            list.add(q);
        }
        return list;
    }

    private static void setId(Object entity, long id) throws Exception {
        Field f = entity.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(entity, id);
    }
}
