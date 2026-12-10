package com.example.celehub.Util;

import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.DecodeFormat;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.example.celehub.R;

/**
 * Helper hiển thị ảnh chuẩn cho Thông báo, Bài tập và Quiz:
 * - Màn hình chi tiết (NotificationDetailFragment, AssignmentDetailFragment, QuizPlayerFragment,
 *   QuizReviewFragment): tuyệt đối KHÔNG dùng centerCrop; luôn dùng {@link #bindFit} để giữ trọn
 *   nội dung, tránh giật layout và không kéo giãn làm mờ ảnh công thức nhỏ (giới hạn 1.0x * density).
 * - Thẻ danh sách / lưới tỷ lệ cố định 4:3 hoặc 16:9: dùng {@link #bindThumbnail} (cho phép centerCrop).
 */
public final class ImageDisplay {

    /** Thẻ meta viewport chuẩn cho WebView KaTeX (Quiz Player & Preview). */
    public static final String KATEX_VIEWPORT_META =
            "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no\">";

    /** Quy chuẩn CSS bắt buộc trong &lt;style&gt; của template WebView KaTeX. */
    public static final String KATEX_WEBVIEW_CSS =
            "body { margin: 0; padding: 0; overflow-x: hidden; word-wrap: break-word; }\n"
            + "img { max-width: 100%; height: auto; display: block; margin: 8px auto; object-fit: contain; }\n"
            + ".katex { font-size: 1.06em; }\n"
            + ".katex-display { overflow-x: auto; overflow-y: hidden; padding: 6px 0; max-width: 100%; }";

    private ImageDisplay() { }

    /**
     * Tải ảnh vừa khít khung hiển thị mà không crop và không giật layout.
     *
     * @param view             ImageView đích
     * @param url              URL ảnh từ backend
     * @param naturalW         chiều rộng gốc (px) do backend trả về, có thể null
     * @param naturalH         chiều cao gốc (px) do backend trả về, có thể null
     * @param containerWidthPx chiều rộng tối đa của vùng chứa (px)
     */
    public static void bindFit(
            @NonNull ImageView view,
            @Nullable String url,
            @Nullable Integer naturalW,
            @Nullable Integer naturalH,
            int containerWidthPx
    ) {
        bindFit(view, url, naturalW, naturalH, containerWidthPx, 0);
    }

    /**
     * Phiên bản {@link #bindFit} cho phép giới hạn chiều cao tối đa (ví dụ 70% màn hình cho poster dài).
     */
    public static void bindFit(
            @NonNull ImageView view,
            @Nullable String url,
            @Nullable Integer naturalW,
            @Nullable Integer naturalH,
            int containerWidthPx,
            int maxHeightPx
    ) {
        if (url == null || url.trim().isEmpty()) {
            Glide.with(view).clear(view);
            view.setImageDrawable(null);
            view.setVisibility(View.GONE);
            return;
        }

        view.setVisibility(View.VISIBLE);
        int effectiveContainerW = resolveContainerWidth(view, containerWidthPx);

        if (naturalW != null && naturalW > 0 && naturalH != null && naturalH > 0 && effectiveContainerW > 0) {
            float density = view.getResources().getDisplayMetrics().density;
            int maxDisplayW = Math.round(naturalW * density); // hệ số 1.0 * density để ảnh công thức nhỏ sắc nét
            int displayW = Math.min(effectiveContainerW, maxDisplayW);
            int displayH = Math.max(1, Math.round((float) displayW * naturalH / naturalW));

            if (maxHeightPx > 0 && displayH > maxHeightPx) {
                displayH = maxHeightPx;
                displayW = Math.max(1, Math.round((float) displayH * naturalW / naturalH));
            }

            ViewGroup.LayoutParams lp = view.getLayoutParams();
            if (lp != null) {
                lp.width = displayW;
                lp.height = displayH;
                if (lp instanceof LinearLayout.LayoutParams) {
                    ((LinearLayout.LayoutParams) lp).gravity = Gravity.CENTER_HORIZONTAL;
                }
                view.setLayoutParams(lp);
            }
            view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (maxHeightPx > 0) {
                view.setMaxHeight(maxHeightPx);
            }

            Glide.with(view)
                    .load(url)
                    .override(displayW, displayH)
                    .fitCenter()
                    .format(DecodeFormat.PREFER_ARGB_8888)
                    .placeholder(R.drawable.bg_image_placeholder)
                    .error(R.drawable.bg_image_error)
                    .into(view);
        } else {
            // Fallback an toàn cho dữ liệu cũ chưa có imageWidth/imageHeight
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            if (lp != null) {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                view.setLayoutParams(lp);
            }
            view.setAdjustViewBounds(true);
            view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (maxHeightPx > 0) {
                view.setMaxHeight(maxHeightPx);
            }

            Glide.with(view)
                    .load(url)
                    .fitCenter()
                    .format(DecodeFormat.PREFER_ARGB_8888)
                    .placeholder(R.drawable.bg_image_placeholder)
                    .error(R.drawable.bg_image_error)
                    .into(view);
        }
    }

    /**
     * Chỉ dùng cho ảnh thumbnail ở danh sách / lưới tỷ lệ cố định (4:3 hoặc 16:9).
     * Không dùng cho màn hình chi tiết.
     */
    public static void bindThumbnail(@NonNull ImageView view, @Nullable String url) {
        if (url == null || url.trim().isEmpty()) {
            Glide.with(view).clear(view);
            view.setImageDrawable(null);
            view.setVisibility(View.GONE);
            return;
        }
        view.setVisibility(View.VISIBLE);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Glide.with(view)
                .load(url)
                .centerCrop()
                .format(DecodeFormat.PREFER_ARGB_8888)
                .placeholder(R.drawable.bg_image_placeholder)
                .error(R.drawable.bg_image_error)
                .into(view);
    }

    /**
     * Tạo thẻ &lt;img&gt; cho WebView KaTeX (Quiz Player & Preview) theo tỷ lệ 1.0x CSS pixel:
     * {@code width: min(${naturalW}px, 100%); height: auto;}.
     */
    public static String katexImgTag(@NonNull String url, @Nullable Integer naturalW) {
        String escapedUrl = url
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
        if (naturalW != null && naturalW > 0) {
            return "<img src=\"" + escapedUrl + "\" style=\"width: min(" + naturalW
                    + "px, 100%); height: auto;\" />";
        }
        return "<img src=\"" + escapedUrl + "\" style=\"max-width: 100%; height: auto;\" />";
    }

    private static int resolveContainerWidth(@NonNull ImageView view, int containerWidthPx) {
        if (containerWidthPx > 0) return containerWidthPx;
        if (view.getWidth() > 0) return view.getWidth();
        if (view.getParent() instanceof View) {
            View parent = (View) view.getParent();
            int pw = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            if (pw > 0) return pw;
        }
        return view.getResources().getDisplayMetrics().widthPixels;
    }

    /**
     * Hiển thị ảnh đại diện hình tròn bằng Glide; nếu chưa có URL hoặc tải lỗi thì hiện chữ cái đầu.
     */
    public static void bindAvatar(
            @Nullable ImageView avatarView,
            @Nullable View initialsView,
            @Nullable String avatarUrl
    ) {
        if (avatarView == null) return;
        if (avatarUrl == null || avatarUrl.trim().isEmpty()) {
            Glide.with(avatarView).clear(avatarView);
            avatarView.setImageDrawable(null);
            avatarView.setVisibility(View.GONE);
            if (initialsView != null) initialsView.setVisibility(View.VISIBLE);
            return;
        }
        avatarView.setVisibility(View.VISIBLE);
        if (initialsView != null) initialsView.setVisibility(View.VISIBLE);
        Glide.with(avatarView)
                .load(avatarUrl)
                .circleCrop()
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                Target<Drawable> target, boolean isFirstResource) {
                        avatarView.setVisibility(View.GONE);
                        if (initialsView != null) initialsView.setVisibility(View.VISIBLE);
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(Drawable resource, Object model,
                                                   Target<Drawable> target, DataSource dataSource,
                                                   boolean isFirstResource) {
                        avatarView.setVisibility(View.VISIBLE);
                        if (initialsView != null) initialsView.setVisibility(View.INVISIBLE);
                        return false;
                    }
                })
                .into(avatarView);
    }
}
