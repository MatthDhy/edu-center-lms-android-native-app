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
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Adapter.LiveAttendanceAdapter;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.AttendanceLiveResponse;
import com.example.celehub.Model.AttendanceSessionItem;
import com.example.celehub.Model.LiveStudentItem;
import com.example.celehub.Model.UpdateRecordRequest;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Chi tiết danh sách điểm danh của một phiên (kể cả đã đóng; cho phép GV sửa tay). */
public class AttendanceSessionSummaryFragment extends Fragment {

    private static final String ARG_SESSION_ID = "session_id";
    private static final String ARG_COURSE_ID = "course_id";
    private static final int FILTER_ALL = 0;
    private static final int FILTER_PRESENT = 1;
    private static final int FILTER_LATE = 2;
    private static final int FILTER_ABSENT = 3;

    private final List<LiveStudentItem> allStudents = new ArrayList<>();
    private long sessionId;
    private int filter = FILTER_ALL;
    private LiveAttendanceAdapter adapter;

    private TextView tvSessionTitle, tvSummaryCounts;
    private TextView chipAll, chipPresent, chipLate, chipAbsent;
    private ProgressBar progressLoading;

    private Call<ApiResponse<AttendanceLiveResponse>> liveCall;
    private Call<ApiResponse<Void>> updateCall;

    public static AttendanceSessionSummaryFragment newInstance(long sessionId, long courseId) {
        AttendanceSessionSummaryFragment f = new AttendanceSessionSummaryFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_SESSION_ID, sessionId);
        args.putLong(ARG_COURSE_ID, courseId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_attendance_session_summary, container, false);
        ChildHeader.bind(this, root, "Chi tiết phiên điểm danh");

        sessionId = getArguments() != null ? getArguments().getLong(ARG_SESSION_ID, 0L) : 0L;

        tvSessionTitle = root.findViewById(R.id.tvSessionTitle);
        tvSummaryCounts = root.findViewById(R.id.tvSummaryCounts);
        chipAll = root.findViewById(R.id.chipAll);
        chipPresent = root.findViewById(R.id.chipPresent);
        chipLate = root.findViewById(R.id.chipLate);
        chipAbsent = root.findViewById(R.id.chipAbsent);
        progressLoading = root.findViewById(R.id.progressLoading);

        RecyclerView rv = root.findViewById(R.id.rvStudents);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new LiveAttendanceAdapter(this::showEditDialog);
        rv.setAdapter(adapter);

        chipAll.setOnClickListener(v -> setFilter(FILTER_ALL));
        chipPresent.setOnClickListener(v -> setFilter(FILTER_PRESENT));
        chipLate.setOnClickListener(v -> setFilter(FILTER_LATE));
        chipAbsent.setOnClickListener(v -> setFilter(FILTER_ABSENT));
        styleChips();

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (sessionId <= 0) {
            toast("Không xác định được phiên điểm danh");
            if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
            return;
        }
        load();
    }

    @Override
    public void onDestroyView() {
        if (liveCall != null) liveCall.cancel();
        liveCall = null;
        if (updateCall != null) updateCall.cancel();
        updateCall = null;
        tvSessionTitle = null;
        tvSummaryCounts = null;
        chipAll = null;
        chipPresent = null;
        chipLate = null;
        chipAbsent = null;
        progressLoading = null;
        adapter = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        if (liveCall != null) liveCall.cancel();
        liveCall = ApiClient.get(requireContext()).getAttendanceLive(sessionId);
        liveCall.enqueue(new Callback<ApiResponse<AttendanceLiveResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AttendanceLiveResponse>> call,
                                   @NonNull Response<ApiResponse<AttendanceLiveResponse>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    AttendanceLiveResponse data = res.body().getData();
                    AttendanceSessionItem s = data.getSession();
                    if (s != null) {
                        String course = s.getCourseName() != null ? s.getCourseName() : "Buổi điểm danh";
                        String time = HomeFormat.dateTime(s.getStartTime());
                        tvSessionTitle.setText(time.isEmpty() ? course : course + " · " + time);
                    }
                    allStudents.clear();
                    if (data.getStudents() != null) allStudents.addAll(data.getStudents());
                    updateSummaryCounts();
                    render();
                } else {
                    toast(ApiErrors.messageOf(res, "Không tải được danh sách"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AttendanceLiveResponse>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void updateSummaryCounts() {
        int present = 0, late = 0, absent = 0;
        for (LiveStudentItem s : allStudents) {
            if ("PRESENT".equals(s.getStatus())) present++;
            else if ("LATE".equals(s.getStatus())) late++;
            else if ("ABSENT".equals(s.getStatus())) absent++;
        }
        tvSummaryCounts.setText(String.format(Locale.US,
                "Tổng %d · Có mặt: %d · Đi muộn: %d · Vắng: %d",
                allStudents.size(), present, late, absent));
    }

    private void setFilter(int next) {
        filter = next;
        styleChips();
        render();
    }

    private void styleChips() {
        styleChip(chipAll, filter == FILTER_ALL);
        styleChip(chipPresent, filter == FILTER_PRESENT);
        styleChip(chipLate, filter == FILTER_LATE);
        styleChip(chipAbsent, filter == FILTER_ABSENT);
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chip.setTextColor(ContextCompat.getColor(requireContext(),
                active ? R.color.color_primary : R.color.color_text_secondary));
    }

    private void render() {
        List<LiveStudentItem> filtered = new ArrayList<>();
        for (LiveStudentItem s : allStudents) {
            String st = s.getStatus();
            if (filter == FILTER_PRESENT && !"PRESENT".equals(st)) continue;
            if (filter == FILTER_LATE && !"LATE".equals(st)) continue;
            if (filter == FILTER_ABSENT && !"ABSENT".equals(st) && !"EXCUSED".equals(st)) continue;
            filtered.add(s);
        }
        if (adapter != null) adapter.setItems(filtered);
    }

    private void showEditDialog(LiveStudentItem student) {
        if (!isAdded() || student.getStudentId() == null) return;
        final String[] labels = {"Có mặt", "Đi muộn", "Có phép", "Vắng"};
        final String[] codes = {"PRESENT", "LATE", "EXCUSED", "ABSENT"};
        int checked = 3;
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(student.getStatus())) { checked = i; break; }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Sửa điểm danh: " + student.getFullName())
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    d.dismiss();
                    if (updateCall != null) updateCall.cancel();
                    updateCall = ApiClient.get(requireContext())
                            .updateAttendanceRecord(new UpdateRecordRequest(sessionId, student.getStudentId(), codes[which]));
                    updateCall.enqueue(new Callback<ApiResponse<Void>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<Void>> call,
                                               @NonNull Response<ApiResponse<Void>> res) {
                            if (!isAdded() || getView() == null) return;
                            if (res.isSuccessful()) {
                                toast("Đã cập nhật");
                                load();
                            } else {
                                toast(ApiErrors.messageOf(res, "Không cập nhật được"));
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<Void>> call, @NonNull Throwable t) {
                            if (!call.isCanceled() && isAdded()) toast(ApiErrors.NETWORK_ERROR);
                        }
                    });
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void toast(String msg) {
        if (isAdded()) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
    }
}
