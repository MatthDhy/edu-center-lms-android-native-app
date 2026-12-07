package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Adapter.GradeEntryAdapter;
import com.example.celehub.Model.CourseGradesItem;
import com.example.celehub.Model.GradeEntry;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;

/** Chi tiết điểm một môn học của Học viên (lọc Tất cả | Quiz | Bài tập). */
public class GradeCourseDetailFragment extends Fragment {

    private static final String ARG_JSON = "course_grades_json";
    private static final String F_ALL = "ALL";
    private static final String F_QUIZ = "QUIZ";
    private static final String F_ESSAY = "ESSAY";

    private CourseGradesItem data;
    private String filter = F_ALL;
    private GradeEntryAdapter adapter;
    private TextView chipAll, chipQuiz, chipEssay, tvEmpty;

    public static GradeCourseDetailFragment newInstance(@NonNull CourseGradesItem item) {
        GradeCourseDetailFragment f = new GradeCourseDetailFragment();
        Bundle args = new Bundle();
        args.putString(ARG_JSON, new Gson().toJson(item));
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_grade_course_detail, container, false);
        ChildHeader.bind(this, root, "Chi tiết môn học");

        if (getArguments() != null) {
            data = new Gson().fromJson(getArguments().getString(ARG_JSON), CourseGradesItem.class);
        }

        TextView tvTitle = root.findViewById(R.id.tvTitle);
        TextView tvSubtitle = root.findViewById(R.id.tvSubtitle);
        TextView tvEssayAvg = root.findViewById(R.id.tvEssayAvg);
        TextView tvQuizAvg = root.findViewById(R.id.tvQuizAvg);
        TextView tvOverallAvg = root.findViewById(R.id.tvOverallAvg);
        chipAll = root.findViewById(R.id.chipAll);
        chipQuiz = root.findViewById(R.id.chipQuiz);
        chipEssay = root.findViewById(R.id.chipEssay);
        tvEmpty = root.findViewById(R.id.tvEmpty);

        RecyclerView rv = root.findViewById(R.id.rvEntries);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new GradeEntryAdapter(entry -> {
            if (!isAdded() || getParentFragmentManager().isStateSaved() || data == null) return;
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, GradeItemDetailFragment.newInstance(data.getCourseName(), entry))
                    .addToBackStack(null)
                    .commit();
        });
        rv.setAdapter(adapter);

        if (data != null) {
            tvTitle.setText(data.getCourseName());
            tvSubtitle.setText("Đã chấm " + data.getGradedCount() + "/" + data.getTotalCount() + " bài");
            tvEssayAvg.setText(data.getAssignmentAvg() != null ? HomeFormat.score(data.getAssignmentAvg()) : "–");
            tvQuizAvg.setText(data.getQuizAvg() != null ? HomeFormat.score(data.getQuizAvg()) : "–");
            tvOverallAvg.setText(data.getOverallAvg() != null ? HomeFormat.score(data.getOverallAvg()) : "–");
        }

        chipAll.setOnClickListener(v -> { filter = F_ALL; styleChips(); render(); });
        chipQuiz.setOnClickListener(v -> { filter = F_QUIZ; styleChips(); render(); });
        chipEssay.setOnClickListener(v -> { filter = F_ESSAY; styleChips(); render(); });
        styleChips();
        render();

        return root;
    }

    @Override
    public void onDestroyView() {
        adapter = null;
        chipAll = null;
        chipQuiz = null;
        chipEssay = null;
        tvEmpty = null;
        super.onDestroyView();
    }

    private void render() {
        if (data == null || adapter == null) return;
        List<GradeEntry> shown = new ArrayList<>();
        if (!F_ESSAY.equals(filter) && data.getQuizzes() != null) shown.addAll(data.getQuizzes());
        if (!F_QUIZ.equals(filter) && data.getAssignments() != null) shown.addAll(data.getAssignments());
        adapter.submit(shown);
        tvEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void styleChips() {
        styleChip(chipAll, F_ALL.equals(filter));
        styleChip(chipQuiz, F_QUIZ.equals(filter));
        styleChip(chipEssay, F_ESSAY.equals(filter));
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chip.setTextColor(active ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
    }
}
