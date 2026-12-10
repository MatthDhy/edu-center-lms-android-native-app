package com.celehub.backend.knowledge;

import java.util.List;

public final class KnowledgeDtos {
    private KnowledgeDtos() {}

    public record KnowledgeMaterialItemDto(
            Long id,
            String title,
            String description,
            String fileUrl,
            String pageHint,
            String matchedLevel,
            String matchedTopicName) {}

    public record KnowledgeResolveDto(
            Long questionId,
            Long courseId,
            String knowledgeNote,
            Long topicId,
            String topicLevel,
            String topicPath,
            boolean fallbackToChapter,
            String emptyReason,
            List<KnowledgeMaterialItemDto> materials) {}
}
