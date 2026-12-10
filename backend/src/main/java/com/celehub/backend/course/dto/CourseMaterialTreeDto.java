package com.celehub.backend.course.dto;

import java.util.List;

import com.celehub.backend.topic.TopicStatus;

public record CourseMaterialTreeDto(
        Long curriculumRootId,
        String curriculumLabel,
        boolean hasCurriculum,
        List<MaterialChapterGroupDto> chapters,
        List<MaterialDto> uncategorized) {

    public record MaterialChapterGroupDto(
            Long chapterId,
            String chapterName,
            int orderIndex,
            List<MaterialDto> materials,
            List<MaterialLessonGroupDto> lessons) {}

    public record MaterialLessonGroupDto(
            Long lessonId,
            String lessonName,
            TopicStatus status,
            int orderIndex,
            List<MaterialDto> materials) {}
}
