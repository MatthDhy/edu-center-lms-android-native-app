package com.example.celehub.Model;

/** Một thông báo (khớp NotificationDto của backend). */
public class NotificationItem {
    private Long id;
    private String title;
    private String content;
    private boolean read;
    private String createdAt;   // ISO "2026-10-15T17:40:00"
    private String type;        // GENERAL | CLASS
    private Long courseId;
    private String imageUrl;
    private Integer imageWidth;
    private Integer imageHeight;
    private String refType;     // ASSIGNMENT | QUIZ | LESSON | TUITION | MATERIAL
    private Long refId;
    private String priority;    // INFO | WARNING | URGENT

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public boolean isRead() { return read; }
    public String getCreatedAt() { return createdAt; }
    public String getType() { return type; }
    public Long getCourseId() { return courseId; }
    public String getImageUrl() { return imageUrl; }
    public Integer getImageWidth() { return imageWidth; }
    public Integer getImageHeight() { return imageHeight; }
    public String getRefType() { return refType; }
    public Long getRefId() { return refId; }
    public String getPriority() { return priority; }
    public void markRead() { this.read = true; }
}