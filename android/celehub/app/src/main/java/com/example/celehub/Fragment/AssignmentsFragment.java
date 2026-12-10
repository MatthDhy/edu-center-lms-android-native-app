package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Adapter.AssignmentAdapter;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.AssignmentItem;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.UnreadCountResponse;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.NotificationBadge;

/** Tab Bài tập của học viên: chuyển đổi Bài tập tự luận | Quiz, lọc theo trạng thái. */
public class AssignmentsFragment extends Fragment {

    private static final String ARG_QUIZ_MODE = "quiz_mode";
    private static final String ARG_SORT = "sort_mode";
    private static final String[] SORT_VALUES = {"deadline_asc", "created_desc", "created_asc"};
    private static final String[] SORT_LABELS = {"Hạn nộp gần nhất", "Mới giao nhất", "Cũ nhất"};
    private static final int TAB_ALL = 0;
    private static final int TAB_PENDING = 1;
    private static final int TAB_SUBMITTED = 2;
    private static final int TAB_OVERDUE = 3;

    private final List<AssignmentItem> all = new ArrayList<>();
    private boolean quizMode;
    private String sortMode = "deadline_asc";
    private int tab = TAB_ALL;
    private AssignmentAdapter adapter;
    private TextView[] tabViews;
    private TextView modeEssay, modeQuiz, btnSort;
    private Call<ApiResponse<UnreadCountResponse>> badgeCall;
    private Call<ApiResponse<List<AssignmentItem>>> assignmentsCall;
    private Call<ApiResponse<List<CourseItem>>> coursesCall;

    public static AssignmentsFragment newInstance(boolean openQuizMode) {
        AssignmentsFragment f = new AssignmentsFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_QUIZ_MODE, openQuizMode);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_assignments, container, false);
        if (savedInstanceState != null) {
            quizMode = savedInstanceState.getBoolean(ARG_QUIZ_MODE, false);
            sortMode = savedInstanceState.getString(ARG_SORT, "deadline_asc");
        } else if (getArguments() != null) {
            quizMode = getArguments().getBoolean(ARG_QUIZ_MODE, false);
        }

        applyStatusBarInset(view.findViewById(R.id.headerContainer));
        text(view, R.id.tvToday).setText(HomeFormat.todayLabel());
        NotificationBadge.bindBell(this, view);
        badgeCall = NotificationBadge.refreshBadge(this, view.findViewById(R.id.tvBadge));

        adapter = new AssignmentAdapter(a -> {
            if (a.getId() == null || !isAdded() || getParentFragmentManager().isStateSaved()) return;
            Fragment target = a.isQuiz()
                    ? QuizLobbyFragment.newInstance(a.getId())
                    : AssignmentDetailFragment.newInstance(a.getId());
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, target)
                    .addToBackStack(null)
                    .commit();
        });
        RecyclerView rv = view.findViewById(R.id.rvAssignments);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        modeEssay = text(view, R.id.modeEssay);
        modeQuiz = text(view, R.id.modeQuiz);
        modeEssay.setOnClickListener(v -> switchMode(false));
        modeQuiz.setOnClickListener(v -> switchMode(true));

        tabViews = new TextView[]{
                text(view, R.id.tabAll), text(view, R.id.tabPending),
                text(view, R.id.tabSubmitted), text(view, R.id.tabOverdue)};
        for (int i = 0; i < tabViews.length; i++) {
            final int index = i;
            tabViews[i].setOnClickListener(v -> selectTab(index));
        }
        btnSort = text(view, R.id.btnSort);
        btnSort.setText(sortLabelOf(sortMode) + " ▾");
        btnSort.setOnClickListener(v -> showSortDialog());
        styleMode();
        selectTab(TAB_ALL);

        loadAssignments();
        loadTeachers();
        return view;
    }
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(ARG_QUIZ_MODE, quizMode);
        outState.putString(ARG_SORT, sortMode);
    }
    private void switchMode(boolean toQuiz) {
        if (quizMode == toQuiz) return;
        quizMode = toQuiz;
        if (getArguments() != null) {
            getArguments().putBoolean(ARG_QUIZ_MODE, toQuiz);
        }
        styleMode();
        all.clear();
        if (adapter != null) adapter.submit(Collections.emptyList());
        loadAssignments();
    }

    // ===================== Gọi API =====================

    private void loadAssignments() {
        View view = getView();
        if (view != null) {
            view.findViewById(R.id.progressLoading).setVisibility(View.VISIBLE);
            view.findViewById(R.id.tvEmpty).setVisibility(View.GONE);
        }
        if (assignmentsCall != null) assignmentsCall.cancel();
        String type = quizMode ? "QUIZ" : "ESSAY";
        assignmentsCall = ApiClient.get(requireContext()).getMyAssignments(null, null, type, sortMode);
        assignmentsCall.enqueue(new Callback<ApiResponse<List<AssignmentItem>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<AssignmentItem>>> call,
                                           Response<ApiResponse<List<AssignmentItem>>> res) {
                        View v = getView();
                        if (!isAdded() || v == null) return;
                        v.findViewById(R.id.progressLoading).setVisibility(View.GONE);

                        if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                            all.clear();
                            all.addAll(res.body().getData());
                            updateBanner();
                            applyFilter();
                        } else {
                            Toast.makeText(requireContext(),
                                    ApiErrors.messageOf(res, "Không tải được danh sách bài tập"),
                                    Toast.LENGTH_SHORT).show();
                            showEmpty("Không tải được danh sách bài tập");
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<AssignmentItem>>> call, Throwable t) {
                        View v = getView();
                        if (!isAdded() || v == null) return;
                        v.findViewById(R.id.progressLoading).setVisibility(View.GONE);
                        Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
                        showEmpty(ApiErrors.NETWORK_ERROR);
                    }
                });
    }

    /** Lấy tên giảng viên theo lớp. Lỗi thì thôi, thẻ vẫn hiện, chỉ thiếu tên giảng viên. */
    private void loadTeachers() {
        if (coursesCall != null) coursesCall.cancel();
        coursesCall = ApiClient.get(requireContext()).getMyCourses();
        coursesCall.enqueue(new Callback<ApiResponse<List<CourseItem>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<CourseItem>>> call,
                                           Response<ApiResponse<List<CourseItem>>> res) {
                        if (!isAdded() || adapter == null) return;
                        if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                            Map<Long, String> map = new HashMap<>();
                            for (CourseItem c : res.body().getData()) {
                                if (c.getId() != null) map.put(c.getId(), c.getTeacherName());
                            }
                            adapter.setTeachers(map);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<CourseItem>>> call, Throwable t) { }
                });
    }

    // ===================== Sắp xếp, lọc, hiển thị =====================

    private void showSortDialog() {
        if (!isAdded()) return;
        int checked = 0;
        for (int i = 0; i < SORT_VALUES.length; i++) {
            if (SORT_VALUES[i].equals(sortMode)) {
                checked = i;
                break;
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Sắp xếp bài tập")
                .setSingleChoiceItems(SORT_LABELS, checked, (dialog, which) -> {
                    sortMode = SORT_VALUES[which];
                    if (btnSort != null) {
                        btnSort.setText(SORT_LABELS[which] + " ▾");
                    }
                    dialog.dismiss();
                    loadAssignments();
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private static String sortLabelOf(String value) {
        for (int i = 0; i < SORT_VALUES.length; i++) {
            if (SORT_VALUES[i].equals(value)) return SORT_LABELS[i];
        }
        return SORT_LABELS[0];
    }

    private void styleMode() {
        if (modeEssay == null || modeQuiz == null || tabViews == null) return;
        styleModePill(modeEssay, !quizMode);
        styleModePill(modeQuiz, quizMode);
        tabViews[TAB_PENDING].setText(quizMode ? "Chưa làm" : "Chưa nộp");
        tabViews[TAB_SUBMITTED].setText(quizMode ? "Đã làm" : "Đã nộp");
    }

    private void styleModePill(TextView pill, boolean active) {
        if (active) {
            pill.setBackgroundResource(R.drawable.bg_round_12);
            pill.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
            pill.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        } else {
            pill.setBackground(null);
            pill.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
        }
    }

    private void selectTab(int index) {
        tab = index;
        for (int i = 0; i < tabViews.length; i++) {
            boolean on = i == index;
            tabViews[i].setBackgroundResource(on ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
            tabViews[i].setTextColor(on ? 0xFFFFFFFF : 0xFF6C4CDC);
        }
        applyFilter();
    }

    private void applyFilter() {
        View view = getView();
        if (view == null) return;

        List<AssignmentItem> shown = new ArrayList<>();
        for (AssignmentItem a : all) {
            if (quizMode != a.isQuiz()) continue;
            boolean keep;
            if (quizMode) {
                String qs = a.getQuizStatus() == null ? "NOT_STARTED" : a.getQuizStatus();
                switch (tab) {
                    case TAB_PENDING: keep = "NOT_STARTED".equals(qs) || "IN_PROGRESS".equals(qs); break;
                    case TAB_SUBMITTED: keep = "SUBMITTED".equals(qs); break;
                    case TAB_OVERDUE: keep = "MISSED".equals(qs); break;
                    default: keep = true;
                }
            } else {
                switch (tab) {
                    case TAB_PENDING: keep = a.isPending(); break;
                    case TAB_SUBMITTED: keep = a.isSubmitted() || a.isGraded(); break;
                    case TAB_OVERDUE: keep = a.isOverdue() || a.isStatusClosed(); break;
                    default: keep = true;
                }
            }
            if (keep) shown.add(a);
        }

        adapter.submit(shown);
        text(view, R.id.tvCount).setText(shown.size() + (quizMode ? " bài quiz" : " bài tập"));

        if (shown.isEmpty()) {
            showEmpty(quizMode
                    ? "Chưa có bài kiểm tra Quiz ở mục này"
                    : (all.isEmpty() ? "Chưa có bài tập nào" : "Không có bài tập ở mục này"));
        } else {
            view.findViewById(R.id.tvEmpty).setVisibility(View.GONE);
        }
    }

    private void updateBanner() {
        View view = getView();
        if (view == null) return;
        int pending = 0;
        for (AssignmentItem a : all) {
            if (quizMode && a.isQuiz()) {
                String qs = a.getQuizStatus() == null ? "NOT_STARTED" : a.getQuizStatus();
                if ("NOT_STARTED".equals(qs) || "IN_PROGRESS".equals(qs)) pending++;
            } else if (!quizMode && !a.isQuiz() && a.isPending()) {
                pending++;
            }
        }
        String noun = quizMode ? "bài Quiz" : "bài tập";
        text(view, R.id.tvBanner).setText(pending > 0
                ? "Bạn còn " + pending + " " + noun + " cần hoàn thành."
                : "Bạn đã hoàn thành hết " + noun + "!");
    }

    @Override
    public void onDestroyView() {
        if (badgeCall != null) { badgeCall.cancel(); badgeCall = null; }
        if (assignmentsCall != null) { assignmentsCall.cancel(); assignmentsCall = null; }
        if (coursesCall != null) { coursesCall.cancel(); coursesCall = null; }
        tabViews = null;
        modeEssay = null;
        modeQuiz = null;
        btnSort = null;
        adapter = null;
        super.onDestroyView();
    }

    private void showEmpty(String message) {
        View view = getView();
        if (view == null) return;
        TextView empty = text(view, R.id.tvEmpty);
        empty.setText(message);
        empty.setVisibility(View.VISIBLE);
    }

    private TextView text(View root, int id) {
        return root.findViewById(id);
    }

    /** Đẩy header xuống đúng bằng chiều cao thanh trạng thái (giống Trang chủ). */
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
}