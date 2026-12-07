package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.example.celehub.Model.CourseGradesItem;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Bảng điểm tổng quan của Học viên (3 cột: Bài tập | Quiz | Trung bình). */
public class GradesFragment extends Fragment {

    private TextView tvOverallAvg, tvCoursesWithScore, tvEmpty;
    private ProgressBar progressLoading;
    private RecyclerView rvCourses;
    private Call<ApiResponse<List<CourseGradesItem>>> call;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_grades, container, false);
        ChildHeader.bind(this, root, "Kết quả học tập");

        tvOverallAvg = root.findViewById(R.id.tvOverallAvg);
        tvCoursesWithScore = root.findViewById(R.id.tvCoursesWithScore);
        tvEmpty = root.findViewById(R.id.tvEmpty);
        progressLoading = root.findViewById(R.id.progressLoading);
        rvCourses = root.findViewById(R.id.rvCourses);
        rvCourses.setLayoutManager(new LinearLayoutManager(requireContext()));

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onDestroyView() {
        if (call != null) call.cancel();
        call = null;
        tvOverallAvg = null;
        tvCoursesWithScore = null;
        tvEmpty = null;
        progressLoading = null;
        rvCourses = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        if (call != null) call.cancel();
        call = ApiClient.get(requireContext()).getMyGrades(null);
        call.enqueue(new Callback<ApiResponse<List<CourseGradesItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<CourseGradesItem>>> call,
                                   @NonNull Response<ApiResponse<List<CourseGradesItem>>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    bindData(res.body().getData());
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được bảng điểm"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<CourseGradesItem>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindData(List<CourseGradesItem> list) {
        double sum = 0;
        int scoredCourses = 0;
        for (CourseGradesItem c : list) {
            if (c.getOverallAvg() != null) {
                sum += c.getOverallAvg();
                scoredCourses++;
            }
        }
        tvOverallAvg.setText(scoredCourses > 0 ? HomeFormat.score(sum / scoredCourses) : "–");
        tvCoursesWithScore.setText(scoredCourses + "/" + list.size());
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        rvCourses.setAdapter(new CourseGradesAdapter(list, c -> openChild(GradeCourseDetailFragment.newInstance(c))));
    }

    private void openChild(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }

    private static class CourseGradesAdapter extends RecyclerView.Adapter<CourseGradesAdapter.VH> {
        interface OnClick { void onClick(CourseGradesItem item); }
        private final List<CourseGradesItem> items;
        private final OnClick onClick;

        CourseGradesAdapter(List<CourseGradesItem> items, OnClick onClick) {
            this.items = items;
            this.onClick = onClick;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_grade_course, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            CourseGradesItem c = items.get(pos);
            h.tvTitle.setText(c.getCourseName());
            h.tvSub.setText("Đã chấm " + c.getGradedCount() + "/" + c.getTotalCount() + " bài");
            h.tvEssayAvg.setText(c.getAssignmentAvg() != null ? HomeFormat.score(c.getAssignmentAvg()) : "–");
            h.tvQuizAvg.setText(c.getQuizAvg() != null ? HomeFormat.score(c.getQuizAvg()) : "–");
            h.tvOverallAvg.setText(c.getOverallAvg() != null ? HomeFormat.score(c.getOverallAvg()) : "–");
            h.itemView.setOnClickListener(v -> onClick.onClick(c));
        }

        @Override
        public int getItemCount() { return items.size(); }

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
