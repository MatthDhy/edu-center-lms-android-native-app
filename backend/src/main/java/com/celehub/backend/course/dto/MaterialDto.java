package com.celehub.backend.course.dto;

import java.time.LocalDateTime;

import com.celehub.backend.course.Material;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.topic.Topic;
import com.celehub.backend.topic.TopicLevel;
import com.celehub.backend.topic.TopicVisibilityMapper;

public record MaterialDto(
        Long id,
        Long courseId,
        String title,
        String description,
        String fileUrl,
        String uploadedByName,
        LocalDateTime createdAt,
        Long topicId,
        String topicName,
        Long chapterId,
        String chapterName,
        String pageHint) {

    /** Gọi trong transaction. Tự động che topic PENDING của người khác. */
    public static MaterialDto from(Material m, AuthUser viewer) {
        Topic visible = TopicVisibilityMapper.visibleTopic(m.getTopic(), viewer);
        Long topicId = null;
        String topicName = null;
        Long chapterId = null;
        String chapterName = null;
        if (visible != null) {
            topicId = visible.getId();
            topicName = visible.getName();
            if (visible.getLevel() == TopicLevel.CHAPTER) {
                chapterId = visible.getId();
                chapterName = visible.getName();
            } else if (visible.getLevel() == TopicLevel.LESSON && visible.getParent() != null) {
                chapterId = visible.getParent().getId();
                chapterName = visible.getParent().getName();
            }
        }
        return new MaterialDto(
                m.getId(),
                m.getCourse().getId(),
                m.getTitle(),
                m.getDescription(),
                m.getFileUrl(),
                m.getUploadedBy() == null ? null : m.getUploadedBy().getFullName(),
                m.getCreatedAt(),
                topicId,
                topicName,
                chapterId,
                chapterName,
                m.getPageHint());
    }
}
