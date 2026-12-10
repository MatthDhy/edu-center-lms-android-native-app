package com.celehub.backend.topic;

import java.util.Objects;

import com.celehub.backend.security.AuthUser;
import com.celehub.backend.user.Role;

/**
 * Nguồn chân lý duy nhất kiểm tra quyền nhìn thấy topic PENDING:
 * chỉ ADMIN hoặc chính GV tạo topic (created_by) mới nhìn thấy; user khác thấy "Chưa phân loại"/null.
 */
public final class TopicVisibilityMapper {
    public static final String UNCATEGORIZED_LABEL = "Chưa phân loại";

    private TopicVisibilityMapper() {}

    public static boolean isVisible(Topic topic, AuthUser me) {
        if (topic == null || topic.getMergedInto() != null) return false;
        if (topic.getStatus() == TopicStatus.APPROVED) return true;
        if (me == null) return false;
        if (me.role() == Role.ADMIN) return true;
        return topic.getCreatedBy() != null && Objects.equals(topic.getCreatedBy().getId(), me.id());
    }

    public static Topic visibleTopic(Topic topic, AuthUser me) {
        return isVisible(topic, me) ? topic : null;
    }

    public static Long visibleTopicId(Topic topic, AuthUser me) {
        Topic visible = visibleTopic(topic, me);
        return visible == null ? null : visible.getId();
    }

    /** Trả tên topic nếu visible; trả "Chưa phân loại" nếu topic tồn tại nhưng bị ẩn do PENDING của người khác. */
    public static String visibleTopicNameOrPlaceholder(Topic topic, AuthUser me) {
        if (topic == null) return null;
        return isVisible(topic, me) ? topic.getName() : UNCATEGORIZED_LABEL;
    }

    /** Trả đường dẫn dạng "Chương ... › Bài ..." (hoặc "Chương ..."), trả null nếu không có hoặc bị ẩn. */
    public static String visibleTopicPath(Topic topic, AuthUser me) {
        Topic visible = visibleTopic(topic, me);
        if (visible == null) return null;
        if (visible.getLevel() == TopicLevel.LESSON && visible.getParent() != null) {
            return visible.getParent().getName() + " › " + visible.getName();
        }
        return visible.getName();
    }
}
