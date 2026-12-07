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
import com.example.celehub.Model.AssignmentItem;
import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizResultDto;
import com.example.celehub.Model.QuizSessionDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.NotificationRouter;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Date;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Phòng chờ làm Quiz (6 trạng thái). */
public class QuizLobbyFragment extends Fragment {

    private static final String ARG_QUIZ_ID = "quiz_id";
    private static final int MAX_EXITS = 2;

    private long quizId;
    private QuizFlowViewModel flowVm;
    private QuizDto quizInfo;
    private AssignmentItem taskMeta;

    private ProgressBar progressLoading;
    private View llError, llContent, cardScore;
    private TextView tvError, tvStatusChip, tvQuizTitle, tvCourseName;
    private TextView tvQuestionCount, tvDuration, tvExitCount;
    private TextView tvScoreValue, tvSubmittedMeta, tvTimeWindow, tvDescription;
    private MaterialButton btnPrimaryAction;

    private Call<ApiResponse<QuizDto>> infoCall;
    private Call<ApiResponse<List<AssignmentItem>>> metaCall;
    private Call<ApiResponse<QuizSessionDto>> startCall;

    public static QuizLobbyFragment newInstance(long quizId) {
        QuizLobbyFragment f = new QuizLobbyFragment();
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
        View root = inflater.inflate(R.layout.fragment_quiz_lobby, container, false);
        ChildHeader.bind(this, root, "Thông tin Quiz");
        flowVm = new ViewModelProvider(requireActivity()).get(QuizFlowViewModel.class);
        quizId = getArguments() != null ? getArguments().getLong(ARG_QUIZ_ID, 0L) : 0L;

        progressLoading = root.findViewById(R.id.progressLoading);
        llError = root.findViewById(R.id.llError);
        tvError = root.findViewById(R.id.tvError);
        llContent = root.findViewById(R.id.llContent);
        cardScore = root.findViewById(R.id.cardScore);
        tvStatusChip = root.findViewById(R.id.tvStatusChip);
        tvQuizTitle = root.findViewById(R.id.tvQuizTitle);
        tvCourseName = root.findViewById(R.id.tvCourseName);
        tvQuestionCount = root.findViewById(R.id.tvQuestionCount);
        tvDuration = root.findViewById(R.id.tvDuration);
        tvExitCount = root.findViewById(R.id.tvExitCount);
        tvScoreValue = root.findViewById(R.id.tvScoreValue);
        tvSubmittedMeta = root.findViewById(R.id.tvSubmittedMeta);
        tvTimeWindow = root.findViewById(R.id.tvTimeWindow);
        tvDescription = root.findViewById(R.id.tvDescription);
        btnPrimaryAction = root.findViewById(R.id.btnPrimaryAction);

        root.findViewById(R.id.btnRetry).setOnClickListener(v -> load());
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isAdded() && getView() != null && quizInfo != null) {
            loadMetaOnly();
        }
    }

    @Override
    public void onDestroyView() {
        if (infoCall != null) infoCall.cancel();
        if (metaCall != null) metaCall.cancel();
        if (startCall != null) startCall.cancel();
        progressLoading = null;
        llError = null;
        llContent = null;
        cardScore = null;
        tvError = null;
        tvStatusChip = null;
        tvQuizTitle = null;
        tvCourseName = null;
        tvQuestionCount = null;
        tvDuration = null;
        tvExitCount = null;
        tvScoreValue = null;
        tvSubmittedMeta = null;
        tvTimeWindow = null;
        tvDescription = null;
        btnPrimaryAction = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        llError.setVisibility(View.GONE);
        llContent.setVisibility(View.GONE);
        btnPrimaryAction.setEnabled(false);

        if (infoCall != null) infoCall.cancel();
        infoCall = ApiClient.get(requireContext()).getQuizInfo(quizId);
        infoCall.enqueue(new Callback<ApiResponse<QuizDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call,
                                   @NonNull Response<ApiResponse<QuizDto>> res) {
                if (!isAdded() || getView() == null) return;
                if (NotificationRouter.isNotFound(res)) {
                    progressLoading.setVisibility(View.GONE);
                    llError.setVisibility(View.VISIBLE);
                    tvError.setText(NotificationRouter.NOT_FOUND_MESSAGE);
                    return;
                }
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    quizInfo = res.body().getData();
                    flowVm.setActiveQuizEndTime(quizInfo.getEndTime());
                    loadMetaOnly();
                } else {
                    progressLoading.setVisibility(View.GONE);
                    llError.setVisibility(View.VISIBLE);
                    tvError.setText(ApiErrors.messageOf(res, "Không tải được thông tin bài quiz"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                llError.setVisibility(View.VISIBLE);
                tvError.setText(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void loadMetaOnly() {
        if (metaCall != null) metaCall.cancel();
        metaCall = ApiClient.get(requireContext()).getMyAssignments(null, null, "QUIZ");
        metaCall.enqueue(new Callback<ApiResponse<List<AssignmentItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<AssignmentItem>>> call,
                                   @NonNull Response<ApiResponse<List<AssignmentItem>>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                taskMeta = null;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    for (AssignmentItem a : res.body().getData()) {
                        if (a.getId() != null && a.getId() == quizId) {
                            taskMeta = a;
                            break;
                        }
                    }
                }
                bindUi();
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<AssignmentItem>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                bindUi();
            }
        });
    }

    private void bindUi() {
        if (quizInfo == null) return;
        llContent.setVisibility(View.VISIBLE);
        tvQuizTitle.setText(quizInfo.getTitle());
        tvCourseName.setText(quizInfo.getCourseName() != null ? quizInfo.getCourseName() : "");
        tvQuestionCount.setText(String.valueOf(quizInfo.getQuestionCount()));
        tvDuration.setText((quizInfo.getDurationMinutes() != null ? quizInfo.getDurationMinutes() : 0) + " phút");

        int exits = taskMeta != null && taskMeta.getExitCount() != null ? taskMeta.getExitCount() : 0;
        tvExitCount.setText(exits + "/" + MAX_EXITS);

        String openStr = quizInfo.getStartTime() != null ? HomeFormat.dateTime(quizInfo.getStartTime()) : "Mở ngay";
        String closeStr = quizInfo.getEndTime() != null ? HomeFormat.dateTime(quizInfo.getEndTime()) : "Không giới hạn";
        tvTimeWindow.setText("Mở: " + openStr + "\nĐóng: " + closeStr);

        if (quizInfo.getDescription() != null && !quizInfo.getDescription().trim().isEmpty()) {
            tvDescription.setVisibility(View.VISIBLE);
            tvDescription.setText(quizInfo.getDescription().trim());
        } else {
            tvDescription.setVisibility(View.GONE);
        }

        String qs = taskMeta != null && taskMeta.getQuizStatus() != null ? taskMeta.getQuizStatus() : "NOT_STARTED";
        Long attemptId = taskMeta != null ? taskMeta.getAttemptId() : null;
        Date startD = HomeFormat.parse(quizInfo.getStartTime());
        Date endD = HomeFormat.parse(quizInfo.getEndTime());
        long now = System.currentTimeMillis();
        boolean beforeStart = startD != null && now < startD.getTime();
        boolean afterEnd = endD != null && now >= endD.getTime();

        cardScore.setVisibility(View.GONE);
        btnPrimaryAction.setEnabled(true);
        btnPrimaryAction.setAlpha(1.0f);

        // 1. Đã nộp
        if ("SUBMITTED".equals(qs)) {
            StatusChip.apply(tvStatusChip, "Đã nộp bài", StatusChip.Variant.SUCCESS);
            cardScore.setVisibility(View.VISIBLE);
            Double score = taskMeta.getQuizScore();
            tvScoreValue.setText(score != null ? HomeFormat.score(score) : "--");
            tvSubmittedMeta.setText("Chạm Xem kết quả để biết chi tiết");
            btnPrimaryAction.setText("Xem kết quả");
            btnPrimaryAction.setOnClickListener(v -> {
                if (attemptId != null) {
                    double fbScore = score != null ? score : -1.0;
                    int fbTotal = (int) quizInfo.getQuestionCount();
                    openChild(QuizResultFragment.newInstance(
                            attemptId, quizId, quizInfo.getEndTime(), fbScore, fbTotal));
                } else {
                    Toast.makeText(requireContext(), "Đang đồng bộ thông tin bài làm, vui lòng thử lại", Toast.LENGTH_SHORT).show();
                    loadMetaOnly();
                }
            });
            return;
        }

        // 2. Hết lượt thoát
        if ("IN_PROGRESS".equals(qs) && exits > MAX_EXITS) {
            StatusChip.apply(tvStatusChip, "Hết lượt thoát", StatusChip.Variant.DANGER);
            btnPrimaryAction.setText("Xem kết quả (tự động nộp)");
            btnPrimaryAction.setOnClickListener(v -> requestStartOrResume(false));
            return;
        }

        // 3. Đang làm dở
        if ("IN_PROGRESS".equals(qs) && !afterEnd) {
            StatusChip.apply(tvStatusChip, "Đang làm dở · Thoát " + exits + "/" + MAX_EXITS, StatusChip.Variant.WARNING);
            btnPrimaryAction.setText("Tiếp tục làm bài");
            btnPrimaryAction.setOnClickListener(v -> requestStartOrResume(false));
            return;
        }

        // 4. Đã đóng chưa làm
        if ("MISSED".equals(qs) || afterEnd) {
            StatusChip.apply(tvStatusChip, "Đã đóng (chưa làm)", StatusChip.Variant.DANGER);
            btnPrimaryAction.setText("Đã quá hạn làm bài");
            btnPrimaryAction.setEnabled(false);
            btnPrimaryAction.setAlpha(0.5f);
            return;
        }

        // 5. Chưa tới giờ mở
        if (beforeStart) {
            StatusChip.apply(tvStatusChip, "Chưa mở đề", StatusChip.Variant.WARNING);
            btnPrimaryAction.setText("Mở lúc " + openStr);
            btnPrimaryAction.setEnabled(false);
            btnPrimaryAction.setAlpha(0.5f);
            return;
        }

        // 6. Sẵn sàng làm bài
        StatusChip.apply(tvStatusChip, "Sẵn sàng làm bài", StatusChip.Variant.PRIMARY);
        btnPrimaryAction.setText("Bắt đầu làm bài");
        btnPrimaryAction.setOnClickListener(v -> confirmStart());
    }

    private void confirmStart() {
        if (!isAdded() || quizInfo == null) return;
        int dur = quizInfo.getDurationMinutes() != null ? quizInfo.getDurationMinutes() : 0;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Bắt đầu làm bài?")
                .setMessage("Thời gian làm bài: " + dur + " phút (" + quizInfo.getQuestionCount() + " câu).\n"
                        + "Lưu ý: Không thoát app quá " + MAX_EXITS + " lần trong khi làm bài.")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Bắt đầu", (d, w) -> requestStartOrResume(true))
                .show();
    }

    private void requestStartOrResume(boolean fresh) {
        if (!isAdded()) return;
        btnPrimaryAction.setEnabled(false);
        btnPrimaryAction.setText("Đang chuẩn bị đề...");

        if (startCall != null) startCall.cancel();
        startCall = ApiClient.get(requireContext()).startQuiz(quizId);
        startCall.enqueue(new Callback<ApiResponse<QuizSessionDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizSessionDto>> call,
                                   @NonNull Response<ApiResponse<QuizSessionDto>> res) {
                if (!isAdded() || getView() == null) return;
                btnPrimaryAction.setEnabled(true);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    QuizSessionDto session = res.body().getData();
                    flowVm.setActiveSession(session);
                    flowVm.setActiveQuizEndTime(quizInfo != null ? quizInfo.getEndTime() : null);

                    if (session.isFinished()) {
                        QuizResultDto synth = null;
                        flowVm.setLastResult(synth);
                        if (session.getAttemptId() != null) {
                            openChild(QuizResultFragment.newInstance(
                                    session.getAttemptId(), quizId,
                                    quizInfo != null ? quizInfo.getEndTime() : null));
                        } else {
                            load();
                        }
                        return;
                    }
                    openChild(QuizPlayerFragment.newInstance(quizId));
                } else {
                    btnPrimaryAction.setText("Thử lại");
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không thể bắt đầu làm bài"), Toast.LENGTH_LONG).show();
                    load();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizSessionDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                btnPrimaryAction.setEnabled(true);
                btnPrimaryAction.setText("Bắt đầu làm bài");
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openChild(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }
}
