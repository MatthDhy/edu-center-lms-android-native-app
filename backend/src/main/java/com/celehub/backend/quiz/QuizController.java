package com.celehub.backend.quiz;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.celehub.backend.common.ApiResponse;
import com.celehub.backend.quiz.QuizDtos.*;
import com.celehub.backend.security.AuthUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class QuizController {
    private final QuizService quizService;

    public QuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    // ---------------- Giảng viên ----------------

    @GetMapping("/quizzes/template")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<byte[]> template(@RequestParam(defaultValue = "xlsx") String format) {
        String fmt = format == null ? "xlsx" : format.trim().toLowerCase(java.util.Locale.ROOT);
        byte[] bytes = quizService.template(fmt);
        return switch (fmt) {
            case "docx" -> ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"quiz_template.docx\"")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                    .body(bytes);
            case "tex" -> ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"quiz_template.tex\"")
                    .contentType(MediaType.parseMediaType("text/plain; charset=UTF-8"))
                    .body(bytes);
            default -> ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"quiz_template.xlsx\"")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(bytes);
        };
    }

    /** Tạo tay (JSON). Xuất bản sau bằng POST /quizzes/{id}/publish. */
    @PostMapping("/courses/{courseId}/quizzes")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<QuizDto> create(@AuthenticationPrincipal AuthUser me, @PathVariable Long courseId,
                                       @Valid @RequestBody CreateQuizRequest req) {
        return ApiResponse.success("Đã lưu quiz (bản nháp)", quizService.create(me, courseId, req));
    }

    /** multipart: title, description?, durationMinutes?, startTime?, endTime?, mode?, defaultTopicId?, inheritPreviousTopic?, file (.xlsx/.tex/.docx) */
    @PostMapping(value = "/courses/{courseId}/quizzes/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<QuizImportResponse> importFile(
            @AuthenticationPrincipal AuthUser me, @PathVariable Long courseId,
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) Integer durationMinutes,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(required = false) QuizMode mode,
            @RequestParam(required = false) Long defaultTopicId,
            @RequestParam(defaultValue = "true") boolean inheritPreviousTopic,
            @RequestPart("file") MultipartFile file) {
        return ApiResponse.success("Đã nhập quiz từ file (bản nháp)",
                quizService.importFile(me, courseId, title, description, durationMinutes, startTime, endTime,
                        mode, defaultTopicId, inheritPreviousTopic, file));
    }

    @GetMapping("/courses/{courseId}/quizzes")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<List<QuizDto>> listByCourse(@AuthenticationPrincipal AuthUser me, @PathVariable Long courseId) {
        return ApiResponse.success(quizService.listByCourse(me, courseId));
    }

    /** Xem trước (có đáp án đúng, render LaTeX phía app). */
    @GetMapping("/quizzes/{id}/preview")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<QuizDetailDto> preview(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.success(quizService.preview(me, id));
    }

    @PutMapping("/quizzes/{id}")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<QuizDto> update(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                       @Valid @RequestBody UpdateQuizRequest req) {
        return ApiResponse.success("Đã cập nhật quiz", quizService.update(me, id, req));
    }

    @PatchMapping("/quizzes/{id}/deadline")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<QuizDto> updateDeadline(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                               @RequestBody(required = false) UpdateQuizDeadlineRequest req) {
        return ApiResponse.success("Đã cập nhật hạn nộp quiz", quizService.updateDeadline(me, id, req));
    }

    @PutMapping("/quizzes/{id}/questions")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<QuizDetailDto> replaceQuestions(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                                       @Valid @RequestBody ReplaceQuestionsRequest req) {
        return ApiResponse.success("Đã cập nhật câu hỏi", quizService.replaceQuestions(me, id, req.questions()));
    }

    /** Upload 1 ảnh lẻ cho Quiz Builder -> { url, width, height }. */
    @PostMapping(value = "/quizzes/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<UploadedImageDto> uploadSingleImage(@AuthenticationPrincipal AuthUser me,
                                                           @PathVariable Long id,
                                                           @RequestParam("file") MultipartFile file) {
        return ApiResponse.success("Đã tải ảnh lên", quizService.uploadSingleImage(me, id, file));
    }

    /** Upload nhiều ảnh hoặc file .zip khớp pendingImage -> { matched, unmatchedUploaded, stillMissing }. */
    @PostMapping(value = "/quizzes/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<BatchImagesUploadResponse> uploadBatchImages(
            @AuthenticationPrincipal AuthUser me,
            @PathVariable Long id,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(value = "zip", required = false) MultipartFile zip) {
        return ApiResponse.success("Đã xử lý gói ảnh đính kèm", quizService.uploadBatchImages(me, id, files, zip));
    }

    @PostMapping("/quizzes/{id}/publish")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<QuizDto> publish(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.success("Đã xuất bản quiz", quizService.publish(me, id));
    }

    @PostMapping("/quizzes/{id}/release-answers")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<QuizDto> releaseAnswers(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.success("Đã công bố đáp án", quizService.releaseAnswers(me, id));
    }

    @DeleteMapping("/quizzes/{id}")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        quizService.delete(me, id);
        return ApiResponse.success("Đã xóa quiz", null);
    }

    /** Màn "Kết quả quiz" của giảng viên: tóm tắt, phổ điểm, từng học viên, thống kê từng câu. */
    @GetMapping("/quizzes/{id}/results")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<QuizResultsDto> results(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.success(quizService.results(me, id));
    }

    // ---------------- Học viên ----------------

    @GetMapping("/quizzes/{id}/info")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<QuizDto> info(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.success(quizService.info(me, id));
    }

    @GetMapping("/quizzes/{id}/my-attempts")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<List<QuizAttemptSummaryDto>> myAttempts(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.success(quizService.myAttempts(me, id));
    }

    @PostMapping("/quizzes/{id}/start")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<QuizSessionDto> start(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.success(quizService.start(me, id));
    }

    @PutMapping("/quiz-attempts/{id}/answers")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<Void> saveAnswer(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                        @Valid @RequestBody AnswerRequest req) {
        quizService.saveAnswer(me, id, req);
        return ApiResponse.success("Đã lưu", null);
    }

    @PostMapping("/quiz-attempts/{id}/check")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<QuestionCheckDto> checkQuestion(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                                         @Valid @RequestBody CheckQuestionRequest req) {
        return ApiResponse.success(quizService.checkQuestion(me, id, req));
    }

    @PostMapping("/quiz-attempts/{id}/submit")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<QuizResultDto> submit(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.success("Đã nộp bài", quizService.submit(me, id));
    }

    @GetMapping("/quiz-attempts/{id}/review")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    public ApiResponse<QuizReviewDto> review(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.success(quizService.review(me, id));
    }
}
