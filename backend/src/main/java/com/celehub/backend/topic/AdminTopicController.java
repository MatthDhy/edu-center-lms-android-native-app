package com.celehub.backend.topic;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.celehub.backend.common.AppException;
import com.celehub.backend.common.ApiResponse;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.topic.TopicDtos.ApproveTopicRequest;
import com.celehub.backend.topic.TopicDtos.CreateTopicRequest;
import com.celehub.backend.topic.TopicDtos.CurriculumImportPayload;
import com.celehub.backend.topic.TopicDtos.MergeTopicRequest;
import com.celehub.backend.topic.TopicDtos.PendingTopicDto;
import com.celehub.backend.topic.TopicDtos.RejectTopicRequest;
import com.celehub.backend.topic.TopicDtos.TopicImportResultDto;
import com.celehub.backend.topic.TopicDtos.TopicNodeDto;
import com.celehub.backend.topic.TopicDtos.UpdateTopicRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/topics")
public class AdminTopicController {
    private final TopicService topicService;
    private final TopicImportService topicImportService;

    public AdminTopicController(TopicService topicService, TopicImportService topicImportService) {
        this.topicService = topicService;
        this.topicImportService = topicImportService;
    }

    @GetMapping("/tree")
    public ApiResponse<List<TopicNodeDto>> tree(@AuthenticationPrincipal AuthUser me,
                                                @RequestParam(required = false) Long rootId) {
        return ApiResponse.success(topicService.getTree(me, rootId, true));
    }

    @PostMapping
    public ApiResponse<TopicNodeDto> create(@AuthenticationPrincipal AuthUser me,
                                            @Valid @RequestBody CreateTopicRequest req) {
        return ApiResponse.success("Đã thêm mục khung chương trình", topicService.create(me, req));
    }

    @PutMapping("/{id}")
    public ApiResponse<TopicNodeDto> update(@PathVariable Long id,
                                            @Valid @RequestBody UpdateTopicRequest req) {
        return ApiResponse.success("Đã cập nhật mục khung chương trình", topicService.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        topicService.delete(id);
        return ApiResponse.success("Đã xóa mục khung chương trình", null);
    }

    @GetMapping("/pending")
    public ApiResponse<List<PendingTopicDto>> pending() {
        return ApiResponse.success(topicService.listPending());
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<TopicNodeDto> approve(@PathVariable Long id,
                                             @Valid @RequestBody(required = false) ApproveTopicRequest req) {
        return ApiResponse.success("Đã duyệt bài học vào khung chuẩn", topicService.approve(id, req));
    }

    @PostMapping("/{id}/merge")
    public ApiResponse<Void> merge(@PathVariable Long id,
                                   @Valid @RequestBody MergeTopicRequest req) {
        topicService.merge(id, req);
        return ApiResponse.success("Đã gộp bài đề xuất vào bài chuẩn", null);
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<Void> reject(@PathVariable Long id,
                                    @Valid @RequestBody(required = false) RejectTopicRequest req) {
        topicService.reject(id, req);
        return ApiResponse.success("Đã từ chối bài đề xuất", null);
    }

    @PostMapping(value = "/import", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<TopicImportResultDto> importJsonBody(@RequestBody CurriculumImportPayload payload) {
        TopicImportResultDto res = topicImportService.importJsonPayload(payload);
        return ApiResponse.success(formatImportMessage(res), res);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<TopicImportResultDto> importFile(
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam(required = false) String preset) {
        if ("math_gdpt2018".equalsIgnoreCase(preset)) {
            TopicImportResultDto res = topicImportService.importSeedMath();
            return ApiResponse.success(formatImportMessage(res), res);
        }
        if (file == null || file.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Vui lòng chọn tệp JSON hoặc CSV để import khung chương trình");
        }
        String ext = StringUtils.getFilenameExtension(file.getOriginalFilename());
        String fmt = ext == null ? "" : ext.trim().toLowerCase(Locale.ROOT);
        try (var in = file.getInputStream()) {
            TopicImportResultDto res = switch (fmt) {
                case "json" -> topicImportService.importJson(in);
                case "csv" -> topicImportService.importCsv(in);
                default -> throw new AppException(HttpStatus.BAD_REQUEST, "Chỉ hỗ trợ tệp .json hoặc .csv");
            };
            return ApiResponse.success(formatImportMessage(res), res);
        } catch (AppException e) {
            throw e;
        } catch (IOException e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không đọc được tệp tải lên");
        }
    }

    private static String formatImportMessage(TopicImportResultDto res) {
        return String.format("Import hoàn tất: thêm %d, cập nhật %d, giữ nguyên %d mục",
                res.created(), res.updated(), res.skipped());
    }
}
