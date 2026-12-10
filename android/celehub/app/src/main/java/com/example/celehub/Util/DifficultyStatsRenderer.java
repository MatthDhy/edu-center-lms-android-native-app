package com.example.celehub.Util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.celehub.Model.DifficultyStatDto;
import com.example.celehub.R;

import java.util.List;
import java.util.Locale;

/** Helper dựng thẻ thống kê tỷ lệ đúng/sai theo 4 mức độ khó (NB/TH/VD/VDC) dùng token colors.xml. */
public final class DifficultyStatsRenderer {

    private DifficultyStatsRenderer() { }

    public static void bind(@NonNull LinearLayout container,
                            @Nullable View sectionWrapper,
                            @Nullable List<DifficultyStatDto> stats) {
        container.removeAllViews();
        if (stats == null || stats.isEmpty()) {
            if (sectionWrapper != null) sectionWrapper.setVisibility(View.GONE);
            return;
        }
        if (sectionWrapper != null) sectionWrapper.setVisibility(View.VISIBLE);

        Context ctx = container.getContext();
        float density = ctx.getResources().getDisplayMetrics().density;

        for (DifficultyStatDto s : stats) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = Math.round(8 * density);
            row.setLayoutParams(rLp);

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView badge = new TextView(ctx);
            badge.setTextSize(11f);
            badge.setTypeface(badge.getTypeface(), Typeface.BOLD);
            badge.setPadding(Math.round(8 * density), Math.round(3 * density),
                    Math.round(8 * density), Math.round(3 * density));
            String diff = s.getDifficulty();
            int fgColor;
            int bgColor;
            String label;
            if ("NB".equals(diff)) {
                label = "NB · Nhận biết";
                fgColor = ContextCompat.getColor(ctx, R.color.color_info);
                bgColor = ContextCompat.getColor(ctx, R.color.color_primary_container);
            } else if ("TH".equals(diff)) {
                label = "TH · Thông hiểu";
                fgColor = ContextCompat.getColor(ctx, R.color.color_success);
                bgColor = ContextCompat.getColor(ctx, R.color.color_success_container);
            } else if ("VD".equals(diff)) {
                label = "VD · Vận dụng";
                fgColor = ContextCompat.getColor(ctx, R.color.color_warning);
                bgColor = ContextCompat.getColor(ctx, R.color.color_warning_container);
            } else if ("VDC".equals(diff)) {
                label = "VDC · Vận dụng cao";
                fgColor = ContextCompat.getColor(ctx, R.color.color_danger);
                bgColor = ContextCompat.getColor(ctx, R.color.color_danger_container);
            } else {
                label = ctx.getString(R.string.quiz_diff_none);
                fgColor = ContextCompat.getColor(ctx, R.color.color_text_secondary);
                bgColor = ContextCompat.getColor(ctx, R.color.color_outline);
            }
            badge.setText(label);
            badge.setBackgroundResource(R.drawable.bg_chip);
            badge.setBackgroundTintList(ColorStateList.valueOf(bgColor));
            badge.setTextColor(fgColor);
            top.addView(badge);

            TextView tvMetric = new TextView(ctx);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            mLp.setMarginStart(Math.round(8 * density));
            tvMetric.setLayoutParams(mLp);
            tvMetric.setGravity(Gravity.END);
            tvMetric.setTextSize(12f);
            tvMetric.setTextColor(ContextCompat.getColor(ctx, R.color.color_on_surface));
            String rateStr = s.getAvgCorrectRate() != null
                    ? String.format(Locale.US, "%.0f%%", s.getAvgCorrectRate()) : "--";
            tvMetric.setText(s.getQuestionCount() + " câu · "
                    + s.getCorrectCount() + "/" + s.getTotalCount() + " đúng (" + rateStr + ")");
            top.addView(tvMetric);
            row.addView(top);

            ProgressBar pb = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.round(6 * density));
            pLp.topMargin = Math.round(5 * density);
            pb.setLayoutParams(pLp);
            pb.setMax(100);
            pb.setProgress(s.getAvgCorrectRate() != null
                    ? Math.max(0, Math.min(100, (int) Math.round(s.getAvgCorrectRate()))) : 0);
            pb.setProgressTintList(ColorStateList.valueOf(fgColor));
            pb.setProgressBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, R.color.color_outline)));
            row.addView(pb);

            container.addView(row);
        }
    }
}
