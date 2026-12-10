package com.celehub.backend.course.dto;

import jakarta.validation.constraints.Size;

/** JSON body cho PATCH /api/materials/{id}. */
public record UpdateMaterialRequest(
        @Size(max = 200, message = "Tiêu đề tối đa 200 ký tự") String title,
        @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự") String description,
        Long topicId,
        Boolean clearTopic,
        @Size(max = 120, message = "Gợi ý trang tối đa 120 ký tự") String pageHint) {}
