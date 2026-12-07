package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Adapter.MyAttendanceAdapter;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.MyAttendanceRecord;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Lịch sử điểm danh theo từng lớp học của học viên. */
public class StudentAttendanceHistoryFragment extends Fragment {

    private static final String ARG_COURSE_ID = "course_id";

    private final List<CourseItem> courses = new ArrayList<>();
    private Long selectedCourseId;
    private MyAttendanceAdapter adapter;

    private TextView tvCourseName;
    private View cardStats;
    private TextView tvRate;
    private TextView tvRateFraction;
    private TextView tvPresentCount;
    private TextView tvLateCount;
    private TextView tvAbsentCount;
    private ProgressBar progressLoading;
    private View llError;
    private TextView tvError;
    private TextView tvEmpty;

    private Call<ApiResponse<List<CourseItem>>> coursesCall;
    private Call<ApiResponse<List<MyAttendanceRecord>>> historyCall;

    public static StudentAttendanceHistoryFragment newInstance(long courseId) {
        StudentAttendanceHistoryFragment f = new StudentAttendanceHistoryFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_COURSE_ID, courseId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_student_attendance_history, container, false);
        ChildHeader.bind(this, root, "Lịch sử điểm danh");

        if (getArguments() != null && getArguments().containsKey(ARG_COURSE_ID)) {
            selectedCourseId = getArguments().getLong(ARG_COURSE_ID);
        }

        tvCourseName = root.findViewById(R.id.tvCourseName);
        cardStats = root.findViewById(R.id.cardStats);
        tvRate = root.findViewById(R.id.tvRate);
        tvRateFraction = root.findViewById(R.id.tvRateFraction);
        tvPresentCount = root.findViewById(R.id.tvPresentCount);
        tvLateCount = root.findViewById(R.id.tvLateCount);
        tvAbsentCount = root.findViewById(R.id.tvAbsentCount);
        progressLoading = root.findViewById(R.id.progressLoading);
        llError = root.findViewById(R.id.llError);
        tvError = root.findViewById(R.id.tvError);
        tvEmpty = root.findViewById(R.id.tvEmpty);

        RecyclerView rv = root.findViewById(R.id.rvHistory);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new MyAttendanceAdapter();
        rv.setAdapter(adapter);

        root.findViewById(R.id.boxCourse).setOnClickListener(v -> showCoursePicker());
        root.findViewById(R.id.btnRetry).setOnClickListener(v -> {
            if (courses.isEmpty()) loadCourses();
            else if (selectedCourseId != null) loadHistory(selectedCourseId);
        });

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadCourses();
    }

    @Override
    public void onDestroyView() {
        if (coursesCall != null) coursesCall.cancel();
        coursesCall = null;
        if (historyCall != null) historyCall.cancel();
        historyCall = null;
        tvCourseName = null;
        cardStats = null;
        tvRate = null;
        tvRateFraction = null;
        tvPresentCount = null;
        tvLateCount = null;
        tvAbsentCount = null;
        progressLoading = null;
        llError = null;
        tvError = null;
        tvEmpty = null;
        adapter = null;
        super.onDestroyView();
    }

    private void loadCourses() {
        showLoadingState();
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
                        tvCourseName.setText("Chưa có lớp học");
                        tvEmpty.setText("Bạn chưa tham gia lớp học nào");
                        tvEmpty.setVisibility(View.VISIBLE);
                        return;
                    }
                    CourseItem picked = courses.get(0);
                    if (selectedCourseId != null) {
                        for (CourseItem c : courses) {
                            if (selectedCourseId.equals(c.getId())) {
                                picked = c;
                                break;
                            }
                        }
                    }
                    selectedCourseId = picked.getId();
                    tvCourseName.setText(picked.getCourseName());
                    if (selectedCourseId != null) loadHistory(selectedCourseId);
                } else {
                    showErrorState(ApiErrors.messageOf(res, "Không tải được danh sách lớp"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<CourseItem>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                showErrorState(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void showCoursePicker() {
        if (!isAdded() || courses.isEmpty()) return;
        String[] labels = new String[courses.size()];
        int checked = 0;
        for (int i = 0; i < courses.size(); i++) {
            CourseItem c = courses.get(i);
            labels[i] = c.getCourseName() != null ? c.getCourseName() : "Lớp #" + c.getId();
            if (selectedCourseId != null && selectedCourseId.equals(c.getId())) checked = i;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chọn khóa học")
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    CourseItem c = courses.get(which);
                    selectedCourseId = c.getId();
                    tvCourseName.setText(labels[which]);
                    d.dismiss();
                    if (selectedCourseId != null) loadHistory(selectedCourseId);
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void loadHistory(long courseId) {
        showLoadingState();
        if (historyCall != null) historyCall.cancel();
        historyCall = ApiClient.get(requireContext()).getMyAttendance(courseId);
        historyCall.enqueue(new Callback<ApiResponse<List<MyAttendanceRecord>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<MyAttendanceRecord>>> call,
                                   @NonNull Response<ApiResponse<List<MyAttendanceRecord>>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    List<MyAttendanceRecord> list = res.body().getData();
                    bindStats(list);
                    adapter.setItems(list);
                    tvEmpty.setText("Chưa có dữ liệu điểm danh cho lớp này");
                    tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    cardStats.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
                } else {
                    showErrorState(ApiErrors.messageOf(res, "Không tải được lịch sử điểm danh"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<MyAttendanceRecord>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                showErrorState(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void bindStats(List<MyAttendanceRecord> list) {
        int present = 0;
        int late = 0;
        int absent = 0;
        for (MyAttendanceRecord r : list) {
            String s = r.getStatus();
            if ("PRESENT".equals(s)) present++;
            else if ("LATE".equals(s)) late++;
            else if ("ABSENT".equals(s)) absent++;
        }
        int total = list.size();
        int attended = present + late;
        int pct = total > 0 ? Math.round((attended * 100f) / total) : 0;
        tvRate.setText(pct + "%");
        tvRateFraction.setText(attended + "/" + total + " buổi");
        tvPresentCount.setText(String.valueOf(present));
        tvLateCount.setText(String.valueOf(late));
        tvAbsentCount.setText(String.valueOf(absent));
    }

    private void showLoadingState() {
        progressLoading.setVisibility(View.VISIBLE);
        llError.setVisibility(View.GONE);
        tvEmpty.setVisibility(View.GONE);
    }

    private void showErrorState(String message) {
        progressLoading.setVisibility(View.GONE);
        tvEmpty.setVisibility(View.GONE);
        llError.setVisibility(View.VISIBLE);
        tvError.setText(message);
    }
}
