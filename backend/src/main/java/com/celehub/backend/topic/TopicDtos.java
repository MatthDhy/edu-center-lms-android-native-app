package com.celehub.backend.topic;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class TopicDtos {
    private TopicDtos() {}

    public record CurriculumSummaryDto(
            Long gradeTopicId,
            Long subjectId,
            String subjectName,
            String gradeName,
            String label,
            int chapterCount,
            int lessonCount) {}

    public record TopicNodeDto(
            Long id,
            Long parentId,
            TopicLevel level,
            String code,
            String name,
            int orderIndex,
            TopicStatus status,
            Long createdById,
            List<TopicNodeDto> children) {}

    public record CreateTopicRequest(
            Long parentId,
            @NotNull(message = "Thiếu cấp độ chủ đề") TopicLevel level,
            @Size(max = 40, message = "Mã chủ đề tối đa 40 ký tự") String code,
            @NotBlank(message = "Tên chủ đề không được để trống")
            @Size(max = 200, message = "Tên chủ đề tối đa 200 ký tự") String name,
            @Min(value = 0, message = "Thứ tự phải >= 0") Integer orderIndex) {}

    public record UpdateTopicRequest(
            @Size(max = 40, message = "Mã chủ đề tối đa 40 ký tự") String code,
            @Size(max = 200, message = "Tên chủ đề tối đa 200 ký tự") String name,
            @Min(value = 0, message = "Thứ tự phải >= 0") Integer orderIndex) {}

    public record ProposeLessonRequest(
            @NotNull(message = "Phải chọn chương cha") Long parentId,
            @NotBlank(message = "Tên bài học không được để trống")
            @Size(max = 200, message = "Tên bài học tối đa 200 ký tự") String name) {}

    public record PendingTopicDto(
            Long id,
            Long parentId,
            String parentName,
            String path,
            String name,
            Long createdById,
            String createdByName,
            LocalDateTime createdAt,
            long materialCount,
            long questionCount) {}

    public record ApproveTopicRequest(
            @Size(max = 200, message = "Tên bài học tối đa 200 ký tự") String name,
            @Min(value = 0, message = "Thứ tự phải >= 0") Integer orderIndex) {}

    public record MergeTopicRequest(
            @NotNull(message = "Phải chọn bài học đích để gộp") Long targetTopicId) {}

    public record RejectTopicRequest(
            @Size(max = 500, message = "Lý do từ chối tối đa 500 ký tự") String reason) {}

    public record TopicImportResultDto(
            int created,
            int updated,
            int skipped,
            List<String> warnings) {}

    // ---------- Schema JSON Import thống nhất (A7 & A11) ----------

    public record ImportLessonNode(String code, String name, Integer orderIndex) {}

    public record ImportChapterNode(String code, String name, Integer orderIndex, List<ImportLessonNode> lessons) {}

    public record ImportGradeNode(String code, String name, Integer orderIndex, List<ImportChapterNode> chapters) {}

    public record ImportSubjectNode(String code, String name, Integer orderIndex, List<ImportGradeNode> grades) {}

    public record CurriculumImportPayload(
            String schemaVersion,
            String curriculum,
            List<ImportSubjectNode> subjects) {}
}
