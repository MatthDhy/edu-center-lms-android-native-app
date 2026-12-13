package com.example.celehub.Util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.example.celehub.Model.AssignmentItem;
import com.example.celehub.Model.SubmissionItem;
import com.example.celehub.R;

/** Chip trạng thái dạng viên thuốc, chuẩn hóa màu, cỡ chữ và icon theo token. */
public final class StatusChip {

    private StatusChip() { }

    public enum Variant { PRIMARY, SUCCESS, WARNING, DANGER, NEUTRAL }

    public static void apply(TextView chip, String text, Variant variant) {
        applyWithIcon(chip, text, 0, variant);
    }

    public static void applyWithIcon(TextView chip, String text, @DrawableRes int iconRes, Variant variant) {
        Context c = chip.getContext();
        int bg;
        int fg;
        switch (variant) {
            case SUCCESS:
                bg = R.color.color_success_container;
                fg = R.color.color_success;
                break;
            case WARNING:
                bg = R.color.color_warning_container;
                fg = R.color.color_warning;
                break;
            case DANGER:
                bg = R.color.color_danger_container;
                fg = R.color.color_danger;
                break;
            case NEUTRAL:
                bg = R.color.color_outline;
                fg = R.color.color_text_muted;
                break;
            default:
                bg = R.color.color_primary_container;
                fg = R.color.color_primary;
        }
        int fgColor = ContextCompat.getColor(c, fg);
        float d = c.getResources().getDisplayMetrics().density;
        chip.setText(text);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        chip.setPadding(Math.round(10 * d), Math.round(4 * d), Math.round(10 * d), Math.round(4 * d));
        chip.setBackgroundResource(R.drawable.bg_chip);
        chip.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(c, bg)));
        chip.setTextColor(fgColor);

        if (iconRes != 0) {
            Drawable icon = ContextCompat.getDrawable(c, iconRes);
            if (icon != null) {
                Drawable wrapped = DrawableCompat.wrap(icon.mutate());
                DrawableCompat.setTint(wrapped, fgColor);
                int size = Math.round(14 * d);
                wrapped.setBounds(0, 0, size, size);
                chip.setCompoundDrawablePadding(Math.round(4 * d));
                chip.setCompoundDrawables(wrapped, null, null, null);
                return;
            }
        }
        chip.setCompoundDrawablePadding(0);
        chip.setCompoundDrawables(null, null, null, null);
    }

    /** Chip trạng thái bài tập của học viên. */
    public static void forAssignment(TextView chip, AssignmentItem a) {
        String status = a.getStatus() == null ? "" : a.getStatus();
        switch (status) {
            case "SUBMITTED": {
                SubmissionItem s = a.getMySubmission();
                if (s != null && s.isLate()) {
                    applyWithIcon(chip, "Nộp trễ", R.drawable.ic_timer, Variant.WARNING);
                } else {
                    applyWithIcon(chip, "Đã nộp", R.drawable.ic_check_circle, Variant.SUCCESS);
                }
                break;
            }
            case "GRADED": {
                String text = "Đã chấm";
                SubmissionItem s = a.getMySubmission();
                if (s != null && s.getScore() != null) {
                    text += " " + HomeFormat.score(s.getScore())
                            + "/" + HomeFormat.score(a.getMaxScoreOrDefault());
                }
                if (s != null && s.isLate()) {
                    text += " · Trễ";
                }
                applyWithIcon(chip, text, R.drawable.ic_check_circle, Variant.SUCCESS);
                break;
            }
            case "OVERDUE":
                applyWithIcon(chip, "Quá hạn", R.drawable.ic_timer, Variant.DANGER);
                break;
            case "CLOSED":
                applyWithIcon(chip, "Đã khóa", R.drawable.ic_lock, Variant.NEUTRAL);
                break;
            default:
                apply(chip, "Chưa nộp", Variant.PRIMARY);
        }
    }

    /** Chip trạng thái bài tập đã giao (giáo viên). */
    public static void forTeacherAssignment(TextView chip, AssignmentItem a) {
        if (a.isLocked()) {
            applyWithIcon(chip, "Đã khóa", R.drawable.ic_lock, Variant.DANGER);
        } else if (a.isPastDeadline()) {
            apply(chip, "Hết hạn", Variant.NEUTRAL);
        } else {
            applyWithIcon(chip, "Đang mở", R.drawable.ic_timer, Variant.WARNING);
        }
    }
}