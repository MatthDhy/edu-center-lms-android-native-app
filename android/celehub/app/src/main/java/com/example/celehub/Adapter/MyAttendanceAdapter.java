package com.example.celehub.Adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Model.MyAttendanceRecord;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;

import java.util.ArrayList;
import java.util.List;

/** Adapter danh sách lịch sử điểm danh từng buổi của học viên. */
public class MyAttendanceAdapter extends RecyclerView.Adapter<MyAttendanceAdapter.VH> {

    private final List<MyAttendanceRecord> items = new ArrayList<>();

    public void setItems(List<MyAttendanceRecord> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_attendance_history, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        MyAttendanceRecord r = items.get(position);
        String dateText = HomeFormat.shortDateTime(r.getStartTime());
        if (dateText.isEmpty()) dateText = "Buổi #" + (items.size() - position);
        h.tvDate.setText(dateText);

        h.tvMethod.setText("Hình thức: " + formatMethod(r.getMethod()));

        String status = r.getStatus() == null ? "" : r.getStatus();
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
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static String formatMethod(String method) {
        if ("QR".equals(method)) return "Quét mã QR";
        if ("PIN".equals(method)) return "Nhập mã PIN";
        if ("MANUAL".equals(method)) return "Giảng viên điểm danh";
        return "Chưa check-in";
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvDate;
        final TextView tvMethod;
        final TextView tvStatus;

        VH(@NonNull View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvMethod = itemView.findViewById(R.id.tvMethod);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}
