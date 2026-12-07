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
import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizResultDto;
import com.example.celehub.Model.QuizReviewDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.android.material.button.MaterialButton;

import java.util.Date;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn hình Kết quả Quiz: khóa "Xem lại đáp án" cho tới khi qua endTime của đề. */
public class QuizResultFragment extends Fragment {

    private static final String ARG_ATTEMPT_ID = "attempt_id";
    private static final String ARG_QUIZ_ID = "quiz_id";
    private static final String ARG_END_TIME = "end_time";
    private static final String ARG_FALLBACK_SCORE = "fallback_score";
    private static final String ARG_FALLBACK_TOTAL = "fallback_total";

    private long attemptId;
    private long quizId;
    @Nullable
    private String endTimeIso;
    private double fallbackScore = -1.0;
    private int fallbackTotal = 0;
    private boolean endTimeVerified;
    private QuizFlowViewModel flowVm;

    private ProgressBar progressLoading;
    private TextView tvAutoSubmittedBanner, tvEncourage, tvScore, tvSubmittedAt;
    private TextView tvCorrectCount, tvWrongCount, tvTotalQuestions, tvLockNotice;
    private MaterialButton btnReviewAnswers;

    private Call<ApiResponse<QuizReviewDto>> reviewCall;
    private Call<ApiResponse<QuizDto>> infoCall;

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
            endTimeIso = getArguments().getString(ARG_END_TIME);
            fallbackScore = getArguments().getDouble(ARG_FALLBACK_SCORE, -1.0);
            fallbackTotal = getArguments().getInt(ARG_FALLBACK_TOTAL, 0);
            endTimeVerified = endTimeIso != null && !endTimeIso.isEmpty();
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

        root.findViewById(R.id.btnBackList).setOnClickListener(v -> {
            if (isAdded() && !getParentFragmentManager().isStateSaved()) {
                getParentFragmentManager().popBackStack();
            }
        });
        btnReviewAnswers.setEnabled(false);
        btnReviewAnswers.setAlpha(0.5f);
        btnReviewAnswers.setOnClickListener(v -> openReview());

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
        }
        if (quizId > 0) {
            fetchQuizEndTime();
        } else {
            updateReviewLockState();
        }
    }

    @Override
    public void onDestroyView() {
        if (reviewCall != null) reviewCall.cancel();
        if (infoCall != null) infoCall.cancel();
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
                    bindResult(res.body().getData().getSummary());
                } else if (res.code() == 409 && fallbackScore >= 0) {
                    bindFallbackSummary();
                } else if (fallbackScore < 0) {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được kết quả bài làm"), Toast.LENGTH_SHORT).show();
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

    private void fetchQuizEndTime() {
        if (infoCall != null) infoCall.cancel();
        infoCall = ApiClient.get(requireContext()).getQuizInfo(quizId);
        infoCall.enqueue(new Callback<ApiResponse<QuizDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    endTimeIso = res.body().getData().getEndTime();
                    endTimeVerified = true;
                    updateReviewLockState();
                } else {
                    lockWithReason("Không xác minh được thời gian đóng đề. Vui lòng thử lại sau.");
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (!endTimeVerified) {
                    lockWithReason("Chưa xác minh được thời gian đóng đề. Kiểm tra mạng rồi thử lại.");
                }
            }
        });
    }

    private void bindResult(QuizResultDto r) {
        double score = r.getScore() != null ? r.getScore() : 0.0;
        tvScore.setText(HomeFormat.score(score));
        tvEncourage.setText(score >= 8.0 ? "Bạn làm rất tốt!" : (score >= 5.0 ? "Hoàn thành bài kiểm tra!" : "Cố gắng hơn lần sau nhé!"));
        tvAutoSubmittedBanner.setVisibility(r.isAutoSubmitted() ? View.VISIBLE : View.GONE);
        String time = HomeFormat.dateTime(r.getSubmittedAt());
        tvSubmittedAt.setText(time.isEmpty() ? "" : "Nộp lúc " + time);

        int total = r.getTotalQuestions();
        int correct = r.getCorrectCount();
        int wrong = Math.max(0, total - correct);
        tvCorrectCount.setText(String.valueOf(correct));
        tvWrongCount.setText(String.valueOf(wrong));
        tvTotalQuestions.setText(String.valueOf(total));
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

    /** Khóa nút Xem lại đáp án cho tới khi qua endTime (tránh lộ đề cho bạn chưa làm). */
    private void updateReviewLockState() {
        if (btnReviewAnswers == null || tvLockNotice == null) return;
        if (!endTimeVerified) {
            lockWithReason("Đang kiểm tra thời gian đóng đề...");
            return;
        }
        Date end = HomeFormat.parse(endTimeIso);
        if (end != null && System.currentTimeMillis() < end.getTime()) {
            lockWithReason("Đáp án và lời giải chi tiết sẽ mở sau " + HomeFormat.dateTime(endTimeIso));
        } else {
            btnReviewAnswers.setEnabled(true);
            btnReviewAnswers.setAlpha(1.0f);
            tvLockNotice.setVisibility(View.GONE);
        }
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
