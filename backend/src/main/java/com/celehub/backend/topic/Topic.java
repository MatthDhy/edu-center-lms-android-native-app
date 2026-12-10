package com.celehub.backend.topic;

import java.time.LocalDateTime;

import com.celehub.backend.user.User;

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

@Entity
@Table(name = "topics")
public class Topic {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Topic parent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TopicLevel level;

    @Column(length = 40)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "name_normalized", nullable = false, length = 200)
    private String nameNormalized;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TopicStatus status = TopicStatus.APPROVED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merged_into")
    private Topic mergedInto;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Topic() {}

    public Topic(Topic parent, TopicLevel level, String code, String name, String nameNormalized,
                 int orderIndex, TopicStatus status, User createdBy) {
        this.parent = parent;
        this.level = level;
        this.code = code;
        this.name = name;
        this.nameNormalized = nameNormalized;
        this.orderIndex = orderIndex;
        this.status = status == null ? TopicStatus.APPROVED : status;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public Topic getParent() { return parent; }
    public void setParent(Topic parent) { this.parent = parent; }
    public TopicLevel getLevel() { return level; }
    public void setLevel(TopicLevel level) { this.level = level; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNameNormalized() { return nameNormalized; }
    public void setNameNormalized(String nameNormalized) { this.nameNormalized = nameNormalized; }
    public int getOrderIndex() { return orderIndex; }
    public void setOrderIndex(int orderIndex) { this.orderIndex = orderIndex; }
    public TopicStatus getStatus() { return status; }
    public void setStatus(TopicStatus status) { this.status = status; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public Topic getMergedInto() { return mergedInto; }
    public void setMergedInto(Topic mergedInto) { this.mergedInto = mergedInto; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
