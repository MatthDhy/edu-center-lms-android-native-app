package com.celehub.backend.notification;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.celehub.backend.common.AppException;
import com.celehub.backend.common.PageResponse;
import com.celehub.backend.course.Course;
import com.celehub.backend.course.CourseRepository;
import com.celehub.backend.course.EnrollmentRepository;
import com.celehub.backend.notification.dto.BroadcastLogDto;
import com.celehub.backend.notification.dto.BroadcastRequest;
import com.celehub.backend.notification.dto.NotificationDto;
import com.celehub.backend.push.PushService;
import com.celehub.backend.user.Role;
import com.celehub.backend.user.User;
import com.celehub.backend.user.UserRepository;
import com.celehub.backend.user.UserStatus;

@Service
public class NotificationService {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final NotificationRepository notificationRepository;
    private final BroadcastLogRepository broadcastLogRepository;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final PushService pushService;

    public NotificationService(NotificationRepository notificationRepository,
                               BroadcastLogRepository broadcastLogRepository,
                               UserRepository userRepository,
                               CourseRepository courseRepository, EnrollmentRepository enrollmentRepository,
                               PushService pushService) {
        this.notificationRepository = notificationRepository;
        this.broadcastLogRepository = broadcastLogRepository;
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.pushService = pushService;
    }

    /** type = null: cả 2 loại. */
    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> list(Long userId, int page, int size, boolean unreadOnly, NotificationType type) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), NEWEST_FIRST);
        Page<Notification> result;
        if (type == null) {
            result = unreadOnly ? notificationRepository.findByUserIdAndReadFalse(userId, pr)
                    : notificationRepository.findByUserId(userId, pr);
        } else {
            result = unreadOnly ? notificationRepository.findByUserIdAndTypeAndReadFalse(userId, type, pr)
                    : notificationRepository.findByUserIdAndType(userId, type, pr);
        }
        return PageResponse.from(result, NotificationDto::from);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> recent(Long userId, int limit) {
        return notificationRepository.findByUserId(userId, PageRequest.of(0, limit, NEWEST_FIRST))
                .getContent().stream().map(NotificationDto::from).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    /** { general, class, total, count } — count = total (giữ tương thích bản cũ). */
    @Transactional(readOnly = true)
    public Map<String, Long> unreadCounts(Long userId) {
        long general = 0;
        long cls = 0;
        for (Object[] r : notificationRepository.countUnreadByType(userId)) {
            long n = ((Number) r[1]).longValue();
            if (r[0] == NotificationType.GENERAL) general = n; else cls = n;
        }
        long total = general + cls;
        return Map.of("general", general, "class", cls, "total", total, "count", total);
    }

    @Transactional
    public void markRead(Long userId, Long notificationId) {
        own(userId, notificationId).markRead();
    }

    @Transactional
    public int markAllRead(Long userId, NotificationType type) {
        return type == null ? notificationRepository.markAllRead(userId)
                : notificationRepository.markAllReadByType(userId, type);
    }

    @Transactional
    public void delete(Long userId, Long notificationId) {
        notificationRepository.delete(own(userId, notificationId));
    }

    // ---------- tạo thông báo loại CLASS / GENERAL (từ nghiệp vụ) ----------

    @Transactional
    public void create(Long userId, String title, String content) {
        create(userId, title, content, null, null, null);
    }

    @Transactional
    public void create(Long userId, String title, String content, Long courseId, String refType, Long refId) {
        create(userId, title, content, courseId, refType, refId, NotificationPriority.INFO, PushService.DEFAULT_CHANNEL);
    }

    @Transactional
    public void create(Long userId, String title, String content, Long courseId, String refType, Long refId,
                       NotificationPriority priority, String channelId) {
        NotificationPriority prio = priority == null ? NotificationPriority.INFO : priority;
        String ch = (channelId == null || channelId.isBlank()) ? PushService.DEFAULT_CHANNEL : channelId;
        notificationRepository.save(new Notification(userRepository.getReferenceById(userId), cut(title, 200), content,
                NotificationType.CLASS, courseId, null, null, null, refType, refId, prio));
        pushService.sendToUsers(List.of(userId), cut(title, 200), content, null,
                data(NotificationType.CLASS, courseId, refType, refId, prio, ch), ch);
    }

    @Transactional
    public void createGeneral(Long userId, String title, String content) {
        notificationRepository.save(new Notification(userRepository.getReferenceById(userId), cut(title, 200), content,
                NotificationType.GENERAL, null, null, null, null, null, null, NotificationPriority.INFO));
        pushService.sendToUsers(List.of(userId), cut(title, 200), content, null,
                data(NotificationType.GENERAL, null, null, null, NotificationPriority.INFO, PushService.DEFAULT_CHANNEL),
                PushService.DEFAULT_CHANNEL);
    }

    @Transactional
    public void createForUsers(Collection<Long> userIds, String title, String content) {
        createForUsers(userIds, title, content, null, null, null);
    }

    @Transactional
    public void createForUsers(Collection<Long> userIds, String title, String content,
                               Long courseId, String refType, Long refId) {
        saveBatch(userIds, title, content, NotificationType.CLASS, courseId, null, null, null, refType, refId,
                NotificationPriority.INFO, PushService.DEFAULT_CHANNEL);
    }

    // ---------- admin broadcast: loại GENERAL, có thể kèm 1 ảnh ----------

    @Transactional
    public int broadcast(BroadcastRequest req) {
        return broadcast(req, null, null, null, null);
    }

    @Transactional
    public int broadcast(BroadcastRequest req, String imageUrl) {
        return broadcast(req, imageUrl, null, null, null);
    }

    @Transactional
    public int broadcast(BroadcastRequest req, String imageUrl, Integer imageWidth, Integer imageHeight, Long sentByUserId) {
        Set<Long> ids = new LinkedHashSet<>();
        Course course = null;
        switch (req.target()) {
            case ALL -> ids.addAll(userRepository.findIdsByRolesAndStatus(
                    List.of(Role.STUDENT, Role.TEACHER), UserStatus.ACTIVE));
            case STUDENTS -> ids.addAll(userRepository.findIdsByRolesAndStatus(
                    List.of(Role.STUDENT), UserStatus.ACTIVE));
            case TEACHERS -> ids.addAll(userRepository.findIdsByRolesAndStatus(
                    List.of(Role.TEACHER), UserStatus.ACTIVE));
            case COURSE -> {
                if (req.courseId() == null) throw new AppException(HttpStatus.BAD_REQUEST, "Thiếu courseId");
                course = courseRepository.findWithTeacher(req.courseId())
                        .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy lớp học"));
                ids.addAll(enrollmentRepository.findActiveStudentIds(course.getId()));
                ids.add(course.getTeacher().getId());
            }
        }
        Long courseId = course != null ? course.getId() : null;
        saveBatch(ids, req.title(), req.content(), NotificationType.GENERAL, courseId,
                imageUrl, imageWidth, imageHeight, null, null,
                NotificationPriority.INFO, PushService.DEFAULT_CHANNEL);
        User sentBy = sentByUserId == null ? null : userRepository.getReferenceById(sentByUserId);
        broadcastLogRepository.save(new BroadcastLog(cut(req.title(), 200), req.content(), imageUrl,
                imageWidth, imageHeight, req.target(), course, ids.size(), sentBy));
        return ids.size();
    }

    @Transactional(readOnly = true)
    public PageResponse<BroadcastLogDto> listBroadcasts(int page, int size) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return PageResponse.from(broadcastLogRepository.findAllWithDetails(pr), BroadcastLogDto::from);
    }

    private void saveBatch(Collection<Long> userIds, String title, String content, NotificationType type,
                           Long courseId, String imageUrl, Integer imageWidth, Integer imageHeight,
                           String refType, Long refId, NotificationPriority priority, String channelId) {
        if (userIds == null || userIds.isEmpty()) return;
        NotificationPriority prio = priority == null ? NotificationPriority.INFO : priority;
        String ch = (channelId == null || channelId.isBlank()) ? PushService.DEFAULT_CHANNEL : channelId;
        String t = cut(title, 200);
        List<Notification> batch = userIds.stream().distinct()
                .map(id -> new Notification(userRepository.getReferenceById(id), t, content, type,
                        courseId, imageUrl, imageWidth, imageHeight, refType, refId, prio)).toList();
        notificationRepository.saveAll(batch);
        pushService.sendToUsers(userIds.stream().distinct().toList(), t, content, imageUrl,
                data(type, courseId, refType, refId, prio, ch), ch);
    }

    /** Dữ liệu kèm push để app nhảy đúng màn khi người dùng bấm thông báo. */
    private static Map<String, String> data(NotificationType type, Long courseId, String refType, Long refId,
                                            NotificationPriority priority, String channelId) {
        Map<String, String> m = new HashMap<>();
        m.put("type", type.name());
        if (courseId != null) m.put("courseId", String.valueOf(courseId));
        if (refType != null) m.put("refType", refType);
        if (refId != null) m.put("refId", String.valueOf(refId));
        m.put("priority", (priority == null ? NotificationPriority.INFO : priority).name());
        m.put("channelId", (channelId == null || channelId.isBlank()) ? PushService.DEFAULT_CHANNEL : channelId);
        return m;
    }

    private Notification own(Long userId, Long notificationId) {
        return notificationRepository.findById(notificationId)
                .filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy thông báo"));
    }

    private static String cut(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
