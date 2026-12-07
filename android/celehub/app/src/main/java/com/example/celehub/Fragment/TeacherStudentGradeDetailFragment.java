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
import com.example.celehub.Model.GradeEntry;
import com.example.celehub.Model.StudentCourseGradesItem;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;

/** Chi tiết đầu điểm của 1 học viên trong lớp (Giảng viên xem). */
public class TeacherStudentGradeDetailFragment extends Fragment {

    private static final String ARG_COURSE_NAME = "course_name";
    private static final String ARG_STUDENT_JSON = "student_json";
    private static final String F_ALL = "ALL";
    private static final String F_QUIZ = "QUIZ";
    private static final String F_ESSAY = "ESSAY";

    private String courseName;
    private StudentCourseGradesItem student;
    private String filter = F_ALL;
    private GradeEntryAdapter adapter;
    private TextView chipAll, chipQuiz, chipEssay, tvEmpty;

    public static TeacherStudentGradeDetailFragment newInstance(@Nullable String courseName,
                                                                @NonNull StudentCourseGradesItem student) {
        TeacherStudentGradeDetailFragment f = new TeacherStudentGradeDetailFragment();
        Bundle args = new Bundle();
        args.putString(ARG_COURSE_NAME, courseName);
        args.putString(ARG_STUDENT_JSON, new Gson().toJson(student));
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_grade_course_detail, container, false);
        ChildHeader.bind(this, root, "Chi tiết học viên");

        if (getArguments() != null) {
            courseName = getArguments().getString(ARG_COURSE_NAME, "");
            student = new Gson().fromJson(getArguments().getString(ARG_STUDENT_JSON), StudentCourseGradesItem.class);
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
            if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, GradeItemDetailFragment.newInstance(courseName, entry))
                    .addToBackStack(null)
                    .commit();
        });
        rv.setAdapter(adapter);

        if (student != null) {
            tvTitle.setText(student.getFullName());
            tvSubtitle.setText(courseName + " · Đã chấm " + student.getGradedCount() + "/" + student.getTotalCount() + " bài");
            tvEssayAvg.setText(student.getAssignmentAvg() != null ? HomeFormat.score(student.getAssignmentAvg()) : "–");
            tvQuizAvg.setText(student.getQuizAvg() != null ? HomeFormat.score(student.getQuizAvg()) : "–");
            tvOverallAvg.setText(student.getOverallAvg() != null ? HomeFormat.score(student.getOverallAvg()) : "–");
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
        if (student == null || student.getEntries() == null || adapter == null) return;
        List<GradeEntry> shown = new ArrayList<>();
        for (GradeEntry e : student.getEntries()) {
            if (F_ALL.equals(filter) || filter.equals(e.getType())) shown.add(e);
        }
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
