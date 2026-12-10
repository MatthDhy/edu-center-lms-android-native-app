package com.celehub.backend.quiz;

import java.util.List;
import java.util.Map;

/** Ma trận mục tiêu của đề kiểm tra/ôn tập (lưu dạng JSONB). */
public record QuizBlueprint(
        Map<QuestionDifficulty, Integer> counts,
        List<TopicBlueprintItem> byTopic) {

    public record TopicBlueprintItem(Long topicId, Integer count) {}
}
