package com.example.celehub.Fragment;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Activity.MainActivity;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.HomeStudentResponse;
import com.example.celehub.Model.HomeTeacherResponse;
import com.example.celehub.Model.LessonSummary;
import com.example.celehub.Model.NotificationItem;
import com.example.celehub.Model.TaskItem;
import com.example.celehub.Model.UserDto;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.ImageDisplay;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Trang chủ dùng chung cho học viên và giảng viên: cùng một layout,
 * khác nhau ở API gọi (home/student hay home/teacher) và vài nhãn chữ.
 */
public class HomeFragment extends Fragment {

    private static final int MAX_TASKS_SHOWN = 5;

    private final List<Call<?>> activeCalls = new ArrayList<>();
    private boolean isTeacher;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        SessionManager session = SessionManager.get(requireContext());
        isTeacher = session.isTeacher();

        // Hiện ngay tên + avatar đã lưu lúc đăng nhập, API về sau sẽ ghi đè nếu khác
        text(view, R.id.tvUserName).setText(session.getFullName());
        TextView tvAvatar = text(view, R.id.tvAvatar);
        tvAvatar.setText(session.getInitials());
        ImageDisplay.bindAvatar(view.findViewById(R.id.ivHomeAvatar), tvAvatar, session.getAvatarUrl());

        text(view, R.id.tvBadge).setVisibility(View.GONE);
        text(view, R.id.tvNotif1).setVisibility(View.GONE);
        text(view, R.id.tvNotif2).setVisibility(View.GONE);

        applyRoleLabels(view);
        applyStatusBarInset(view.findViewById(R.id.headerContainer));
        setupClicks(view);
        loadHome();

        return view;
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) {
            c.cancel();
        }
        activeCalls.clear();
        super.onDestroyView();
    }

    // ===================== Nhãn theo role =====================

    private void applyRoleLabels(View view) {
        if (!isTeacher) return;   // layout mặc định đang là bản học viên
        text(view, R.id.tvGreeting).setText("Xin chào, thầy/cô");
        text(view, R.id.tvLessonLabel).setText("Ca dạy tiếp theo");
        text(view, R.id.tvTaskSection).setText("Bài tập đã giao");
        text(view, R.id.tvTileTuition).setText("Lương");
        text(view, R.id.tvTileSchedule).setText("Lịch dạy");
        text(view, R.id.tvTileGrades).setText("Bảng điểm lớp");
        text(view, R.id.tvTileDocs).setText("Duyệt đơn");
    }

    // ===================== Gọi API =====================

    private void loadHome() {
        if (isTeacher) {
            Call<ApiResponse<HomeTeacherResponse>> call = ApiClient.get(requireContext()).getHomeTeacher();
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<HomeTeacherResponse>>() {
                @Override
                public void onResponse(Call<ApiResponse<HomeTeacherResponse>> c,
                                       Response<ApiResponse<HomeTeacherResponse>> res) {
                    activeCalls.remove(c);
                    if (c.isCanceled() || !usable(res)) return;
                    HomeTeacherResponse d = res.body().getData();
                    bind(d.getUser(), d.getUnreadNotifications(),
                            d.getNextLesson(), d.getUpcomingTasks(), d.getRecentNotifications());
                }

                @Override
                public void onFailure(Call<ApiResponse<HomeTeacherResponse>> c, Throwable t) {
                    activeCalls.remove(c);
                    if (!c.isCanceled()) networkError();
                }
            });
        } else {
            Call<ApiResponse<HomeStudentResponse>> call = ApiClient.get(requireContext()).getHomeStudent();
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<HomeStudentResponse>>() {
                @Override
                public void onResponse(Call<ApiResponse<HomeStudentResponse>> c,
                                       Response<ApiResponse<HomeStudentResponse>> res) {
                    activeCalls.remove(c);
                    if (c.isCanceled() || !usable(res)) return;
                    HomeStudentResponse d = res.body().getData();
                    bind(d.getUser(), d.getUnreadNotifications(),
                            d.getNextLesson(), d.getUpcomingTasks(), d.getRecentNotifications());
                }

                @Override
                public void onFailure(Call<ApiResponse<HomeStudentResponse>> c, Throwable t) {
                    activeCalls.remove(c);
                    if (!c.isCanceled()) networkError();
                }
            });
        }
    }

    /** true nếu fragment còn sống và server trả dữ liệu hợp lệ; ngược lại báo lỗi rồi trả false. */
    private <T> boolean usable(Response<ApiResponse<T>> res) {
        if (!isAdded() || getView() == null) return false;
        if (res.isSuccessful() && res.body() != null && res.body().getData() != null) return true;
        Toast.makeText(requireContext(),
                ApiErrors.messageOf(res, "Không tải được trang chủ"), Toast.LENGTH_SHORT).show();
        return false;
    }

    private void networkError() {
        if (!isAdded() || getView() == null) return;
        Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
    }

    // ===================== Hiển thị =====================

    private void bind(UserDto user, long unread, LessonSummary lesson, List<TaskItem> tasks, List<NotificationItem> notifications) {
        View view = getView();
        if (view == null) return;

        if (user != null) {
            SessionManager.get(requireContext()).saveUser(user);
            if (user.getFullName() != null && !user.getFullName().isEmpty()) {
                text(view, R.id.tvUserName).setText(user.getFullName());
            }
            TextView tvAvatar = text(view, R.id.tvAvatar);
            tvAvatar.setText(SessionManager.get(requireContext()).getInitials());
            ImageDisplay.bindAvatar(view.findViewById(R.id.ivHomeAvatar), tvAvatar, user.getAvatarUrl());
        }

        TextView badge = text(view, R.id.tvBadge);
        badge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        badge.setText(unread > 99 ? "99+" : String.valueOf(unread));

        bindLesson(view, lesson);
        bindTask(view, tasks);
        bindNotifications(view, notifications);
    }

    /** 1. Ca học / ca dạy tiếp theo. lesson = null nghĩa là chưa có buổi nào sắp tới. */
    private void bindLesson(View view, @Nullable LessonSummary lesson) {
        TextView name = text(view, R.id.tvLessonName);
        TextView time = text(view, R.id.tvLessonTime);
        TextView sub = text(view, R.id.tvLessonSub);
        View button = view.findViewById(R.id.btnViewClass);

        if (lesson == null) {
            name.setText(isTeacher ? "Chưa có ca dạy sắp tới" : "Chưa có ca học sắp tới");
            time.setVisibility(View.GONE);
            sub.setVisibility(View.GONE);
            button.setVisibility(View.GONE);
            return;
        }

        name.setText(lesson.getCourseName());
        time.setText(HomeFormat.lessonTime(lesson));
        time.setVisibility(View.VISIBLE);

        // Học viên: "Nguyễn Thu Hà • Bắt đầu sau 20 phút". Giảng viên: "24 học viên • Bắt đầu sau 20 phút".
        String who = isTeacher
                ? (lesson.getStudentCount() == null ? null : lesson.getStudentCount() + " học viên")
                : lesson.getTeacherName();
        String countdown = HomeFormat.countdown(lesson);
        sub.setText(who == null || who.isEmpty() ? countdown : who + " • " + countdown);
        sub.setVisibility(View.VISIBLE);

        button.setVisibility(View.VISIBLE);
        if (lesson.getCourseId() != null) {
            button.setOnClickListener(v -> openChild(
                    CourseDetailFragment.newInstance(lesson.getCourseId(), lesson.getCourseName())));
        }
    }

    /** 2. Bài tập sắp đến hạn (học viên) / đã giao (giảng viên). Hiện bài gần hạn nhất. */
    private void bindTask(View view, @Nullable List<TaskItem> tasks) {
        LinearLayout list = view.findViewById(R.id.llTasks);
        View empty = view.findViewById(R.id.tvTaskEmpty);
        list.removeAllViews();

        if (tasks == null || tasks.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            return;
        }
        empty.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int count = Math.min(tasks.size(), MAX_TASKS_SHOWN);
        for (int i = 0; i < count; i++) {
            TaskItem t = tasks.get(i);
            View row = inflater.inflate(R.layout.item_home_task, list, false);

            text(row, R.id.tvTaskTitle).setText(t.getTitle());
            text(row, R.id.tvTaskSub).setText(("QUIZ".equals(t.getType()) ? "Quiz • " : "")
                    + HomeFormat.taskSub(t));

            if ("QUIZ".equals(t.getType())) {
                ((ImageView) row.findViewById(R.id.imgTaskIcon)).setImageResource(R.drawable.ic_home_quiz);
            }

            TextView badge = text(row, R.id.tvTaskBadge);
            badge.setText(HomeFormat.remaining(t));
            if (t.isUrgent()) {
                badge.setBackgroundTintList(ColorStateList.valueOf(requireContext().getColor(R.color.color_danger_container)));
                badge.setTextColor(requireContext().getColor(R.color.color_danger));
            } else {
                badge.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#FEF3C7")));
                badge.setTextColor(Color.parseColor("#B45309"));
            }

            row.setOnClickListener(v -> openTask(t));
            list.addView(row);
        }
    }

    // ===================== Điều hướng =====================

    private void openTask(TaskItem t) {
        if (t.getId() == null) return;
        if ("QUIZ".equals(t.getType())) {
            openChild(isTeacher
                    ? QuizResultsFragment.newInstance(t.getId())
                    : QuizLobbyFragment.newInstance(t.getId()));
            return;
        }
        if (isTeacher) {
            openChild(TeacherAssignmentDetailFragment.newInstance(t.getId()));
            return;
        }
        openChild(AssignmentDetailFragment.newInstance(t.getId()));
    }

    private void openAssignmentsTab(boolean openQuiz) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).navigateToAssignments(openQuiz);
        } else {
            BottomNavigationView nav = requireActivity().findViewById(R.id.bottomNav);
            nav.setSelectedItemId(R.id.nav_assignments);
        }
    }

    private void openChild(Fragment fragment) {
        FragmentManager fm = getParentFragmentManager();
        if (fm.isStateSaved()) return;
        fm.beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .addToBackStack(null)
                .commit();
    }

    /** Thông báo mới. Hiện tối đa 2 dòng; không có thì báo "không có thông báo mới". */
    private void bindNotifications(View view, @Nullable List<NotificationItem> list) {
        TextView line1 = text(view, R.id.tvNotif1);
        TextView line2 = text(view, R.id.tvNotif2);
        View empty = view.findViewById(R.id.tvNotifEmpty);

        int count = list == null ? 0 : list.size();
        empty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);

        line1.setVisibility(count >= 1 ? View.VISIBLE : View.GONE);
        if (count >= 1) line1.setText(HomeFormat.notification(list.get(0)));

        line2.setVisibility(count >= 2 ? View.VISIBLE : View.GONE);
        if (count >= 2) line2.setText(HomeFormat.notification(list.get(1)));
    }

    private TextView text(View root, int id) {
        return root.findViewById(id);
    }

    private void applyStatusBarInset(View header) {
        final int basePaddingTop = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(header, (v, insets) -> {
            int statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            v.setPadding(v.getPaddingLeft(), basePaddingTop + statusBarHeight,
                    v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(header);
    }

    private void setupClicks(View root) {
        root.findViewById(R.id.btnNotification).setOnClickListener(v -> openChild(new NotificationFragment()));

        root.findViewById(R.id.tileAttendance).setOnClickListener(v -> openChild(
                isTeacher ? new TeacherAttendanceFragment() : new StudentAttendanceFragment()));
        root.findViewById(R.id.tileTuition).setOnClickListener(v -> openChild(
                isTeacher ? PayrollFragment.newInstance(null) : new TuitionFragment()));
        root.findViewById(R.id.tileQuiz).setOnClickListener(v -> openAssignmentsTab(true));
        root.findViewById(R.id.tileGrades).setOnClickListener(v -> openChild(
                isTeacher ? new TeacherClassGradesFragment() : new GradesFragment()));
        root.findViewById(R.id.tileSchedule).setOnClickListener(v -> openChild(new ScheduleFragment()));
        root.findViewById(R.id.tileDocs).setOnClickListener(v -> openChild(
                isTeacher ? new TeacherLeaveFragment() : new StudentLeaveFragment()));

        root.findViewById(R.id.tvViewAllNotifications).setOnClickListener(v -> openChild(new NotificationFragment()));
        root.findViewById(R.id.tvViewAllAssignments).setOnClickListener(v -> openAssignmentsTab(false));
    }

    private void bindToast(View root, int viewId, String message) {
        root.findViewById(viewId).setOnClickListener(v ->
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show());
    }
}
