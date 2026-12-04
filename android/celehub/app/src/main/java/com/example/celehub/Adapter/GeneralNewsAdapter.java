package com.example.celehub.Adapter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Model.NotificationItem;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.ImageDisplay;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

/** Adapter lưới 2 cột cho tab "Chung" (type=GENERAL). */
public class GeneralNewsAdapter extends RecyclerView.Adapter<GeneralNewsAdapter.Holder> {

    public interface OnItemClickListener {
        void onItemClick(NotificationItem item);
    }

    private final List<NotificationItem> items = new ArrayList<>();
    private final OnItemClickListener listener;

    public GeneralNewsAdapter(@NonNull OnItemClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<NotificationItem> data) {
        items.clear();
        items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification_general, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        NotificationItem item = items.get(position);
        Context ctx = h.itemView.getContext();
        boolean read = item.isRead();

        h.card.setCardBackgroundColor(read
                ? Color.WHITE : ctx.getColor(R.color.color_primary_container));
        h.dotUnread.setVisibility(read ? View.INVISIBLE : View.VISIBLE);

        h.tvTitle.setText(item.getTitle());
        h.tvTitle.setTypeface(h.tvTitle.getTypeface(), read ? Typeface.NORMAL : Typeface.BOLD);
        h.tvTitle.setTextColor(ctx.getColor(
                read ? R.color.color_text_secondary : R.color.color_on_surface));
        h.tvTime.setText(HomeFormat.ago(item.getCreatedAt()));

        ImageDisplay.bindThumbnail(h.imgThumb, item.getImageUrl());
        h.itemView.setOnClickListener(v -> listener.onItemClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final ImageView imgThumb;
        final View dotUnread;
        final TextView tvTitle;
        final TextView tvTime;

        Holder(@NonNull View itemView) {
            super(itemView);
            card = (MaterialCardView) itemView;
            imgThumb = itemView.findViewById(R.id.imgThumb);
            dotUnread = itemView.findViewById(R.id.dotUnread);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvTime = itemView.findViewById(R.id.tvTime);
        }
    }
}
