package com.example.celehub.Util;

import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.celehub.R;

/** Helper dùng chung cho trạng thái tải (Skeleton) và danh sách trống / lỗi mạng (Empty State). */
public final class UiStateHelper {

    private UiStateHelper() { }

    public static void showSkeleton(@Nullable View skeletonRoot, boolean show) {
        if (skeletonRoot == null) return;
        if (show) {
            skeletonRoot.setVisibility(View.VISIBLE);
            if (skeletonRoot.getAnimation() == null) {
                AlphaAnimation anim = new AlphaAnimation(0.55f, 1.0f);
                anim.setDuration(650L);
                anim.setRepeatMode(Animation.REVERSE);
                anim.setRepeatCount(Animation.INFINITE);
                skeletonRoot.startAnimation(anim);
            }
        } else {
            skeletonRoot.clearAnimation();
            skeletonRoot.setVisibility(View.GONE);
        }
    }

    public static void showEmpty(@Nullable View emptyRoot,
                                 @NonNull String title,
                                 @Nullable String subtitle,
                                 @DrawableRes int iconRes,
                                 @Nullable Runnable retryAction) {
        if (emptyRoot == null) return;
        emptyRoot.setVisibility(View.VISIBLE);
        TextView tvTitle = emptyRoot.findViewById(R.id.tvEmptyTitle);
        TextView tvSub = emptyRoot.findViewById(R.id.tvEmptySub);
        ImageView ivIcon = emptyRoot.findViewById(R.id.ivEmptyIcon);
        View btnRetry = emptyRoot.findViewById(R.id.btnEmptyRetry);

        if (tvTitle != null) tvTitle.setText(title);
        if (tvSub != null) {
            if (subtitle != null && !subtitle.trim().isEmpty()) {
                tvSub.setText(subtitle.trim());
                tvSub.setVisibility(View.VISIBLE);
            } else {
                tvSub.setVisibility(View.GONE);
            }
        }
        if (ivIcon != null && iconRes != 0) {
            ivIcon.setImageResource(iconRes);
        }
        if (btnRetry != null) {
            if (retryAction != null) {
                btnRetry.setVisibility(View.VISIBLE);
                btnRetry.setOnClickListener(v -> retryAction.run());
            } else {
                btnRetry.setVisibility(View.GONE);
            }
        }
    }

    public static void hideEmpty(@Nullable View emptyRoot) {
        if (emptyRoot != null) emptyRoot.setVisibility(View.GONE);
    }
}
