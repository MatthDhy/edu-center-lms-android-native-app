package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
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
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
import com.example.celehub.Util.UiStateHelper;

/** Tab Bài tập của học viên: tìm kiếm cục bộ, lọc theo lớp & trạng thái, nhóm mốc thời gian khi sort mặc định. */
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
    @Nullable private Long selectedCourseId = null;
    private String searchQuery = "";

    private AssignmentAdapter adapter;
    private TextView[] tabViews;
    private TextView modeEssay, modeQuiz, btnSort;
    private SwipeRefreshLayout swipeRefresh;
    private View viewSkeleton, viewEmptyState, hsCourseFilter;
    private LinearLayout llCourseFilter;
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

        swipeRefresh = view.findViewById(R.id.swipeRefreshAssignments);
        viewSkeleton = view.findViewById(R.id.viewSkeleton);
        viewEmptyState = view.findViewById(R.id.viewEmptyState);
        hsCourseFilter = view.findViewById(R.id.hsCourseFilter);
        llCourseFilter = view.findViewById(R.id.llCourseFilter);

        swipeRefresh.setColorSchemeResources(R.color.color_primary);
        swipeRefresh.setOnRefreshListener(this::loadAssignments);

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

        EditText etSearch = view.findViewById(R.id.etSearch);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                searchQuery = s == null ? "" : s.toString();
                applyFilter();
            }
        });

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
        selectedCourseId = null;
        if (getArguments() != null) {
            getArguments().putBoolean(ARG_QUIZ_MODE, toQuiz);
        }
        styleMode();
        all.clear();
        if (adapter != null) adapter.submit(Collections.emptyList(), false);
        loadAssignments();
    }

    private void loadAssignments() {
        if (all.isEmpty()) {
            UiStateHelper.showSkeleton(viewSkeleton, true);
        }
        UiStateHelper.hideEmpty(viewEmptyState);
        if (assignmentsCall != null) assignmentsCall.cancel();
        String type = quizMode ? "QUIZ" : "ESSAY";
        assignmentsCall = ApiClient.get(requireContext()).getMyAssignments(null, null, type, sortMode);
        assignmentsCall.enqueue(new Callback<ApiResponse<List<AssignmentItem>>>() {
            @Override
            public void onResponse(Call<ApiResponse<List<AssignmentItem>>> call,
                                   Response<ApiResponse<List<AssignmentItem>>> res) {
                View v = getView();
                if (call.isCanceled() || !isAdded() || v == null) return;
                UiStateHelper.showSkeleton(viewSkeleton, false);
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);

                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    all.clear();
                    all.addAll(res.body().getData());
                    buildCourseFilterChips();
                    updateBanner();
                    applyFilter();
                } else {
                    String msg = ApiErrors.messageOf(res, "Không tải được danh sách bài tập");
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                    if (all.isEmpty()) {
                        UiStateHelper.showEmpty(viewEmptyState, msg, null, R.drawable.ic_description, AssignmentsFragment.this::loadAssignments);
                    }
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<AssignmentItem>>> call, Throwable t) {
                View v = getView();
                if (call.isCanceled() || !isAdded() || v == null) return;
                UiStateHelper.showSkeleton(viewSkeleton, false);
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
                if (all.isEmpty()) {
                    UiStateHelper.showEmpty(viewEmptyState, "Không có kết nối mạng",
                            ApiErrors.NETWORK_ERROR, R.drawable.ic_description, AssignmentsFragment.this::loadAssignments);
                }
            }
        });
    }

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

    private void buildCourseFilterChips() {
        if (llCourseFilter == null || hsCourseFilter == null) return;
        Map<Long, String> coursesMap = new LinkedHashMap<>();
        for (AssignmentItem a : all) {
            if (a.getCourseId() != null && a.getCourseName() != null && !a.getCourseName().trim().isEmpty()) {
                coursesMap.putIfAbsent(a.getCourseId(), a.getCourseName().trim());
            }
        }
        llCourseFilter.removeAllViews();
        if (coursesMap.size() <= 1) {
            hsCourseFilter.setVisibility(View.GONE);
            selectedCourseId = null;
            return;
        }
        hsCourseFilter.setVisibility(View.VISIBLE);
        if (selectedCourseId != null && !coursesMap.containsKey(selectedCourseId)) {
            selectedCourseId = null;
        }

        addCourseChip(null, getString(R.string.assign_filter_all_courses));
        for (Map.Entry<Long, String> entry : coursesMap.entrySet()) {
            addCourseChip(entry.getKey(), entry.getValue());
        }
    }

    private void addCourseChip(@Nullable Long cid, String label) {
        TextView chip = new TextView(requireContext());
        float d = getResources().getDisplayMetrics().density;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (llCourseFilter.getChildCount() > 0) lp.setMarginStart(Math.round(8 * d));
        chip.setLayoutParams(lp);
        chip.setText(label);
        chip.setTextSize(12f);
        chip.setMinHeight(Math.round(36 * d));
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setPadding(Math.round(12 * d), Math.round(6 * d), Math.round(12 * d), Math.round(6 * d));
        boolean active = (cid == null && selectedCourseId == null) || (cid != null && cid.equals(selectedCourseId));
        chip.setBackgroundResource(active ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chip.setTextColor(active ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_primary));
        chip.setOnClickListener(v -> {
            selectedCourseId = cid;
            buildCourseFilterChips();
            applyFilter();
        });
        llCourseFilter.addView(chip);
    }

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
            tabViews[i].setTextColor(on ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_primary));
        }
        applyFilter();
    }

    private void applyFilter() {
        View view = getView();
        if (view == null || adapter == null) return;

        String q = normalize(searchQuery);
        List<AssignmentItem> shown = new ArrayList<>();
        for (AssignmentItem a : all) {
            if (quizMode != a.isQuiz()) continue;
            if (selectedCourseId != null && !selectedCourseId.equals(a.getCourseId())) continue;
            if (!q.isEmpty()
                    && !normalize(a.getTitle()).contains(q)
                    && !normalize(a.getCourseName()).contains(q)) {
                continue;
            }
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

        // Nhóm theo mốc thời gian khi ở sort mặc định deadline_asc; giữ phẳng khi sort created_*
        boolean groupByTimeline = "deadline_asc".equals(sortMode);
        adapter.submit(shown, groupByTimeline);
        text(view, R.id.tvCount).setText(shown.size() + (quizMode ? " bài quiz" : " bài tập"));

        if (shown.isEmpty()) {
            String msg = quizMode
                    ? "Chưa có bài kiểm tra Quiz ở mục này"
                    : (all.isEmpty() ? "Chưa có bài tập nào" : "Không tìm thấy bài tập phù hợp");
            UiStateHelper.showEmpty(viewEmptyState, msg, null,
                    quizMode ? R.drawable.ic_home_quiz : R.drawable.ic_description, null);
        } else {
            UiStateHelper.hideEmpty(viewEmptyState);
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
        swipeRefresh = null;
        viewSkeleton = null;
        viewEmptyState = null;
        hsCourseFilter = null;
        llCourseFilter = null;
        adapter = null;
        super.onDestroyView();
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase().trim();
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
}
