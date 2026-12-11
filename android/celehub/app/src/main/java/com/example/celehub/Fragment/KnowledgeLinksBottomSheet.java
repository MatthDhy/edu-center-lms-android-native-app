package com.example.celehub.Fragment;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentManager;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.KnowledgeResolveDto;
import com.example.celehub.R;
import com.example.celehub.Util.FileUtils;
import com.example.celehub.Util.KatexViewHelper;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** BottomSheet hiển thị "Kiến thức liên quan" (ghi chú KaTeX + tài liệu cùng lớp) cho một câu hỏi Quiz. */
public class KnowledgeLinksBottomSheet extends BottomSheetDialogFragment {

    private static final String ARG_QUESTION_ID = "question_id";
    private static final String ARG_COURSE_ID = "course_id";

    private long questionId;
    private Long courseId;
    @Nullable private Long resolvedCourseId;
    @Nullable private Long resolvedTopicId;
    private Call<ApiResponse<KnowledgeResolveDto>> resolveCall;

    private ProgressBar progressLoading;
    private TextView tvTopicPath, tvEmpty, tvChapterFallbackBadge;
    private View scrollKnowledge, llNoteBox, llMaterialsBox;
    private WebView wvKnowledgeNote;
    private LinearLayout llMaterialsList;
    private MaterialButton btnOpenInCourse;

    public static KnowledgeLinksBottomSheet newInstance(long questionId, @Nullable Long courseId) {
        KnowledgeLinksBottomSheet f = new KnowledgeLinksBottomSheet();
        Bundle args = new Bundle();
        args.putLong(ARG_QUESTION_ID, questionId);
        if (courseId != null && courseId > 0L) {
            args.putLong(ARG_COURSE_ID, courseId);
        }
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_knowledge_links, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            questionId = args.getLong(ARG_QUESTION_ID, 0L);
            long cid = args.getLong(ARG_COURSE_ID, -1L);
            courseId = cid > 0L ? cid : null;
        }

        progressLoading = view.findViewById(R.id.progressLoading);
        tvTopicPath = view.findViewById(R.id.tvTopicPath);
        tvEmpty = view.findViewById(R.id.tvEmpty);
        tvChapterFallbackBadge = view.findViewById(R.id.tvChapterFallbackBadge);
        scrollKnowledge = view.findViewById(R.id.scrollKnowledge);
        llNoteBox = view.findViewById(R.id.llNoteBox);
        llMaterialsBox = view.findViewById(R.id.llMaterialsBox);
        wvKnowledgeNote = view.findViewById(R.id.wvKnowledgeNote);
        llMaterialsList = view.findViewById(R.id.llMaterialsList);
        btnOpenInCourse = view.findViewById(R.id.btnOpenInCourse);
        btnOpenInCourse.setOnClickListener(v -> openInCourse());

        load();
    }

    @Override
    public void onDestroyView() {
        if (resolveCall != null) resolveCall.cancel();
        resolveCall = null;
        KatexViewHelper.destroy(wvKnowledgeNote);
        wvKnowledgeNote = null;
        progressLoading = null;
        tvTopicPath = null;
        tvEmpty = null;
        tvChapterFallbackBadge = null;
        scrollKnowledge = null;
        llNoteBox = null;
        llMaterialsBox = null;
        llMaterialsList = null;
        btnOpenInCourse = null;
        super.onDestroyView();
    }

    private void load() {
        if (questionId <= 0L) {
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText(R.string.knowledge_empty_default);
            return;
        }
        progressLoading.setVisibility(View.VISIBLE);
        resolveCall = ApiClient.get(requireContext()).resolveKnowledge(questionId, courseId);
        resolveCall.enqueue(new Callback<ApiResponse<KnowledgeResolveDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<KnowledgeResolveDto>> call,
                                   @NonNull Response<ApiResponse<KnowledgeResolveDto>> res) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    bindData(res.body().getData());
                } else {
                    tvEmpty.setVisibility(View.VISIBLE);
                    tvEmpty.setText(ApiErrors.messageOf(res, getString(R.string.knowledge_empty_default)));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<KnowledgeResolveDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                tvEmpty.setVisibility(View.VISIBLE);
                tvEmpty.setText(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void bindData(KnowledgeResolveDto data) {
        if (!isAdded() || getView() == null) return;

        resolvedCourseId = data.getCourseId() != null && data.getCourseId() > 0L ? data.getCourseId() : courseId;
        resolvedTopicId = data.getTopicId() != null && data.getTopicId() > 0L ? data.getTopicId() : null;
        if (btnOpenInCourse != null) {
            btnOpenInCourse.setVisibility(resolvedCourseId != null && resolvedCourseId > 0L ? View.VISIBLE : View.GONE);
        }

        if (data.getTopicPath() != null && !data.getTopicPath().trim().isEmpty()) {
            tvTopicPath.setVisibility(View.VISIBLE);
            tvTopicPath.setText(data.getTopicPath().trim());
        } else {
            tvTopicPath.setVisibility(View.GONE);
        }

        boolean hasNote = data.getKnowledgeNote() != null && !data.getKnowledgeNote().trim().isEmpty();
        boolean hasMaterials = data.getMaterials() != null && !data.getMaterials().isEmpty();

        if (!hasNote && !hasMaterials) {
            scrollKnowledge.setVisibility(View.GONE);
            tvEmpty.setVisibility(View.VISIBLE);
            String reason = data.getEmptyReason();
            tvEmpty.setText(reason != null && !reason.trim().isEmpty()
                    ? reason : getString(R.string.knowledge_empty_default));
            return;
        }

        tvEmpty.setVisibility(View.GONE);
        scrollKnowledge.setVisibility(View.VISIBLE);

        if (hasNote) {
            llNoteBox.setVisibility(View.VISIBLE);
            KatexViewHelper.bindCompact(wvKnowledgeNote, data.getKnowledgeNote(), null, null, this::openZoomImage);
        } else {
            llNoteBox.setVisibility(View.GONE);
        }

        if (hasMaterials) {
            llMaterialsBox.setVisibility(View.VISIBLE);
            tvChapterFallbackBadge.setVisibility(data.isFallbackToChapter() ? View.VISIBLE : View.GONE);
            llMaterialsList.removeAllViews();

            float density = getResources().getDisplayMetrics().density;
            int pad = Math.round(12 * density);

            for (KnowledgeResolveDto.KnowledgeMaterialItem item : data.getMaterials()) {
                MaterialCardView card = new MaterialCardView(requireContext());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = Math.round(8 * density);
                card.setLayoutParams(lp);
                card.setRadius(12 * density);
                card.setCardElevation(0f);
                card.setStrokeWidth(Math.round(1 * density));
                card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.color_outline));
                card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));
                card.setClickable(true);
                card.setFocusable(true);

                LinearLayout row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(pad, pad, pad, pad);

                String resolvedUrl = FileUtils.resolveUrl(item.getFileUrl());
                boolean isPdf = FileUtils.isPdfUrl(resolvedUrl);
                boolean isImg = !isPdf && FileUtils.isImageUrl(resolvedUrl);

                ImageView icon = new ImageView(requireContext());
                int iconSize = Math.round(36 * density);
                LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(iconSize, iconSize);
                icon.setLayoutParams(iLp);
                icon.setBackgroundResource(R.drawable.bg_circle);
                icon.setBackgroundTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_primary_container)));
                int iconPad = Math.round(8 * density);
                icon.setPadding(iconPad, iconPad, iconPad, iconPad);
                icon.setImageResource(isImg ? R.drawable.ic_image : R.drawable.ic_description);
                icon.setImageTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_primary)));
                row.addView(icon);

                LinearLayout col = new LinearLayout(requireContext());
                col.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                cLp.setMarginStart(Math.round(10 * density));
                col.setLayoutParams(cLp);

                TextView tvTitle = new TextView(requireContext());
                tvTitle.setText(item.getTitle() != null ? item.getTitle() : "");
                tvTitle.setTextSize(14f);
                tvTitle.setTypeface(tvTitle.getTypeface(), android.graphics.Typeface.BOLD);
                tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
                col.addView(tvTitle);

                if (item.getPageHint() != null && !item.getPageHint().trim().isEmpty()) {
                    TextView tvHint = new TextView(requireContext());
                    tvHint.setText(item.getPageHint().trim());
                    tvHint.setTextSize(11f);
                    tvHint.setTypeface(tvHint.getTypeface(), android.graphics.Typeface.BOLD);
                    tvHint.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_primary));
                    LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    hLp.topMargin = Math.round(2 * density);
                    tvHint.setLayoutParams(hLp);
                    col.addView(tvHint);
                }

                if (item.getDescription() != null && !item.getDescription().trim().isEmpty()) {
                    TextView tvDesc = new TextView(requireContext());
                    tvDesc.setText(item.getDescription().trim());
                    tvDesc.setTextSize(12f);
                    tvDesc.setMaxLines(2);
                    tvDesc.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
                    col.addView(tvDesc);
                }

                if (!isPdf && !isImg) {
                    TextView tvExtHint = new TextView(requireContext());
                    tvExtHint.setText(R.string.pdf_external_hint);
                    tvExtHint.setTextSize(12f);
                    tvExtHint.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
                    col.addView(tvExtHint);
                }

                row.addView(col);

                ImageView arrow = new ImageView(requireContext());
                int arrowSize = Math.round(18 * density);
                arrow.setLayoutParams(new LinearLayout.LayoutParams(arrowSize, arrowSize));
                arrow.setImageResource(R.drawable.ic_arrow_outward);
                arrow.setImageTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_primary)));
                row.addView(arrow);

                card.addView(row);
                card.setOnClickListener(v -> openMaterialItem(item));
                llMaterialsList.addView(card);
            }
        } else {
            llMaterialsBox.setVisibility(View.GONE);
            if (data.getEmptyReason() != null && !data.getEmptyReason().trim().isEmpty()) {
                tvEmpty.setVisibility(View.VISIBLE);
                tvEmpty.setText(data.getEmptyReason().trim());
            }
        }
    }

    private void openMaterialItem(KnowledgeResolveDto.KnowledgeMaterialItem item) {
        if (!isAdded()) return;
        String url = FileUtils.resolveUrl(item.getFileUrl());
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), R.string.pdf_error_load, Toast.LENGTH_SHORT).show();
            return;
        }
        FragmentManager fm = getParentFragmentManager();
        if (FileUtils.isPdfUrl(url)) {
            if (!fm.isStateSaved()) {
                PdfViewerDialogFragment.newInstance(url, item.getTitle(), item.getPageHint())
                        .show(fm, "pdf_viewer");
            }
            return;
        }
        if (FileUtils.isImageUrl(url)) {
            openZoomImage(url);
            return;
        }
        FileUtils.open(requireContext(), url);
    }

    private void openZoomImage(@Nullable String rawUrl) {
        if (!isAdded() || rawUrl == null || rawUrl.trim().isEmpty()) return;
        FragmentManager fm = getParentFragmentManager();
        if (!fm.isStateSaved()) {
            ImageViewerDialogFragment.newInstance(FileUtils.resolveUrl(rawUrl))
                    .show(fm, "knowledge_zoom_image");
        }
    }

    private void openInCourse() {
        Long cid = resolvedCourseId != null ? resolvedCourseId : courseId;
        if (!isAdded() || cid == null || cid <= 0L) return;
        FragmentManager fm = requireActivity().getSupportFragmentManager();
        dismissAllowingStateLoss();
        if (!fm.isStateSaved()) {
            fm.beginTransaction()
                    .replace(R.id.fragmentContainer, CourseDetailFragment.newInstance(cid, "", resolvedTopicId))
                    .addToBackStack(null)
                    .commit();
        }
    }
}
