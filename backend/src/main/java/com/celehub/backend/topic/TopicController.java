package com.celehub.backend.topic;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.celehub.backend.common.ApiResponse;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.topic.TopicDtos.CurriculumSummaryDto;
import com.celehub.backend.topic.TopicDtos.ProposeLessonRequest;
import com.celehub.backend.topic.TopicDtos.TopicNodeDto;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/topics")
public class TopicController {
    private final TopicService topicService;

    public TopicController(TopicService topicService) {
        this.topicService = topicService;
    }

    @GetMapping("/curricula")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ApiResponse<List<CurriculumSummaryDto>> curricula() {
        return ApiResponse.success(topicService.listCurricula());
    }

    @GetMapping("/tree")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    public ApiResponse<List<TopicNodeDto>> tree(@AuthenticationPrincipal AuthUser me,
                                                @RequestParam(required = false) Long rootId,
                                                @RequestParam(defaultValue = "true") boolean includePending) {
        return ApiResponse.success(topicService.getTree(me, rootId, includePending));
    }

    @PostMapping("/propose")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<TopicNodeDto> propose(@AuthenticationPrincipal AuthUser me,
                                             @Valid @RequestBody ProposeLessonRequest req) {
        return ApiResponse.success("Đã gửi đề xuất bài học mới", topicService.proposeLesson(me, req));
    }
}
