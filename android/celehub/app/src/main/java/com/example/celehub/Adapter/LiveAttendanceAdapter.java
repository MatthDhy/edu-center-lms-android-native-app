package com.example.celehub.Adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Model.LiveStudentItem;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.ImageDisplay;
import com.example.celehub.Util.StatusChip;

import java.util.ArrayList;
import java.util.List;

/** Adapter danh sách học viên trực tiếp hoặc tổng kết buổi điểm danh (cho phép chạm sửa thủ công). */
public class LiveAttendanceAdapter extends RecyclerView.Adapter<LiveAttendanceAdapter.VH> {

    public interface OnStudentClickListener {
        void onStudentClick(LiveStudentItem student);
    }

    private final List<LiveStudentItem> items = new ArrayList<>();
    private final OnStudentClickListener listener;

    public LiveAttendanceAdapter(OnStudentClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<LiveStudentItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_live_attendance, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        LiveStudentItem item = items.get(position);
        String name = item.getFullName() != null ? item.getFullName() : "Học viên";
        h.tvStudentName.setText(name);
        h.tvInitials.setText(HomeFormat.initials(name));
        ImageDisplay.bindAvatar(h.ivAvatar, h.tvInitials, item.getAvatarUrl());

        String time = HomeFormat.dateTime(item.getCheckInTime());
        String methodLabel = formatMethod(item.getMethod());
        if (!time.isEmpty()) {
            h.tvMethodTime.setText(methodLabel + " · " + time);
        } else {
            h.tvMethodTime.setText(methodLabel);
        }

        String status = item.getStatus() == null ? "ABSENT" : item.getStatus();
        switch (status) {
            case "PRESENT":
                StatusChip.apply(h.tvStatus, "Có mặt", StatusChip.Variant.SUCCESS);
                break;
            case "LATE":
                StatusChip.apply(h.tvStatus, "Đi muộn", StatusChip.Variant.WARNING);
                break;
            case "EXCUSED":
                StatusChip.apply(h.tvStatus, "Có phép", StatusChip.Variant.PRIMARY);
                break;
            case "ABSENT":
            default:
                StatusChip.apply(h.tvStatus, "Vắng", StatusChip.Variant.DANGER);
                break;
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onStudentClick(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static String formatMethod(String method) {
        if ("QR".equals(method)) return "Quét QR";
        if ("PIN".equals(method)) return "Nhập PIN";
        if ("MANUAL".equals(method)) return "Chỉnh tay";
        return "Chưa điểm danh";
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvInitials;
        final ImageView ivAvatar;
        final TextView tvStudentName;
        final TextView tvMethodTime;
        final TextView tvStatus;

        VH(@NonNull View itemView) {
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvInitials);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            tvStudentName = itemView.findViewById(R.id.tvStudentName);
            tvMethodTime = itemView.findViewById(R.id.tvMethodTime);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}
