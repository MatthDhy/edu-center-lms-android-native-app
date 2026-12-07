package com.example.celehub.Fragment;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.LeaveRequestItem;
import com.example.celehub.Model.LeaveReviewRequest;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Chi tiết đơn xin nghỉ (HV & GV; GV có nút Duyệt / Không duyệt khi đơn đang Chờ duyệt). */
public class LeaveDetailFragment extends Fragment {

    private static final String ARG_JSON = "leave_json";
    private static final String ARG_ID = "leave_id";

    private LeaveRequestItem item;
    private long targetLeaveId;
    private boolean isTeacher;
    private final List<Call<?>> activeCalls = new ArrayList<>();

    private ProgressBar progressLoading;
    private View llContent, boxStatusBanner, boxRejectReason, llTeacherActions;
    private TextView tvStatusChip, tvStatusSub, tvDetailStudent, tvDetailBody;
    private TextView tvMakeupTitle, tvMakeupSub, tvRejectReason, tvCreatedAt;
    private MaterialButton btnViewAttachment;

    public static LeaveDetailFragment newInstance(@NonNull LeaveRequestItem item) {
        LeaveDetailFragment f = new LeaveDetailFragment();
        Bundle args = new Bundle();
        args.putString(ARG_JSON, new Gson().toJson(item));
        f.setArguments(args);
        return f;
    }

    public static LeaveDetailFragment newInstanceById(long leaveId) {
        LeaveDetailFragment f = new LeaveDetailFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_ID, leaveId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_leave_detail, container, false);
        ChildHeader.bind(this, root, "Chi tiết đơn xin nghỉ");
        isTeacher = SessionManager.get(requireContext()).isTeacher();

        if (getArguments() != null) {
            String json = getArguments().getString(ARG_JSON);
            if (json != null) item = new Gson().fromJson(json, LeaveRequestItem.class);
            targetLeaveId = getArguments().getLong(ARG_ID, 0L);
        }

        progressLoading = root.findViewById(R.id.progressLoading);
        llContent = root.findViewById(R.id.llContent);
        boxStatusBanner = root.findViewById(R.id.boxStatusBanner);
        boxRejectReason = root.findViewById(R.id.boxRejectReason);
        llTeacherActions = root.findViewById(R.id.llTeacherActions);
        tvStatusChip = root.findViewById(R.id.tvStatusChip);
        tvStatusSub = root.findViewById(R.id.tvStatusSub);
        tvDetailStudent = root.findViewById(R.id.tvDetailStudent);
        tvDetailBody = root.findViewById(R.id.tvDetailBody);
        tvMakeupTitle = root.findViewById(R.id.tvMakeupTitle);
        tvMakeupSub = root.findViewById(R.id.tvMakeupSub);
        tvRejectReason = root.findViewById(R.id.tvRejectReason);
        tvCreatedAt = root.findViewById(R.id.tvCreatedAt);
        btnViewAttachment = root.findViewById(R.id.btnViewAttachment);

        root.findViewById(R.id.btnApprove).setOnClickListener(v -> confirmApprove());
        root.findViewById(R.id.btnReject).setOnClickListener(v -> showRejectDialog());

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (item != null) {
            bindItem();
        } else if (targetLeaveId > 0) {
            fetchById();
        }
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) c.cancel();
        activeCalls.clear();
        progressLoading = null;
        llContent = null;
        boxStatusBanner = null;
        boxRejectReason = null;
        llTeacherActions = null;
        tvStatusChip = null;
        tvStatusSub = null;
        tvDetailStudent = null;
        tvDetailBody = null;
        tvMakeupTitle = null;
        tvMakeupSub = null;
        tvRejectReason = null;
        tvCreatedAt = null;
        btnViewAttachment = null;
        super.onDestroyView();
    }

    private void fetchById() {
        progressLoading.setVisibility(View.VISIBLE);
        llContent.setVisibility(View.GONE);
        Call<ApiResponse<List<LeaveRequestItem>>> call = isTeacher
                ? ApiClient.get(requireContext()).getTeacherLeaveRequests(null)
                : ApiClient.get(requireContext()).getMyLeaveRequests();
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<LeaveRequestItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<LeaveRequestItem>>> call,
                                   @NonNull Response<ApiResponse<List<LeaveRequestItem>>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    for (LeaveRequestItem r : res.body().getData()) {
                        if (r.getId() != null && r.getId() == targetLeaveId) {
                            item = r;
                            bindItem();
                            return;
                        }
                    }
                    Toast.makeText(requireContext(), "Không tìm thấy đơn xin nghỉ", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<LeaveRequestItem>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (!call.isCanceled() && isAdded() && getView() != null) {
                    progressLoading.setVisibility(View.GONE);
                    Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void bindItem() {
        if (item == null) return;
        llContent.setVisibility(View.VISIBLE);
        String st = item.getStatus() == null ? "PENDING" : item.getStatus();
        switch (st) {
            case "APPROVED":
                boxStatusBanner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_success_container)));
                StatusChip.apply(tvStatusChip, "Đã duyệt", StatusChip.Variant.SUCCESS);
                tvStatusSub.setText("Đơn xin nghỉ đã được giảng viên phê duyệt.");
                break;
            case "REJECTED":
                boxStatusBanner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_danger_container)));
                StatusChip.apply(tvStatusChip, "Không duyệt", StatusChip.Variant.DANGER);
                tvStatusSub.setText("Giảng viên đã từ chối đơn xin nghỉ này.");
                break;
            default:
                boxStatusBanner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_warning_container)));
                StatusChip.apply(tvStatusChip, "Đang chờ duyệt", StatusChip.Variant.WARNING);
                tvStatusSub.setText("Đơn đang chờ giảng viên xem xét.");
                break;
        }

        tvDetailStudent.setText(item.getStudentName() != null ? item.getStudentName() : "Học viên");
        String room = item.getRoom() != null && !item.getRoom().isEmpty() ? " · Phòng " + item.getRoom() : "";
        tvDetailBody.setText("Lớp: " + (item.getCourseName() != null ? item.getCourseName() : "")
                + "\nBuổi nghỉ: " + HomeFormat.dateTime(item.getLessonStart()) + room
                + "\nLý do: " + (item.getReason() != null ? item.getReason() : ""));

        String attUrl = item.getAttachmentUrl();
        if (attUrl != null && !attUrl.trim().isEmpty()) {
            btnViewAttachment.setVisibility(View.VISIBLE);
            btnViewAttachment.setOnClickListener(v -> openAttachment(attUrl.trim()));
        } else {
            btnViewAttachment.setVisibility(View.GONE);
        }

        if (item.getMakeupLessonId() != null) {
            tvMakeupTitle.setText("Có lịch học bù kèm theo");
            String mRoom = item.getMakeupRoom() != null ? " · Phòng " + item.getMakeupRoom() : "";
            tvMakeupSub.setText((item.getMakeupCourseName() != null ? item.getMakeupCourseName() : "")
                    + "\n" + HomeFormat.dateTime(item.getMakeupStart()) + mRoom);
        } else {
            tvMakeupTitle.setText("Không đăng ký học bù");
            tvMakeupSub.setText("Học viên chỉ xin phép nghỉ buổi học này.");
        }

        if ("REJECTED".equals(st) && item.getRejectReason() != null && !item.getRejectReason().isEmpty()) {
            boxRejectReason.setVisibility(View.VISIBLE);
            tvRejectReason.setText(item.getRejectReason());
        } else {
            boxRejectReason.setVisibility(View.GONE);
        }

        String created = HomeFormat.dateTime(item.getCreatedAt());
        tvCreatedAt.setText(created.isEmpty() ? "" : "Gửi lúc " + created);

        llTeacherActions.setVisibility(isTeacher && "PENDING".equals(st) ? View.VISIBLE : View.GONE);
    }

    private void openAttachment(String url) {
        String path = Uri.parse(url).getPath();
        String lower = (path != null ? path : url).toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception e) {
                Toast.makeText(requireContext(), "Không mở được tệp PDF", Toast.LENGTH_SHORT).show();
            }
        } else if (isAdded() && !getParentFragmentManager().isStateSaved()) {
            ImageViewerDialogFragment.newInstance(url).show(getParentFragmentManager(), "image_viewer");
        }
    }

    private void confirmApprove() {
        if (!isAdded() || item == null || item.getId() == null) return;
        String makeupNote = item.getMakeupLessonId() != null
                ? "\nLịch học bù (" + item.getMakeupCourseName() + ") cũng sẽ được xác nhận."
                : "";
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Xác nhận duyệt đơn?")
                .setMessage("Duyệt đơn xin nghỉ của " + item.getStudentName() + "?" + makeupNote)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Duyệt đơn", (d, w) -> callApprove())
                .show();
    }

    private void callApprove() {
        Call<ApiResponse<LeaveRequestItem>> call = ApiClient.get(requireContext()).approveLeaveRequest(item.getId());
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<LeaveRequestItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<LeaveRequestItem>> call,
                                   @NonNull Response<ApiResponse<LeaveRequestItem>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    item = res.body().getData();
                    bindItem();
                    Toast.makeText(requireContext(), "Đã duyệt đơn xin nghỉ", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(), ApiErrors.messageOf(res, "Không duyệt được đơn"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<LeaveRequestItem>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (!call.isCanceled() && isAdded()) Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showRejectDialog() {
        if (!isAdded() || item == null || item.getId() == null) return;
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * density);
        box.setPadding(pad, pad / 2, pad, 0);

        EditText et = new EditText(requireContext());
        et.setHint("Nhập lý do từ chối...");
        et.setMinLines(2);

        String[] quickReasons = {
                "Vắng vào ngày kiểm tra",
                "Quá số buổi nghỉ cho phép",
                "Cần bổ sung minh chứng"
        };
        for (String r : quickReasons) {
            TextView chip = new TextView(requireContext());
            chip.setText("• " + r);
            chip.setTextSize(12f);
            chip.setTextColor(0xFF3B2A78);
            chip.setPadding(Math.round(10 * density), Math.round(6 * density),
                    Math.round(10 * density), Math.round(6 * density));
            chip.setBackgroundResource(R.drawable.bg_round_12);
            chip.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFEFEAFB));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Math.round(6 * density);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                et.setText(r);
                et.setSelection(r.length());
            });
            box.addView(chip);
        }
        box.addView(et);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Không duyệt đơn?")
                .setView(box)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Xác nhận không duyệt", (d, w) -> {
                    String reason = et.getText().toString().trim();
                    callReject(reason.isEmpty() ? null : reason);
                })
                .show();
    }

    private void callReject(@Nullable String reason) {
        Call<ApiResponse<LeaveRequestItem>> call = ApiClient.get(requireContext())
                .rejectLeaveRequest(item.getId(), new LeaveReviewRequest(reason));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<LeaveRequestItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<LeaveRequestItem>> call,
                                   @NonNull Response<ApiResponse<LeaveRequestItem>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    item = res.body().getData();
                    bindItem();
                    Toast.makeText(requireContext(), "Đã từ chối đơn", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(), ApiErrors.messageOf(res, "Không từ chối được đơn"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<LeaveRequestItem>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (!call.isCanceled() && isAdded()) Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
