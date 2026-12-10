package com.example.celehub.Model;

public class UpdateMaterialRequest {
    private String title;
    private String description;
    private Long topicId;
    private Boolean clearTopic;
    private String pageHint;

    public UpdateMaterialRequest() {}

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Long getTopicId() { return topicId; }
    public void setTopicId(Long topicId) { this.topicId = topicId; }
    public Boolean getClearTopic() { return clearTopic; }
    public void setClearTopic(Boolean clearTopic) { this.clearTopic = clearTopic; }
    public String getPageHint() { return pageHint; }
    public void setPageHint(String pageHint) { this.pageHint = pageHint; }
}
