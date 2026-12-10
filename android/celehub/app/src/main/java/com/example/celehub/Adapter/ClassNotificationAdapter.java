package com.example.celehub.Adapter;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Model.NotificationItem;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

/** Adapter danh sách dọc cho tab "Lớp học" (type=CLASS), hỗ trợ vuốt xóa. */
public class ClassNotificationAdapter extends RecyclerView.Adapter<ClassNotificationAdapter.Holder> {

    public interface OnItemClickListener {
        void onItemClick(NotificationItem item);
    }

    private final List<NotificationItem> items = new ArrayList<>();
    private final OnItemClickListener listener;

    public ClassNotificationAdapter(@NonNull OnItemClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<NotificationItem> data) {
        items.clear();
        items.addAll(data);
        notifyDataSetChanged();
    }

    public NotificationItem getItem(int position) {
        return items.get(position);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        NotificationItem item = items.get(position);
        Context ctx = h.itemView.getContext();
        boolean read = item.isRead();

        h.card.setCardBackgroundColor(ContextCompat.getColor(ctx,
                read ? R.color.white : R.color.color_primary_container));
        h.dotUnread.setVisibility(read ? View.INVISIBLE : View.VISIBLE);

        h.tvTitle.setText(item.getTitle());
        h.tvTitle.setTypeface(h.tvTitle.getTypeface(), read ? Typeface.NORMAL : Typeface.BOLD);
        h.tvTitle.setTextColor(ContextCompat.getColor(ctx,
                read ? R.color.color_text_secondary : R.color.color_on_surface));

        String prio = item.getPriority();
        if ("URGENT".equalsIgnoreCase(prio)) {
            h.tvPriorityBadge.setVisibility(View.VISIBLE);
            StatusChip.apply(h.tvPriorityBadge, ctx.getString(R.string.notif_priority_urgent), StatusChip.Variant.DANGER);
        } else if ("WARNING".equalsIgnoreCase(prio)) {
            h.tvPriorityBadge.setVisibility(View.VISIBLE);
            StatusChip.apply(h.tvPriorityBadge, ctx.getString(R.string.notif_priority_warning), StatusChip.Variant.WARNING);
        } else {
            h.tvPriorityBadge.setVisibility(View.GONE);
        }

        boolean hasContent = item.getContent() != null && !item.getContent().trim().isEmpty();
        h.tvContent.setVisibility(hasContent ? View.VISIBLE : View.GONE);
        if (hasContent) h.tvContent.setText(item.getContent());

        h.tvTime.setText(HomeFormat.ago(item.getCreatedAt()));
        h.itemView.setOnClickListener(v -> listener.onItemClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final View dotUnread;
        final TextView tvTitle;
        final TextView tvPriorityBadge;
        final TextView tvContent;
        final TextView tvTime;

        Holder(@NonNull View itemView) {
            super(itemView);
            card = (MaterialCardView) itemView;
            dotUnread = itemView.findViewById(R.id.dotUnread);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvPriorityBadge = itemView.findViewById(R.id.tvPriorityBadge);
            tvContent = itemView.findViewById(R.id.tvContent);
            tvTime = itemView.findViewById(R.id.tvTime);
        }
    }
}
