package com.celehub.backend.quiz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Xáo đề quiz xác định theo từng lượt làm bài (quizId + attemptId):
 * - Giữ nguyên phân tách 3 phần THPT: Phần I (MCQ) -> Phần II (TRUE_FALSE) -> Phần III (SHORT_ANSWER).
 * - Đảo thứ tự câu hỏi bên trong từng phần và đánh lại orderIndex 1..N.
 * - Với câu MCQ, đảo thứ tự các phương án và gán lại nhãn A, B, C, D... trong khi giữ nguyên option.getId()
 *   để chấm điểm chính xác và khớp 100% giữa màn làm bài, kiểm tra câu và xem lại bài làm.
 */
public final class QuizShuffle {

    private static final String[] MCQ_LABELS = {"A", "B", "C", "D", "E", "F"};

    private QuizShuffle() {}

    public record ShuffledOption(QuestionOption option, String displayLabel) {}

    public record ShuffledQuestion(Question question, int displayOrderIndex, List<ShuffledOption> options) {}

    public static List<ShuffledQuestion> orderForAttempt(List<Question> original,
                                                       long quizId,
                                                       long attemptId,
                                                       boolean shuffleEnabled) {
        if (original == null || original.isEmpty()) {
            return List.of();
        }
        if (!shuffleEnabled) {
            List<ShuffledQuestion> out = new ArrayList<>(original.size());
            for (int i = 0; i < original.size(); i++) {
                Question q = original.get(i);
                int idx = q.getOrderIndex() > 0 ? q.getOrderIndex() : (i + 1);
                List<ShuffledOption> opts = q.getOptions().stream()
                        .map(o -> new ShuffledOption(o, o.getLabel()))
                        .toList();
                out.add(new ShuffledQuestion(q, idx, opts));
            }
            return out;
        }

        List<Question> mcq = new ArrayList<>();
        List<Question> tf = new ArrayList<>();
        List<Question> sa = new ArrayList<>();
        List<Question> other = new ArrayList<>();
        for (Question q : original) {
            if (q.getType() == QuestionType.MCQ) {
                mcq.add(q);
            } else if (q.getType() == QuestionType.TRUE_FALSE) {
                tf.add(q);
            } else if (q.getType() == QuestionType.SHORT_ANSWER) {
                sa.add(q);
            } else {
                other.add(q);
            }
        }

        long baseSeed = attemptId * 0x9E3779B97F4A7C15L ^ (quizId * 31L);
        Random qRng = new Random(baseSeed);
        Collections.shuffle(mcq, qRng);
        Collections.shuffle(tf, qRng);
        Collections.shuffle(sa, qRng);
        if (other.size() > 1) {
            Collections.shuffle(other, qRng);
        }

        List<Question> merged = new ArrayList<>(original.size());
        merged.addAll(mcq);
        merged.addAll(tf);
        merged.addAll(sa);
        merged.addAll(other);

        List<ShuffledQuestion> out = new ArrayList<>(merged.size());
        for (int i = 0; i < merged.size(); i++) {
            Question q = merged.get(i);
            out.add(new ShuffledQuestion(q, i + 1, optionsForQuestion(q, quizId, attemptId, true)));
        }
        return out;
    }

    public static List<ShuffledOption> optionsForQuestion(Question q,
                                                            long quizId,
                                                            long attemptId,
                                                            boolean shuffleEnabled) {
        List<QuestionOption> rawOpts = q.getOptions();
        if (!shuffleEnabled || q.getType() != QuestionType.MCQ || rawOpts.size() <= 1) {
            return rawOpts.stream()
                    .map(o -> new ShuffledOption(o, o.getLabel()))
                    .toList();
        }

        long baseSeed = attemptId * 0x9E3779B97F4A7C15L ^ (quizId * 31L);
        long qId = q.getId() != null ? q.getId() : q.getOrderIndex();
        Random optRng = new Random(baseSeed ^ (qId * 0xBF58476D1CE4E5B9L));

        List<QuestionOption> copy = new ArrayList<>(rawOpts);
        Collections.shuffle(copy, optRng);

        List<ShuffledOption> out = new ArrayList<>(copy.size());
        for (int i = 0; i < copy.size(); i++) {
            String label = i < MCQ_LABELS.length ? MCQ_LABELS[i] : String.valueOf(i + 1);
            out.add(new ShuffledOption(copy.get(i), label));
        }
        return out;
    }
}
