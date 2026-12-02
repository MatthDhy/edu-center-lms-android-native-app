package com.celehub.backend.notification.dto;

import java.time.LocalDateTime;

import com.celehub.backend.notification.BroadcastLog;

public record BroadcastLogDto(
        Long id,
        String title,
        String content,
        String imageUrl,
        Integer imageWidth,
        Integer imageHeight,
        BroadcastRequest.Target target,
        Long courseId,
        String courseName,
        int recipientCount,
        Long sentById,
        String sentByName,
        LocalDateTime createdAt) {

    public static BroadcastLogDto from(BroadcastLog b) {
        return new BroadcastLogDto(
                b.getId(),
                b.getTitle(),
                b.getContent(),
                b.getImageUrl(),
                b.getImageWidth(),
                b.getImageHeight(),
                b.getTarget(),
                b.getCourse() == null ? null : b.getCourse().getId(),
                b.getCourse() == null ? null : b.getCourse().getCourseName(),
                b.getRecipientCount(),
                b.getSentBy() == null ? null : b.getSentBy().getId(),
                b.getSentBy() == null ? null : b.getSentBy().getFullName(),
                b.getCreatedAt()
        );
    }
}
