package com.example.celehub.Fragment;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.DialogFragment;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.davemorrissey.labs.subscaleview.ImageSource;
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView;
import com.example.celehub.R;

import java.io.File;

/**
 * Màn xem ảnh toàn màn hình hỗ trợ pinch-to-zoom, double-tap zoom và kéo xem chi tiết
 * ảnh độ phân giải cao (poster, đồ thị, công thức, đề thi) qua {@link SubsamplingScaleImageView}.
 */
public class ImageViewerDialogFragment extends DialogFragment {

    private static final String ARG_IMAGE_URL = "image_url";

    private SubsamplingScaleImageView subsamplingImageView;
    private ProgressBar progressBar;
    private TextView tvError;
    @Nullable
    private CustomTarget<File> downloadTarget;

    public static ImageViewerDialogFragment newInstance(@NonNull String imageUrl) {
        ImageViewerDialogFragment f = new ImageViewerDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_IMAGE_URL, imageUrl);
        f.setArguments(args);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setStyle(DialogFragment.STYLE_NO_TITLE, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null && dialog.getWindow() != null) {
            Window window = dialog.getWindow();
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_image_viewer, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        subsamplingImageView = view.findViewById(R.id.subsamplingImageView);
        progressBar = view.findViewById(R.id.progressBar);
        tvError = view.findViewById(R.id.tvError);
        View btnClose = view.findViewById(R.id.btnClose);

        btnClose.setOnClickListener(v -> dismissAllowingStateLoss());
        applyCloseButtonInsets(btnClose);

        subsamplingImageView.setMinimumDpi(80);
        subsamplingImageView.setMaxScale(6f);
        subsamplingImageView.setDoubleTapZoomScale(2.5f);
        subsamplingImageView.setOrientation(SubsamplingScaleImageView.ORIENTATION_USE_EXIF);
        subsamplingImageView.setOnImageEventListener(new SubsamplingScaleImageView.DefaultOnImageEventListener() {
            @Override
            public void onImageLoadError(Exception e) {
                showError();
            }
        });

        String imageUrl = getArguments() == null ? null : getArguments().getString(ARG_IMAGE_URL);
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            showError();
            return;
        }

        downloadTarget = new CustomTarget<File>() {
            @Override
            public void onResourceReady(@NonNull File resource, @Nullable Transition<? super File> transition) {
                if (!isAdded() || getView() == null) return;
                progressBar.setVisibility(View.GONE);
                tvError.setVisibility(View.GONE);
                subsamplingImageView.setVisibility(View.VISIBLE);
                subsamplingImageView.setImage(ImageSource.uri(Uri.fromFile(resource)));
            }

            @Override
            public void onLoadFailed(@Nullable Drawable errorDrawable) {
                if (!isAdded() || getView() == null) return;
                showError();
            }

            @Override
            public void onLoadCleared(@Nullable Drawable placeholder) {
                // Không cần xử lý thêm
            }
        };

        Glide.with(this)
                .downloadOnly()
                .load(imageUrl)
                .into(downloadTarget);
    }

    private void showError() {
        if (!isAdded() || getView() == null || tvError == null) return;
        progressBar.setVisibility(View.GONE);
        subsamplingImageView.setVisibility(View.GONE);
        tvError.setVisibility(View.VISIBLE);
    }

    private void applyCloseButtonInsets(View btnClose) {
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) btnClose.getLayoutParams();
        final int baseTop = lp.topMargin;
        final int baseEnd = lp.getMarginEnd();
        ViewCompat.setOnApplyWindowInsetsListener(btnClose, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.statusBars()
                    | WindowInsetsCompat.Type.displayCutout());
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            params.topMargin = baseTop + bars.top;
            params.setMarginEnd(baseEnd + bars.right);
            v.setLayoutParams(params);
            return insets;
        });
        ViewCompat.requestApplyInsets(btnClose);
    }

    @Override
    public void onDestroyView() {
        if (downloadTarget != null) {
            Glide.with(this).clear(downloadTarget);
            downloadTarget = null;
        }
        if (subsamplingImageView != null) {
            subsamplingImageView.recycle();
            subsamplingImageView = null;
        }
        progressBar = null;
        tvError = null;
        super.onDestroyView();
    }
}
