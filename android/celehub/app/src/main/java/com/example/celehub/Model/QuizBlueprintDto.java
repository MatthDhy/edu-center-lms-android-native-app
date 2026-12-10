package com.example.celehub.Model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class QuizBlueprintDto {
    private Map<String, Integer> counts;
    private List<TopicBlueprintItem> byTopic;

    public QuizBlueprintDto() {
        this.counts = new HashMap<>();
    }

    public QuizBlueprintDto(Map<String, Integer> counts, List<TopicBlueprintItem> byTopic) {
        this.counts = counts;
        this.byTopic = byTopic;
    }

    public Map<String, Integer> getCounts() { return counts; }
    public void setCounts(Map<String, Integer> counts) { this.counts = counts; }
    public List<TopicBlueprintItem> getByTopic() { return byTopic; }
    public void setByTopic(List<TopicBlueprintItem> byTopic) { this.byTopic = byTopic; }

    public int getCount(String difficulty) {
        if (counts == null || difficulty == null) return 0;
        Integer v = counts.get(difficulty);
        return v != null ? v : 0;
    }

    public int getTotalTarget() {
        if (counts == null) return 0;
        int sum = 0;
        for (Integer v : counts.values()) {
            if (v != null && v > 0) sum += v;
        }
        return sum;
    }

    public static class TopicBlueprintItem {
        private Long topicId;
        private String topicName;
        private Map<String, Integer> counts;

        public TopicBlueprintItem() {}

        public TopicBlueprintItem(Long topicId, String topicName, Map<String, Integer> counts) {
            this.topicId = topicId;
            this.topicName = topicName;
            this.counts = counts;
        }

        public Long getTopicId() { return topicId; }
        public void setTopicId(Long topicId) { this.topicId = topicId; }
        public String getTopicName() { return topicName; }
        public void setTopicName(String topicName) { this.topicName = topicName; }
        public Map<String, Integer> getCounts() { return counts; }
        public void setCounts(Map<String, Integer> counts) { this.counts = counts; }
    }
}
