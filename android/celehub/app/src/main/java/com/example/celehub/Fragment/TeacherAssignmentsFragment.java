package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Adapter.AssignmentAdapter;
import com.example.celehub.Adapter.SubmissionAdapter;
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Data.TeacherAssignmentsViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.AssignmentItem;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.GradeRow;
import com.example.celehub.Model.QuizBankItemDto;
import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizResultsDto;
import com.example.celehub.Model.SaveToBankRequest;
import com.example.celehub.Model.SubmissionItem;
import com.example.celehub.Model.SubmissionsOverview;
import com.example.celehub.Model.TeacherTaskItem;
import com.example.celehub.Model.UnreadCountResponse;
import com.example.celehub.Model.UpdateQuizDeadlineRequest;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.NotificationBadge;
import com.example.celehub.Util.StatusChip;
import com.example.celehub.Util.UiStateHelper;

/** Tab Bài tập của giảng viên: Chờ chấm, Đã chấm và Quản lý (Bài tập & Quiz), theo từng lớp. */
public class TeacherAssignmentsFragment extends Fragment {

    private static final String ARG_OPEN_QUIZ_MANAGE = "open_quiz_manage";
    private static final String[] SORT_VALUES = {"deadline_asc", "created_desc", "pending_desc"};
    private static final String[] SORT_LABELS = {"Hạn nộp gần nhất", "Mới giao nhất", "Nhiều bài chờ chấm"};
    private static final int TAB_PENDING = 0;
    private static final int TAB_GRADED = 1;
    private static final int TAB_MANAGE = 2;

    private final List<CourseItem> courses = new ArrayList<>();
    private final List<AssignmentItem> assignments = new ArrayList<>();
    private final List<QuizDto> quizzes = new ArrayList<>();
    private final List<GradeRow> rows = new ArrayList<>();      // mọi bài nộp của lớp đang chọn
    private final List<Call<?>> activeCalls = new ArrayList<>();
    private List<GradeRow> shown = new ArrayList<>();           // bài nộp đang hiện trên tab

    private TeacherAssignmentsViewModel viewModel;
    private QuizFlowViewModel quizFlowVm;
    private int selected = -1;
    private int requestId = 0;          // bỏ qua kết quả của lớp đã chọn trước đó
    private int tab = TAB_PENDING;
    private boolean manageQuizMode;
    private String sortMode = "deadline_asc";
    private boolean assignmentsReady;
    private boolean quizzesReady;
    private boolean rowsReady;

    private AssignmentAdapter assignmentAdapter;
    private TeacherQuizAdapter quizAdapter;
    private SubmissionAdapter submissionAdapter;
    private TextView[] tabViews;
    private TextView chipManageEssay, chipManageQuiz, btnSort;
    private SwipeRefreshLayout swipeRefresh;
    private View viewEmptyState;
    private Call<ApiResponse<UnreadCountResponse>> badgeCall;

    public static TeacherAssignmentsFragment newInstance(boolean openQuizManage) {
        TeacherAssignmentsFragment f = new TeacherAssignmentsFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_OPEN_QUIZ_MANAGE, openQuizManage);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_teacher_assignments, container, false);

        viewModel = new ViewModelProvider(requireActivity()).get(TeacherAssignmentsViewModel.class);
        quizFlowVm = new ViewModelProvider(requireActivity()).get(QuizFlowViewModel.class);
        if (getArguments() != null && getArguments().getBoolean(ARG_OPEN_QUIZ_MANAGE, false)) {
            tab = TAB_MANAGE;
            manageQuizMode = true;
            viewModel.setLastTab(TAB_MANAGE);
        } else {
            tab = viewModel.getLastTab();
        }

        applyStatusBarInset(view.findViewById(R.id.headerContainer));
        NotificationBadge.bindBell(this, view);
        badgeCall = NotificationBadge.refreshBadge(this, view.findViewById(R.id.tvBadge));

        // Tab Quản lý: danh sách bài đã giao
        assignmentAdapter = new AssignmentAdapter(true, a -> {
            if (a.getId() != null) {
                openChildFragment(TeacherAssignmentDetailFragment.newInstance(a.getId()));
            }
        });
        RecyclerView rvAssignments = view.findViewById(R.id.rvAssignments);
        rvAssignments.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvAssignments.setAdapter(assignmentAdapter);

        quizAdapter = new TeacherQuizAdapter(this::onQuizCardClick, this::onQuizMenuClick);
        RecyclerView rvQuizzes = view.findViewById(R.id.rvQuizzes);
        rvQuizzes.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvQuizzes.setAdapter(quizAdapter);

        // Tab Chờ chấm / Đã chấm: danh sách bài nộp
        submissionAdapter = new SubmissionAdapter((position, row) -> openGrade(position));
        RecyclerView rvSubmissions = view.findViewById(R.id.rvSubmissions);
        rvSubmissions.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvSubmissions.setAdapter(submissionAdapter);

        chipManageEssay = text(view, R.id.chipManageEssay);
        chipManageQuiz = text(view, R.id.chipManageQuiz);
        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        viewEmptyState = view.findViewById(R.id.viewEmptyState);
        if (swipeRefresh != null) {
            swipeRefresh.setColorSchemeResources(R.color.color_primary);
            swipeRefresh.setOnRefreshListener(() -> {
                if (courses.isEmpty()) loadCourses();
                else loadClassData();
            });
        }
        chipManageEssay.setOnClickListener(v -> { manageQuizMode = false; styleManageChips(); applyTab(); });
        chipManageQuiz.setOnClickListener(v -> { manageQuizMode = true; styleManageChips(); applyTab(); });
        btnSort = text(view, R.id.btnSort);
        btnSort.setText(sortLabelOf(sortMode) + " ▾");
        btnSort.setOnClickListener(v -> showSortDialog());
        view.findViewById(R.id.btnQuizBank).setOnClickListener(v -> openQuizBank());

        tabViews = new TextView[]{
                text(view, R.id.tabPending), text(view, R.id.tabGraded), text(view, R.id.tabManage)};
        for (int i = 0; i < tabViews.length; i++) {
            final int index = i;
            tabViews[i].setOnClickListener(v -> selectTab(index));
        }
        styleTabs();
        styleManageChips();

        view.findViewById(R.id.boxClass).setOnClickListener(v -> showCoursePicker());
        view.findViewById(R.id.btnCreate).setOnClickListener(v -> {
            if (tab == TAB_MANAGE && manageQuizMode) openCreateQuizSheet();
            else openCreate();
        });

        applyTab();
        loadCourses();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (quizFlowVm != null && quizFlowVm.consumeRefreshQuizList() && selected >= 0) {
            loadCourseQuizzes(requestId);
        }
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
        quizzesReady = false;
        rowsReady = false;
        assignments.clear();
        quizzes.clear();
        rows.clear();
        assignmentAdapter.submit(new ArrayList<>());
        quizAdapter.submit(new ArrayList<>());
        applyTab();
        loadCourseQuizzes(myRequest);

        Call<ApiResponse<List<TeacherTaskItem>>> call = ApiClient.get(requireContext()).getTeacherTasks(courseId, sortMode);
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

    private void loadCourseQuizzes(final int myRequest) {
        if (selected < 0 || selected >= courses.size()) return;
        Long courseId = courses.get(selected).getId();
        if (courseId == null) return;
        Call<ApiResponse<List<QuizDto>>> qCall = ApiClient.get(requireContext()).getCourseQuizzes(courseId);
        activeCalls.add(qCall);
        qCall.enqueue(new Callback<ApiResponse<List<QuizDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<QuizDto>>> call,
                                   @NonNull Response<ApiResponse<List<QuizDto>>> res) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null || myRequest != requestId) return;
                quizzes.clear();
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    quizzes.addAll(res.body().getData());
                }
                quizAdapter.submit(quizzes);
                quizzesReady = true;
                applyTab();
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<QuizDto>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null || myRequest != requestId) return;
                quizzesReady = true;
                applyTab();
            }
        });
    }

    private void styleManageChips() {
        if (chipManageEssay == null || chipManageQuiz == null) return;
        chipManageEssay.setBackgroundResource(!manageQuizMode ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chipManageEssay.setTextColor(!manageQuizMode ? 0xFFFFFFFF : ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
        chipManageQuiz.setBackgroundResource(manageQuizMode ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chipManageQuiz.setTextColor(manageQuizMode ? 0xFFFFFFFF : ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
    }

    /** Cập nhật mọi thứ trên màn hình theo tab, lớp và trạng thái tải hiện tại. */
    private void applyTab() {
        View v = getView();
        if (v == null) return;

        boolean manage = tab == TAB_MANAGE;
        boolean showQuiz = manage && manageQuizMode;
        boolean ready = manage ? (showQuiz ? quizzesReady : assignmentsReady) : rowsReady;
        boolean hasCourses = !courses.isEmpty();

        v.findViewById(R.id.llManageControls).setVisibility(manage && hasCourses ? View.VISIBLE : View.GONE);
        if (btnSort != null) {
            btnSort.setVisibility(manage && !showQuiz && hasCourses ? View.VISIBLE : View.GONE);
        }
        v.findViewById(R.id.rvAssignments).setVisibility(manage && !showQuiz ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.rvQuizzes).setVisibility(showQuiz ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.rvSubmissions).setVisibility(manage ? View.GONE : View.VISIBLE);
        MaterialButton btnCreate = v.findViewById(R.id.btnCreate);
        btnCreate.setVisibility(manage && hasCourses ? View.VISIBLE : View.GONE);
        btnCreate.setText(showQuiz ? "Tạo Quiz" : "Tạo bài tập");
        v.findViewById(R.id.progressLoading).setVisibility(ready ? View.GONE : View.VISIBLE);
        if (ready && swipeRefresh != null) {
            swipeRefresh.setRefreshing(false);
        }

        TextView title = text(v, R.id.tvListTitle);
        TextView count = text(v, R.id.tvCount);
        UiStateHelper.hideEmpty(viewEmptyState);

        if (manage) {
            if (showQuiz) {
                title.setText("Bài kiểm tra Quiz");
                count.setText(ready ? quizzes.size() + " đề quiz" : "");
                if (ready && quizzes.isEmpty()) {
                    showEmpty(hasCourses ? "Lớp này chưa có đề Quiz nào" : "Bạn chưa phụ trách lớp nào");
                }
            } else {
                title.setText("Bài tập đã giao");
                count.setText(ready ? assignments.size() + " bài tập" : "");
                if (ready && assignments.isEmpty()) {
                    showEmpty(hasCourses ? "Lớp này chưa có bài tập nào" : "Bạn chưa phụ trách lớp nào");
                }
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
                    if (btnSort != null) btnSort.setText(SORT_LABELS[which] + " ▾");
                    dialog.dismiss();
                    loadClassData();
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
        openChildFragment(GradeSubmissionFragment.newInstance(
                assignmentId, submissionId, position, tab == TAB_PENDING));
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
        openChildFragment(CreateAssignmentFragment.newInstance(ids, names, selected));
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
        chipManageEssay = null;
        chipManageQuiz = null;
        btnSort = null;
        swipeRefresh = null;
        viewEmptyState = null;
        assignmentAdapter = null;
        quizAdapter = null;
        submissionAdapter = null;
        super.onDestroyView();
    }

    private void openQuizBank() {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        Long cId = (selected >= 0 && selected < courses.size()) ? courses.get(selected).getId() : null;
        String cName = (selected >= 0 && selected < courses.size()) ? courses.get(selected).getCourseName() : null;
        openChildFragment(QuizBankFragment.newInstance(cId, cName));
    }

    private void openCreateQuizSheet() {
        if (!isAdded() || selected < 0 || selected >= courses.size()) return;
        CourseItem c = courses.get(selected);
        long cId = c.getId() != null ? c.getId() : 0L;
        String cName = c.getCourseName() != null ? c.getCourseName() : "";
        BottomSheetDialog d = new BottomSheetDialog(requireContext());
        android.widget.LinearLayout box = new android.widget.LinearLayout(requireContext());
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        TextView t = new TextView(requireContext());
        t.setText("Tạo đề Quiz mới");
        t.setTextSize(17f);
        t.setTextColor(0xFF18181B);
        t.setPadding(0, 0, 0, pad / 2);
        box.addView(t);

        String[] items = {
                "Soạn thủ công (3 dạng THPT)",
                "Nhập từ file (.xlsx, .tex, .docx)",
                "Chọn đề từ Kho Quiz"
        };
        for (int i = 0; i < items.length; i++) {
            final int choice = i;
            MaterialButton btn = new MaterialButton(requireContext());
            btn.setText(items[i]);
            btn.setAllCaps(false);
            btn.setCornerRadius(Math.round(12 * getResources().getDisplayMetrics().density));
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    choice == 0 ? 0xFF7E65DC : 0xFFEFEAFB));
            btn.setTextColor(choice == 0 ? 0xFFFFFFFF : 0xFF3B2A78);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(8 * getResources().getDisplayMetrics().density);
            btn.setOnClickListener(v -> {
                d.dismiss();
                if (choice == 0) openChildFragment(CreateEditQuizFragment.newInstance(cId, cName, 0L));
                else if (choice == 1) openChildFragment(QuizImportFragment.newInstance(cId, cName));
                else openChildFragment(QuizBankFragment.newInstance(cId, cName));
            });
            box.addView(btn, lp);
        }
        d.setContentView(box);
        d.show();
    }

    private void onQuizCardClick(QuizDto q) {
        if (q.getId() == null) return;
        if (q.isPublished()) {
            openChildFragment(QuizResultsFragment.newInstance(q.getId()));
        } else {
            openChildFragment(CreateEditQuizFragment.newInstance(
                    q.getCourseId() != null ? q.getCourseId() : 0L,
                    q.getCourseName() != null ? q.getCourseName() : "",
                    q.getId()));
        }
    }

    private void onQuizMenuClick(QuizDto q, View anchor) {
        if (!isAdded() || getView() == null || q.getId() == null) return;
        if (!q.isPublished()) {
            showQuizPopup(q, anchor, false);
            return;
        }
        Call<ApiResponse<QuizResultsDto>> call = ApiClient.get(requireContext()).getQuizResults(q.getId());
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<QuizResultsDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizResultsDto>> call,
                                   @NonNull Response<ApiResponse<QuizResultsDto>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                boolean hasAttempts = true;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    QuizResultsDto data = res.body().getData();
                    int attemptCount = 0;
                    if (data.getStudents() != null && !data.getStudents().isEmpty()) {
                        for (QuizResultsDto.StudentResultDto s : data.getStudents()) {
                            if (s.getStatus() != null && !"NOT_STARTED".equals(s.getStatus())) {
                                attemptCount++;
                            }
                        }
                    } else {
                        attemptCount = data.getSubmittedCount() + data.getInProgressCount();
                    }
                    hasAttempts = attemptCount > 0;
                }
                showQuizPopup(q, anchor, hasAttempts);
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizResultsDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                // Fail-safe: nếu lỗi mạng coi như đã có lượt làm để tránh sửa/xóa nhầm
                showQuizPopup(q, anchor, true);
            }
        });
    }

    private void showQuizPopup(QuizDto q, View anchor, boolean hasAttempts) {
        if (!isAdded() || getView() == null || q.getId() == null || !anchor.isAttachedToWindow()) return;
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        if (!q.isPublished()) {
            popup.getMenu().add(0, 1, 0, "Xem trước & đáp án");
            popup.getMenu().add(0, 2, 1, "Chỉnh sửa đề");
            popup.getMenu().add(0, 3, 2, "Xuất bản ngay");
            popup.getMenu().add(0, 5, 3, "Lưu vào Kho Quiz");
            popup.getMenu().add(0, 6, 4, "Xóa đề");
        } else {
            popup.getMenu().add(0, 4, 0, "Xem kết quả & thống kê");
            popup.getMenu().add(0, 1, 1, "Xem trước & đáp án");
            popup.getMenu().add(0, 7, 2, "Sửa hạn nộp");
            popup.getMenu().add(0, 2, 3, hasAttempts ? "Gia hạn / Sửa mô tả" : "Chỉnh sửa đề");
            popup.getMenu().add(0, 5, 4, "Lưu vào Kho Quiz");
            if (!hasAttempts) {
                popup.getMenu().add(0, 6, 5, "Xóa đề");
            }
        }

        long courseId = q.getCourseId() != null ? q.getCourseId() : 0L;
        String courseName = q.getCourseName() != null ? q.getCourseName() : "";

        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 1) openChildFragment(QuizPreviewFragment.newInstance(q.getId()));
            else if (id == 2) openChildFragment(CreateEditQuizFragment.newInstance(
                    courseId, courseName, q.getId(), hasAttempts));
            else if (id == 3) confirmPublishQuiz(q);
            else if (id == 4) openChildFragment(QuizResultsFragment.newInstance(q.getId()));
            else if (id == 5) showSaveToBankDialog(q);
            else if (id == 6) confirmDeleteQuiz(q);
            else if (id == 7) showEditQuizDeadlineDialog(q);
            return true;
        });
        popup.show();
    }

    private void showEditQuizDeadlineDialog(QuizDto q) {
        if (!isAdded() || q.getId() == null) return;
        java.util.TimeZone vnTz = java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
        java.util.Calendar cal = java.util.Calendar.getInstance(vnTz);
        Date parsed = HomeFormat.parse(q.getEndTime());
        if (parsed != null) cal.setTime(parsed);

        new android.app.DatePickerDialog(requireContext(), (dp, y, m, d) -> {
            cal.set(y, m, d);
            new android.app.TimePickerDialog(requireContext(), (tp, h, min) -> {
                cal.set(java.util.Calendar.HOUR_OF_DAY, h);
                cal.set(java.util.Calendar.MINUTE, min);
                cal.set(java.util.Calendar.SECOND, 0);
                java.text.SimpleDateFormat isoFmt = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
                isoFmt.setTimeZone(vnTz);
                String iso = isoFmt.format(cal.getTime());
                submitQuizDeadlineUpdate(q.getId(), iso);
            }, cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE), true).show();
        }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    private void submitQuizDeadlineUpdate(long quizId, @Nullable String endTimeIso) {
        Call<ApiResponse<QuizDto>> call = ApiClient.get(requireContext())
                .updateQuizDeadline(quizId, new UpdateQuizDeadlineRequest(endTimeIso));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<QuizDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                activeCalls.remove(call);
                if (!isAdded()) return;
                if (res.isSuccessful()) {
                    Toast.makeText(requireContext(), "Đã cập nhật hạn nộp Quiz", Toast.LENGTH_SHORT).show();
                    loadCourseQuizzes(requestId);
                } else {
                    Toast.makeText(requireContext(), ApiErrors.messageOf(res, "Không thể cập nhật hạn nộp"), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (!call.isCanceled() && isAdded()) Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmPublishQuiz(QuizDto q) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Xuất bản Quiz?")
                .setMessage("Học viên sẽ nhìn thấy và làm bài theo lịch đã đặt.")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Xuất bản", (d, w) -> {
                    Call<ApiResponse<QuizDto>> call = ApiClient.get(requireContext()).publishQuiz(q.getId());
                    activeCalls.add(call);
                    call.enqueue(new Callback<ApiResponse<QuizDto>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                            activeCalls.remove(call);
                            if (!isAdded()) return;
                            if (res.isSuccessful()) {
                                Toast.makeText(requireContext(), "Đã xuất bản Quiz", Toast.LENGTH_SHORT).show();
                                loadCourseQuizzes(requestId);
                            } else {
                                Toast.makeText(requireContext(), ApiErrors.messageOf(res, "Không xuất bản được"), Toast.LENGTH_LONG).show();
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                            activeCalls.remove(call);
                            if (!call.isCanceled() && isAdded()) Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void showSaveToBankDialog(QuizDto q) {
        android.widget.LinearLayout box = new android.widget.LinearLayout(requireContext());
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        android.widget.EditText etGrade = new android.widget.EditText(requireContext());
        etGrade.setHint("Khối lớp (VD: Lớp 12)");
        if (q.getGradeLevel() != null) etGrade.setText(q.getGradeLevel());
        box.addView(etGrade);

        android.widget.EditText etSubj = new android.widget.EditText(requireContext());
        etSubj.setHint("Môn học (VD: Toán học)");
        if (q.getSubject() != null) etSubj.setText(q.getSubject());
        box.addView(etSubj);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Lưu đề vào Kho Quiz")
                .setView(box)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Lưu vào kho", (d, w) -> {
                    String g = etGrade.getText().toString().trim();
                    String s = etSubj.getText().toString().trim();
                    Call<ApiResponse<QuizBankItemDto>> call = ApiClient.get(requireContext())
                            .saveQuizToBank(q.getId(), new SaveToBankRequest(
                                    g.isEmpty() ? null : g, s.isEmpty() ? null : s));
                    activeCalls.add(call);
                    call.enqueue(new Callback<ApiResponse<QuizBankItemDto>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<QuizBankItemDto>> call, @NonNull Response<ApiResponse<QuizBankItemDto>> res) {
                            activeCalls.remove(call);
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), res.isSuccessful()
                                    ? "Đã lưu đề vào Kho Quiz"
                                    : ApiErrors.messageOf(res, "Không lưu được"), Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<QuizBankItemDto>> call, @NonNull Throwable t) {
                            activeCalls.remove(call);
                            if (!call.isCanceled() && isAdded()) Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void confirmDeleteQuiz(QuizDto q) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Xóa đề Quiz?")
                .setMessage("Thao tác này xóa đề \"" + q.getTitle() + "\" và không thể hoàn tác.")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Xóa", (d, w) -> {
                    Call<ApiResponse<Void>> call = ApiClient.get(requireContext()).deleteQuiz(q.getId());
                    activeCalls.add(call);
                    call.enqueue(new Callback<ApiResponse<Void>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<Void>> call, @NonNull Response<ApiResponse<Void>> res) {
                            activeCalls.remove(call);
                            if (!isAdded()) return;
                            if (res.isSuccessful()) {
                                Toast.makeText(requireContext(), "Đã xóa Quiz", Toast.LENGTH_SHORT).show();
                                loadCourseQuizzes(requestId);
                            } else {
                                Toast.makeText(requireContext(), ApiErrors.messageOf(res, "Không xóa được"), Toast.LENGTH_LONG).show();
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<Void>> call, @NonNull Throwable t) {
                            activeCalls.remove(call);
                            if (!call.isCanceled() && isAdded()) Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void openChildFragment(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }

    private static class TeacherQuizAdapter extends RecyclerView.Adapter<TeacherQuizAdapter.VH> {
        interface OnCard { void onClick(QuizDto q); }
        interface OnMenu { void onMenu(QuizDto q, View anchor); }
        private final List<QuizDto> items = new ArrayList<>();
        private final OnCard onCard;
        private final OnMenu onMenu;

        TeacherQuizAdapter(OnCard onCard, OnMenu onMenu) {
            this.onCard = onCard;
            this.onMenu = onMenu;
        }

        void submit(List<QuizDto> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_teacher_quiz, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            QuizDto q = items.get(pos);
            h.tvTitle.setText(q.getTitle());
            String modeLabel = q.isPractice() ? "Ôn tập" : "Kiểm tra";
            String dur = q.getDurationMinutes() != null ? q.getDurationMinutes() + " phút" : "Không giới hạn";
            String open = q.getStartTime() != null ? HomeFormat.dateTime(q.getStartTime()) : "Mở ngay";
            String close = q.getEndTime() != null ? HomeFormat.dateTime(q.getEndTime()) : "Không giới hạn";
            h.tvMeta.setText(modeLabel + " · " + q.getQuestionCount() + " câu · " + dur + "\n" + open + " → " + close);

            long now = System.currentTimeMillis();
            Date start = HomeFormat.parse(q.getStartTime());
            Date end = HomeFormat.parse(q.getEndTime());
            if (!q.isPublished()) {
                StatusChip.apply(h.tvStatus, "Nháp", StatusChip.Variant.NEUTRAL);
            } else if (start != null && now < start.getTime()) {
                StatusChip.apply(h.tvStatus, "Chờ mở", StatusChip.Variant.WARNING);
            } else if (end != null && now >= end.getTime()) {
                StatusChip.apply(h.tvStatus, "Đã kết thúc", StatusChip.Variant.SUCCESS);
            } else {
                StatusChip.apply(h.tvStatus, "Đang mở", StatusChip.Variant.PRIMARY);
            }

            h.itemView.setOnClickListener(v -> onCard.onClick(q));
            h.btnMenu.setOnClickListener(v -> onMenu.onMenu(q, h.btnMenu));
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvStatus, btnMenu, tvTitle, tvMeta;
            VH(@NonNull View v) {
                super(v);
                tvStatus = v.findViewById(R.id.tvQuizStatus);
                btnMenu = v.findViewById(R.id.btnQuizMenu);
                tvTitle = v.findViewById(R.id.tvQuizTitle);
                tvMeta = v.findViewById(R.id.tvQuizMeta);
            }
        }
    }

    private void showEmpty(String message) {
        if (viewEmptyState == null) return;
        UiStateHelper.showEmpty(viewEmptyState, message, null,
                R.drawable.ic_nav_assignments,
                courses.isEmpty() ? this::loadCourses : this::loadClassData);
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