package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.TeacherAssignmentsViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.AssignmentItem;
import com.example.celehub.Model.GradeBody;
import com.example.celehub.Model.GradeRow;
import com.example.celehub.Model.SubmissionItem;
import com.example.celehub.Model.SubmissionsOverview;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.FileUtils;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.NotificationRouter;

/**
 * Giảng viên chấm một bài nộp.
 * queue = true (mở từ tab Chờ chấm): lưu xong tự chuyển sang bài kế tiếp trong danh sách.
 * queue = false (mở từ tab Đã chấm): lưu xong quay lại danh sách.
 */
public class GradeSubmissionFragment extends Fragment {

    private static final String ARG_ASSIGNMENT_ID = "assignment_id";
    private static final String ARG_SUBMISSION_ID = "submission_id";
    private static final String ARG_INDEX = "index";
    private static final String ARG_QUEUE = "queue";

    private final List<Call<?>> activeCalls = new ArrayList<>();
    private TeacherAssignmentsViewModel viewModel;
    private List<GradeRow> rows;
    private long assignmentId;
    private long submissionId;
    private int index;
    private boolean queue;
    private boolean saving;

    public static GradeSubmissionFragment newInstance(long assignmentId, long submissionId, int index, boolean queue) {
        GradeSubmissionFragment f = new GradeSubmissionFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_ASSIGNMENT_ID, assignmentId);
        args.putLong(ARG_SUBMISSION_ID, submissionId);
        args.putInt(ARG_INDEX, index);
        args.putBoolean(ARG_QUEUE, queue);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_grade_submission, container, false);

        Bundle args = requireArguments();
        assignmentId = args.getLong(ARG_ASSIGNMENT_ID, -1L);
        submissionId = args.getLong(ARG_SUBMISSION_ID, -1L);
        index = savedInstanceState != null
                ? savedInstanceState.getInt(ARG_INDEX, args.getInt(ARG_INDEX, 0))
                : args.getInt(ARG_INDEX, 0);
        queue = args.getBoolean(ARG_QUEUE, false);

        viewModel = new ViewModelProvider(requireActivity()).get(TeacherAssignmentsViewModel.class);
        rows = viewModel.getGradeQueue();

        ChildHeader.bind(this, view, "Chấm bài");

        view.findViewById(R.id.btnOpenFile).setOnClickListener(v -> {
            if (hasValidCurrent()) {
                FileUtils.open(requireContext(), current().getSubmission().getFileUrl());
            }
        });
        view.findViewById(R.id.btnSave).setOnClickListener(v -> save());

        if (rows != null && !rows.isEmpty()) {
            if (index < 0 || index >= rows.size()) {
                index = findSubmissionIndex(rows, submissionId);
            }
            if (index < 0 || index >= rows.size()) index = 0;
            bindRow(view);
        } else if (assignmentId > 0) {
            reloadQueue(view);
        } else {
            Toast.makeText(requireContext(), "Không có bài để chấm", Toast.LENGTH_SHORT).show();
            popBackSafely();
        }
        return view;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(ARG_INDEX, index);
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) {
            c.cancel();
        }
        activeCalls.clear();
        super.onDestroyView();
    }

    private boolean hasValidCurrent() {
        return rows != null && index >= 0 && index < rows.size();
    }

    private int findSubmissionIndex(List<GradeRow> list, long targetSubId) {
        if (targetSubId <= 0) return 0;
        for (int i = 0; i < list.size(); i++) {
            SubmissionItem s = list.get(i).getSubmission();
            if (s != null && s.getId() != null && s.getId() == targetSubId) return i;
        }
        return 0;
    }

    private void reloadQueue(View view) {
        view.findViewById(R.id.btnSave).setEnabled(false);
        Call<ApiResponse<SubmissionsOverview>> call = ApiClient.get(requireContext()).getSubmissions(assignmentId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<SubmissionsOverview>>() {
            @Override
            public void onResponse(Call<ApiResponse<SubmissionsOverview>> c, Response<ApiResponse<SubmissionsOverview>> res) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (NotificationRouter.isNotFound(res)) {
                    Toast.makeText(requireContext(), NotificationRouter.NOT_FOUND_MESSAGE, Toast.LENGTH_SHORT).show();
                    popBackSafely();
                    return;
                }
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null
                        && res.body().getData().getSubmitted() != null) {
                    SubmissionsOverview o = res.body().getData();
                    AssignmentItem a = o.getAssignment();
                    List<GradeRow> rebuilt = new ArrayList<>();
                    for (SubmissionItem s : o.getSubmitted()) {
                        rebuilt.add(new GradeRow(s, assignmentId,
                                a != null ? a.getTitle() : "",
                                a != null ? a.getCourseName() : "",
                                a != null ? a.getMaxScoreOrDefault() : 10.0,
                                a == null || a.isGradedAssignment()));
                    }
                    viewModel.setGradeQueue(rebuilt);
                    rows = viewModel.getGradeQueue();
                    if (rows.isEmpty()) {
                        Toast.makeText(requireContext(), "Không có bài để chấm", Toast.LENGTH_SHORT).show();
                        popBackSafely();
                        return;
                    }
                    index = findSubmissionIndex(rows, submissionId);
                    getView().findViewById(R.id.btnSave).setEnabled(true);
                    bindRow(getView());
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được bài nộp"),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<SubmissionsOverview>> c, Throwable t) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void popBackSafely() {
        if (!isAdded()) return;
        FragmentManager fm = getParentFragmentManager();
        if (!fm.isStateSaved()) {
            fm.popBackStack();
        }
    }

    private GradeRow current() {
        return rows.get(index);
    }

    // ===================== Hiển thị =====================

    private void bindRow(View v) {
        GradeRow row = current();
        SubmissionItem s = row.getSubmission();

        text(v, R.id.tvAvatar).setText(HomeFormat.initials(s.getStudentName()));
        text(v, R.id.tvStudent).setText(s.getStudentName() + " • " + HomeFormat.studentCode(s.getStudentId()));
        text(v, R.id.tvCourse).setText(row.getCourseName());
        text(v, R.id.tvAssignment).setText(row.getAssignmentTitle());
        text(v, R.id.tvSubmitted).setText("Đã nộp " + HomeFormat.dateTime(s.getSubmittedAt())
                + " • " + (s.isLate() ? "Nộp trễ" : "Đúng hạn"));

        TextView position = text(v, R.id.tvPosition);
        position.setVisibility(queue ? View.VISIBLE : View.GONE);
        position.setText("Bài " + (index + 1) + "/" + rows.size());

        String fileName = FileUtils.nameFromUrl(s.getFileUrl());
        text(v, R.id.tvFileName).setText(fileName.isEmpty() ? "Bài làm" : fileName);
        text(v, R.id.tvFileType).setText(FileUtils.typeLabel(fileName));

        text(v, R.id.tvScoreLabel).setText("Điểm (tối đa " + HomeFormat.score(row.getMaxScore()) + ")");
        text(v, R.id.tvScoreMax).setText("/ " + HomeFormat.score(row.getMaxScore()));

        EditText etScore = v.findViewById(R.id.etScore);
        etScore.setError(null);
        etScore.setText(s.getScore() == null ? "" : HomeFormat.score(s.getScore()));
        ((EditText) v.findViewById(R.id.etFeedback)).setText(s.getFeedback() == null ? "" : s.getFeedback());

        text(v, R.id.btnSave).setText(saveLabel());
    }

    private String saveLabel() {
        if (!queue) return "Lưu điểm";
        return index + 1 < rows.size() ? "Lưu & chấm bài tiếp" : "Lưu & hoàn tất";
    }

    // ===================== Lưu điểm =====================

    private void save() {
        View v = getView();
        if (v == null || saving) return;

        GradeRow row = current();
        EditText etScore = v.findViewById(R.id.etScore);
        String raw = etScore.getText().toString().trim().replace(',', '.');
        if (raw.isEmpty()) {
            etScore.setError("Vui lòng nhập điểm");
            etScore.requestFocus();
            return;
        }

        double score;
        try {
            score = Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            etScore.setError("Điểm không hợp lệ");
            etScore.requestFocus();
            return;
        }
        if (score < 0 || score > row.getMaxScore()) {
            etScore.setError("Điểm phải từ 0 đến " + HomeFormat.score(row.getMaxScore()));
            etScore.requestFocus();
            return;
        }

        String feedback = ((EditText) v.findViewById(R.id.etFeedback)).getText().toString().trim();
        final Long targetSubmissionId = row.getSubmission().getId();
        if (targetSubmissionId == null) return;

        setSaving(true);
        Call<ApiResponse<SubmissionItem>> call = ApiClient.get(requireContext()).gradeSubmission(targetSubmissionId, new GradeBody(score, feedback));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<SubmissionItem>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<SubmissionItem>> call,
                                           Response<ApiResponse<SubmissionItem>> res) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded()) return;
                        setSaving(false);
                        if (!res.isSuccessful()) {
                            Toast.makeText(requireContext(),
                                    ApiErrors.messageOf(res, "Lưu điểm thất bại"),
                                    Toast.LENGTH_LONG).show();
                            return;
                        }

                        // Cập nhật bản sao trong danh sách bằng kết quả server vừa trả về
                        if (res.body() != null && res.body().getData() != null) {
                            rows.set(index, new GradeRow(res.body().getData(), row.getAssignmentId(),
                                    row.getAssignmentTitle(), row.getCourseName(),
                                    row.getMaxScore(), row.isGradedAssignment()));
                        }
                        Toast.makeText(requireContext(), "Đã lưu điểm", Toast.LENGTH_SHORT).show();

                        View view = getView();
                        if (queue && index + 1 < rows.size() && view != null) {
                            index++;
                            SubmissionItem nextSub = rows.get(index).getSubmission();
                            if (nextSub != null && nextSub.getId() != null) {
                                submissionId = nextSub.getId();
                            }
                            bindRow(view);
                            ((NestedScrollView) view.findViewById(R.id.scroll)).scrollTo(0, 0);
                        } else {
                            popBackSafely();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<SubmissionItem>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded()) return;
                        setSaving(false);
                        Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void setSaving(boolean value) {
        saving = value;
        View v = getView();
        if (v == null) return;
        TextView button = text(v, R.id.btnSave);
        button.setText(value ? "Đang lưu..." : saveLabel());
        button.setEnabled(!value);
    }

    private TextView text(View root, int id) {
        return root.findViewById(id);
    }
}