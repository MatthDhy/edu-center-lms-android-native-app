package com.celehub.backend.grades;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.celehub.backend.common.ApiResponse;
import com.celehub.backend.grades.GradesService.ClassGrades;
import com.celehub.backend.grades.GradesService.CourseGrades;
import com.celehub.backend.security.AuthUser;

/** Bảng điểm học viên (GET /api/me/grades) và Bảng điểm lớp học của giảng viên (GET /api/courses/{courseId}/grades). */
@RestController
@RequestMapping("/api")
public class GradesController {
    private final GradesService service;

    public GradesController(GradesService service) {
        this.service = service;
    }

    @GetMapping("/me/grades")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<List<CourseGrades>> grades(@AuthenticationPrincipal AuthUser me,
                                                  @RequestParam(required = false) Long courseId) {
        return ApiResponse.success(service.mine(me.id(), courseId));
    }

    @GetMapping("/courses/{courseId}/grades")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ApiResponse<ClassGrades> classGrades(@AuthenticationPrincipal AuthUser me,
                                                @PathVariable Long courseId) {
        return ApiResponse.success(service.classGrades(me, courseId));
    }
}
