package com.celehub.backend.topic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.celehub.backend.common.AppException;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseRepository;
import com.celehub.backend.course.MaterialRepository;
import com.celehub.backend.notification.NotificationService;
import com.celehub.backend.quiz.QuestionRepository;
import com.celehub.backend.security.AuthUser;
import com.celehub.backend.topic.TopicDtos.ApproveTopicRequest;
import com.celehub.backend.topic.TopicDtos.CreateTopicRequest;
import com.celehub.backend.topic.TopicDtos.CurriculumSummaryDto;
import com.celehub.backend.topic.TopicDtos.MergeTopicRequest;
import com.celehub.backend.topic.TopicDtos.PendingTopicDto;
import com.celehub.backend.topic.TopicDtos.ProposeLessonRequest;
import com.celehub.backend.topic.TopicDtos.RejectTopicRequest;
import com.celehub.backend.topic.TopicDtos.TopicNodeDto;
import com.celehub.backend.topic.TopicDtos.UpdateTopicRequest;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;

@Service
public class TopicService {
    private final TopicRepository topicRepository;
    private final CourseRepository courseRepository;
    private final MaterialRepository materialRepository;
    private final QuestionRepository questionRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public TopicService(TopicRepository topicRepository, CourseRepository courseRepository,
                        MaterialRepository materialRepository, QuestionRepository questionRepository,
                        UserRepository userRepository, NotificationService notificationService) {
        this.topicRepository = topicRepository;
        this.courseRepository = courseRepository;
        this.materialRepository = materialRepository;
        this.questionRepository = questionRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    /** Danh sách các khung chương trình chuẩn (SUBJECT -> GRADE) đã duyệt. */
    @Transactional(readOnly = true)
    public List<CurriculumSummaryDto> listCurricula() {
        List<Topic> all = topicRepository.findAllActive();
        Map<Long, List<Topic>> byParent = new LinkedHashMap<>();
        List<Topic> subjects = new ArrayList<>();
        for (Topic t : all) {
            if (t.getStatus() != TopicStatus.APPROVED) continue;
            if (t.getParent() == null) {
                if (t.getLevel() == TopicLevel.SUBJECT) subjects.add(t);
            } else {
                byParent.computeIfAbsent(t.getParent().getId(), k -> new ArrayList<>()).add(t);
            }
        }
        List<CurriculumSummaryDto> out = new ArrayList<>();
        for (Topic subj : subjects) {
            for (Topic grade : byParent.getOrDefault(subj.getId(), List.of())) {
                if (grade.getLevel() != TopicLevel.GRADE) continue;
                List<Topic> chapters = byParent.getOrDefault(grade.getId(), List.of()).stream()
                        .filter(c -> c.getLevel() == TopicLevel.CHAPTER)
                        .toList();
                int lessonCount = 0;
                for (Topic ch : chapters) {
                    lessonCount += (int) byParent.getOrDefault(ch.getId(), List.of()).stream()
                            .filter(l -> l.getLevel() == TopicLevel.LESSON)
                            .count();
                }
                out.add(new CurriculumSummaryDto(
                        grade.getId(),
                        subj.getId(),
                        subj.getName(),
                        grade.getName(),
                        subj.getName() + " · " + grade.getName(),
                        chapters.size(),
                        lessonCount));
            }
        }
        return out;
    }

    /**
     * Lấy cây chủ đề.
     * - rootId == null: toàn bộ cây từ SUBJECT.
     * - rootId != null: các con trực tiếp dưới rootId (ví dụ rootId là GRADE -> trả CHAPTER -> LESSON).
     * Lọc PENDING chỉ trả nếu includePending && (ADMIN || createdBy == me.id).
     */
    @Transactional(readOnly = true)
    public List<TopicNodeDto> getTree(AuthUser me, Long rootId, boolean includePending) {
        if (rootId != null) {
            topicRepository.findDetail(rootId)
                    .filter(t -> t.getMergedInto() == null)
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy nút khung chương trình"));
        }
        List<Topic> all = topicRepository.findAllActive();
        Map<Long, List<Topic>> childrenByParent = new LinkedHashMap<>();
        List<Topic> roots = new ArrayList<>();
        for (Topic t : all) {
            if (!canSeeInTree(t, me, includePending)) continue;
            Long pid = t.getParent() == null ? null : t.getParent().getId();
            if (Objects.equals(pid, rootId)) {
                roots.add(t);
            }
            if (pid != null) {
                childrenByParent.computeIfAbsent(pid, k -> new ArrayList<>()).add(t);
            }
        }
        return roots.stream().map(t -> toNodeDto(t, childrenByParent)).toList();
    }

    /** Giảng viên đề xuất 1 Bài học mới (PENDING) dưới một Chương APPROVED. */
    @Transactional
    public TopicNodeDto proposeLesson(AuthUser me, ProposeLessonRequest req) {
        if (me.role() != Role.TEACHER) {
            throw new AppException(HttpStatus.FORBIDDEN, "Chỉ giảng viên mới được đề xuất bài học mới");
        }
        Topic parent = topicRepository.findDetail(req.parentId())
                .filter(t -> t.getMergedInto() == null)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy chương cha"));
        if (parent.getLevel() != TopicLevel.CHAPTER || parent.getStatus() != TopicStatus.APPROVED) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Chỉ được đề xuất bài mới dưới một Chương đã được duyệt");
        }

        String trimmed = requireCleanName(req.name());
        String norm = TopicNormalizer.normalize(trimmed);

        topicRepository.findApprovedSibling(parent.getId(), norm).ifPresent(existing -> {
            throw new AppException(HttpStatus.CONFLICT,
                    "Bài '" + existing.getName() + "' đã tồn tại trong chương này, vui lòng chọn trực tiếp");
        });
        topicRepository.findPendingByOwnerSibling(parent.getId(), me.id(), norm).ifPresent(existing -> {
            throw new AppException(HttpStatus.CONFLICT,
                    "Bạn đã đề xuất bài '" + existing.getName() + "' trong chương này rồi");
        });

        int nextOrder = topicRepository.findMaxOrderIndex(parent.getId()) + 1;
        User creator = userRepository.getReferenceById(me.id());
        Topic created = topicRepository.save(new Topic(
                parent, TopicLevel.LESSON, null, trimmed, norm, nextOrder, TopicStatus.PENDING, creator));
        return toNodeDto(created, Map.of());
    }

    // ===================== ADMIN CRUD =====================

    @Transactional
    public TopicNodeDto create(AuthUser admin, CreateTopicRequest req) {
        Topic parent = null;
        if (req.level() == TopicLevel.SUBJECT) {
            if (req.parentId() != null) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Môn học (SUBJECT) không được có nút cha");
            }
        } else {
            if (req.parentId() == null) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Cấp " + req.level() + " bắt buộc phải có nút cha");
            }
            parent = topicRepository.findDetail(req.parentId())
                    .filter(t -> t.getMergedInto() == null)
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy nút cha"));
            TopicLevel expectedParent = switch (req.level()) {
                case GRADE -> TopicLevel.SUBJECT;
                case CHAPTER -> TopicLevel.GRADE;
                case LESSON -> TopicLevel.CHAPTER;
                case SUBJECT -> null;
            };
            if (parent.getLevel() != expectedParent || parent.getStatus() != TopicStatus.APPROVED) {
                throw new AppException(HttpStatus.BAD_REQUEST,
                        "Nút cha của " + req.level() + " phải là " + expectedParent + " đã duyệt");
            }
        }

        String trimmed = requireCleanName(req.name());
        String norm = TopicNormalizer.normalize(trimmed);
        Long parentId = parent == null ? null : parent.getId();
        topicRepository.findApprovedSibling(parentId, norm).ifPresent(existing -> {
            throw new AppException(HttpStatus.CONFLICT,
                    "Đã tồn tại mục '" + existing.getName() + "' trong cùng nhánh");
        });

        String code = normalizeCode(req.code());
        if (code != null) {
            topicRepository.findActiveByCode(code).ifPresent(existing -> {
                throw new AppException(HttpStatus.CONFLICT, "Mã chủ đề '" + code + "' đã tồn tại");
            });
        }

        int orderIndex = req.orderIndex() != null ? req.orderIndex() : topicRepository.findMaxOrderIndex(parentId) + 1;
        User creator = admin == null ? null : userRepository.getReferenceById(admin.id());
        Topic created = topicRepository.save(new Topic(
                parent, req.level(), code, trimmed, norm, orderIndex, TopicStatus.APPROVED, creator));
        return toNodeDto(created, Map.of());
    }

    @Transactional
    public TopicNodeDto update(Long id, UpdateTopicRequest req) {
        Topic t = topicRepository.findDetail(id)
                .filter(x -> x.getMergedInto() == null)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy chủ đề"));
        Long parentId = t.getParent() == null ? null : t.getParent().getId();

        if (req.name() != null) {
            String trimmed = requireCleanName(req.name());
            String norm = TopicNormalizer.normalize(trimmed);
            if (t.getStatus() == TopicStatus.APPROVED) {
                topicRepository.findApprovedSibling(parentId, norm)
                        .filter(other -> !other.getId().equals(t.getId()))
                        .ifPresent(other -> {
                            throw new AppException(HttpStatus.CONFLICT,
                                    "Đã tồn tại mục '" + other.getName() + "' trong cùng nhánh");
                        });
            }
            t.setName(trimmed);
            t.setNameNormalized(norm);
        }

        if (req.code() != null) {
            String code = normalizeCode(req.code());
            if (code != null) {
                topicRepository.findActiveByCode(code)
                        .filter(other -> !other.getId().equals(t.getId()))
                        .ifPresent(other -> {
                            throw new AppException(HttpStatus.CONFLICT, "Mã chủ đề '" + code + "' đã tồn tại");
                        });
            }
            t.setCode(code);
        }

        if (req.orderIndex() != null) {
            t.setOrderIndex(req.orderIndex());
        }
        return toNodeDto(t, Map.of());
    }

    @Transactional
    public void delete(Long id) {
        Topic t = topicRepository.findDetail(id)
                .filter(x -> x.getMergedInto() == null)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy chủ đề"));

        long children = topicRepository.countByParentIdAndMergedIntoIsNull(id);
        long courses = courseRepository.countByCurriculumRootId(id);
        long materials = materialRepository.countByTopicId(id);
        long questions = questionRepository.countByTopicId(id);

        List<String> refs = new ArrayList<>();
        if (children > 0) refs.add(children + " mục con");
        if (courses > 0) refs.add(courses + " khóa học");
        if (materials > 0) refs.add(materials + " tài liệu");
        if (questions > 0) refs.add(questions + " câu hỏi");

        if (!refs.isEmpty()) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Không thể xóa '" + t.getName() + "' vì đang được tham chiếu bởi " + String.join(", ", refs));
        }
        topicRepository.delete(t);
    }

    // ===================== ADMIN DUYỆT / GỘP / TỪ CHỐI PENDING =====================

    @Transactional(readOnly = true)
    public List<PendingTopicDto> listPending() {
        return topicRepository.findAllPending().stream().map(t -> {
            Topic parent = t.getParent();
            String path = buildAncestorPath(parent);
            User creator = t.getCreatedBy();
            return new PendingTopicDto(
                    t.getId(),
                    parent == null ? null : parent.getId(),
                    parent == null ? null : parent.getName(),
                    path,
                    t.getName(),
                    creator == null ? null : creator.getId(),
                    creator == null ? null : creator.getFullName(),
                    t.getCreatedAt(),
                    materialRepository.countByTopicId(t.getId()),
                    questionRepository.countByTopicId(t.getId()));
        }).toList();
    }

    @Transactional
    public TopicNodeDto approve(Long id, ApproveTopicRequest req) {
        Topic s = requirePending(id);
        Long parentId = s.getParent() == null ? null : s.getParent().getId();

        String nextName = req != null && req.name() != null && !req.name().isBlank()
                ? requireCleanName(req.name())
                : s.getName();
        String norm = TopicNormalizer.normalize(nextName);

        topicRepository.findApprovedSibling(parentId, norm).ifPresent(existing -> {
            throw new AppException(HttpStatus.CONFLICT,
                    "Chương này đã có bài '" + existing.getName() + "' được duyệt, hãy dùng chức năng Gộp thay vì Duyệt");
        });

        s.setName(nextName);
        s.setNameNormalized(norm);
        if (req != null && req.orderIndex() != null) {
            s.setOrderIndex(req.orderIndex());
        }
        s.setStatus(TopicStatus.APPROVED);
        topicRepository.save(s);

        if (s.getCreatedBy() != null) {
            notificationService.createGeneral(
                    s.getCreatedBy().getId(),
                    "Đề xuất bài học đã được duyệt",
                    "Bài đề xuất '" + s.getName() + "' đã được Quản trị duyệt vào khung chương trình chuẩn.");
        }
        return toNodeDto(s, Map.of());
    }

    @Transactional
    public void merge(Long id, MergeTopicRequest req) {
        Topic source = requirePending(id);
        if (req == null || req.targetTopicId() == null) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Phải chọn bài học đích để gộp");
        }
        if (Objects.equals(source.getId(), req.targetTopicId())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể gộp bài học vào chính nó");
        }
        Topic target = topicRepository.findDetail(req.targetTopicId())
                .filter(t -> t.getMergedInto() == null)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy bài học đích"));
        if (target.getLevel() != TopicLevel.LESSON || target.getStatus() != TopicStatus.APPROVED) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Chỉ được gộp vào một Bài học (LESSON) đã được duyệt");
        }

        // Cập nhật ĐỒNG THỜI cả câu hỏi (kể cả Kho Quiz & câu đã clone) và tài liệu lớp
        questionRepository.reassignTopic(source.getId(), target);
        materialRepository.reassignTopic(source.getId(), target);
        source.setMergedInto(target);
        topicRepository.save(source);

        if (source.getCreatedBy() != null) {
            notificationService.createGeneral(
                    source.getCreatedBy().getId(),
                    "Đề xuất bài học đã được gộp",
                    "Bài đề xuất '" + source.getName() + "' đã được gộp vào '" + target.getName() + "'.");
        }
    }

    @Transactional
    public void reject(Long id, RejectTopicRequest req) {
        Topic source = requirePending(id);
        String reason = req != null && req.reason() != null ? req.reason().trim() : "";

        questionRepository.clearTopic(source.getId());
        materialRepository.clearTopic(source.getId());
        User creator = source.getCreatedBy();
        String name = source.getName();
        topicRepository.delete(source);

        if (creator != null) {
            String content = reason.isEmpty()
                    ? "Bài đề xuất '" + name + "' chưa được duyệt và các mục gắn kèm đã chuyển về Chưa phân loại."
                    : "Bài đề xuất '" + name + "' đã bị từ chối. Lý do: " + reason;
            notificationService.createGeneral(creator.getId(), "Đề xuất bài học bị từ chối", content);
        }
    }

    private Topic requirePending(Long id) {
        Topic t = topicRepository.findDetail(id)
                .filter(x -> x.getMergedInto() == null)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy chủ đề đề xuất"));
        if (t.getStatus() != TopicStatus.PENDING) {
            throw new AppException(HttpStatus.CONFLICT, "Chủ đề này không ở trạng thái chờ duyệt");
        }
        return t;
    }

    private static String buildAncestorPath(Topic node) {
        List<String> parts = new ArrayList<>();
        Topic cur = node;
        int guard = 0;
        while (cur != null && guard++ < 6) {
            parts.add(0, cur.getName());
            cur = cur.getParent();
        }
        return String.join(" › ", parts);
    }

    // ===================== Helpers dùng chung cho Course / Material / Quiz =====================

    @Transactional(readOnly = true)
    public Topic requireApprovedGrade(Long gradeTopicId) {
        if (gradeTopicId == null) return null;
        Topic t = topicRepository.findDetail(gradeTopicId)
                .filter(x -> x.getMergedInto() == null)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy khung chương trình"));
        if (t.getLevel() != TopicLevel.GRADE || t.getStatus() != TopicStatus.APPROVED) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Khung chương trình của lớp phải là cấp Khối đã được duyệt");
        }
        return t;
    }

    /**
     * Kiểm tra topicId có được phép gán vào tài liệu / câu hỏi của khóa học hay không.
     * Chấp nhận CHAPTER hoặc LESSON, hiển thị hợp lệ với người dùng, và thuộc curriculumRoot của lớp (nếu lớp đã gắn khung).
     */
    @Transactional(readOnly = true)
    public Topic validateAssignableTopic(AuthUser me, Course course, Long topicId) {
        if (topicId == null) return null;
        Topic t = topicRepository.findDetail(topicId)
                .filter(x -> x.getMergedInto() == null)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy bài học / chủ đề"));
        if (t.getLevel() != TopicLevel.LESSON && t.getLevel() != TopicLevel.CHAPTER) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Chỉ có thể gán tài liệu hoặc câu hỏi vào cấp Chương hoặc Bài");
        }
        if (!TopicVisibilityMapper.isVisible(t, me)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền sử dụng chủ đề đang chờ duyệt của người khác");
        }
        if (course != null && course.getCurriculumRoot() != null) {
            Topic gradeRoot = findGradeAncestor(t);
            if (gradeRoot == null || !Objects.equals(gradeRoot.getId(), course.getCurriculumRoot().getId())) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Chủ đề được chọn không thuộc khung chương trình của lớp này");
            }
        }
        return t;
    }

    /**
     * Tra cứu nhẹ topic theo mã code hoặc tên chuẩn hóa khi import Quiz (A6-mở rộng).
     * Không ném lỗi nếu không khớp để giữ tương thích file import.
     */
    @Transactional(readOnly = true)
    public Topic resolveForImport(AuthUser me, Course course, String rawTopic) {
        if (rawTopic == null || rawTopic.isBlank()) return null;
        String trimmed = rawTopic.trim();
        Topic byCode = topicRepository.findActiveByCode(trimmed).orElse(null);
        if (byCode != null && (byCode.getLevel() == TopicLevel.LESSON || byCode.getLevel() == TopicLevel.CHAPTER)
                && TopicVisibilityMapper.isVisible(byCode, me)) {
            if (course == null || course.getCurriculumRoot() == null
                    || Objects.equals(findGradeAncestorId(byCode), course.getCurriculumRoot().getId())) {
                return byCode;
            }
        }
        String norm = TopicNormalizer.normalize(trimmed);
        Long rootId = course != null && course.getCurriculumRoot() != null ? course.getCurriculumRoot().getId() : null;
        for (Topic candidate : topicRepository.findAllActive()) {
            if ((candidate.getLevel() != TopicLevel.LESSON && candidate.getLevel() != TopicLevel.CHAPTER)
                    || !TopicVisibilityMapper.isVisible(candidate, me)) {
                continue;
            }
            if (rootId != null && !Objects.equals(findGradeAncestorId(candidate), rootId)) {
                continue;
            }
            if (norm.equals(candidate.getNameNormalized())) {
                return candidate;
            }
        }
        return null;
    }

    public static String formatCurriculumLabel(Topic gradeTopic) {
        if (gradeTopic == null) return null;
        if (gradeTopic.getParent() != null) {
            return gradeTopic.getParent().getName() + " · " + gradeTopic.getName();
        }
        return gradeTopic.getName();
    }

    private static Topic findGradeAncestor(Topic t) {
        Topic cur = t;
        int guard = 0;
        while (cur != null && guard++ < 6) {
            if (cur.getLevel() == TopicLevel.GRADE) return cur;
            cur = cur.getParent();
        }
        return null;
    }

    private static Long findGradeAncestorId(Topic t) {
        Topic g = findGradeAncestor(t);
        return g == null ? null : g.getId();
    }

    private static boolean canSeeInTree(Topic t, AuthUser me, boolean includePending) {
        if (t.getMergedInto() != null) return false;
        if (t.getStatus() == TopicStatus.APPROVED) return true;
        if (!includePending || me == null) return false;
        if (me.role() == Role.ADMIN) return true;
        return t.getCreatedBy() != null && Objects.equals(t.getCreatedBy().getId(), me.id());
    }

    private static TopicNodeDto toNodeDto(Topic t, Map<Long, List<Topic>> childrenByParent) {
        List<TopicNodeDto> children = childrenByParent.getOrDefault(t.getId(), List.of()).stream()
                .map(c -> toNodeDto(c, childrenByParent))
                .toList();
        return new TopicNodeDto(
                t.getId(),
                t.getParent() == null ? null : t.getParent().getId(),
                t.getLevel(),
                t.getCode(),
                t.getName(),
                t.getOrderIndex(),
                t.getStatus(),
                t.getCreatedBy() == null ? null : t.getCreatedBy().getId(),
                children);
    }

    private static String requireCleanName(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) throw new AppException(HttpStatus.BAD_REQUEST, "Tên chủ đề không được để trống");
        if (s.length() > 200) throw new AppException(HttpStatus.BAD_REQUEST, "Tên chủ đề tối đa 200 ký tự");
        return s;
    }

    private static String normalizeCode(String raw) {
        if (raw == null) return null;
        String t = raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (t.isEmpty()) return null;
        if (t.length() > 40) throw new AppException(HttpStatus.BAD_REQUEST, "Mã chủ đề tối đa 40 ký tự");
        return t;
    }
}
