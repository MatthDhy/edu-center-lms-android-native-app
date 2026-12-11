package com.example.celehub.Fragment;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.davemorrissey.labs.subscaleview.ImageSource;
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView;
import com.example.celehub.R;
import com.example.celehub.Util.FileUtils;
import com.example.celehub.Util.InsetsUtil;
import com.example.celehub.Util.PdfCacheManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Call;

/**
 * Trình xem tài liệu PDF ngay trong ứng dụng bằng {@link PdfRenderer} + {@link SubsamplingScaleImageView}.
 * Không rời khỏi màn hình Quiz/Khóa học hiện tại và tự nhảy tới số trang đầu tiên parse từ pageHint.
 */
public class PdfViewerDialogFragment extends DialogFragment {

    private static final String ARG_URL = "pdf_url";
    private static final String ARG_TITLE = "pdf_title";
    private static final String ARG_PAGE_HINT = "pdf_page_hint";
    private static final int MAX_RENDER_DIM = 2048;
    private static final Pattern PAGE_INT_PATTERN = Pattern.compile("\\d+");

    private String pdfUrl = "";
    private String title = "";
    @Nullable private String pageHint;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ExecutorService renderExecutor;
    @Nullable private Call downloadCall;
    @Nullable private ParcelFileDescriptor pfd;
    @Nullable private PdfRenderer renderer;
    private int pageCount = 0;
    private int currentPage = 0;
    private boolean destroyed = false;

    private SubsamplingScaleImageView pdfPageView;
    private View llPdfLoading, llPdfError, pdfBottomBar;
    private TextView tvPdfTitle, tvPdfError, tvPageIndicator;
    private MaterialButton btnPrevPage, btnNextPage;

    public static PdfViewerDialogFragment newInstance(@NonNull String url,
                                                      @Nullable String title,
                                                      @Nullable String pageHint) {
        PdfViewerDialogFragment f = new PdfViewerDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_URL, url);
        args.putString(ARG_TITLE, title);
        args.putString(ARG_PAGE_HINT, pageHint);
        f.setArguments(args);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setStyle(DialogFragment.STYLE_NO_TITLE, R.style.Theme_Test);
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog d = getDialog();
        if (d != null && d.getWindow() != null) {
            Window w = d.getWindow();
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_pdf_viewer, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        destroyed = false;
        renderExecutor = Executors.newSingleThreadExecutor();

        Bundle args = getArguments();
        if (args != null) {
            pdfUrl = args.getString(ARG_URL, "");
            title = args.getString(ARG_TITLE, "");
            pageHint = args.getString(ARG_PAGE_HINT);
        }

        InsetsUtil.applyStatusBar(view.findViewById(R.id.pdfHeader));

        pdfPageView = view.findViewById(R.id.pdfPageView);
        llPdfLoading = view.findViewById(R.id.llPdfLoading);
        llPdfError = view.findViewById(R.id.llPdfError);
        pdfBottomBar = view.findViewById(R.id.pdfBottomBar);
        tvPdfTitle = view.findViewById(R.id.tvPdfTitle);
        tvPdfError = view.findViewById(R.id.tvPdfError);
        tvPageIndicator = view.findViewById(R.id.tvPageIndicator);
        btnPrevPage = view.findViewById(R.id.btnPrevPage);
        btnNextPage = view.findViewById(R.id.btnNextPage);

        tvPdfTitle.setText(title != null && !title.trim().isEmpty() ? title.trim() : getString(R.string.pdf_viewer_title));
        pdfPageView.setMinimumDpi(80);
        pdfPageView.setMaxScale(5f);
        pdfPageView.setDoubleTapZoomScale(2.2f);

        view.findViewById(R.id.btnClosePdf).setOnClickListener(v -> dismissAllowingStateLoss());
        view.findViewById(R.id.btnOpenExternal).setOnClickListener(v -> openExternally());
        view.findViewById(R.id.btnExternalFallback).setOnClickListener(v -> openExternally());
        view.findViewById(R.id.btnRetryPdf).setOnClickListener(v -> startDownload());

        btnPrevPage.setOnClickListener(v -> {
            if (currentPage > 0) renderPage(currentPage - 1);
        });
        btnNextPage.setOnClickListener(v -> {
            if (currentPage < pageCount - 1) renderPage(currentPage + 1);
        });
        tvPageIndicator.setOnClickListener(v -> showJumpDialog());

        startDownload();
    }

    private void startDownload() {
        if (!isAdded() || pdfUrl == null || pdfUrl.trim().isEmpty()) {
            showError(getString(R.string.pdf_error_load));
            return;
        }
        if (downloadCall != null) downloadCall.cancel();
        llPdfLoading.setVisibility(View.VISIBLE);
        llPdfError.setVisibility(View.GONE);
        pdfPageView.setVisibility(View.GONE);
        pdfBottomBar.setVisibility(View.GONE);

        downloadCall = PdfCacheManager.enqueueOrGet(requireContext(), pdfUrl, new PdfCacheManager.Callback() {
            @Override
            public void onSuccess(@NonNull File file) {
                mainHandler.post(() -> {
                    if (destroyed || !isAdded() || getView() == null) return;
                    openRenderer(file);
                });
            }

            @Override
            public void onError(@NonNull Throwable error) {
                mainHandler.post(() -> {
                    if (destroyed || !isAdded() || getView() == null) return;
                    String msg = error instanceof PdfCacheManager.TooLargeException
                            ? getString(R.string.pdf_error_too_large)
                            : getString(R.string.pdf_error_load);
                    showError(msg);
                });
            }
        });
    }

    private void openRenderer(@NonNull File file) {
        closeRenderer();
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            renderer = new PdfRenderer(pfd);
            pageCount = renderer.getPageCount();
            if (pageCount <= 0) {
                showError(getString(R.string.pdf_error_load));
                return;
            }
            int initialPage = parseInitialPageIndex(pageHint, pageCount);
            llPdfLoading.setVisibility(View.GONE);
            llPdfError.setVisibility(View.GONE);
            pdfPageView.setVisibility(View.VISIBLE);
            pdfBottomBar.setVisibility(View.VISIBLE);
            renderPage(initialPage);
        } catch (SecurityException se) {
            closeRenderer();
            showError(getString(R.string.pdf_error_protected));
        } catch (IOException ioe) {
            closeRenderer();
            showError(getString(R.string.pdf_error_load));
        }
    }

    private void renderPage(int pageIndex) {
        if (renderer == null || renderExecutor == null || renderExecutor.isShutdown()) return;
        final int clamped = Math.max(0, Math.min(pageIndex, pageCount - 1));
        currentPage = clamped;
        updateNavControls();

        renderExecutor.execute(() -> {
            if (destroyed) return;
            Bitmap bitmap = null;
            synchronized (this) {
                if (destroyed || renderer == null) return;
                try (PdfRenderer.Page page = renderer.openPage(clamped)) {
                    int pw = Math.max(1, page.getWidth());
                    int ph = Math.max(1, page.getHeight());
                    float scale = Math.min(2.5f, (float) MAX_RENDER_DIM / Math.max(pw, ph));
                    if (scale < 1f) scale = (float) MAX_RENDER_DIM / Math.max(pw, ph);
                    int bw = Math.max(1, Math.round(pw * scale));
                    int bh = Math.max(1, Math.round(ph * scale));
                    bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                    new Canvas(bitmap).drawColor(Color.WHITE);
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                } catch (Throwable t) {
                    if (bitmap != null) bitmap.recycle();
                    bitmap = null;
                }
            }
            final Bitmap finalBmp = bitmap;
            mainHandler.post(() -> {
                if (destroyed || !isAdded() || getView() == null || pdfPageView == null) {
                    if (finalBmp != null) finalBmp.recycle();
                    return;
                }
                if (finalBmp == null) {
                    Toast.makeText(requireContext(), R.string.pdf_error_load, Toast.LENGTH_SHORT).show();
                    return;
                }
                pdfPageView.setImage(ImageSource.bitmap(finalBmp));
            });
        });
    }

    private void updateNavControls() {
        if (tvPageIndicator != null) {
            tvPageIndicator.setText(getString(R.string.pdf_page_indicator, currentPage + 1, pageCount));
        }
        if (btnPrevPage != null) btnPrevPage.setEnabled(currentPage > 0);
        if (btnNextPage != null) btnNextPage.setEnabled(currentPage < pageCount - 1);
    }

    private void showJumpDialog() {
        if (!isAdded() || pageCount <= 1) return;
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint(getString(R.string.pdf_jump_hint, pageCount));
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(requireContext());
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pdf_jump_title)
                .setView(box)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Đi tới", (d, w) -> {
                    String s = input.getText() != null ? input.getText().toString().trim() : "";
                    try {
                        int page = Integer.parseInt(s);
                        if (page >= 1 && page <= pageCount) {
                            renderPage(page - 1);
                        } else {
                            Toast.makeText(requireContext(), "Số trang không hợp lệ", Toast.LENGTH_SHORT).show();
                        }
                    } catch (NumberFormatException ignored) {
                        Toast.makeText(requireContext(), "Số trang không hợp lệ", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showError(String message) {
        if (llPdfLoading != null) llPdfLoading.setVisibility(View.GONE);
        if (pdfPageView != null) pdfPageView.setVisibility(View.GONE);
        if (pdfBottomBar != null) pdfBottomBar.setVisibility(View.GONE);
        if (llPdfError != null) llPdfError.setVisibility(View.VISIBLE);
        if (tvPdfError != null) tvPdfError.setText(message);
    }

    private void openExternally() {
        if (!isAdded()) return;
        FileUtils.open(requireContext(), FileUtils.resolveUrl(pdfUrl));
    }

    /** Trích số nguyên dương đầu tiên từ pageHint (VD "Trang 12-14" -> index 11); fallback 0. */
    public static int parseInitialPageIndex(@Nullable String pageHint, int totalPages) {
        if (pageHint == null || totalPages <= 0) return 0;
        Matcher m = PAGE_INT_PATTERN.matcher(pageHint);
        if (m.find()) {
            try {
                int oneBased = Integer.parseInt(m.group());
                if (oneBased >= 1) {
                    return Math.min(oneBased - 1, totalPages - 1);
                }
            } catch (NumberFormatException ignored) { }
        }
        return 0;
    }

    private synchronized void closeRenderer() {
        if (renderer != null) {
            try { renderer.close(); } catch (Exception ignored) { }
            renderer = null;
        }
        if (pfd != null) {
            try { pfd.close(); } catch (IOException ignored) { }
            pfd = null;
        }
    }

    @Override
    public void onDestroyView() {
        destroyed = true;
        mainHandler.removeCallbacksAndMessages(null);
        if (downloadCall != null) {
            downloadCall.cancel();
            downloadCall = null;
        }
        if (pdfPageView != null) {
            pdfPageView.recycle();
            pdfPageView = null;
        }
        if (renderExecutor != null) {
            renderExecutor.shutdownNow();
            renderExecutor = null;
        }
        closeRenderer();
        llPdfLoading = null;
        llPdfError = null;
        pdfBottomBar = null;
        tvPdfTitle = null;
        tvPdfError = null;
        tvPageIndicator = null;
        btnPrevPage = null;
        btnNextPage = null;
        super.onDestroyView();
    }
}
