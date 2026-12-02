package com.celehub.backend.notification;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.celehub.backend.course.Course;
import com.celehub.backend.notification.dto.BroadcastRequest;
import com.celehub.backend.user.User;

@Entity
@Table(name = "broadcast_logs")
public class BroadcastLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "image_width")
    private Integer imageWidth;

    @Column(name = "image_height")
    private Integer imageHeight;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BroadcastRequest.Target target;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;

    @Column(name = "recipient_count", nullable = false)
    private int recipientCount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sent_by")
    private User sentBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected BroadcastLog() {}

    public BroadcastLog(String title, String content, String imageUrl, Integer imageWidth, Integer imageHeight,
                        BroadcastRequest.Target target, Course course, int recipientCount, User sentBy) {
        this.title = title;
        this.content = content;
        this.imageUrl = imageUrl;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.target = target;
        this.course = course;
        this.recipientCount = recipientCount;
        this.sentBy = sentBy;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getImageUrl() { return imageUrl; }
    public Integer getImageWidth() { return imageWidth; }
    public Integer getImageHeight() { return imageHeight; }
    public BroadcastRequest.Target getTarget() { return target; }
    public Course getCourse() { return course; }
    public int getRecipientCount() { return recipientCount; }
    public User getSentBy() { return sentBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
