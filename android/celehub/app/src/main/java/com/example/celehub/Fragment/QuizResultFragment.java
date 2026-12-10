package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.QuizAttemptSummaryDto;
import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizResultDto;
import com.example.celehub.Model.QuizReviewDto;
import com.example.celehub.Model.QuizSessionDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.android.material.button.MaterialButton;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn hình Kết quả Quiz: sử dụng trạng thái reviewAvailable & reviewLockReason trực tiếp từ server. */
public class QuizResultFragment extends Fragment {

    private static final String ARG_ATTEMPT_ID = "attempt_id";
    private static final String ARG_QUIZ_ID = "quiz_id";
    private static final String ARG_END_TIME = "end_time";
    private static final String ARG_FALLBACK_SCORE = "fallback_score";
    private static final String ARG_FALLBACK_TOTAL = "fallback_total";

    private long attemptId;
    private long quizId;
    private double fallbackScore = -1.0;
    private int fallbackTotal = 0;
    private boolean isPractice;
    private boolean startingRetry;
    private QuizFlowViewModel flowVm;

    private ProgressBar progressLoading;
    private TextView tvAutoSubmittedBanner, tvEncourage, tvScore, tvSubmittedAt;
    private TextView tvCorrectCount, tvWrongCount, tvTotalQuestions, tvLockNotice;
    private MaterialButton btnReviewAnswers, btnRetryPractice;

    private Call<ApiResponse<QuizReviewDto>> reviewCall;
    private Call<ApiResponse<QuizDto>> infoCall;
    private Call<ApiResponse<List<QuizAttemptSummaryDto>>> attemptsCall;
    private Call<ApiResponse<QuizSessionDto>> retryCall;

    public static QuizResultFragment newInstance(long attemptId, long quizId, @Nullable String endTimeIso) {
        return newInstance(attemptId, quizId, endTimeIso, -1.0, 0);
    }

    public static QuizResultFragment newInstance(long attemptId, long quizId, @Nullable String endTimeIso,
                                                 double fallbackScore, int fallbackTotal) {
        QuizResultFragment f = new QuizResultFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_ATTEMPT_ID, attemptId);
        args.putLong(ARG_QUIZ_ID, quizId);
        if (endTimeIso != null) args.putString(ARG_END_TIME, endTimeIso);
        args.putDouble(ARG_FALLBACK_SCORE, fallbackScore);
        args.putInt(ARG_FALLBACK_TOTAL, fallbackTotal);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_quiz_result, container, false);
        ChildHeader.bind(this, root, "Kết quả Quiz");
        flowVm = new ViewModelProvider(requireActivity()).get(QuizFlowViewModel.class);

        if (getArguments() != null) {
            attemptId = getArguments().getLong(ARG_ATTEMPT_ID, 0L);
            quizId = getArguments().getLong(ARG_QUIZ_ID, 0L);
            fallbackScore = getArguments().getDouble(ARG_FALLBACK_SCORE, -1.0);
            fallbackTotal = getArguments().getInt(ARG_FALLBACK_TOTAL, 0);
        }

        progressLoading = root.findViewById(R.id.progressLoading);
        tvAutoSubmittedBanner = root.findViewById(R.id.tvAutoSubmittedBanner);
        tvEncourage = root.findViewById(R.id.tvEncourage);
        tvScore = root.findViewById(R.id.tvScore);
        tvSubmittedAt = root.findViewById(R.id.tvSubmittedAt);
        tvCorrectCount = root.findViewById(R.id.tvCorrectCount);
        tvWrongCount = root.findViewById(R.id.tvWrongCount);
        tvTotalQuestions = root.findViewById(R.id.tvTotalQuestions);
        tvLockNotice = root.findViewById(R.id.tvLockNotice);
        btnReviewAnswers = root.findViewById(R.id.btnReviewAnswers);
        btnRetryPractice = root.findViewById(R.id.btnRetryPractice);

        root.findViewById(R.id.btnBackList).setOnClickListener(v -> {
            if (isAdded() && !getParentFragmentManager().isStateSaved()) {
                getParentFragmentManager().popBackStack();
            }
        });
        btnReviewAnswers.setEnabled(false);
        btnReviewAnswers.setAlpha(0.5f);
        btnReviewAnswers.setOnClickListener(v -> openReview());
        btnRetryPractice.setOnClickListener(v -> startPracticeRetry());

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        QuizResultDto cached = flowVm.getLastResult();
        if (cached != null && attemptId == (cached.getAttemptId() != null ? cached.getAttemptId() : -1L)) {
            bindResult(cached);
        } else {
            if (fallbackScore >= 0) bindFallbackSummary();
            loadResult();
            if (quizId > 0) loadQuizMeta();
        }
    }

    @Override
    public void onDestroyView() {
        if (reviewCall != null) reviewCall.cancel();
        if (infoCall != null) infoCall.cancel();
        if (attemptsCall != null) attemptsCall.cancel();
        if (retryCall != null) retryCall.cancel();
        progressLoading = null;
        tvAutoSubmittedBanner = null;
        tvEncourage = null;
        tvScore = null;
        tvSubmittedAt = null;
        tvCorrectCount = null;
        tvWrongCount = null;
        tvTotalQuestions = null;
        tvLockNotice = null;
        btnReviewAnswers = null;
        btnRetryPractice = null;
        super.onDestroyView();
    }

    private void loadResult() {
        progressLoading.setVisibility(View.VISIBLE);
        if (reviewCall != null) reviewCall.cancel();
        reviewCall = ApiClient.get(requireContext()).reviewQuiz(attemptId);
        reviewCall.enqueue(new Callback<ApiResponse<QuizReviewDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizReviewDto>> call,
                                   @NonNull Response<ApiResponse<QuizReviewDto>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null
                        && res.body().getData().getSummary() != null) {
                    QuizResultDto summary = res.body().getData().getSummary();
                    bindResult(summary);
                } else if (res.code() == 409) {
                    lockWithReason(ApiErrors.messageOf(res, "Chưa thể xem lại đáp án lúc này"));
                    if (fallbackScore >= 0) bindFallbackSummary();
                    if (quizId > 0) loadLockedAttemptSummary();
                } else {
                    if (fallbackScore < 0) {
                        Toast.makeText(requireContext(),
                                ApiErrors.messageOf(res, "Không tải được kết quả bài làm"), Toast.LENGTH_SHORT).show();
                    }
                    lockWithReason(ApiErrors.messageOf(res, "Không thể xác minh trạng thái đáp án"));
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

    private void loadLockedAttemptSummary() {
        if (attemptsCall != null) attemptsCall.cancel();
        attemptsCall = ApiClient.get(requireContext()).getMyQuizAttempts(quizId);
        attemptsCall.enqueue(new Callback<ApiResponse<List<QuizAttemptSummaryDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<QuizAttemptSummaryDto>>> call,
                                   @NonNull Response<ApiResponse<List<QuizAttemptSummaryDto>>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    for (QuizAttemptSummaryDto item : res.body().getData()) {
                        if (item.getAttemptId() != null && item.getAttemptId() == attemptId) {
                            double s = item.getScore() != null ? item.getScore() : 0.0;
                            tvScore.setText(HomeFormat.score(s));
                            tvEncourage.setText(s >= 8.0 ? "Bạn làm rất tốt!" : (s >= 5.0 ? "Hoàn thành bài kiểm tra!" : "Cố gắng hơn lần sau nhé!"));
                            tvAutoSubmittedBanner.setVisibility(item.isAutoSubmitted() ? View.VISIBLE : View.GONE);
                            String time = HomeFormat.dateTime(item.getSubmittedAt());
                            tvSubmittedAt.setText(time.isEmpty() ? "" : "Nộp lúc " + time);
                            int total = item.getTotalQuestions();
                            int correct = item.getCorrectCount();
                            tvCorrectCount.setText(String.valueOf(correct));
                            tvWrongCount.setText(String.valueOf(Math.max(0, total - correct)));
                            tvTotalQuestions.setText(String.valueOf(total));
                            applyServerReviewState(item.isReviewAvailable(), item.getReviewLockReason());
                            break;
                        }
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<QuizAttemptSummaryDto>>> call, @NonNull Throwable t) { }
        });
    }

    private void loadQuizMeta() {
        if (infoCall != null) infoCall.cancel();
        infoCall = ApiClient.get(requireContext()).getQuizInfo(quizId);
        infoCall.enqueue(new Callback<ApiResponse<QuizDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    QuizDto q = res.body().getData();
                    isPractice = q.isPractice();
                    updateRetryButton();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) { }
        });
    }

    private void bindResult(QuizResultDto r) {
        isPractice = r.isPractice();
        double score = r.getScore() != null ? r.getScore() : 0.0;
        tvScore.setText(HomeFormat.score(score));
        tvEncourage.setText(score >= 8.0 ? "Bạn làm rất tốt!"
                : (score >= 5.0 ? (isPractice ? "Hoàn thành lượt ôn tập!" : "Hoàn thành bài kiểm tra!") : "Cố gắng hơn lần sau nhé!"));
        tvAutoSubmittedBanner.setVisibility(r.isAutoSubmitted() ? View.VISIBLE : View.GONE);
        String time = HomeFormat.dateTime(r.getSubmittedAt());
        String attemptNote = (isPractice && r.getAttemptNo() > 0) ? "Lượt #" + r.getAttemptNo() + " • " : "";
        tvSubmittedAt.setText(time.isEmpty() ? "" : attemptNote + "Nộp lúc " + time);

        int total = r.getTotalQuestions();
        int correct = r.getCorrectCount();
        int wrong = Math.max(0, total - correct);
        tvCorrectCount.setText(String.valueOf(correct));
        tvWrongCount.setText(String.valueOf(wrong));
        tvTotalQuestions.setText(String.valueOf(total));

        applyServerReviewState(r.isReviewAvailable(), r.getReviewLockReason());
        updateRetryButton();
    }

    private void updateRetryButton() {
        if (btnRetryPractice == null) return;
        btnRetryPractice.setVisibility(isPractice && quizId > 0 ? View.VISIBLE : View.GONE);
    }

    private void applyServerReviewState(boolean available, @Nullable String lockReason) {
        if (btnReviewAnswers == null || tvLockNotice == null) return;
        if (available) {
            btnReviewAnswers.setEnabled(true);
            btnReviewAnswers.setAlpha(1.0f);
            tvLockNotice.setVisibility(View.GONE);
        } else {
            lockWithReason(lockReason != null && !lockReason.trim().isEmpty()
                    ? lockReason
                    : "Chưa mở xem lại đáp án");
        }
    }

    private void startPracticeRetry() {
        if (!isAdded() || startingRetry || quizId <= 0) return;
        startingRetry = true;
        if (btnRetryPractice != null) {
            btnRetryPractice.setEnabled(false);
            btnRetryPractice.setText("Đang tạo lượt mới...");
        }
        if (retryCall != null) retryCall.cancel();
        retryCall = ApiClient.get(requireContext()).startQuiz(quizId);
        retryCall.enqueue(new Callback<ApiResponse<QuizSessionDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizSessionDto>> call,
                                   @NonNull Response<ApiResponse<QuizSessionDto>> res) {
                startingRetry = false;
                if (!isAdded() || getView() == null) return;
                if (btnRetryPractice != null) {
                    btnRetryPractice.setEnabled(true);
                    btnRetryPractice.setText("Làm lại lượt mới");
                }
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    flowVm.setActiveSession(res.body().getData());
                    if (!getParentFragmentManager().isStateSaved()) {
                        getParentFragmentManager().popBackStack();
                        getParentFragmentManager()
                                .beginTransaction()
                                .replace(R.id.fragmentContainer, QuizPlayerFragment.newInstance(quizId))
                                .addToBackStack(null)
                                .commit();
                    }
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không thể tạo lượt làm mới"), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizSessionDto>> call, @NonNull Throwable t) {
                startingRetry = false;
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (btnRetryPractice != null) {
                    btnRetryPractice.setEnabled(true);
                    btnRetryPractice.setText("Làm lại lượt mới");
                }
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindFallbackSummary() {
        tvScore.setText(HomeFormat.score(fallbackScore));
        tvEncourage.setText(fallbackScore >= 8.0 ? "Bạn làm rất tốt!" : (fallbackScore >= 5.0 ? "Hoàn thành bài kiểm tra!" : "Cố gắng hơn lần sau nhé!"));
        tvTotalQuestions.setText(fallbackTotal > 0 ? String.valueOf(fallbackTotal) : "–");
        tvCorrectCount.setText("–");
        tvWrongCount.setText("–");
    }

    private void lockWithReason(String msg) {
        if (btnReviewAnswers == null || tvLockNotice == null) return;
        btnReviewAnswers.setEnabled(false);
        btnReviewAnswers.setAlpha(0.5f);
        tvLockNotice.setVisibility(View.VISIBLE);
        tvLockNotice.setText(msg);
    }

    private void openReview() {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, QuizReviewFragment.newInstance(attemptId))
                .addToBackStack(null)
                .commit();
    }
}
