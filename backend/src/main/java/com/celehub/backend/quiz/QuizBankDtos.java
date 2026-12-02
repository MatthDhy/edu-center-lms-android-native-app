package com.celehub.backend.quiz;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class QuizBankDtos {
    private QuizBankDtos() {}

    public record SaveToBankRequest(
            @Size(max = 30, message = "Khối lớp tối đa 30 ký tự") String gradeLevel,
            @Size(max = 80, message = "Môn học tối đa 80 ký tự") String subject) {}

    public record CloneQuizRequest(
            @NotNull(message = "Chọn lớp học đích") Long courseId,
            @Size(max = 200, message = "Tên đề tối đa 200 ký tự") String title) {}

    public record ShareQuizRequest(
            @NotEmpty(message = "Chọn ít nhất 1 giảng viên") List<@NotNull Long> teacherIds) {}

    public record SharedTeacherDto(Long teacherId, String fullName, String email, LocalDateTime grantedAt) {}

    public record QuizBankItemDto(
            Long id,
            String title,
            String description,
            Integer durationMinutes,
            long questionCount,
            ScoringConfig scoringConfig,
            String gradeLevel,
            String subject,
            Long createdById,
            String createdByName,
            List<SharedTeacherDto> sharedWith,
            LocalDateTime createdAt) {}
}
