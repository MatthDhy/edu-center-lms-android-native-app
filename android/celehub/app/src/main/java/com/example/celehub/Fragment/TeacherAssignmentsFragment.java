package com.example.celehub.Fragment;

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
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Adapter.AssignmentAdapter;
import com.example.celehub.Adapter.SubmissionAdapter;
import com.example.celehub.Data.TeacherAssignmentsViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.AssignmentItem;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.GradeRow;
import com.example.celehub.Model.SubmissionItem;
import com.example.celehub.Model.SubmissionsOverview;
import com.example.celehub.Model.TeacherTaskItem;
import com.example.celehub.Model.UnreadCountResponse;
import com.example.celehub.R;
import com.example.celehub.Util.NotificationBadge;

/** Tab Bài tập của giảng viên: Chờ chấm, Đã chấm và Quản lý, theo từng lớp. */
public class TeacherAssignmentsFragment extends Fragment {

    private static final int TAB_PENDING = 0;
    private static final int TAB_GRADED = 1;
    private static final int TAB_MANAGE = 2;

    private final List<CourseItem> courses = new ArrayList<>();
    private final List<AssignmentItem> assignments = new ArrayList<>();
    private final List<GradeRow> rows = new ArrayList<>();      // mọi bài nộp của lớp đang chọn
    private final List<Call<?>> activeCalls = new ArrayList<>();
    private List<GradeRow> shown = new ArrayList<>();           // bài nộp đang hiện trên tab

    private TeacherAssignmentsViewModel viewModel;
    private int selected = -1;
    private int requestId = 0;          // bỏ qua kết quả của lớp đã chọn trước đó
    private int tab = TAB_PENDING;
    private boolean assignmentsReady;
    private boolean rowsReady;

    private AssignmentAdapter assignmentAdapter;
    private SubmissionAdapter submissionAdapter;
    private TextView[] tabViews;
    private Call<ApiResponse<UnreadCountResponse>> badgeCall;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_teacher_assignments, container, false);

        viewModel = new ViewModelProvider(requireActivity()).get(TeacherAssignmentsViewModel.class);
        tab = viewModel.getLastTab();

        applyStatusBarInset(view.findViewById(R.id.headerContainer));
        NotificationBadge.bindBell(this, view);
        badgeCall = NotificationBadge.refreshBadge(this, view.findViewById(R.id.tvBadge));

        // Tab Quản lý: danh sách bài đã giao
        assignmentAdapter = new AssignmentAdapter(true, a ->
                getParentFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragmentContainer, TeacherAssignmentDetailFragment.newInstance(a.getId()))
                        .addToBackStack(null)
                        .commit());
        RecyclerView rvAssignments = view.findViewById(R.id.rvAssignments);
        rvAssignments.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvAssignments.setAdapter(assignmentAdapter);

        // Tab Chờ chấm / Đã chấm: danh sách bài nộp
        submissionAdapter = new SubmissionAdapter((position, row) -> openGrade(position));
        RecyclerView rvSubmissions = view.findViewById(R.id.rvSubmissions);
        rvSubmissions.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvSubmissions.setAdapter(submissionAdapter);

        tabViews = new TextView[]{
                text(view, R.id.tabPending), text(view, R.id.tabGraded), text(view, R.id.tabManage)};
        for (int i = 0; i < tabViews.length; i++) {
            final int index = i;
            tabViews[i].setOnClickListener(v -> selectTab(index));
        }
        styleTabs();

        view.findViewById(R.id.boxClass).setOnClickListener(v -> showCoursePicker());
        view.findViewById(R.id.btnCreate).setOnClickListener(v -> openCreate());

        applyTab();
        loadCourses();
        return view;
    }

    // ===================== Gọi API =====================

    private void loadCourses() {
        Call<ApiResponse<List<CourseItem>>> call = ApiClient.get(requireContext()).getMyCourses();
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<CourseItem>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<CourseItem>>> call,
                                           Response<ApiResponse<List<CourseItem>>> res) {
                        activeCalls.remove(call);
                        View v = getView();
                        if (call.isCanceled() || !isAdded() || v == null) return;

                        if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                            courses.clear();
                            courses.addAll(res.body().getData());
                            if (courses.isEmpty()) {
                                assignmentsReady = true;
                                rowsReady = true;
                                applyTab();
                                return;
                            }
                            selected = indexOfCourse(viewModel.getLastCourseId());
                            bindSelected();
                            loadClassData();
                        } else {
                            assignmentsReady = true;
                            rowsReady = true;
                            applyTab();
                            Toast.makeText(requireContext(),
                                    ApiErrors.messageOf(res, "Không tải được danh sách lớp"),
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<CourseItem>>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded() || getView() == null) return;
                        assignmentsReady = true;
                        rowsReady = true;
                        applyTab();
                        Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
                    }
                });
    }

    /** Tải nhiệm vụ của lớp qua GET /api/teacher/tasks, chỉ tải bài nộp cho bài có chấm điểm và đã có người nộp. */
    private void loadClassData() {
        if (selected < 0) return;
        Long courseId = courses.get(selected).getId();
        if (courseId == null) return;

        final int myRequest = ++requestId;
        assignmentsReady = false;
        rowsReady = false;
        assignments.clear();
        rows.clear();
        assignmentAdapter.submit(new ArrayList<>());
        applyTab();

        Call<ApiResponse<List<TeacherTaskItem>>> call = ApiClient.get(requireContext()).getTeacherTasks(courseId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<TeacherTaskItem>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<TeacherTaskItem>>> call,
                                           Response<ApiResponse<List<TeacherTaskItem>>> res) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded() || getView() == null || myRequest != requestId) return;

                        if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                            for (TeacherTaskItem task : res.body().getData()) {
                                if (task.isEssay()) {
                                    assignments.add(AssignmentItem.fromTeacherTask(task));
                                }
                            }
                            Collections.sort(assignments, TeacherAssignmentsFragment::compareAssignments);
                            assignmentAdapter.submit(assignments);
                            assignmentsReady = true;
                            fetchSubmissions(myRequest);
                        } else {
                            assignmentsReady = true;
                            rowsReady = true;
                            Toast.makeText(requireContext(),
                                    ApiErrors.messageOf(res, "Không tải được bài tập"),
                                    Toast.LENGTH_SHORT).show();
                        }
                        applyTab();
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<TeacherTaskItem>>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded() || getView() == null || myRequest != requestId) return;
                        assignmentsReady = true;
                        rowsReady = true;
                        applyTab();
                        Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
                    }
                });
    }

    /** Chỉ gọi /submissions cho các bài tự luận CÓ chấm điểm (graded=true) và đã có người nộp. */
    private void fetchSubmissions(final int myRequest) {
        List<AssignmentItem> withSubmissions = new ArrayList<>();
        for (AssignmentItem a : assignments) {
            long submitted = a.getSubmittedCount() == null ? 0 : a.getSubmittedCount();
            if (a.isGradedAssignment() && submitted > 0 && a.getId() != null) {
                withSubmissions.add(a);
            }
        }
        if (withSubmissions.isEmpty()) {
            rowsReady = true;
            applyTab();
            return;
        }

        final int[] remaining = {withSubmissions.size()};
        for (final AssignmentItem a : withSubmissions) {
            Call<ApiResponse<SubmissionsOverview>> call = ApiClient.get(requireContext()).getSubmissions(a.getId());
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<SubmissionsOverview>>() {
                        @Override
                        public void onResponse(Call<ApiResponse<SubmissionsOverview>> call,
                                               Response<ApiResponse<SubmissionsOverview>> res) {
                            activeCalls.remove(call);
                            if (call.isCanceled() || !isAdded() || myRequest != requestId) return;
                            if (res.isSuccessful() && res.body() != null && res.body().getData() != null
                                    && res.body().getData().getSubmitted() != null) {
                                AssignmentItem serverA = res.body().getData().getAssignment();
                                boolean gradedAssignment = serverA != null ? serverA.isGradedAssignment() : a.isGradedAssignment();
                                double maxScore = serverA != null ? serverA.getMaxScoreOrDefault() : a.getMaxScoreOrDefault();
                                for (SubmissionItem s : res.body().getData().getSubmitted()) {
                                    rows.add(new GradeRow(s, a.getId(), a.getTitle(), a.getCourseName(),
                                            maxScore, gradedAssignment));
                                }
                            }
                            finishOne(myRequest, remaining);
                        }

                        @Override
                        public void onFailure(Call<ApiResponse<SubmissionsOverview>> call, Throwable t) {
                            activeCalls.remove(call);
                            if (call.isCanceled() || !isAdded() || myRequest != requestId) return;
                            finishOne(myRequest, remaining);
                        }
                    });
        }
    }

    private void finishOne(int myRequest, int[] remaining) {
        if (myRequest != requestId) return;
        remaining[0]--;
        if (remaining[0] == 0) {
            rowsReady = true;
            applyTab();
        }
    }

    // ===================== Tab và hiển thị =====================

    private void selectTab(int index) {
        tab = index;
        viewModel.setLastTab(index);
        styleTabs();
        applyTab();
    }

    private void styleTabs() {
        for (int i = 0; i < tabViews.length; i++) {
            boolean on = i == tab;
            if (on) {
                tabViews[i].setBackgroundResource(R.drawable.bg_round_12);
                tabViews[i].setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
                tabViews[i].setTextColor(ContextCompat.getColor(requireContext(), R.color.color_primary));
            } else {
                tabViews[i].setBackground(null);
                tabViews[i].setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
            }
        }
    }

    /** Cập nhật mọi thứ trên màn hình theo tab, lớp và trạng thái tải hiện tại. */
    private void applyTab() {
        View v = getView();
        if (v == null) return;

        boolean manage = tab == TAB_MANAGE;
        boolean ready = manage ? assignmentsReady : rowsReady;
        boolean hasCourses = !courses.isEmpty();

        v.findViewById(R.id.rvAssignments).setVisibility(manage ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.rvSubmissions).setVisibility(manage ? View.GONE : View.VISIBLE);
        v.findViewById(R.id.btnCreate).setVisibility(manage && hasCourses ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.progressLoading).setVisibility(ready ? View.GONE : View.VISIBLE);

        TextView title = text(v, R.id.tvListTitle);
        TextView count = text(v, R.id.tvCount);
        TextView empty = text(v, R.id.tvEmpty);
        empty.setVisibility(View.GONE);

        if (manage) {
            title.setText("Bài tập đã giao");
            count.setText(ready ? assignments.size() + " bài tập" : "");
            if (ready && assignments.isEmpty()) {
                showEmpty(hasCourses ? "Lớp này chưa có bài tập nào" : "Bạn chưa phụ trách lớp nào");
            }
            return;
        }

        // Chờ chấm và Đã chấm dùng chung danh sách bài nộp của bài có chấm điểm
        boolean wantGraded = tab == TAB_GRADED;
        List<GradeRow> list = new ArrayList<>();
        for (GradeRow r : rows) {
            if (r.isGradedAssignment() && r.isGraded() == wantGraded) {
                list.add(r);
            }
        }
        Collections.sort(list, (x, y) -> wantGraded
                ? nz(y.getSubmission().getGradedAt()).compareTo(nz(x.getSubmission().getGradedAt()))   // chấm gần nhất trước
                : nz(x.getSubmission().getSubmittedAt()).compareTo(nz(y.getSubmission().getSubmittedAt()))); // nộp sớm nhất trước
        shown = list;
        submissionAdapter.submit(list);

        title.setText(wantGraded ? "Bài đã chấm" : "Bài đang chờ chấm");
        count.setText(ready ? list.size() + " bài" : "");
        if (ready && list.isEmpty()) {
            showEmpty(!hasCourses ? "Bạn chưa phụ trách lớp nào"
                    : wantGraded ? "Chưa có bài nào được chấm" : "Không có bài nào đang chờ chấm");
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /** Bài đang mở lên trước (hạn gần nhất trước), bài đã đóng xuống sau (mới nhất trước). */
    private static int compareAssignments(AssignmentItem x, AssignmentItem y) {
        boolean cx = x.isClosed();
        boolean cy = y.isClosed();
        if (cx != cy) return cx ? 1 : -1;
        String dx = nz(x.getDeadline());
        String dy = nz(y.getDeadline());
        return cx ? dy.compareTo(dx) : dx.compareTo(dy);
    }

    // ===================== Chọn lớp, mở màn khác =====================

    private void showCoursePicker() {
        if (courses.isEmpty()) return;
        String[] names = new String[courses.size()];
        for (int i = 0; i < names.length; i++) names[i] = courses.get(i).getCourseName();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chọn lớp học")
                .setSingleChoiceItems(names, selected, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == selected) return;
                    selected = which;
                    Long chosenId = courses.get(which).getId();
                    viewModel.setLastCourseId(chosenId == null ? -1L : chosenId);
                    bindSelected();
                    loadClassData();
                })
                .show();
    }

    private void bindSelected() {
        View view = getView();
        if (view == null || selected < 0) return;
        text(view, R.id.tvClassName).setText(courses.get(selected).getCourseName());
    }
    private int indexOfCourse(long id){
        for(int i = 0; i < courses.size(); i++){
            Long courseId = courses.get(i).getId();
            if (courseId != null && courseId == id) return i;
        }
        return 0;
    }

    /** Mở màn Chấm bài với danh sách đang hiện, bắt đầu từ bài được bấm (qua ViewModel). */
    private void openGrade(int position) {
        if (position < 0 || position >= shown.size()) return;
        GradeRow target = shown.get(position);
        viewModel.setGradeQueue(shown);
        long assignmentId = target.getAssignmentId() != null ? target.getAssignmentId() : -1L;
        long submissionId = target.getSubmission() != null && target.getSubmission().getId() != null
                ? target.getSubmission().getId() : -1L;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer,
                        GradeSubmissionFragment.newInstance(assignmentId, submissionId, position, tab == TAB_PENDING))
                .addToBackStack(null)
                .commit();
    }

    private void openCreate() {
        if (courses.isEmpty() || selected < 0) {
            Toast.makeText(requireContext(), "Bạn chưa có lớp nào để giao bài", Toast.LENGTH_SHORT).show();
            return;
        }
        long[] ids = new long[courses.size()];
        String[] names = new String[courses.size()];
        for (int i = 0; i < ids.length; i++) {
            Long id = courses.get(i).getId();
            ids[i] = id == null ? -1 : id;
            names[i] = courses.get(i).getCourseName();
        }
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, CreateAssignmentFragment.newInstance(ids, names, selected))
                .addToBackStack(null)
                .commit();
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) {
            c.cancel();
        }
        activeCalls.clear();
        if (badgeCall != null) {
            badgeCall.cancel();
            badgeCall = null;
        }
        tabViews = null;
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