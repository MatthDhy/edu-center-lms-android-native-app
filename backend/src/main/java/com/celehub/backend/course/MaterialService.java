package com.celehub.backend.course;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.dto.CourseMaterialTreeDto;
import com.celehub.backend.course.dto.CourseMaterialTreeDto.MaterialChapterGroupDto;
import com.celehub.backend.course.dto.CourseMaterialTreeDto.MaterialLessonGroupDto;
import com.celehub.backend.course.dto.MaterialDto;
import com.celehub.backend.course.dto.UpdateMaterialRequest;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.storage.UploadValidator;
import com.celehub.backend.topic.Topic;
import com.celehub.backend.topic.TopicDtos.TopicNodeDto;
import com.celehub.backend.topic.TopicService;
import com.celehub.backend.topic.TopicVisibilityMapper;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.UserRepository;

@Service
public class MaterialService {
    private static final long MAX_FILE = 20L * 1024 * 1024;

    private final MaterialRepository materialRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final CourseService courseService;
    private final StorageService storageService;
    private final NotificationService notificationService;
    private final TopicService topicService;

    public MaterialService(MaterialRepository materialRepository, EnrollmentRepository enrollmentRepository,
                           UserRepository userRepository, CourseService courseService,
                           StorageService storageService, NotificationService notificationService,
                           TopicService topicService) {
        this.materialRepository = materialRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.userRepository = userRepository;
        this.courseService = courseService;
        this.storageService = storageService;
        this.notificationService = notificationService;
        this.topicService = topicService;
    }

    @Transactional(readOnly = true)
    public List<MaterialDto> list(AuthUser me, Long courseId) {
        courseService.requireAccess(me, courseId);
        return materialRepository.findByCourse(courseId).stream()
                .map(m -> MaterialDto.from(m, me))
                .toList();
    }

    @Transactional(readOnly = true)
    public CourseMaterialTreeDto tree(AuthUser me, Long courseId, Boolean hideEmptyParam) {
        Course c = courseService.requireAccess(me, courseId);
        boolean hideEmpty = hideEmptyParam != null ? hideEmptyParam : (me.role() == Role.STUDENT);
        List<Material> rawMaterials = materialRepository.findByCourse(courseId);

        Topic root = c.getCurriculumRoot();
        if (root == null) {
            List<MaterialDto> uncategorized = rawMaterials.stream()
                    .map(m -> MaterialDto.from(m, me))
                    .toList();
            return new CourseMaterialTreeDto(null, null, false, List.of(), uncategorized);
        }

        List<TopicNodeDto> chapterNodes = topicService.getTree(me, root.getId(), true);
        Map<Long, List<MaterialDto>> byTopicId = new LinkedHashMap<>();
        List<MaterialDto> uncategorized = new ArrayList<>();

        for (Material m : rawMaterials) {
            MaterialDto dto = MaterialDto.from(m, me);
            Topic visible = TopicVisibilityMapper.visibleTopic(m.getTopic(), me);
            if (visible == null) {
                uncategorized.add(dto);
            } else {
                byTopicId.computeIfAbsent(visible.getId(), k -> new ArrayList<>()).add(dto);
            }
        }

        List<MaterialChapterGroupDto> chapters = new ArrayList<>();
        java.util.Set<Long> placedTopicIds = new java.util.HashSet<>();
        for (TopicNodeDto ch : chapterNodes) {
            placedTopicIds.add(ch.id());
            List<MaterialDto> chMaterials = byTopicId.getOrDefault(ch.id(), List.of());
            List<MaterialLessonGroupDto> lessons = new ArrayList<>();
            for (TopicNodeDto ls : ch.children()) {
                placedTopicIds.add(ls.id());
                List<MaterialDto> lsMaterials = byTopicId.getOrDefault(ls.id(), List.of());
                if (hideEmpty && lsMaterials.isEmpty()) continue;
                lessons.add(new MaterialLessonGroupDto(ls.id(), ls.name(), ls.status(), ls.orderIndex(), lsMaterials));
            }
            if (hideEmpty && chMaterials.isEmpty() && lessons.isEmpty()) continue;
            chapters.add(new MaterialChapterGroupDto(ch.id(), ch.name(), ch.orderIndex(), chMaterials, lessons));
        }

        // Bất kỳ tài liệu nào gắn vào topic không còn nằm trong khung hiện tại của lớp -> đưa về uncategorized
        for (Map.Entry<Long, List<MaterialDto>> entry : byTopicId.entrySet()) {
            if (!placedTopicIds.contains(entry.getKey())) {
                uncategorized.addAll(entry.getValue());
            }
        }

        return new CourseMaterialTreeDto(
                root.getId(),
                TopicService.formatCurriculumLabel(root),
                true,
                chapters,
                uncategorized);
    }

    @Transactional
    public MaterialDto upload(AuthUser me, Long courseId, String title, String description,
                              Long topicId, String pageHint, MultipartFile file) {
        Course c = requireManage(me, courseId);
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) throw new AppException(HttpStatus.BAD_REQUEST, "Tiêu đề tài liệu không được để trống");
        if (t.length() > 200) throw new AppException(HttpStatus.BAD_REQUEST, "Tiêu đề tối đa 200 ký tự");
        String hint = cleanPageHint(pageHint);
        Topic topic = topicId == null ? null : topicService.validateAssignableTopic(me, c, topicId);

        UploadValidator.require(file, UploadValidator.DOCUMENTS, MAX_FILE, "tài liệu");

        String url = storageService.upload(file, "materials");
        String desc = description == null || description.isBlank() ? null : description.trim();
        Material entity = new Material(c, userRepository.getReferenceById(me.id()), t, desc, url);
        entity.setTopic(topic);
        entity.setPageHint(hint);
        Material m = materialRepository.save(entity);

        notificationService.createForUsers(enrollmentRepository.findActiveStudentIds(courseId),
                "Tài liệu mới: " + t, c.getCourseName(), courseId, "MATERIAL", m.getId());
        return MaterialDto.from(m, me);
    }

    @Transactional
    public MaterialDto update(AuthUser me, Long materialId, UpdateMaterialRequest req) {
        Material m = materialRepository.findDetail(materialId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy tài liệu"));
        Course c = requireManage(me, m.getCourse().getId());

        if (req.title() != null) {
            String t = req.title().trim();
            if (t.isEmpty()) throw new AppException(HttpStatus.BAD_REQUEST, "Tiêu đề tài liệu không được để trống");
            if (t.length() > 200) throw new AppException(HttpStatus.BAD_REQUEST, "Tiêu đề tối đa 200 ký tự");
            m.setTitle(t);
        }
        if (req.description() != null) {
            String desc = req.description().trim();
            m.setDescription(desc.isEmpty() ? null : desc);
        }
        if (Boolean.TRUE.equals(req.clearTopic())) {
            m.setTopic(null);
        } else if (req.topicId() != null) {
            m.setTopic(topicService.validateAssignableTopic(me, c, req.topicId()));
        }
        if (req.pageHint() != null) {
            m.setPageHint(cleanPageHint(req.pageHint()));
        }
        return MaterialDto.from(m, me);
    }

    @Transactional
    public void delete(AuthUser me, Long materialId) {
        Material m = materialRepository.findDetail(materialId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy tài liệu"));
        requireManage(me, m.getCourse().getId());
        String url = m.getFileUrl();
        materialRepository.delete(m);
        if (url != null) storageService.delete(url);
    }

    /** ADMIN: mọi lớp. TEACHER: chỉ lớp mình phụ trách. */
    private Course requireManage(AuthUser me, Long courseId) {
        if (me.role() == Role.ADMIN) return courseService.load(courseId);
        return courseService.requireTeacherOf(me, courseId);
    }

    private static String cleanPageHint(String raw) {
        if (raw == null) return null;
        String t = raw.trim();
        if (t.isEmpty()) return null;
        if (t.length() > 120) throw new AppException(HttpStatus.BAD_REQUEST, "Gợi ý trang tối đa 120 ký tự");
        return t;
    }
}
