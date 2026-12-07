package com.example.celehub.Adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Model.GradeEntry;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;

import java.util.ArrayList;
import java.util.List;

/** Adapter chung cho các đầu điểm Quiz & Bài tập của 1 môn / 1 học viên. */
public class GradeEntryAdapter extends RecyclerView.Adapter<GradeEntryAdapter.VH> {

    public interface OnClick {
        void onClick(GradeEntry entry);
    }

    private final List<GradeEntry> items = new ArrayList<>();
    private final OnClick listener;

    public GradeEntryAdapter(OnClick listener) {
        this.listener = listener;
    }

    public void submit(List<GradeEntry> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_grade_entry, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        GradeEntry e = items.get(position);
        h.tvTitle.setText(e.getTitle());
        String typeLabel = "QUIZ".equals(e.getType()) ? "Quiz" : "Bài tập";
        String dt = HomeFormat.date(e.getDate());
        h.tvMeta.setText(dt.isEmpty() ? typeLabel : typeLabel + " · " + dt);

        String st = e.getStatus() == null ? "GRADED" : e.getStatus();
        if (e.getScore() != null) {
            h.tvScore.setText(HomeFormat.score(e.getScore()) + "/" + HomeFormat.score(e.getMaxScore()));
            StatusChip.apply(h.tvStatus, "Đã chấm", StatusChip.Variant.SUCCESS);
        } else if ("PENDING".equals(st)) {
            h.tvScore.setText("–");
            StatusChip.apply(h.tvStatus, "Đang chờ chấm", StatusChip.Variant.WARNING);
        } else {
            h.tvScore.setText("–");
            StatusChip.apply(h.tvStatus, "Chưa nộp", StatusChip.Variant.NEUTRAL);
        }
        h.itemView.setOnClickListener(v -> listener.onClick(e));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvTitle, tvMeta, tvScore, tvStatus;

        VH(@NonNull View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tvEntryTitle);
            tvMeta = v.findViewById(R.id.tvEntryMeta);
            tvScore = v.findViewById(R.id.tvEntryScore);
            tvStatus = v.findViewById(R.id.tvEntryStatus);
        }
    }
}
