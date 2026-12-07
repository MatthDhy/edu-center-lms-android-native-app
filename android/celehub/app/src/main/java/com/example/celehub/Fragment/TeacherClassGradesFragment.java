package com.example.celehub.Fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.ClassGradesResponse;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.StudentCourseGradesItem;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn hình Bảng điểm lớp học của Giảng viên (3 cột: Bài tập | Quiz | Trung bình, tìm tên & sort). */
public class TeacherClassGradesFragment extends Fragment {

    private final List<CourseItem> courses = new ArrayList<>();
    private final List<StudentCourseGradesItem> allStudents = new ArrayList<>();
    private Long selectedCourseId;
    private String selectedCourseName = "";
    private String searchQuery = "";
    private boolean sortByAvgDesc;

    private TextView tvCourseName, tvClassAvg, tvGradedStudents, tvMaxAvg, btnSort, tvEmpty;
    private View cardSummary;
    private ProgressBar progressLoading;
    private StudentGradesAdapter adapter;

    private Call<ApiResponse<List<CourseItem>>> coursesCall;
    private Call<ApiResponse<ClassGradesResponse>> gradesCall;
    private static final String STATE_COURSE_ID = "selected_course_id";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_teacher_class_grades, container, false);
        ChildHeader.bind(this, root, "Bảng điểm lớp học");

        tvCourseName = root.findViewById(R.id.tvCourseName);
        tvClassAvg = root.findViewById(R.id.tvClassAvg);
        tvGradedStudents = root.findViewById(R.id.tvGradedStudents);
        tvMaxAvg = root.findViewById(R.id.tvMaxAvg);
        btnSort = root.findViewById(R.id.btnSort);
        tvEmpty = root.findViewById(R.id.tvEmpty);
        cardSummary = root.findViewById(R.id.cardSummary);
        progressLoading = root.findViewById(R.id.progressLoading);

        RecyclerView rv = root.findViewById(R.id.rvStudents);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new StudentGradesAdapter(s ->
                openChild(TeacherStudentGradeDetailFragment.newInstance(selectedCourseName, s)));
        rv.setAdapter(adapter);

        root.findViewById(R.id.boxCourse).setOnClickListener(v -> showCoursePicker());
        btnSort.setOnClickListener(v -> {
            sortByAvgDesc = !sortByAvgDesc;
            if (!selectedCourseName.isEmpty()) {
                tvCourseName.setText(selectedCourseName);
            }
            btnSort.setText(sortByAvgDesc ? "TB cao→thấp" : "Tên A→Z");
            renderStudents();
        });
        ((EditText) root.findViewById(R.id.etSearch)).addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                searchQuery = s.toString().trim().toLowerCase(Locale.ROOT);
                renderStudents();
            }
        });

        return root;
    }
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_COURSE_ID)) {
            selectedCourseId = savedInstanceState.getLong(STATE_COURSE_ID);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (selectedCourseId != null) {
            outState.putLong(STATE_COURSE_ID, selectedCourseId);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadCourses();
    }

    @Override
    public void onDestroyView() {
        if (coursesCall != null) coursesCall.cancel();
        if (gradesCall != null) gradesCall.cancel();
        tvCourseName = null;
        tvClassAvg = null;
        tvGradedStudents = null;
        tvMaxAvg = null;
        btnSort = null;
        tvEmpty = null;
        cardSummary = null;
        progressLoading = null;
        adapter = null;
        super.onDestroyView();
    }

    private void loadCourses() {
        progressLoading.setVisibility(View.VISIBLE);
        if (coursesCall != null) coursesCall.cancel();
        coursesCall = ApiClient.get(requireContext()).getMyCourses();
        coursesCall.enqueue(new Callback<ApiResponse<List<CourseItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<CourseItem>>> call,
                                   @NonNull Response<ApiResponse<List<CourseItem>>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    courses.clear();
                    courses.addAll(res.body().getData());
                    if (courses.isEmpty()) {
                        progressLoading.setVisibility(View.GONE);
                        tvCourseName.setText("Chưa có lớp phụ trách");
                        tvEmpty.setText("Bạn chưa phụ trách lớp nào");
                        tvEmpty.setVisibility(View.VISIBLE);
                        return;
                    }
                    CourseItem chosen = null;
                    if (selectedCourseId != null) {
                        for (CourseItem item : courses) {
                            if (selectedCourseId.equals(item.getId())) {
                                chosen = item;
                                break;
                            }
                        }
                    }
                    if (chosen == null) {
                        chosen = courses.get(0);
                    }
                    selectedCourseId = chosen.getId();
                    selectedCourseName = chosen.getCourseName();
                    tvCourseName.setText(selectedCourseName);
                    if (selectedCourseId != null) loadClassGrades(selectedCourseId);
                } else {
                    progressLoading.setVisibility(View.GONE);
                    Toast.makeText(requireContext(), ApiErrors.messageOf(res, "Không tải được danh sách lớp"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<CourseItem>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showCoursePicker() {
        if (!isAdded() || courses.isEmpty()) return;
        String[] names = new String[courses.size()];
        for (int i = 0; i < courses.size(); i++) names[i] = courses.get(i).getCourseName();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chọn lớp phụ trách")
                .setItems(names, (d, which) -> {
                    CourseItem c = courses.get(which);
                    selectedCourseId = c.getId();
                    selectedCourseName = c.getCourseName();
                    tvCourseName.setText(selectedCourseName);
                    if (selectedCourseId != null) loadClassGrades(selectedCourseId);
                })
                .show();
    }

    private void loadClassGrades(long courseId) {
        progressLoading.setVisibility(View.VISIBLE);
        if (gradesCall != null) gradesCall.cancel();
        gradesCall = ApiClient.get(requireContext()).getClassGrades(courseId);
        gradesCall.enqueue(new Callback<ApiResponse<ClassGradesResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<ClassGradesResponse>> call,
                                   @NonNull Response<ApiResponse<ClassGradesResponse>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    ClassGradesResponse data = res.body().getData();
                    cardSummary.setVisibility(View.VISIBLE);
                    tvClassAvg.setText(data.getClassAvg() != null ? HomeFormat.score(data.getClassAvg()) : "–");
                    tvGradedStudents.setText(String.valueOf(data.getGradedStudents()));
                    tvMaxAvg.setText(data.getMaxAvg() != null ? HomeFormat.score(data.getMaxAvg()) : "–");

                    allStudents.clear();
                    if (data.getStudents() != null) allStudents.addAll(data.getStudents());
                    renderStudents();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được bảng điểm lớp"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<ClassGradesResponse>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void renderStudents() {
        List<StudentCourseGradesItem> shown = new ArrayList<>();
        for (StudentCourseGradesItem s : allStudents) {
            String name = s.getFullName() != null ? s.getFullName().toLowerCase(Locale.ROOT) : "";
            if (!searchQuery.isEmpty() && !name.contains(searchQuery)) continue;
            shown.add(s);
        }
        if (sortByAvgDesc) {
            Collections.sort(shown, (a, b) -> {
                double da = a.getOverallAvg() != null ? a.getOverallAvg() : -1.0;
                double db = b.getOverallAvg() != null ? b.getOverallAvg() : -1.0;
                return Double.compare(db, da);
            });
        }
        tvEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        if (adapter != null) adapter.submit(shown);
    }

    private void openChild(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }

    private static class StudentGradesAdapter extends RecyclerView.Adapter<StudentGradesAdapter.VH> {
        interface OnClick { void onClick(StudentCourseGradesItem item); }
        private final List<StudentCourseGradesItem> list = new ArrayList<>();
        private final OnClick onClick;

        StudentGradesAdapter(OnClick onClick) { this.onClick = onClick; }

        void submit(List<StudentCourseGradesItem> items) {
            list.clear();
            list.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_grade_course, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            StudentCourseGradesItem s = list.get(pos);
            h.tvTitle.setText(s.getFullName());
            h.tvSub.setText("Đã chấm " + s.getGradedCount() + "/" + s.getTotalCount() + " bài");
            h.tvEssayAvg.setText(s.getAssignmentAvg() != null ? HomeFormat.score(s.getAssignmentAvg()) : "–");
            h.tvQuizAvg.setText(s.getQuizAvg() != null ? HomeFormat.score(s.getQuizAvg()) : "–");
            h.tvOverallAvg.setText(s.getOverallAvg() != null ? HomeFormat.score(s.getOverallAvg()) : "–");
            h.itemView.setOnClickListener(v -> onClick.onClick(s));
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvTitle, tvSub, tvEssayAvg, tvQuizAvg, tvOverallAvg;
            VH(@NonNull View v) {
                super(v);
                tvTitle = v.findViewById(R.id.tvTitle);
                tvSub = v.findViewById(R.id.tvSub);
                tvEssayAvg = v.findViewById(R.id.tvEssayAvg);
                tvQuizAvg = v.findViewById(R.id.tvQuizAvg);
                tvOverallAvg = v.findViewById(R.id.tvOverallAvg);
            }
        }
    }
}
