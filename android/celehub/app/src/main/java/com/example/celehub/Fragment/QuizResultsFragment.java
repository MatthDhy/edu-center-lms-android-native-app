package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizResultsDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.DifficultyStatsRenderer;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn hình Kết quả & Thống kê Quiz dành cho Giảng viên (phổ điểm 5 cột, học viên, theo câu). */
public class QuizResultsFragment extends Fragment {

    private static final String ARG_QUIZ_ID = "quiz_id";

    private long quizId;
    private QuizResultsDto results;
    private boolean showQuestionsTab;

    private ProgressBar progressLoading;
    private TextView tvQuizTitle, tvModeBadge, tvReleasedBadge, tvAvgScore, tvSubmittedRatio, tvMinMax, tabStudents, tabQuestions;
    private MaterialButton btnReleaseAnswers;
    private View llDifficultySection;
    private LinearLayout llHistogram, llDifficultyStats, llListContainer;
    private Call<ApiResponse<QuizResultsDto>> call;
    private Call<ApiResponse<QuizDto>> releaseCall;

    public static QuizResultsFragment newInstance(long quizId) {
        QuizResultsFragment f = new QuizResultsFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_QUIZ_ID, quizId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_quiz_results, container, false);
        ChildHeader.bind(this, root, "Kết quả Quiz");
        quizId = getArguments() != null ? getArguments().getLong(ARG_QUIZ_ID, 0L) : 0L;

        progressLoading = root.findViewById(R.id.progressLoading);
        tvQuizTitle = root.findViewById(R.id.tvQuizTitle);
        tvModeBadge = root.findViewById(R.id.tvModeBadge);
        tvReleasedBadge = root.findViewById(R.id.tvReleasedBadge);
        btnReleaseAnswers = root.findViewById(R.id.btnReleaseAnswers);
        tvAvgScore = root.findViewById(R.id.tvAvgScore);
        tvSubmittedRatio = root.findViewById(R.id.tvSubmittedRatio);
        tvMinMax = root.findViewById(R.id.tvMinMax);
        tabStudents = root.findViewById(R.id.tabStudents);
        tabQuestions = root.findViewById(R.id.tabQuestions);
        llHistogram = root.findViewById(R.id.llHistogram);
        llDifficultySection = root.findViewById(R.id.llDifficultySection);
        llDifficultyStats = root.findViewById(R.id.llDifficultyStats);
        llListContainer = root.findViewById(R.id.llListContainer);

        tabStudents.setOnClickListener(v -> { showQuestionsTab = false; styleTabs(); renderList(); });
        tabQuestions.setOnClickListener(v -> { showQuestionsTab = true; styleTabs(); renderList(); });
        btnReleaseAnswers.setOnClickListener(v -> confirmReleaseAnswers());
        styleTabs();

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onDestroyView() {
        if (call != null) call.cancel();
        if (releaseCall != null) releaseCall.cancel();
        call = null;
        releaseCall = null;
        progressLoading = null;
        tvQuizTitle = null;
        tvModeBadge = null;
        tvReleasedBadge = null;
        btnReleaseAnswers = null;
        tvAvgScore = null;
        tvSubmittedRatio = null;
        tvMinMax = null;
        tabStudents = null;
        tabQuestions = null;
        llHistogram = null;
        llDifficultySection = null;
        llDifficultyStats = null;
        llListContainer = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        if (call != null) call.cancel();
        call = ApiClient.get(requireContext()).getQuizResults(quizId);
        call.enqueue(new Callback<ApiResponse<QuizResultsDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizResultsDto>> call,
                                   @NonNull Response<ApiResponse<QuizResultsDto>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    results = res.body().getData();
                    bindOverview();
                    renderList();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được kết quả"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizResultsDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindOverview() {
        if (results == null) return;
        QuizDto q = results.getQuiz();
        if (q != null) {
            tvQuizTitle.setText(q.getTitle());
            boolean practice = q.isPractice();
            StatusChip.apply(tvModeBadge, practice ? "Ôn tập" : "Kiểm tra",
                    practice ? StatusChip.Variant.PRIMARY : StatusChip.Variant.WARNING);
            boolean isManual = "MANUAL".equals(q.getRevealPolicy());
            btnReleaseAnswers.setVisibility(isManual && !q.isAnswersReleased() ? View.VISIBLE : View.GONE);
            tvReleasedBadge.setVisibility(isManual && q.isAnswersReleased() ? View.VISIBLE : View.GONE);
        }
        tvAvgScore.setText(results.getAvgScore() != null ? HomeFormat.score(results.getAvgScore()) : "--");
        tvSubmittedRatio.setText(results.getSubmittedCount() + "/" + results.getTotalStudents());
        String minS = results.getMinScore() != null ? HomeFormat.score(results.getMinScore()) : "--";
        String maxS = results.getMaxScore() != null ? HomeFormat.score(results.getMaxScore()) : "--";
        tvMinMax.setText(minS + " / " + maxS);
        renderHistogram(results.getHistogram());
        if (llDifficultyStats != null) {
            DifficultyStatsRenderer.bind(llDifficultyStats, llDifficultySection, results.getDifficultyStats());
        }
    }

    private void confirmReleaseAnswers() {
        if (!isAdded()) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Công bố đáp án?")
                .setMessage("Học viên đã nộp bài sẽ xem được đáp án đúng và lời giải chi tiết. Thao tác này không thể hoàn tác.")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Công bố", (d, w) -> releaseAnswers())
                .show();
    }

    private void releaseAnswers() {
        if (btnReleaseAnswers != null) {
            btnReleaseAnswers.setEnabled(false);
            btnReleaseAnswers.setText("Đang công bố...");
        }
        if (releaseCall != null) releaseCall.cancel();
        releaseCall = ApiClient.get(requireContext()).releaseQuizAnswers(quizId);
        releaseCall.enqueue(new Callback<ApiResponse<QuizDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                if (!isAdded() || getView() == null) return;
                if (btnReleaseAnswers != null) {
                    btnReleaseAnswers.setEnabled(true);
                    btnReleaseAnswers.setText("Công bố đáp án cho học viên");
                }
                if (res.isSuccessful()) {
                    Toast.makeText(requireContext(), "Đã công bố đáp án cho học viên", Toast.LENGTH_SHORT).show();
                    load();
                } else {
                    Toast.makeText(requireContext(), ApiErrors.messageOf(res, "Không thể công bố đáp án"), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (btnReleaseAnswers != null) {
                    btnReleaseAnswers.setEnabled(true);
                    btnReleaseAnswers.setText("Công bố đáp án cho học viên");
                }
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void renderHistogram(@Nullable List<Integer> buckets10) {
        llHistogram.removeAllViews();
        int[] bins = new int[5];
        if (buckets10 != null && buckets10.size() >= 10) {
            for (int i = 0; i < 5; i++) {
                bins[i] = buckets10.get(i * 2) + buckets10.get(i * 2 + 1);
            }
        }
        int maxVal = 1;
        for (int b : bins) if (b > maxVal) maxVal = b;

        String[] labels = {"0-2", "2-4", "4-6", "6-8", "8-10"};
        float density = getResources().getDisplayMetrics().density;
        int maxBarPx = Math.round(76 * density);

        for (int i = 0; i < 5; i++) {
            LinearLayout col = new LinearLayout(requireContext());
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

            TextView tvNum = new TextView(requireContext());
            tvNum.setText(String.valueOf(bins[i]));
            tvNum.setTextSize(11f);
            tvNum.setTextColor(Color.parseColor("#3B2A78"));
            col.addView(tvNum);

            View bar = new View(requireContext());
            int barH = Math.max(Math.round(4 * density), Math.round((float) bins[i] / maxVal * maxBarPx));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(Math.round(28 * density), barH);
            bLp.topMargin = Math.round(2 * density);
            bar.setLayoutParams(bLp);
            bar.setBackgroundResource(R.drawable.bg_round_12);
            bar.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_primary)));
            col.addView(bar);

            TextView tvLbl = new TextView(requireContext());
            tvLbl.setText(labels[i]);
            tvLbl.setTextSize(11f);
            tvLbl.setTextColor(Color.parseColor("#6B7280"));
            tvLbl.setPadding(0, Math.round(4 * density), 0, 0);
            col.addView(tvLbl);

            llHistogram.addView(col);
        }
    }

    private void renderList() {
        if (results == null || llListContainer == null) return;
        llListContainer.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(14 * density);

        if (!showQuestionsTab) {
            List<QuizResultsDto.StudentResultDto> students = results.getStudents();
            if (students == null || students.isEmpty()) return;
            for (QuizResultsDto.StudentResultDto s : students) {
                MaterialCardView card = makeCard(density);
                LinearLayout row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(pad, pad, pad, pad);

                LinearLayout info = new LinearLayout(requireContext());
                info.setOrientation(LinearLayout.VERTICAL);
                info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView tvName = new TextView(requireContext());
                tvName.setText(s.getFullName());
                tvName.setTextSize(14f);
                tvName.setTextColor(0xFF18181B);
                info.addView(tvName);

                boolean practice = results.getQuiz() != null && results.getQuiz().isPractice();
                String st = s.getStatus() == null ? "NOT_STARTED" : s.getStatus();
                boolean canViewAttempt = "SUBMITTED".equals(st) && s.getAttemptId() != null && s.getAttemptId() > 0;
                String sub;
                if ("SUBMITTED".equals(st)) {
                    sub = "Nộp lúc " + HomeFormat.dateTime(s.getSubmittedAt())
                            + (practice && s.getAttemptCount() > 0
                                    ? " · " + s.getAttemptCount() + " lượt"
                                      + (s.getBestScore() != null ? " · Cao nhất: " + HomeFormat.score(s.getBestScore()) + "đ" : "")
                                    : (s.getExitCount() > 0 ? " · Thoát: " + s.getExitCount() : ""))
                            + (canViewAttempt ? " · Xem bài làm ›" : "");
                } else if ("IN_PROGRESS".equals(st)) {
                    sub = practice ? "Đang làm lượt #" + Math.max(1, s.getAttemptCount()) : "Đang làm dở · Thoát: " + s.getExitCount();
                } else {
                    sub = "Chưa làm bài";
                }
                TextView tvSub = new TextView(requireContext());
                tvSub.setText(sub);
                tvSub.setTextSize(12f);
                tvSub.setTextColor(canViewAttempt
                        ? ContextCompat.getColor(requireContext(), R.color.color_primary)
                        : 0xFF6B7280);
                info.addView(tvSub);
                row.addView(info);

                TextView tvRight = new TextView(requireContext());
                tvRight.setPadding(Math.round(10 * density), Math.round(4 * density),
                        Math.round(10 * density), Math.round(4 * density));
                tvRight.setTextSize(12f);
                if ("SUBMITTED".equals(st) && s.getScore() != null) {
                    StatusChip.apply(tvRight, HomeFormat.score(s.getScore()) + "đ", StatusChip.Variant.SUCCESS);
                } else if ("IN_PROGRESS".equals(st)) {
                    StatusChip.apply(tvRight, "Đang làm", StatusChip.Variant.WARNING);
                } else {
                    StatusChip.apply(tvRight, "Chưa làm", StatusChip.Variant.NEUTRAL);
                }
                row.addView(tvRight);
                card.addView(row);
                if (canViewAttempt) {
                    card.setClickable(true);
                    card.setFocusable(true);
                    final long attemptId = s.getAttemptId();
                    final String studentTitle = "Bài làm: "
                            + (s.getFullName() != null && !s.getFullName().isEmpty() ? s.getFullName() : "Học viên");
                    card.setOnClickListener(v -> {
                        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                        getParentFragmentManager().beginTransaction()
                                .replace(R.id.fragmentContainer,
                                        QuizReviewFragment.newInstance(attemptId, studentTitle))
                                .addToBackStack(null)
                                .commit();
                    });
                }
                llListContainer.addView(card);
            }
        } else {
            List<QuizResultsDto.QuestionStatDto> stats = results.getQuestionStats();
            if (stats == null || stats.isEmpty()) return;
            for (int qi = 0; qi < stats.size(); qi++) {
                QuizResultsDto.QuestionStatDto q = stats.get(qi);
                MaterialCardView card = makeCard(density);
                LinearLayout box = new LinearLayout(requireContext());
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding(pad, pad, pad, pad);

                LinearLayout top = new LinearLayout(requireContext());
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);

                TextView tvQ = new TextView(requireContext());
                tvQ.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                int displayIdx = q.getOrderIndex() > 0 ? q.getOrderIndex() : (qi + 1);
                tvQ.setText("Câu " + displayIdx + " · " + q.getCorrectCount() + "/" + q.getAnsweredCount() + " đúng");
                tvQ.setTextSize(14f);
                tvQ.setTextColor(0xFF18181B);
                top.addView(tvQ);

                TextView chip = new TextView(requireContext());
                chip.setPadding(Math.round(8 * density), Math.round(3 * density),
                        Math.round(8 * density), Math.round(3 * density));
                chip.setTextSize(11f);
                if (q.getCorrectRate() != null) {
                    long pct = Math.round(q.getCorrectRate());
                    StatusChip.apply(chip, pct + "% đúng",
                            pct >= 70 ? StatusChip.Variant.SUCCESS : (pct >= 40 ? StatusChip.Variant.WARNING : StatusChip.Variant.DANGER));
                } else {
                    StatusChip.apply(chip, "Chưa có dữ liệu", StatusChip.Variant.NEUTRAL);
                }
                top.addView(chip);
                box.addView(top);

                if (q.getContent() != null) {
                    TextView tvSnippet = new TextView(requireContext());
                    tvSnippet.setText(q.getContent());
                    tvSnippet.setMaxLines(2);
                    tvSnippet.setTextSize(12f);
                    tvSnippet.setTextColor(0xFF6B7280);
                    tvSnippet.setPadding(0, Math.round(6 * density), 0, 0);
                    box.addView(tvSnippet);
                }
                card.addView(box);
                llListContainer.addView(card);
            }
        }
    }

    private MaterialCardView makeCard(float density) {
        MaterialCardView card = new MaterialCardView(requireContext());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Math.round(8 * density);
        card.setLayoutParams(lp);
        card.setRadius(16 * density);
        card.setCardElevation(0f);
        card.setStrokeWidth(Math.round(1 * density));
        card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.color_outline));
        card.setCardBackgroundColor(Color.WHITE);
        return card;
    }

    private void styleTabs() {
        styleTab(tabStudents, !showQuestionsTab);
        styleTab(tabQuestions, showQuestionsTab);
    }

    private void styleTab(TextView tab, boolean active) {
        if (active) {
            tab.setBackgroundResource(R.drawable.bg_round_12);
            tab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
            tab.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        } else {
            tab.setBackground(null);
            tab.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
        }
    }
}
