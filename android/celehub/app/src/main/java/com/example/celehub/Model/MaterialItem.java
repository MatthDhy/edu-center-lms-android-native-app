package com.example.celehub.Model;

/** Tài liệu của lớp (khớp MaterialDto của backend). */
public class MaterialItem {
    private Long id;
    private Long courseId;
    private String title;
    private String description;
    private String fileUrl;
    private Long topicId;
    private String topicName;
    private Long chapterId;
    private String chapterName;
    private String pageHint;
    private String uploadedByName;
    private String createdAt;

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getFileUrl() { return fileUrl; }
    public Long getTopicId() { return topicId; }
    public String getTopicName() { return topicName; }
    public Long getChapterId() { return chapterId; }
    public String getChapterName() { return chapterName; }
    public String getPageHint() { return pageHint; }
    public String getUploadedByName() { return uploadedByName; }
    public String getCreatedAt() { return createdAt; }
}