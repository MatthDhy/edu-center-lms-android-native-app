package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.DifficultyStatDto;
import com.example.celehub.Model.QuizOptionDto;
import com.example.celehub.Model.QuizQuestionDto;
import com.example.celehub.Model.QuizReviewDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.DifficultyStatsRenderer;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.KatexViewHelper;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Xem lại đáp án & lời giải chi tiết 3 dạng THPT sau khi hết hạn làm bài. */
public class QuizReviewFragment extends Fragment {

    private static final String ARG_ATTEMPT_ID = "attempt_id";
    private static final String ARG_TITLE = "header_title";
    private static final int FILTER_ALL = 0;
    private static final int FILTER_WRONG = 1;
    private static final int FILTER_CORRECT = 2;

    private long attemptId;
    @Nullable private Long reviewCourseId;
    private int filter = FILTER_ALL;
    private final List<QuizQuestionDto> questions = new ArrayList<>();
    private final List<DifficultyStatDto> difficultyStats = new ArrayList<>();
    private final List<WebView> activeWebViews = new ArrayList<>();

    private TextView chipAll, chipWrong, chipCorrect;
    private ProgressBar progressLoading;
    private View scrollReviewContent;
    private View llReviewDifficultySection;
    private LinearLayout llReviewDifficultyStats;
    private LinearLayout llReviewContainer;
    private LinearLayout layoutEmptyFilter;
    private TextView tvEmptyFilterTitle, tvEmptyFilterSub;
    private Call<ApiResponse<QuizReviewDto>> reviewCall;

    public static QuizReviewFragment newInstance(long attemptId) {
        return newInstance(attemptId, null);
    }

    public static QuizReviewFragment newInstance(long attemptId, @Nullable String headerTitle) {
        QuizReviewFragment f = new QuizReviewFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_ATTEMPT_ID, attemptId);
        if (headerTitle != null && !headerTitle.trim().isEmpty()) {
            args.putString(ARG_TITLE, headerTitle.trim());
        }
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_quiz_review, container, false);
        String customTitle = getArguments() != null ? getArguments().getString(ARG_TITLE) : null;
        ChildHeader.bind(this, root, customTitle != null && !customTitle.isEmpty() ? customTitle : "Xem lại đáp án");

        attemptId = getArguments() != null ? getArguments().getLong(ARG_ATTEMPT_ID, 0L) : 0L;
        chipAll = root.findViewById(R.id.chipAll);
        chipWrong = root.findViewById(R.id.chipWrong);
        chipCorrect = root.findViewById(R.id.chipCorrect);
        progressLoading = root.findViewById(R.id.progressLoading);
        llReviewDifficultySection = root.findViewById(R.id.llReviewDifficultySection);
        llReviewDifficultyStats = root.findViewById(R.id.llReviewDifficultyStats);
        llReviewContainer = root.findViewById(R.id.llReviewContainer);
        scrollReviewContent = root.findViewById(R.id.scrollReviewContent);
        layoutEmptyFilter = root.findViewById(R.id.layoutEmptyFilter);
        tvEmptyFilterTitle = root.findViewById(R.id.tvEmptyFilterTitle);
        tvEmptyFilterSub = root.findViewById(R.id.tvEmptyFilterSub);

        chipAll.setOnClickListener(v -> { filter = FILTER_ALL; styleChips(); render(); });
        chipWrong.setOnClickListener(v -> { filter = FILTER_WRONG; styleChips(); render(); });
        chipCorrect.setOnClickListener(v -> { filter = FILTER_CORRECT; styleChips(); render(); });
        styleChips();
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onDestroyView() {
        if (reviewCall != null) reviewCall.cancel();
        reviewCall = null;
        clearWebViews();
        chipAll = null;
        chipWrong = null;
        chipCorrect = null;
        progressLoading = null;
        llReviewDifficultySection = null;
        llReviewDifficultyStats = null;
        llReviewContainer = null;
        scrollReviewContent = null;
        layoutEmptyFilter = null;
        tvEmptyFilterTitle = null;
        tvEmptyFilterSub = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        if (reviewCall != null) reviewCall.cancel();
        reviewCall = ApiClient.get(requireContext()).reviewQuiz(attemptId);
        reviewCall.enqueue(new Callback<ApiResponse<QuizReviewDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizReviewDto>> call,
                                   @NonNull Response<ApiResponse<QuizReviewDto>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    reviewCourseId = res.body().getData().getCourseId();
                    questions.clear();
                    if (res.body().getData().getQuestions() != null) {
                        questions.addAll(res.body().getData().getQuestions());
                    }
                    difficultyStats.clear();
                    if (res.body().getData().getDifficultyStats() != null) {
                        difficultyStats.addAll(res.body().getData().getDifficultyStats());
                    }
                    if (llReviewDifficultyStats != null) {
                        DifficultyStatsRenderer.bind(llReviewDifficultyStats, llReviewDifficultySection, difficultyStats);
                    }
                    render();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được chi tiết bài làm"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizReviewDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void styleChips() {
        styleChip(chipAll, filter == FILTER_ALL);
        styleChip(chipWrong, filter == FILTER_WRONG);
        styleChip(chipCorrect, filter == FILTER_CORRECT);
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chip.setTextColor(active ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
    }

    private void render() {
        if (llReviewContainer == null) return;
        clearWebViews();
        llReviewContainer.removeAllViews();

        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(14 * density);
        int shownCount = 0;

        for (int i = 0; i < questions.size(); i++) {
            QuizQuestionDto q = questions.get(i);
            boolean isCorrect = Boolean.TRUE.equals(q.getCorrect());
            if (filter == FILTER_WRONG && isCorrect) continue;
            if (filter == FILTER_CORRECT && !isCorrect) continue;
            shownCount++;

            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Math.round(12 * density);
            card.setLayoutParams(lp);
            card.setRadius(16 * density);
            card.setCardElevation(0f);
            card.setStrokeWidth(Math.round(1 * density));
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.color_outline));
            card.setCardBackgroundColor(Color.WHITE);

            LinearLayout box = new LinearLayout(requireContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(pad, pad, pad, pad);

            LinearLayout topRow = new LinearLayout(requireContext());
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(android.view.Gravity.CENTER_VERTICAL);

            TextView tvNum = new TextView(requireContext());
            tvNum.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            int displayIdx = q.getOrderIndex() > 0 ? q.getOrderIndex() : (i + 1);
            tvNum.setText("Câu " + displayIdx);
            tvNum.setTextSize(15f);
            tvNum.setTypeface(tvNum.getTypeface(), android.graphics.Typeface.BOLD);
            tvNum.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
            topRow.addView(tvNum);

            if (q.getDifficulty() != null && !q.getDifficulty().trim().isEmpty()) {
                String diff = q.getDifficulty().trim();
                TextView diffBadge = new TextView(requireContext());
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dLp.setMarginEnd(Math.round(6 * density));
                diffBadge.setLayoutParams(dLp);
                diffBadge.setPadding(Math.round(8 * density), Math.round(3 * density),
                        Math.round(8 * density), Math.round(3 * density));
                diffBadge.setTextSize(11f);
                StatusChip.Variant v = "TH".equals(diff) ? StatusChip.Variant.SUCCESS
                        : ("VD".equals(diff) ? StatusChip.Variant.WARNING
                        : ("VDC".equals(diff) ? StatusChip.Variant.DANGER : StatusChip.Variant.PRIMARY));
                StatusChip.apply(diffBadge, diff, v);
                topRow.addView(diffBadge);
            }

            TextView badge = new TextView(requireContext());
            badge.setPadding(Math.round(8 * density), Math.round(3 * density),
                    Math.round(8 * density), Math.round(3 * density));
            badge.setTextSize(11f);
            if (q.getCorrect() == null) {
                StatusChip.apply(badge, "Bỏ trống", StatusChip.Variant.NEUTRAL);
            } else if (isCorrect) {
                String pts = q.getEarnedPoints() != null ? " (+" + HomeFormat.score(q.getEarnedPoints()) + "đ)" : "";
                StatusChip.apply(badge, "Đúng" + pts, StatusChip.Variant.SUCCESS);
            } else {
                StatusChip.apply(badge, "Sai", StatusChip.Variant.DANGER);
            }
            topRow.addView(badge);
            box.addView(topRow);

            if (q.getTopicPath() != null && !q.getTopicPath().trim().isEmpty()) {
                TextView tvTopic = new TextView(requireContext());
                tvTopic.setText(q.getTopicPath().trim());
                tvTopic.setTextSize(11f);
                tvTopic.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_primary));
                tvTopic.setPadding(0, Math.round(4 * density), 0, 0);
                box.addView(tvTopic);
            }

            WebView wvQ = new WebView(requireContext());
            activeWebViews.add(wvQ);
            KatexViewHelper.bind(wvQ, q.getContent(), q.getImageUrl(), q.getImageWidth(), this::openZoomImage);
            box.addView(wvQ);

            String type = q.getType() != null ? q.getType() : "MCQ";
            if ("MCQ".equals(type) && q.getOptions() != null) {
                for (QuizOptionDto opt : q.getOptions()) {
                    boolean picked = opt.getId() != null && opt.getId().equals(q.getSelectedOptionId());
                    boolean right = opt.isCorrect();
                    String prefix = (opt.getLabel() != null ? opt.getLabel() + ". " : "")
                            + (right ? "✓ " : (picked ? "✗ " : ""));
                    LinearLayout row = new LinearLayout(requireContext());
                    row.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.topMargin = Math.round(6 * density);
                    row.setLayoutParams(rLp);
                    int rPad = Math.round(10 * density);
                    row.setPadding(rPad, rPad, rPad, rPad);
                    row.setBackgroundResource(R.drawable.bg_round_12);
                    if (right) {
                        row.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#E6F7EE")));
                    } else if (picked) {
                        row.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#FDECEC")));
                    } else {
                        row.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#F9F8FE")));
                    }
                    WebView wvOpt = new WebView(requireContext());
                    activeWebViews.add(wvOpt);
                    KatexViewHelper.bindCompact(wvOpt, prefix + (opt.getContent() != null ? opt.getContent() : ""),
                            opt.getImageUrl(), opt.getImageWidth(), this::openZoomImage);
                    row.addView(wvOpt);
                    box.addView(row);
                }
            } else if ("TRUE_FALSE".equals(type) && q.getOptions() != null) {
                Map<Long, Boolean> choices = q.getTfChoices();
                for (QuizOptionDto opt : q.getOptions()) {
                    Boolean userChoice = (choices != null && opt.getId() != null) ? choices.get(opt.getId()) : null;
                    boolean rightVal = opt.isCorrect();
                    boolean match = userChoice != null && userChoice == rightVal;
                    String summary = (opt.getLabel() != null ? opt.getLabel() + ") " : "")
                            + (opt.getContent() != null ? opt.getContent() : "")
                            + "\n→ Chọn: " + (userChoice == null ? "Bỏ trống" : (userChoice ? "Đúng" : "Sai"))
                            + " · Đáp án: " + (rightVal ? "Đúng" : "Sai");
                    LinearLayout row = new LinearLayout(requireContext());
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.topMargin = Math.round(6 * density);
                    row.setLayoutParams(rLp);
                    int rPad = Math.round(10 * density);
                    row.setPadding(rPad, rPad, rPad, rPad);
                    row.setBackgroundResource(R.drawable.bg_round_12);
                    row.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                            match ? Color.parseColor("#E6F7EE") : Color.parseColor("#FDECEC")));
                    WebView wvOpt = new WebView(requireContext());
                    activeWebViews.add(wvOpt);
                    KatexViewHelper.bindCompact(wvOpt, summary, opt.getImageUrl(), opt.getImageWidth(), this::openZoomImage);
                    row.addView(wvOpt);
                    box.addView(row);
                }
            } else if ("SHORT_ANSWER".equals(type)) {
                TextView tvSa = new TextView(requireContext());
                tvSa.setText("Bài làm: " + (q.getAnswerText() != null ? q.getAnswerText() : "Bỏ trống")
                        + "   |   Đáp án chuẩn: " + (q.getCorrectAnswer() != null ? q.getCorrectAnswer() : ""));
                tvSa.setTextSize(15f);
                tvSa.setTextColor(isCorrect ? Color.parseColor("#166534") : Color.parseColor("#991B1B"));
                tvSa.setPadding(0, Math.round(8 * density), 0, 0);
                box.addView(tvSa);
            }

            if (q.getExplanation() != null && !q.getExplanation().trim().isEmpty()) {
                LinearLayout expBox = new LinearLayout(requireContext());
                expBox.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                eLp.topMargin = Math.round(8 * density);
                expBox.setLayoutParams(eLp);
                int ePad = Math.round(10 * density);
                expBox.setPadding(ePad, ePad, ePad, ePad);
                expBox.setBackgroundResource(R.drawable.bg_round_12);
                expBox.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#F5F2FF")));

                TextView tvExpTitle = new TextView(requireContext());
                tvExpTitle.setText("Lời giải chi tiết:");
                tvExpTitle.setTextSize(14f);
                tvExpTitle.setTypeface(tvExpTitle.getTypeface(), android.graphics.Typeface.BOLD);
                tvExpTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
                expBox.addView(tvExpTitle);

                WebView wvExp = new WebView(requireContext());
                activeWebViews.add(wvExp);
                KatexViewHelper.bindCompact(wvExp, q.getExplanation(), null, null, null);
                expBox.addView(wvExp);
                box.addView(expBox);
            }

            if (q.getId() != null) {
                MaterialButton btnKnowledge = new MaterialButton(
                        requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                LinearLayout.LayoutParams kLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                kLp.topMargin = Math.round(8 * density);
                btnKnowledge.setLayoutParams(kLp);
                btnKnowledge.setText(R.string.knowledge_title);
                btnKnowledge.setAllCaps(false);
                btnKnowledge.setTextSize(13f);
                btnKnowledge.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_primary));
                btnKnowledge.setStrokeColor(android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_primary)));
                btnKnowledge.setCornerRadius(Math.round(10 * density));
                btnKnowledge.setOnClickListener(v -> {
                    if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                    KnowledgeLinksBottomSheet.newInstance(q.getId(), reviewCourseId)
                            .show(getParentFragmentManager(), "knowledge_links_review");
                });
                box.addView(btnKnowledge);
            }

            card.addView(box);
            llReviewContainer.addView(card);
        }
        if (shownCount == 0) {
            if (scrollReviewContent != null) scrollReviewContent.setVisibility(View.GONE);
            if (layoutEmptyFilter != null) {
                layoutEmptyFilter.setVisibility(View.VISIBLE);
                if (filter == FILTER_WRONG) {
                    tvEmptyFilterTitle.setText("Không có câu sai nào!");
                    tvEmptyFilterSub.setText("Xuất sắc! Bạn đã trả lời đúng toàn bộ bài quiz này.");
                } else if (filter == FILTER_CORRECT) {
                    tvEmptyFilterTitle.setText("Chưa có câu trả lời đúng");
                    tvEmptyFilterSub.setText("Bạn chưa trả lời đúng câu nào trong lần làm bài này.");
                } else {
                    tvEmptyFilterTitle.setText("Không có dữ liệu câu hỏi");
                    tvEmptyFilterSub.setText("");
                }
            }
        } else {
            if (layoutEmptyFilter != null) layoutEmptyFilter.setVisibility(View.GONE);
            if (scrollReviewContent != null) scrollReviewContent.setVisibility(View.VISIBLE);
        }
    }

    private void openZoomImage(String url) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        ImageViewerDialogFragment.newInstance(url).show(getParentFragmentManager(), "image_viewer");
    }

    private void clearWebViews() {
        for (WebView wv : activeWebViews) {
            KatexViewHelper.destroy(wv);
        }
        activeWebViews.clear();
    }

}