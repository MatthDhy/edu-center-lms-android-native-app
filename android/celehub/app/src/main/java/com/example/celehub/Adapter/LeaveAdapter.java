package com.example.celehub.Adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Model.LeaveRequestItem;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;

import java.util.ArrayList;
import java.util.List;

/** Adapter danh sách đơn xin nghỉ (dùng chung cho Học viên và Giảng viên). */
public class LeaveAdapter extends RecyclerView.Adapter<LeaveAdapter.VH> {

    public interface OnClick {
        void onClick(LeaveRequestItem item);
    }

    private final List<LeaveRequestItem> items = new ArrayList<>();
    private final boolean teacherMode;
    private final OnClick listener;

    public LeaveAdapter(boolean teacherMode, OnClick listener) {
        this.teacherMode = teacherMode;
        this.listener = listener;
    }

    public void setItems(List<LeaveRequestItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_leave_request, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        LeaveRequestItem r = items.get(position);
        if (teacherMode) {
            h.tvTitle.setText(r.getStudentName() != null ? r.getStudentName() : "Học viên");
            h.tvMeta.setText((r.getCourseName() != null ? r.getCourseName() : "")
                    + " · Nghỉ: " + HomeFormat.dateTime(r.getLessonStart()));
        } else {
            h.tvTitle.setText(r.getCourseName() != null ? r.getCourseName() : "Đơn xin nghỉ");
            h.tvMeta.setText("Buổi nghỉ: " + HomeFormat.dateTime(r.getLessonStart()));
        }

        String st = r.getStatus() == null ? "PENDING" : r.getStatus();
        switch (st) {
            case "APPROVED":
                StatusChip.apply(h.tvStatus, "Đã duyệt", StatusChip.Variant.SUCCESS);
                break;
            case "REJECTED":
                StatusChip.apply(h.tvStatus, "Không duyệt", StatusChip.Variant.DANGER);
                break;
            default:
                StatusChip.apply(h.tvStatus, "Chờ duyệt", StatusChip.Variant.WARNING);
                break;
        }

        if (r.getMakeupLessonId() != null) {
            StatusChip.apply(h.tvMakeupBadge, "Có học bù", StatusChip.Variant.PRIMARY);
        } else {
            StatusChip.apply(h.tvMakeupBadge, "Không học bù", StatusChip.Variant.NEUTRAL);
        }

        String created = HomeFormat.date(r.getCreatedAt());
        h.tvCreatedAt.setText(created.isEmpty() ? "" : "Gửi " + created);
        h.itemView.setOnClickListener(v -> listener.onClick(r));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvTitle, tvStatus, tvMeta, tvMakeupBadge, tvCreatedAt;

        VH(@NonNull View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tvLeaveTitle);
            tvStatus = v.findViewById(R.id.tvLeaveStatus);
            tvMeta = v.findViewById(R.id.tvLeaveMeta);
            tvMakeupBadge = v.findViewById(R.id.tvMakeupBadge);
            tvCreatedAt = v.findViewById(R.id.tvCreatedAt);
        }
    }
}
