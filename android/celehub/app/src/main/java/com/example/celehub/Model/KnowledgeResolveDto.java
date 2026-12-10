package com.example.celehub.Model;

import java.util.Collections;
import java.util.List;

public class KnowledgeResolveDto {
    private Long questionId;
    private Long courseId;
    private String knowledgeNote;
    private Long topicId;
    private String topicLevel;
    private String topicPath;
    private boolean fallbackToChapter;
    private String emptyReason;
    private List<KnowledgeMaterialItem> materials;

    public Long getQuestionId() { return questionId; }
    public Long getCourseId() { return courseId; }
    public String getKnowledgeNote() { return knowledgeNote; }
    public Long getTopicId() { return topicId; }
    public String getTopicLevel() { return topicLevel; }
    public String getTopicPath() { return topicPath; }
    public boolean isFallbackToChapter() { return fallbackToChapter; }
    public String getEmptyReason() { return emptyReason; }
    public List<KnowledgeMaterialItem> getMaterials() {
        return materials != null ? materials : Collections.emptyList();
    }

    public static class KnowledgeMaterialItem {
        private Long id;
        private String title;
        private String description;
        private String fileUrl;
        private String pageHint;
        private String matchedLevel;
        private String matchedTopicName;

        public Long getId() { return id; }
        public String getTitle() { return title; }
        public String getDescription() { return description; }
        public String getFileUrl() { return fileUrl; }
        public String getPageHint() { return pageHint; }
        public String getMatchedLevel() { return matchedLevel; }
        public String getMatchedTopicName() { return matchedTopicName; }
    }
}
