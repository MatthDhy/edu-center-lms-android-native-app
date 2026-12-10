package com.celehub.backend.course.dto;

/** Body cho PATCH /api/courses/{id}/curriculum (curriculumRootId = null để bỏ gắn khung). */
public record UpdateCourseCurriculumRequest(Long curriculumRootId) {}
