package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.celehub.Model.GradeEntry;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.gson.Gson;

/** Chi tiết một đầu điểm (Quiz hoặc Bài tập tự luận kèm nhận xét GV). */
public class GradeItemDetailFragment extends Fragment {

    private static final String ARG_COURSE_NAME = "course_name";
    private static final String ARG_ENTRY_JSON = "entry_json";

    public static GradeItemDetailFragment newInstance(@Nullable String courseName, @NonNull GradeEntry entry) {
        GradeItemDetailFragment f = new GradeItemDetailFragment();
        Bundle args = new Bundle();
        args.putString(ARG_COURSE_NAME, courseName);
        args.putString(ARG_ENTRY_JSON, new Gson().toJson(entry));
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_grade_item_detail, container, false);
        ChildHeader.bind(this, root, "Chi tiết điểm");

        String courseName = getArguments() != null ? getArguments().getString(ARG_COURSE_NAME, "") : "";
        GradeEntry entry = getArguments() != null
                ? new Gson().fromJson(getArguments().getString(ARG_ENTRY_JSON), GradeEntry.class)
                : null;
        if (entry == null) return root;

        ((TextView) root.findViewById(R.id.tvItemTitle)).setText(entry.getTitle());
        ((TextView) root.findViewById(R.id.tvCourseName)).setText(courseName);

        TextView tvScoreLabel = root.findViewById(R.id.tvScoreLabel);
        TextView tvScoreValue = root.findViewById(R.id.tvScoreValue);
        TextView tvStatusSub = root.findViewById(R.id.tvStatusSub);
        TextView tvMeta = root.findViewById(R.id.tvMeta);
        View boxFeedback = root.findViewById(R.id.boxFeedback);
        TextView tvFeedback = root.findViewById(R.id.tvFeedback);

        String typeLabel = "QUIZ".equals(entry.getType()) ? "Bài kiểm tra Quiz" : "Bài tập tự luận";
        String dt = HomeFormat.dateTime(entry.getDate());
        tvMeta.setText("Loại bài: " + typeLabel + "\nThời gian: " + (dt.isEmpty() ? "Chưa cập nhật" : dt));

        if (entry.getScore() != null) {
            tvScoreLabel.setText("Điểm đạt được");
            tvScoreValue.setText(HomeFormat.score(entry.getScore()) + "/" + HomeFormat.score(entry.getMaxScore()));
            tvStatusSub.setText("Đã chấm · Quy đổi thang điểm 10 khi tính TB");
        } else if ("PENDING".equals(entry.getStatus())) {
            tvScoreLabel.setText("Trạng thái");
            tvScoreValue.setText("Đang chờ chấm");
            tvStatusSub.setText("Giảng viên chưa chấm bài này.");
        } else {
            tvScoreLabel.setText("Trạng thái");
            tvScoreValue.setText("Chưa nộp");
            tvStatusSub.setText("Chưa tính vào điểm trung bình.");
        }

        if (entry.getFeedback() != null && !entry.getFeedback().trim().isEmpty()) {
            boxFeedback.setVisibility(View.VISIBLE);
            tvFeedback.setText(entry.getFeedback().trim());
        } else {
            boxFeedback.setVisibility(View.GONE);
        }

        return root;
    }
}
