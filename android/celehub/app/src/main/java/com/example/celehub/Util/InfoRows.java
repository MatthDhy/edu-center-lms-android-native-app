package com.example.celehub.Util;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.example.celehub.R;

/** Thêm một dòng "nhãn - giá trị" (có thể kèm nút sao chép) vào một LinearLayout. */
public final class InfoRows {

    private InfoRows() { }

    /** copyValue = null thì ẩn nút sao chép. */
    public static void add(LinearLayout parent, String label, @Nullable String value,
                           @Nullable String copyValue) {
        Context ctx = parent.getContext();
        View row = LayoutInflater.from(ctx).inflate(R.layout.item_info_row, parent, false);
        ((TextView) row.findViewById(R.id.tvInfoLabel)).setText(label);
        ((TextView) row.findViewById(R.id.tvInfoValue)).setText(value == null ? "" : value);

        View copy = row.findViewById(R.id.btnInfoCopy);
        if (copyValue == null) {
            copy.setVisibility(View.GONE);
        } else {
            copy.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm == null) return;
                cm.setPrimaryClip(ClipData.newPlainText(label, copyValue));
                Toast.makeText(ctx, "Đã sao chép " + label.toLowerCase(), Toast.LENGTH_SHORT).show();
            });
        }
        parent.addView(row);
    }
}