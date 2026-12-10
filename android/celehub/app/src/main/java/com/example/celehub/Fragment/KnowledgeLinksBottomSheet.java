package com.example.celehub.Fragment;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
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

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.KnowledgeResolveDto;
import com.example.celehub.R;
import com.example.celehub.Util.KatexViewHelper;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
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
    private Call<ApiResponse<KnowledgeResolveDto>> resolveCall;

    private ProgressBar progressLoading;
    private TextView tvTopicPath, tvEmpty, tvChapterFallbackBadge;
    private View scrollKnowledge, llNoteBox, llMaterialsBox;
    private WebView wvKnowledgeNote;
    private LinearLayout llMaterialsList;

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

        load();
    }

    @Override
    public void onDestroyView() {
        if (resolveCall != null) resolveCall.cancel();
        resolveCall = null;
        if (wvKnowledgeNote != null) {
            wvKnowledgeNote.stopLoading();
            wvKnowledgeNote.destroy();
        }
        wvKnowledgeNote = null;
        progressLoading = null;
        tvTopicPath = null;
        tvEmpty = null;
        tvChapterFallbackBadge = null;
        scrollKnowledge = null;
        llNoteBox = null;
        llMaterialsBox = null;
        llMaterialsList = null;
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
            KatexViewHelper.bindCompact(wvKnowledgeNote, data.getKnowledgeNote(), null, null, null);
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

                ImageView icon = new ImageView(requireContext());
                int iconSize = Math.round(36 * density);
                LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(iconSize, iconSize);
                icon.setLayoutParams(iLp);
                icon.setBackgroundResource(R.drawable.bg_circle);
                icon.setBackgroundTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_primary_container)));
                int iconPad = Math.round(8 * density);
                icon.setPadding(iconPad, iconPad, iconPad, iconPad);
                icon.setImageResource(R.drawable.ic_description);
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

                row.addView(col);

                ImageView arrow = new ImageView(requireContext());
                int arrowSize = Math.round(18 * density);
                arrow.setLayoutParams(new LinearLayout.LayoutParams(arrowSize, arrowSize));
                arrow.setImageResource(R.drawable.ic_arrow_outward);
                arrow.setImageTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_primary)));
                row.addView(arrow);

                card.addView(row);
                card.setOnClickListener(v -> openMaterialUrl(item.getFileUrl()));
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

    private void openMaterialUrl(@Nullable String rawUrl) {
        if (!isAdded() || rawUrl == null || rawUrl.trim().isEmpty()) return;
        String url = rawUrl.trim();
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            String base = ApiClient.BASE_URL;
            if (base.endsWith("/") && url.startsWith("/")) {
                url = base.substring(0, base.length() - 1) + url;
            } else if (!base.endsWith("/") && !url.startsWith("/")) {
                url = base + "/" + url;
            } else {
                url = base + url;
            }
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Không có ứng dụng hỗ trợ mở tệp này", Toast.LENGTH_SHORT).show();
        }
    }
}
