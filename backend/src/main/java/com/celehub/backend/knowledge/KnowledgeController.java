package com.celehub.backend.knowledge;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.celehub.backend.common.ApiResponse;
import com.celehub.backend.knowledge.KnowledgeDtos.KnowledgeResolveDto;
import com.celehub.backend.security.AuthUser;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {
    private final KnowledgeService knowledgeService;

    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @GetMapping("/resolve")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    public ApiResponse<KnowledgeResolveDto> resolve(@AuthenticationPrincipal AuthUser me,
                                                    @RequestParam Long questionId,
                                                    @RequestParam Long courseId) {
        return ApiResponse.success(knowledgeService.resolve(me, questionId, courseId));
    }
}
