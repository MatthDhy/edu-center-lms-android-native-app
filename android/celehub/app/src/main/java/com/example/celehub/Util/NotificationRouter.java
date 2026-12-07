package com.example.celehub.Util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.example.celehub.Data.SessionManager;
import com.example.celehub.Fragment.AssignmentDetailFragment;
import com.example.celehub.Fragment.CourseDetailFragment;
import com.example.celehub.Fragment.LeaveDetailFragment;
import com.example.celehub.Fragment.NotificationDetailFragment;
import com.example.celehub.Fragment.NotificationFragment;
import com.example.celehub.Fragment.PayrollFragment;
import com.example.celehub.Fragment.QuizLobbyFragment;
import com.example.celehub.Fragment.QuizResultsFragment;
import com.example.celehub.Fragment.ScheduleFragment;
import com.example.celehub.Fragment.StudentLeaveFragment;
import com.example.celehub.Fragment.TeacherAssignmentDetailFragment;
import com.example.celehub.Fragment.TeacherLeaveFragment;
import com.example.celehub.Fragment.TuitionFragment;
import com.example.celehub.Model.NotificationItem;
import com.example.celehub.R;

import retrofit2.Response;

/**
 * Điều hướng thống nhất khi người dùng bấm thông báo (từ FCM push hoặc từ NotificationDetailFragment).
 * Hỗ trợ ngay ASSIGNMENT, MATERIAL/COURSE, LESSON, TUITION;
 * đặt sẵn khung QUIZ, PAYROLL, LEAVE cho các phase A2–A4.
 */
public final class NotificationRouter {

    public static final String NOT_FOUND_MESSAGE = "Nội dung không còn tồn tại hoặc đã bị xóa";

    private NotificationRouter() { }

    public static boolean isNotFound(@Nullable Response<?> res) {
        return res != null && res.code() == 404;
    }

    @Nullable
    public static Long parseRefId(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            long val = Long.parseLong(raw.trim());
            return val > 0 ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Kiểm tra xem thông báo có đối tượng liên quan mở được trực tiếp trên app hiện tại không. */
    public static boolean canOpenRelated(@Nullable String refType, long refId, boolean isTeacher) {
        return canOpenRelated(refType, refId, null, isTeacher);
    }

    public static boolean canOpenRelated(@Nullable String refType,
                                         long refId,
                                         @Nullable Long courseId,
                                         boolean isTeacher) {
        if (refType == null) return false;
        switch (refType) {
            case "ASSIGNMENT":
            case "COURSE":
                return refId > 0;
            case "MATERIAL":
                return (courseId != null && courseId > 0) || refId > 0;
            case "LESSON":
                return true;
            case "TUITION":
                return !isTeacher;
            case "PAYROLL":
                return isTeacher;
            case "QUIZ":
                return refId > 0;
            case "LEAVE":
                return true;
            default:
                return false;
        }
    }

    /** Trả về nhãn nút hành động phù hợp với loại thông báo và vai trò người dùng. */
    @StringRes
    public static int relatedActionLabelRes(@Nullable String refType, boolean isTeacher) {
        if (refType == null) return R.string.notif_action_default;
        switch (refType) {
            case "ASSIGNMENT":
                return R.string.notif_action_assignment;
            case "QUIZ":
                return isTeacher ? R.string.notif_action_quiz_teacher : R.string.notif_action_quiz_student;
            case "LEAVE":
                return isTeacher ? R.string.notif_action_leave_teacher : R.string.notif_action_leave_student;
            case "MATERIAL":
                return R.string.notif_action_material;
            case "COURSE":
                return R.string.notif_action_course;
            case "LESSON":
                return R.string.notif_action_lesson;
            case "TUITION":
                return R.string.notif_action_tuition;
            case "PAYROLL":
                return R.string.notif_action_payroll;
            default:
                return R.string.notif_action_default;
        }
    }

    /**
     * Điều hướng tới màn hình tương ứng trong {@code R.id.fragmentContainer}.
     * Nếu loại chưa hỗ trợ hoặc thiếu {@code refId}, rơi về {@link NotificationDetailFragment}
     * (nếu có {@code fallback}) hoặc {@link NotificationFragment}.
     */
    public static void route(@NonNull FragmentActivity activity,
                             @NonNull SessionManager session,
                             @Nullable String refType,
                             @Nullable Long refId,
                             @Nullable NotificationItem fallback) {
        Long courseId = fallback != null ? fallback.getCourseId() : null;
        route(activity, session, refType, refId, courseId, fallback);
    }

    public static void route(@NonNull FragmentActivity activity,
                             @NonNull SessionManager session,
                             @Nullable String refType,
                             @Nullable Long refId,
                             @Nullable Long courseId,
                             @Nullable NotificationItem fallback) {
        FragmentManager fm = activity.getSupportFragmentManager();
        if (fm.isStateSaved()) return;

        Fragment target = resolveTarget(session, refType, refId, courseId, fallback);
        fm.beginTransaction()
                .replace(R.id.fragmentContainer, target)
                .addToBackStack(null)
                .commit();
    }

    @NonNull
    private static Fragment resolveTarget(@NonNull SessionManager session,
                                          @Nullable String refType,
                                          @Nullable Long refId,
                                          @Nullable Long courseId,
                                          @Nullable NotificationItem fallback) {
        boolean isTeacher = session.isTeacher();
        if (refType != null) {
            switch (refType) {
                case "ASSIGNMENT":
                    if (refId != null && refId > 0) {
                        return isTeacher
                                ? TeacherAssignmentDetailFragment.newInstance(refId)
                                : AssignmentDetailFragment.newInstance(refId);
                    }
                    break;
                case "MATERIAL": {
                    Long targetCourseId = (courseId != null && courseId > 0) ? courseId : refId;
                    if (targetCourseId != null && targetCourseId > 0) {
                        return CourseDetailFragment.newInstance(targetCourseId, "");
                    }
                    break;
                }
                case "COURSE":
                    if (refId != null && refId > 0) {
                        return CourseDetailFragment.newInstance(refId, "");
                    }
                    break;
                case "LESSON":
                    return new ScheduleFragment();
                case "TUITION":
                    if (!isTeacher) {
                        return new TuitionFragment();
                    }
                    break;
                case "QUIZ":
                    if (refId != null && refId > 0) {
                        return isTeacher
                                ? QuizResultsFragment.newInstance(refId)
                                : QuizLobbyFragment.newInstance(refId);
                    }
                    break;
                case "PAYROLL":
                    if (isTeacher) {
                        return PayrollFragment.newInstance(null);
                    }
                    break;
                case "LEAVE":
                    if (refId != null && refId > 0) {
                        return LeaveDetailFragment.newInstanceById(refId);
                    }
                    return isTeacher ? new TeacherLeaveFragment() : new StudentLeaveFragment();
                default:
                    break;
            }
        }
        if (fallback != null) {
            return NotificationDetailFragment.newInstance(fallback);
        }
        return new NotificationFragment();
    }
}
