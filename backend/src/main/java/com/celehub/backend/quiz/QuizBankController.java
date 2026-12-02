package com.celehub.backend.quiz;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.celehub.backend.common.ApiResponse;
import com.celehub.backend.quiz.QuizBankDtos.CloneQuizRequest;
import com.celehub.backend.quiz.QuizBankDtos.QuizBankItemDto;
import com.celehub.backend.quiz.QuizBankDtos.SaveToBankRequest;
import com.celehub.backend.quiz.QuizBankDtos.ShareQuizRequest;
import com.celehub.backend.quiz.QuizBankDtos.SharedTeacherDto;
import com.celehub.backend.quiz.QuizDtos.QuizDto;
import com.celehub.backend.security.AuthUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class QuizBankController {
    private final QuizBankService bankService;

    public QuizBankController(QuizBankService bankService) {
        this.bankService = bankService;
    }

    // ---------------- Giảng viên ----------------

    @GetMapping("/quizzes/bank")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<List<QuizBankItemDto>> teacherBank(
            @AuthenticationPrincipal AuthUser me,
            @RequestParam(defaultValue = "mine") String scope,
            @RequestParam(required = false) String gradeLevel,
            @RequestParam(required = false) String subject) {
        return ApiResponse.success(bankService.teacherBank(me, scope, gradeLevel, subject));
    }

    @PostMapping("/quizzes/{id}/save-to-bank")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<QuizBankItemDto> saveToBank(
            @AuthenticationPrincipal AuthUser me,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) SaveToBankRequest req) {
        return ApiResponse.success("Đã lưu đề vào Kho Quiz", bankService.saveToBank(me, id, req));
    }

    @PostMapping("/quizzes/{id}/clone")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<QuizDto> cloneToCourse(
            @AuthenticationPrincipal AuthUser me,
            @PathVariable Long id,
            @Valid @RequestBody CloneQuizRequest req) {
        return ApiResponse.success("Đã sao chép đề về lớp học (bản nháp)", bankService.cloneToCourse(me, id, req));
    }

    // ---------------- Quản trị ----------------

    @GetMapping("/admin/quizzes/bank")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<QuizBankItemDto>> adminBank(
            @RequestParam(required = false) String gradeLevel,
            @RequestParam(required = false) String subject) {
        return ApiResponse.success(bankService.adminBank(gradeLevel, subject));
    }

    @PostMapping("/admin/quizzes/{id}/shares")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<SharedTeacherDto>> share(
            @AuthenticationPrincipal AuthUser me,
            @PathVariable Long id,
            @Valid @RequestBody ShareQuizRequest req) {
        return ApiResponse.success("Đã cấp quyền sử dụng đề mẫu",
                bankService.shareWithTeachers(me, id, req.teacherIds()));
    }

    @DeleteMapping("/admin/quizzes/{id}/shares/{teacherId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> revokeShare(@PathVariable Long id, @PathVariable Long teacherId) {
        bankService.revokeShare(id, teacherId);
        return ApiResponse.success("Đã thu hồi quyền sử dụng đề mẫu", null);
    }
}
