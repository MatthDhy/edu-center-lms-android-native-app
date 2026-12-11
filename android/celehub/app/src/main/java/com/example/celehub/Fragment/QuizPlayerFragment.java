package com.example.celehub.Fragment;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Activity.MainActivity;
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Model.AnswerRequest;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.CheckQuestionRequest;
import com.example.celehub.Model.QuestionCheckDto;
import com.example.celehub.Model.QuizOptionDto;
import com.example.celehub.Model.QuizQuestionDto;
import com.example.celehub.Model.QuizResultDto;
import com.example.celehub.Model.QuizSessionDto;
import com.example.celehub.Model.SavedAnswerDto;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.InsetsUtil;
import com.example.celehub.Util.KatexViewHelper;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn hình làm bài Quiz 3 dạng THPT (Trắc nghiệm, Đúng/Sai 4 ý, Trả lời ngắn). */
public class QuizPlayerFragment extends Fragment {

    private static final String ARG_QUIZ_ID = "quiz_id";
    private static final int DEFAULT_MAX_EXITS = 2;
    private static final long SHORT_ANSWER_DEBOUNCE_MS = 600L;
    private static final long RETRY_SAVE_DELAY_MS = 3000L;
    private long lastImageClickMs = 0L;

    private long quizId;
    private QuizFlowViewModel flowVm;
    private QuizSessionDto session;
    private final List<QuizQuestionDto> questions = new ArrayList<>();
    private final Map<Long, LocalAnswer> answers = new HashMap<>();
    private final Map<Long, QuestionCheckDto> checkedQuestions = new HashMap<>();
    private final Set<Long> flaggedIds = new HashSet<>();
    private final Map<String, AnswerRequest> pendingQueue = new LinkedHashMap<>();
    private final List<WebView> dynamicWebViews = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Call<?>> activeCalls = new ArrayList<>();
    private static final int MAX_SUBMIT_FLUSH_RETRIES = 5;
    private static final int MAX_AUTO_SUBMIT_RETRIES = 10;
    private final Set<String> inFlightKeys = new HashSet<>();

    // Giữ tham chiếu view của câu hiện tại để cập nhật chọn/bỏ chọn tại chỗ, tránh load lại KaTeX WebView
    private final Map<Long, McqRowHolder> currentMcqHolders = new LinkedHashMap<>();
    private final Map<Long, TfRowHolder> currentTfHolders = new LinkedHashMap<>();
    private TextView tvTfProgress;

    private int currentIndex = 0;
    private boolean bindingQuestion;
    private boolean submittedOrLeaving;
    private boolean leftAppWhileActive;
    private boolean openingImageViewer;
    private boolean isPracticeMode;
    private int submitFlushRetries = 0;
    private int submitAutoRetries = 0;
    private long deadlineElapsedMs = 0L;
    private boolean pendingSubmitAfterFlush;
    private boolean pendingSubmitAuto;
    private Long pendingCheckQuestionId;
    private boolean checkingQuestion;
    private Runnable shortAnswerDebounce;
    private final Runnable retryFlushRunnable = this::flushQueue;
    private CountDownTimer timer;
    private BottomSheetDialog gridDialog;

    private ViewGroup rootContainer;
    private View exitBannerView;
    private TextView tvQuizTitle, tvExitBadge, tvTimer, tvQuestionIndex, tvSaveStatus, btnFlag;
    private TextView tvCheckStatus, tvCheckCorrectAnswer;
    private WebView wvQuestion, wvCheckExplanation;
    private LinearLayout llMcqOptions, llTrueFalseStatements, llShortAnswer;
    private MaterialCardView cardCheckResult;
    private EditText etShortAnswer;
    private LinearProgressIndicator pbQuizProgress;
    private MaterialButton btnPrev, btnNext, btnCheckQuestion, btnCheckKnowledge;

    public static QuizPlayerFragment newInstance(long quizId) {
        QuizPlayerFragment f = new QuizPlayerFragment();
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
        View root = inflater.inflate(R.layout.fragment_quiz_player, container, false);
        if (root instanceof ViewGroup) {
            rootContainer = (ViewGroup) root;
        }
        InsetsUtil.applyStatusBar(root.findViewById(R.id.playerHeader));
        flowVm = new ViewModelProvider(requireActivity()).get(QuizFlowViewModel.class);
        quizId = getArguments() != null ? getArguments().getLong(ARG_QUIZ_ID, 0L) : 0L;

        tvQuizTitle = root.findViewById(R.id.tvQuizTitle);
        tvExitBadge = root.findViewById(R.id.tvExitBadge);
        tvTimer = root.findViewById(R.id.tvTimer);
        tvQuestionIndex = root.findViewById(R.id.tvQuestionIndex);
        tvSaveStatus = root.findViewById(R.id.tvSaveStatus);
        btnFlag = root.findViewById(R.id.btnFlag);
        wvQuestion = root.findViewById(R.id.wvQuestion);
        llMcqOptions = root.findViewById(R.id.llMcqOptions);
        llTrueFalseStatements = root.findViewById(R.id.llTrueFalseStatements);
        llShortAnswer = root.findViewById(R.id.llShortAnswer);
        etShortAnswer = root.findViewById(R.id.etShortAnswer);
        btnPrev = root.findViewById(R.id.btnPrev);
        btnNext = root.findViewById(R.id.btnNext);
        btnCheckQuestion = root.findViewById(R.id.btnCheckQuestion);
        btnCheckKnowledge = root.findViewById(R.id.btnCheckKnowledge);
        pbQuizProgress = root.findViewById(R.id.pbQuizProgress);
        cardCheckResult = root.findViewById(R.id.cardCheckResult);
        tvCheckStatus = root.findViewById(R.id.tvCheckStatus);
        tvCheckCorrectAnswer = root.findViewById(R.id.tvCheckCorrectAnswer);
        wvCheckExplanation = root.findViewById(R.id.wvCheckExplanation);
        btnCheckQuestion.setOnClickListener(v -> checkCurrentQuestion());

        // Giới hạn tối đa 4 ký tự theo chuẩn Phần III THPT
        etShortAnswer.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});

        root.findViewById(R.id.btnBack).setOnClickListener(v -> confirmExit());
        root.findViewById(R.id.btnSubmitTop).setOnClickListener(v -> confirmSubmit());
        root.findViewById(R.id.btnQuestionList).setOnClickListener(v -> {
            flushPendingShortAnswer();
            showQuestionGridSheet();
        });
        btnFlag.setOnClickListener(v -> toggleFlagCurrent());
        btnPrev.setOnClickListener(v -> {
            if (currentIndex > 0) {
                flushPendingShortAnswer();
                currentIndex--;
                renderCurrentQuestion();
            }
        });
        btnNext.setOnClickListener(v -> {
            flushPendingShortAnswer();
            if (currentIndex < questions.size() - 1) {
                currentIndex++;
                renderCurrentQuestion();
            } else {
                confirmSubmit();
            }
        });

        etShortAnswer.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (bindingQuestion || questions.isEmpty()) return;
                QuizQuestionDto q = questions.get(currentIndex);
                if (!"SHORT_ANSWER".equals(q.getType()) || q.getId() == null) return;
                String raw = s.toString();
                String filtered = raw.replaceAll("[^0-9\\-.,]", "");
                if (filtered.length() > 4) {
                    filtered = filtered.substring(0, 4);
                }
                if (!filtered.equals(raw)) {
                    bindingQuestion = true;
                    etShortAnswer.setText(filtered);
                    etShortAnswer.setSelection(filtered.length());
                    bindingQuestion = false;
                }
                LocalAnswer ans = getOrCreateAnswer(q.getId());
                ans.answerText = filtered;
                syncRuntimeStateToVm();
                updateProgressIndicator();
                if (shortAnswerDebounce != null) handler.removeCallbacks(shortAnswerDebounce);
                final long qId = q.getId();
                final String finalVal = filtered;
                shortAnswerDebounce = () -> enqueueSave(new AnswerRequest(qId, null, null, finalVal));
                handler.postDelayed(shortAnswerDebounce, SHORT_ANSWER_DEBOUNCE_MS);
            }
        });

        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        confirmExit();
                    }
                });

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).setBottomNavHidden(true);
        }
        session = flowVm.getActiveSession();
        if (session != null && (quizId <= 0 || Long.valueOf(quizId).equals(session.getQuizId()))) {
            if (session.isFinished()) {
                handleAutoSubmittedConflict("Bài làm đã kết thúc và được nộp tự động");
                return;
            }
            initFromSession(session);
        } else {
            reloadSession(false);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).setBottomNavHidden(true);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        openingImageViewer = false;
        if (leftAppWhileActive && !submittedOrLeaving && isAdded() && !isPracticeMode) {
            leftAppWhileActive = false;
            reloadSession(true);
        }
        leftAppWhileActive = false;
    }

    @Override
    public void onStop() {
        super.onStop();
        if (!submittedOrLeaving
                && isAdded()
                && !requireActivity().isChangingConfigurations()
                && !openingImageViewer
                && session != null
                && !session.isFinished()) {
            flushPendingShortAnswer();
            if (!isPracticeMode) {
                leftAppWhileActive = true;
            }
        }
    }

    @Override
    public void onDestroyView() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).setBottomNavHidden(false);
        }
        if (timer != null) { timer.cancel(); timer = null; }
        handler.removeCallbacksAndMessages(null);
        for (Call<?> c : activeCalls) c.cancel();
        activeCalls.clear();
        inFlightKeys.clear();
        if (gridDialog != null && gridDialog.isShowing()) gridDialog.dismiss();
        gridDialog = null;
        dismissExitBanner();
        currentMcqHolders.clear();
        currentTfHolders.clear();
        tvTfProgress = null;
        clearDynamicWebViews();
        KatexViewHelper.destroy(wvQuestion);
        wvQuestion = null;
        KatexViewHelper.destroy(wvCheckExplanation);
        wvCheckExplanation = null;
        rootContainer = null;
        tvQuizTitle = null;
        tvExitBadge = null;
        tvTimer = null;
        tvQuestionIndex = null;
        tvSaveStatus = null;
        btnFlag = null;
        pbQuizProgress = null;
        llMcqOptions = null;
        llTrueFalseStatements = null;
        llShortAnswer = null;
        etShortAnswer = null;
        btnPrev = null;
        btnNext = null;
        btnCheckQuestion = null;
        btnCheckKnowledge = null;
        cardCheckResult = null;
        tvCheckStatus = null;
        tvCheckCorrectAnswer = null;
        super.onDestroyView();
    }

    private void reloadSession(boolean isResumeFromBackground) {
        if (quizId <= 0 && session != null && session.getQuizId() != null) {
            quizId = session.getQuizId();
        }
        Call<ApiResponse<QuizSessionDto>> call = ApiClient.get(requireContext()).startQuiz(quizId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<QuizSessionDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizSessionDto>> call,
                                   @NonNull Response<ApiResponse<QuizSessionDto>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    session = res.body().getData();
                    flowVm.setActiveSession(session);
                    if (session.isFinished()) {
                        handleAutoSubmittedConflict("Hết giờ hoặc vượt quá số lần rời bài, bài đã được nộp tự động");
                        return;
                    }
                    if (isResumeFromBackground) {
                        syncSessionStateOnResume(session);
                    } else {
                        initFromSession(session);
                    }
                } else {
                    if (!isResumeFromBackground) {
                        Toast.makeText(requireContext(),
                                ApiErrors.messageOf(res, "Không tải được phiên làm bài"), Toast.LENGTH_LONG).show();
                        if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizSessionDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded()) return;
                if (!isResumeFromBackground) {
                    Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void initFromSession(QuizSessionDto s) {
        isPracticeMode = s.isPractice();
        tvQuizTitle.setText(s.getTitle());
        int maxExits = getMaxExits(s);
        if (isPracticeMode) {
            tvExitBadge.setVisibility(View.GONE);
        } else {
            tvExitBadge.setVisibility(View.VISIBLE);
            tvExitBadge.setText("Thoát: " + s.getExitCount() + "/" + maxExits);
            if (s.getExitCount() > 0) {
                showExitWarningBanner(s.getExitCount(), maxExits);
            }
        }

        questions.clear();
        if (s.getQuestions() != null) questions.addAll(s.getQuestions());

        QuizFlowViewModel.PlayerRuntimeState runtime = s.getAttemptId() != null
                ? flowVm.getOrCreatePlayerState(s.getAttemptId()) : null;

        answers.clear();
        checkedQuestions.clear();
        flaggedIds.clear();

        if (runtime != null && runtime.initialized) {
            for (Map.Entry<Long, QuizFlowViewModel.PlayerAnswerSnapshot> e : runtime.answers.entrySet()) {
                LocalAnswer la = new LocalAnswer();
                la.selectedOptionId = e.getValue().selectedOptionId;
                la.tfChoices.putAll(e.getValue().tfChoices);
                la.answerText = e.getValue().answerText;
                answers.put(e.getKey(), la);
            }
            checkedQuestions.putAll(runtime.checkedQuestions);
            flaggedIds.addAll(runtime.flaggedIds);
            currentIndex = Math.max(0, Math.min(runtime.currentIndex, Math.max(0, questions.size() - 1)));
        } else {
            if (s.getAnswers() != null) {
                for (Map.Entry<Long, SavedAnswerDto> e : s.getAnswers().entrySet()) {
                    LocalAnswer la = new LocalAnswer();
                    if (e.getValue() != null) {
                        la.selectedOptionId = e.getValue().getSelectedOptionId();
                        if (e.getValue().getTfChoices() != null) la.tfChoices.putAll(e.getValue().getTfChoices());
                        la.answerText = e.getValue().getAnswerText();
                    }
                    answers.put(e.getKey(), la);
                }
            }
            if (s.getCheckedQuestions() != null) {
                checkedQuestions.putAll(s.getCheckedQuestions());
            }
            currentIndex = 0;
        }

        boolean hasTimer = !isPracticeMode || s.getDurationMinutes() != null || s.getEndsAt() != null;
        if (!hasTimer) {
            tvTimer.setVisibility(View.GONE);
        } else {
            tvTimer.setVisibility(View.VISIBLE);
            long rem;
            if (runtime != null && runtime.initialized && runtime.deadlineElapsedMs > 0L) {
                rem = (runtime.deadlineElapsedMs - SystemClock.elapsedRealtime() + 999L) / 1000L;
            } else {
                rem = s.getRemainingSeconds();
            }
            if (rem <= 0L) {
                performSubmit(true);
                return;
            }
            startCountdown(rem);
        }
        if (runtime != null) {
            runtime.initialized = true;
            syncRuntimeStateToVm();
        }
        if (!questions.isEmpty()) {
            renderCurrentQuestion();
        }
    }

    private void syncRuntimeStateToVm() {
        if (session == null || session.getAttemptId() == null) return;
        QuizFlowViewModel.PlayerRuntimeState st = flowVm.getOrCreatePlayerState(session.getAttemptId());
        st.initialized = true;
        st.currentIndex = currentIndex;
        st.deadlineElapsedMs = deadlineElapsedMs;
        st.answers.clear();
        for (Map.Entry<Long, LocalAnswer> e : answers.entrySet()) {
            QuizFlowViewModel.PlayerAnswerSnapshot snap = new QuizFlowViewModel.PlayerAnswerSnapshot();
            snap.selectedOptionId = e.getValue().selectedOptionId;
            snap.tfChoices.putAll(e.getValue().tfChoices);
            snap.answerText = e.getValue().answerText;
            st.answers.put(e.getKey(), snap);
        }
        st.checkedQuestions.clear();
        st.checkedQuestions.putAll(checkedQuestions);
        st.flaggedIds.clear();
        st.flaggedIds.addAll(flaggedIds);
    }

    private void updateProgressIndicator() {
        if (pbQuizProgress == null || questions.isEmpty()) return;
        int done = 0;
        for (QuizQuestionDto q : questions) {
            if (isAnswered(q)) done++;
        }
        int pct = Math.round(done * 100f / questions.size());
        pbQuizProgress.setProgress(pct);
    }

    private void syncSessionStateOnResume(QuizSessionDto s) {
        int maxExits = getMaxExits(s);
        tvExitBadge.setText("Thoát: " + s.getExitCount() + "/" + maxExits);
        showExitWarningBanner(s.getExitCount(), maxExits);

        long rem = s.getRemainingSeconds();
        if (rem <= 0L) {
            performSubmit(true);
            return;
        }
        startCountdown(rem);
        if (!pendingQueue.isEmpty()) {
            flushQueue();
        }
    }

    private void showExitWarningBanner(int exitCount, int maxExits) {
        if (!isAdded() || rootContainer == null) return;
        dismissExitBanner();

        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(14 * density);
        int padV = Math.round(10 * density);

        LinearLayout banner = new LinearLayout(requireContext());
        banner.setOrientation(LinearLayout.HORIZONTAL);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setBackgroundColor(Color.parseColor("#DC2626"));
        banner.setPadding(padH, padV, padH, padV);
        banner.setElevation(8 * density);

        TextView tvMsg = new TextView(requireContext());
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tvMsg.setLayoutParams(msgLp);
        tvMsg.setTextColor(Color.WHITE);
        tvMsg.setTextSize(12.5f);
        String msg = exitCount >= maxExits
                ? "Bạn vừa rời khỏi ứng dụng (lần " + exitCount + "/" + maxExits + "). Lần rời tiếp theo bài sẽ tự động nộp."
                : "Bạn vừa rời khỏi ứng dụng (lần " + exitCount + "/" + maxExits + "). Rời quá " + maxExits + " lần, bài sẽ tự động nộp.";
        tvMsg.setText(msg);

        TextView btnDismiss = new TextView(requireContext());
        btnDismiss.setText("Đã hiểu");
        btnDismiss.setTextColor(Color.WHITE);
        btnDismiss.setTextSize(12.5f);
        btnDismiss.setPadding(Math.round(10 * density), Math.round(4 * density), 0, Math.round(4 * density));
        btnDismiss.setOnClickListener(v -> dismissExitBanner());

        banner.addView(tvMsg);
        banner.addView(btnDismiss);

        if (rootContainer instanceof FrameLayout) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
            rootContainer.addView(banner, lp);
        } else {
            rootContainer.addView(banner, 0);
        }
        exitBannerView = banner;
    }

    private void dismissExitBanner() {
        if (exitBannerView != null && exitBannerView.getParent() instanceof ViewGroup) {
            ((ViewGroup) exitBannerView.getParent()).removeView(exitBannerView);
        }
        exitBannerView = null;
    }

    private void startCountdown(long secondsLeft) {
        if (timer != null) timer.cancel();
        deadlineElapsedMs = android.os.SystemClock.elapsedRealtime() + secondsLeft * 1000L;
        timer = new CountDownTimer(secondsLeft * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (!isAdded() || tvTimer == null) return;
                long sec = millisUntilFinished / 1000L;
                long min = sec / 60L;
                long rem = sec % 60L;
                if (sec <= 60) {
                    tvTimer.setText(String.format(Locale.US, "%02d:%02d • Sắp hết giờ", min, rem));
                    tvTimer.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_danger));
                } else {
                    tvTimer.setText(String.format(Locale.US, "%02d:%02d", min, rem));
                    tvTimer.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_primary));
                }
            }

            @Override
            public void onFinish() {
                if (!isAdded() || submittedOrLeaving) return;
                if (tvTimer != null) tvTimer.setText("00:00");
                performSubmit(true);
            }
        }.start();
    }

    private void renderCurrentQuestion() {
        if (questions.isEmpty() || currentIndex < 0 || currentIndex >= questions.size()) return;
        bindingQuestion = true;
        currentMcqHolders.clear();
        currentTfHolders.clear();
        tvTfProgress = null;
        clearDynamicWebViews();
        llMcqOptions.removeAllViews();
        llTrueFalseStatements.removeAllViews();

        QuizQuestionDto q = questions.get(currentIndex);
        String type = q.getType() != null ? q.getType() : "MCQ";
        tvQuestionIndex.setText("Câu " + (currentIndex + 1) + "/" + questions.size() + " · " + typeLabel(type));
        styleFlagButton(flaggedIds.contains(q.getId()));

        btnPrev.setEnabled(currentIndex > 0);
        btnNext.setText(currentIndex == questions.size() - 1 ? "Nộp bài" : "Câu sau ›");

        KatexViewHelper.bind(wvQuestion, q.getContent(), q.getImageUrl(), q.getImageWidth(), this::openZoomImage);

        llMcqOptions.setVisibility("MCQ".equals(type) ? View.VISIBLE : View.GONE);
        llTrueFalseStatements.setVisibility("TRUE_FALSE".equals(type) ? View.VISIBLE : View.GONE);
        llShortAnswer.setVisibility("SHORT_ANSWER".equals(type) ? View.VISIBLE : View.GONE);

        LocalAnswer currentAns = q.getId() != null ? answers.get(q.getId()) : null;
        QuestionCheckDto checked = (isPracticeMode && q.getId() != null) ? checkedQuestions.get(q.getId()) : null;
        boolean locked = checked != null && checked.isLocked();

        if ("MCQ".equals(type) && q.getOptions() != null) {
            renderMcqOptions(q, currentAns, locked);
        } else if ("TRUE_FALSE".equals(type) && q.getOptions() != null) {
            renderTrueFalseOptions(q, currentAns, locked);
        } else if ("SHORT_ANSWER".equals(type)) {
            etShortAnswer.setText(currentAns != null && currentAns.answerText != null ? currentAns.answerText : "");
            etShortAnswer.setEnabled(!locked);
        }
        bindCheckSection(q, checked);
        updateProgressIndicator();
        syncRuntimeStateToVm();
        bindingQuestion = false;
    }

    private void renderMcqOptions(QuizQuestionDto q, @Nullable LocalAnswer ans, boolean locked) {
        Long selectedOpt = ans != null ? ans.selectedOptionId : null;
        float density = getResources().getDisplayMetrics().density;
        float tapSlop = 24f * density;
        int pad = Math.round(14 * density);

        for (QuizOptionDto opt : q.getOptions()) {
            boolean isSelected = selectedOpt != null && selectedOpt.equals(opt.getId());
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = Math.round(10 * density);
            card.setLayoutParams(cardLp);
            card.setMinimumHeight(Math.round(48 * density));
            card.setRadius(14 * density);
            card.setCardElevation(0f);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Math.round(48 * density));
            row.setPadding(pad, pad, pad, pad);

            TextView badge = new TextView(requireContext());
            int badgeSize = Math.round(32 * density);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(badgeSize, badgeSize);
            badge.setLayoutParams(bLp);
            badge.setGravity(Gravity.CENTER);
            badge.setText(opt.getLabel() != null ? opt.getLabel() : "•");
            badge.setTextSize(14f);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            badge.setBackgroundResource(R.drawable.bg_circle);
            row.addView(badge);

            WebView wvOpt = new WebView(requireContext());
            LinearLayout.LayoutParams wvLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            wvLp.setMarginStart(Math.round(10 * density));
            wvOpt.setLayoutParams(wvLp);
            wvOpt.setFocusable(false);
            wvOpt.setFocusableInTouchMode(false);
            wvOpt.setLongClickable(false);
            wvOpt.setOnLongClickListener(v -> true);
            wvOpt.setHapticFeedbackEnabled(false);

            final boolean hasImage = (opt.getImageUrl() != null && !opt.getImageUrl().trim().isEmpty())
                    || (opt.getContent() != null && opt.getContent().contains("<img"));
            final float[] downPos = new float[2];
            final long[] downTime = new long[1];

            wvOpt.setOnTouchListener((v, event) -> {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downPos[0] = event.getX();
                        downPos[1] = event.getY();
                        downTime[0] = SystemClock.uptimeMillis();
                        card.setPressed(true);
                        return false;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.hypot(event.getX() - downPos[0], event.getY() - downPos[1]) > tapSlop) {
                            card.setPressed(false);
                        }
                        return false;
                    case MotionEvent.ACTION_CANCEL:
                        card.setPressed(false);
                        return false;
                    case MotionEvent.ACTION_UP:
                        card.setPressed(false);
                        boolean isTap = Math.hypot(event.getX() - downPos[0], event.getY() - downPos[1]) <= tapSlop
                                && (SystemClock.uptimeMillis() - downTime[0]) < 600L;
                        if (!isTap) return false;
                        if (!hasImage) {
                            card.performClick();
                            return true;
                        }
                        handler.postDelayed(() -> {
                            if (isAdded() && SystemClock.uptimeMillis() - lastImageClickMs > 300L) {
                                card.performClick();
                            }
                        }, 60L);
                        return false;
                }
                return false;
            });

            dynamicWebViews.add(wvOpt);
            KatexViewHelper.bindCompact(wvOpt, opt.getContent(), opt.getImageUrl(), opt.getImageWidth(), this::openZoomImage);
            row.addView(wvOpt);

            McqRowHolder holder = new McqRowHolder(card, badge);
            styleMcqCard(holder, isSelected, density);
            if (opt.getId() != null) {
                currentMcqHolders.put(opt.getId(), holder);
            }

            card.setClickable(!locked);
            card.setOnClickListener(v -> {
                if (locked || q.getId() == null || opt.getId() == null) return;
                LocalAnswer la = getOrCreateAnswer(q.getId());
                la.selectedOptionId = opt.getId().equals(la.selectedOptionId) ? null : opt.getId();
                enqueueSave(new AnswerRequest(q.getId(), la.selectedOptionId, null, null));
                syncRuntimeStateToVm();
                updateProgressIndicator();
                for (Map.Entry<Long, McqRowHolder> entry : currentMcqHolders.entrySet()) {
                    styleMcqCard(entry.getValue(), entry.getKey().equals(la.selectedOptionId), density);
                }
            });
            card.addView(row);
            llMcqOptions.addView(card);
        }
    }

    private void styleMcqCard(McqRowHolder holder, boolean isSelected, float density) {
        holder.card.setStrokeWidth(Math.round((isSelected ? 2f : 1f) * density));
        holder.card.setStrokeColor(ContextCompat.getColor(requireContext(),
                isSelected ? R.color.color_primary : R.color.color_outline));
        holder.card.setCardBackgroundColor(isSelected ? Color.parseColor("#F5F2FF") : Color.WHITE);
        holder.badge.setBackgroundTintList(ColorStateList.valueOf(
                isSelected ? ContextCompat.getColor(requireContext(), R.color.color_primary) : Color.parseColor("#F4F4F6")));
        holder.badge.setTextColor(isSelected ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_on_surface));
    }

    private void renderTrueFalseOptions(QuizQuestionDto q, @Nullable LocalAnswer ans, boolean locked) {
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(12 * density);
        int totalStmts = q.getOptions().size();
        int initialChosen = ans != null ? ans.tfChoices.size() : 0;

        tvTfProgress = new TextView(requireContext());
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        progLp.bottomMargin = Math.round(8 * density);
        tvTfProgress.setLayoutParams(progLp);
        tvTfProgress.setTextSize(14f);
        tvTfProgress.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
        tvTfProgress.setText("Đã chọn " + initialChosen + "/" + totalStmts + " ý");
        llTrueFalseStatements.addView(tvTfProgress);

        for (QuizOptionDto opt : q.getOptions()) {
            Boolean chosen = (ans != null && opt.getId() != null) ? ans.tfChoices.get(opt.getId()) : null;
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Math.round(10 * density);
            card.setLayoutParams(lp);
            card.setRadius(14 * density);
            card.setCardElevation(0f);
            card.setStrokeWidth(Math.round(1 * density));
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.color_outline));
            card.setCardBackgroundColor(Color.WHITE);

            LinearLayout box = new LinearLayout(requireContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(pad, pad, pad, pad);

            LinearLayout headerRow = new LinearLayout(requireContext());
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView lbl = new TextView(requireContext());
            lbl.setText((opt.getLabel() != null ? opt.getLabel() : "") + ")");
            lbl.setTextSize(16f);
            lbl.setTypeface(null, android.graphics.Typeface.BOLD);
            lbl.setTextColor(Color.parseColor("#3B2A78"));
            headerRow.addView(lbl);

            WebView wvStmt = new WebView(requireContext());
            LinearLayout.LayoutParams wvLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            wvLp.setMarginStart(Math.round(8 * density));
            wvStmt.setLayoutParams(wvLp);
            dynamicWebViews.add(wvStmt);
            KatexViewHelper.bindCompact(wvStmt, opt.getContent(), opt.getImageUrl(), opt.getImageWidth(), this::openZoomImage);
            headerRow.addView(wvStmt);
            box.addView(headerRow);

            LinearLayout btnRow = new LinearLayout(requireContext());
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams btnRowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            btnRowLp.topMargin = Math.round(10 * density);
            btnRow.setLayoutParams(btnRowLp);

            MaterialButton btnTrue = createTfButton("Đúng", Boolean.TRUE.equals(chosen), density);
            MaterialButton btnFalse = createTfButton("Sai", Boolean.FALSE.equals(chosen), density);
            btnTrue.setEnabled(!locked);
            btnFalse.setEnabled(!locked);
            LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, Math.round(48 * density), 1f);
            LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, Math.round(48 * density), 1f);
            b2Lp.setMarginStart(Math.round(8 * density));
            btnRow.addView(btnTrue, b1Lp);
            btnRow.addView(btnFalse, b2Lp);

            if (opt.getId() != null) {
                currentTfHolders.put(opt.getId(), new TfRowHolder(btnTrue, btnFalse));
            }

            btnTrue.setOnClickListener(v -> { if (!locked) toggleTfChoice(q, opt.getId(), true); });
            btnFalse.setOnClickListener(v -> { if (!locked) toggleTfChoice(q, opt.getId(), false); });

            box.addView(btnRow);
            card.addView(box);
            llTrueFalseStatements.addView(card);
        }
    }

    private MaterialButton createTfButton(String text, boolean selected, float density) {
        MaterialButton btn = new MaterialButton(requireContext());
        btn.setText(text);
        btn.setTextSize(14f);
        btn.setAllCaps(false);
        btn.setInsetTop(0);
        btn.setInsetBottom(0);
        btn.setCornerRadius(Math.round(10 * density));
        styleTfButton(btn, selected);
        return btn;
    }

    private void styleTfButton(MaterialButton btn, boolean selected) {
        if (selected) {
            btn.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_primary)));
            btn.setTextColor(Color.WHITE);
        } else {
            btn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#F4F4F6")));
            btn.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        }
    }

    private void toggleTfChoice(QuizQuestionDto q, @Nullable Long optId, boolean value) {
        if (q.getId() == null || optId == null) return;
        LocalAnswer la = getOrCreateAnswer(q.getId());
        Boolean prev = la.tfChoices.get(optId);
        Boolean next = (prev != null && prev == value) ? null : value;
        if (next == null) la.tfChoices.remove(optId);
        else la.tfChoices.put(optId, next);
        enqueueSave(new AnswerRequest(q.getId(), optId, next, null));
        syncRuntimeStateToVm();
        updateProgressIndicator();

        TfRowHolder holder = currentTfHolders.get(optId);
        if (holder != null) {
            styleTfButton(holder.btnTrue, Boolean.TRUE.equals(next));
            styleTfButton(holder.btnFalse, Boolean.FALSE.equals(next));
        }
        if (tvTfProgress != null && q.getOptions() != null) {
            tvTfProgress.setText("Đã chọn " + la.tfChoices.size() + "/" + q.getOptions().size() + " ý");
        }
    }

    private void flushPendingShortAnswer() {
        if (shortAnswerDebounce != null) {
            handler.removeCallbacks(shortAnswerDebounce);
            shortAnswerDebounce.run();
            shortAnswerDebounce = null;
        }
    }

    private void enqueueSave(AnswerRequest req) {
        if (session == null || session.getAttemptId() == null) return;
        pendingQueue.put(reqKey(req), req);
        flushQueue();
    }

    private String reqKey(AnswerRequest r) {
        if (isTrueFalseQuestion(r.getQuestionId())) {
            return r.getQuestionId() + ":tf:" + r.getOptionId();
        }
        return r.getQuestionId() + ":single";   // MCQ, Trả lời ngắn: 1 khóa cho mỗi câu
    }

    private boolean isTrueFalseQuestion(@Nullable Long questionId) {
        if (questionId == null) return false;
        for (QuizQuestionDto q : questions) {
            if (questionId.equals(q.getId())) return "TRUE_FALSE".equals(q.getType());
        }
        return false;
    }

    private void setSaveStatus(String text) {
        if (tvSaveStatus != null) tvSaveStatus.setText(text);
    }

    private void flushQueue() {
        handler.removeCallbacks(retryFlushRunnable);
        if (session == null || session.getAttemptId() == null || pendingQueue.isEmpty()) return;
        if (!isAdded()) return;

        List<Map.Entry<String, AnswerRequest>> ready = new ArrayList<>();
        for (Map.Entry<String, AnswerRequest> e : pendingQueue.entrySet()) {
            if (!inFlightKeys.contains(e.getKey())) ready.add(e);
        }
        if (ready.isEmpty()) return;
        setSaveStatus("Đang lưu...");

        for (Map.Entry<String, AnswerRequest> entry : ready) {
            final String key = entry.getKey();
            final AnswerRequest item = entry.getValue();
            pendingQueue.remove(key);
            inFlightKeys.add(key);
            Call<ApiResponse<Void>> call = ApiClient.get(requireContext())
                    .saveQuizAnswer(session.getAttemptId(), item);
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<Void>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<Void>> call, @NonNull Response<ApiResponse<Void>> res) {
                    activeCalls.remove(call);
                    inFlightKeys.remove(key);
                    if (call.isCanceled() || !isAdded() || getView() == null) return;
                    if (res.isSuccessful()) {
                        if (!pendingQueue.isEmpty()) {
                            flushQueue();
                        } else if (inFlightKeys.isEmpty()) {
                            setSaveStatus("Đã lưu tự động");
                            maybeProceedDeferredCheck();
                            maybeProceedDeferredSubmit();
                        }
                    } else if (res.code() == 409) {
                        pendingSubmitAfterFlush = false;
                        pendingCheckQuestionId = null;
                        checkingQuestion = false;
                        handleAutoSubmittedConflict(ApiErrors.messageOf(res, "Đã hết giờ, bài đã được nộp tự động"));
                    } else {
                        onSaveFailed(key, item);
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<Void>> call, @NonNull Throwable t) {
                    activeCalls.remove(call);
                    inFlightKeys.remove(key);
                    if (call.isCanceled() || !isAdded() || getView() == null) return;
                    onSaveFailed(key, item);
                }
            });
        }
    }

    private void onSaveFailed(String key, AnswerRequest item) {
        if (!pendingQueue.containsKey(key)) pendingQueue.put(key, item);   // đáp án mới hơn thì giữ
        setSaveStatus("Chưa lưu được, đang thử lại...");
        scheduleRetryFlush();
        if (pendingCheckQuestionId != null) {
            pendingCheckQuestionId = null;
            checkingQuestion = false;
            if (btnCheckQuestion != null) {
                btnCheckQuestion.setEnabled(true);
                btnCheckQuestion.setText("Kiểm tra đáp án");
            }
            Toast.makeText(requireContext(), "Chưa lưu được đáp án, vui lòng thử kiểm tra lại", Toast.LENGTH_SHORT).show();
        }
        if (!pendingSubmitAfterFlush) return;

        submitFlushRetries++;
        if (submitFlushRetries <= MAX_SUBMIT_FLUSH_RETRIES) return;
        pendingSubmitAfterFlush = false;
        submitFlushRetries = 0;
        if (pendingSubmitAuto) {
            sendSubmitRequest(true);   // hết giờ rồi, server cũng không nhận thêm đáp án
            return;
        }
        submittedOrLeaving = false;   // nộp thủ công: hủy lần nộp, cho làm tiếp
        long remainMs = deadlineElapsedMs - android.os.SystemClock.elapsedRealtime();
        if (remainMs > 0) {
            startCountdown((remainMs + 999L) / 1000L);
        } else {
            performSubmit(true);
            return;
        }
        Toast.makeText(requireContext(),
                "Chưa lưu được đáp án, vui lòng kiểm tra mạng rồi nộp lại", Toast.LENGTH_LONG).show();
    }

    private void scheduleRetryFlush() {
        handler.removeCallbacks(retryFlushRunnable);
        handler.postDelayed(retryFlushRunnable, RETRY_SAVE_DELAY_MS);
    }

    private void maybeProceedDeferredSubmit() {
        if (!pendingSubmitAfterFlush) return;
        pendingSubmitAfterFlush = false;
        sendSubmitRequest(pendingSubmitAuto);
    }

    private void maybeProceedDeferredCheck() {
        if (pendingCheckQuestionId == null) return;
        long qId = pendingCheckQuestionId;
        pendingCheckQuestionId = null;
        sendCheckQuestionRequest(qId);
    }

    private boolean hasAnyInput(QuizQuestionDto q) {
        if (q == null || q.getId() == null) return false;
        LocalAnswer a = answers.get(q.getId());
        if (a == null) return false;
        String type = q.getType() != null ? q.getType() : "MCQ";
        if ("TRUE_FALSE".equals(type)) return !a.tfChoices.isEmpty();
        if ("SHORT_ANSWER".equals(type)) return a.answerText != null && !a.answerText.trim().isEmpty();
        return a.selectedOptionId != null;
    }

    private void bindCheckSection(QuizQuestionDto q, @Nullable QuestionCheckDto checked) {
        if (btnCheckQuestion == null || cardCheckResult == null) return;
        if (!isPracticeMode) {
            btnCheckQuestion.setVisibility(View.GONE);
            cardCheckResult.setVisibility(View.GONE);
            return;
        }
        if (checked == null) {
            btnCheckQuestion.setVisibility(View.VISIBLE);
            btnCheckQuestion.setEnabled(!checkingQuestion);
            btnCheckQuestion.setText(checkingQuestion ? "Đang kiểm tra..." : "Kiểm tra đáp án");
            cardCheckResult.setVisibility(View.GONE);
            return;
        }
        btnCheckQuestion.setVisibility(View.GONE);
        cardCheckResult.setVisibility(View.VISIBLE);

        double earned = checked.getEarnedPoints() != null ? checked.getEarnedPoints() : 0.0;
        double max = checked.getMaxPoints() != null ? checked.getMaxPoints() : 1.0;
        boolean fullOk = Boolean.TRUE.equals(checked.getCorrect());
        int statusColor;
        int strokeColor;
        int bgColor;
        String statusText;
        if (fullOk) {
            statusColor = ContextCompat.getColor(requireContext(), R.color.color_success);
            strokeColor = statusColor;
            bgColor = Color.parseColor("#F0FDF4");
            statusText = "Chính xác! (+" + HomeFormat.score(earned) + "/" + HomeFormat.score(max) + " điểm)";
        } else if (earned > 0) {
            statusColor = ContextCompat.getColor(requireContext(), R.color.color_warning);
            strokeColor = statusColor;
            bgColor = Color.parseColor("#FFFBEB");
            statusText = "Đúng một phần (" + HomeFormat.score(earned) + "/" + HomeFormat.score(max) + " điểm)";
        } else {
            statusColor = ContextCompat.getColor(requireContext(), R.color.color_danger);
            strokeColor = statusColor;
            bgColor = Color.parseColor("#FEF2F2");
            statusText = "Chưa chính xác (0/" + HomeFormat.score(max) + " điểm)";
        }
        cardCheckResult.setCardBackgroundColor(bgColor);
        cardCheckResult.setStrokeColor(strokeColor);
        tvCheckStatus.setTextColor(statusColor);
        tvCheckStatus.setText(statusText);

        String correctStr = formatCorrectAnswerSummary(q, checked);
        if (correctStr != null && !correctStr.isEmpty()) {
            tvCheckCorrectAnswer.setVisibility(View.VISIBLE);
            tvCheckCorrectAnswer.setText(correctStr);
        } else {
            tvCheckCorrectAnswer.setVisibility(View.GONE);
        }

        String exp = checked.getExplanation();
        if (exp != null && !exp.trim().isEmpty()) {
            wvCheckExplanation.setVisibility(View.VISIBLE);
            KatexViewHelper.bindCompact(wvCheckExplanation, exp, null, null, this::openZoomImage);
        } else {
            wvCheckExplanation.setVisibility(View.GONE);
        }

        if (btnCheckKnowledge != null) {
            if (q.getId() != null) {
                btnCheckKnowledge.setVisibility(View.VISIBLE);
                btnCheckKnowledge.setOnClickListener(v -> {
                    if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                    Long cid = session != null ? session.getCourseId() : null;
                    KnowledgeLinksBottomSheet.newInstance(q.getId(), cid)
                            .show(getParentFragmentManager(), "knowledge_links_player");
                });
            } else {
                btnCheckKnowledge.setVisibility(View.GONE);
            }
        }
    }

    @Nullable
    private String formatCorrectAnswerSummary(QuizQuestionDto q, QuestionCheckDto checked) {
        if ("TRUE_FALSE".equals(q.getType()) && checked.getOptions() != null && !checked.getOptions().isEmpty()) {
            StringBuilder sb = new StringBuilder("Đáp án đúng: ");
            for (int i = 0; i < checked.getOptions().size(); i++) {
                QuizOptionDto o = checked.getOptions().get(i);
                if (i > 0) sb.append(" · ");
                sb.append(o.getLabel() != null ? o.getLabel() : "").append(") ")
                        .append(o.isCorrect() ? "Đúng" : "Sai");
            }
            return sb.toString();
        }
        if (checked.getCorrectAnswer() != null && !checked.getCorrectAnswer().trim().isEmpty()) {
            return "Đáp án đúng: " + checked.getCorrectAnswer().trim();
        }
        if (checked.getOptions() != null) {
            for (QuizOptionDto o : checked.getOptions()) {
                if (o.isCorrect()) {
                    return "Đáp án đúng: " + (o.getLabel() != null ? o.getLabel() : "");
                }
            }
        }
        return null;
    }

    private void checkCurrentQuestion() {
        if (!isPracticeMode || checkingQuestion || session == null || session.getAttemptId() == null) return;
        if (questions.isEmpty() || currentIndex < 0 || currentIndex >= questions.size()) return;
        QuizQuestionDto q = questions.get(currentIndex);
        if (q.getId() == null) return;
        if (checkedQuestions.containsKey(q.getId())) return;
        flushPendingShortAnswer();
        if (!hasAnyInput(q)) {
            Toast.makeText(requireContext(), "Vui lòng chọn hoặc nhập đáp án trước khi kiểm tra", Toast.LENGTH_SHORT).show();
            return;
        }
        checkingQuestion = true;
        btnCheckQuestion.setEnabled(false);
        btnCheckQuestion.setText("Đang kiểm tra...");
        if (!pendingQueue.isEmpty() || !inFlightKeys.isEmpty()) {
            pendingCheckQuestionId = q.getId();
            flushQueue();
        } else {
            sendCheckQuestionRequest(q.getId());
        }
    }

    private void sendCheckQuestionRequest(long qId) {
        if (!isAdded() || session == null || session.getAttemptId() == null) return;
        Call<ApiResponse<QuestionCheckDto>> call = ApiClient.get(requireContext())
                .checkQuizQuestion(session.getAttemptId(), new CheckQuestionRequest(qId));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<QuestionCheckDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuestionCheckDto>> call,
                                   @NonNull Response<ApiResponse<QuestionCheckDto>> res) {
                activeCalls.remove(call);
                checkingQuestion = false;
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    QuestionCheckDto dto = res.body().getData();
                    checkedQuestions.put(qId, dto);
                    syncRuntimeStateToVm();
                    if (!questions.isEmpty() && currentIndex < questions.size()
                            && Long.valueOf(qId).equals(questions.get(currentIndex).getId())) {
                        renderCurrentQuestion();
                    }
                } else {
                    if (btnCheckQuestion != null) {
                        btnCheckQuestion.setEnabled(true);
                        btnCheckQuestion.setText("Kiểm tra đáp án");
                    }
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không kiểm tra được đáp án"), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuestionCheckDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                checkingQuestion = false;
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (btnCheckQuestion != null) {
                    btnCheckQuestion.setEnabled(true);
                    btnCheckQuestion.setText("Kiểm tra đáp án");
                }
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void handleAutoSubmittedConflict(String message) {
        if (submittedOrLeaving || !isAdded()) return;
        submittedOrLeaving = true;
        if (timer != null) timer.cancel();
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
        openResultScreen(session != null ? session.getAttemptId() : null);
    }

    private void toggleFlagCurrent() {
        if (questions.isEmpty()) return;
        Long qId = questions.get(currentIndex).getId();
        if (qId == null) return;
        if (flaggedIds.contains(qId)) flaggedIds.remove(qId);
        else flaggedIds.add(qId);
        styleFlagButton(flaggedIds.contains(qId));
        syncRuntimeStateToVm();
    }

    private void styleFlagButton(boolean flagged) {
        btnFlag.setText(flagged ? "Đã đánh dấu" : "Đánh dấu");
        btnFlag.setBackgroundResource(flagged ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        btnFlag.setTextColor(flagged ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
    }

    private void showQuestionGridSheet() {
        if (!isAdded()) return;
        if (gridDialog != null && gridDialog.isShowing()) gridDialog.dismiss();

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        View sheet = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_quiz_question_grid, null);
        dialog.setContentView(sheet);

        TextView chipAll = sheet.findViewById(R.id.chipAll);
        TextView chipUnanswered = sheet.findViewById(R.id.chipUnanswered);
        TextView chipFlagged = sheet.findViewById(R.id.chipFlagged);
        chipFlagged.setText("Đã đánh dấu (" + flaggedIds.size() + ")");
        RecyclerView rvGrid = sheet.findViewById(R.id.rvQuestionGrid);
        rvGrid.setLayoutManager(new GridLayoutManager(requireContext(), 5));

        final int[] filter = {0};
        GridAdapter gridAdapter = new GridAdapter(idx -> {
            currentIndex = idx;
            dialog.dismiss();
            renderCurrentQuestion();
        });
        rvGrid.setAdapter(gridAdapter);

        Runnable applyFilter = () -> {
            styleSheetChip(chipAll, filter[0] == 0);
            styleSheetChip(chipUnanswered, filter[0] == 1);
            styleSheetChip(chipFlagged, filter[0] == 2);
            List<Integer> indices = new ArrayList<>();
            for (int i = 0; i < questions.size(); i++) {
                QuizQuestionDto q = questions.get(i);
                Long qId = q.getId();
                boolean answered = isAnswered(q);
                boolean flagged = flaggedIds.contains(qId);
                if (filter[0] == 1 && answered) continue;
                if (filter[0] == 2 && !flagged) continue;
                indices.add(i);
            }
            gridAdapter.submit(indices);
        };

        chipAll.setOnClickListener(v -> { filter[0] = 0; applyFilter.run(); });
        chipUnanswered.setOnClickListener(v -> { filter[0] = 1; applyFilter.run(); });
        chipFlagged.setOnClickListener(v -> { filter[0] = 2; applyFilter.run(); });
        sheet.findViewById(R.id.btnContinue).setOnClickListener(v -> dialog.dismiss());
        sheet.findViewById(R.id.btnSubmitNow).setOnClickListener(v -> {
            dialog.dismiss();
            confirmSubmit();
        });
        applyFilter.run();

        dialog.setOnDismissListener(d -> { if (gridDialog == dialog) gridDialog = null; });
        gridDialog = dialog;
        dialog.show();
    }

    private void styleSheetChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chip.setTextColor(active ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
    }

    private void confirmExit() {
        if (!isAdded()) return;
        flushPendingShortAnswer();
        String msg;
        if (isPracticeMode) {
            msg = "Thoát về phòng chờ? Tiến độ làm bài hiện tại của bạn vẫn được lưu lại.";
        } else {
            int exitCount = session != null ? session.getExitCount() : 0;
            int maxExits = getMaxExits(session);
            msg = "Thoát bây giờ, lần vào lại sẽ tính 1 lần rời bài (đã rời "
                    + exitCount + "/" + maxExits + "). Rời quá " + maxExits + " lần, bài tự động nộp.";
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Thoát bài quiz?")
                .setMessage(msg)
                .setNegativeButton("Tiếp tục làm", null)
                .setPositiveButton("Chấp nhận và thoát", (d, w) -> {
                    submittedOrLeaving = true;
                    flowVm.setActiveSession(null);
                    if (isAdded() && !getParentFragmentManager().isStateSaved()) {
                        getParentFragmentManager().popBackStack();
                    }
                })
                .show();
    }

    private void confirmSubmit() {
        if (!isAdded()) return;
        flushPendingShortAnswer();
        int unanswered = 0;
        for (QuizQuestionDto q : questions) {
            if (!isAnswered(q)) unanswered++;
        }
        int flaggedCount = flaggedIds.size();
        StringBuilder msg = new StringBuilder();
        if (unanswered > 0) {
            msg.append("Bạn còn ").append(unanswered).append(" câu chưa hoàn thành");
            if (flaggedCount > 0) msg.append(" và ").append(flaggedCount).append(" câu đã đánh dấu");
            msg.append(". Bạn chắc chắn muốn nộp bài ngay?");
        } else if (flaggedCount > 0) {
            msg.append("Bạn còn ").append(flaggedCount).append(" câu đã đánh dấu xem lại. Xác nhận nộp bài?");
        } else {
            msg.append("Bạn đã hoàn thành tất cả câu hỏi. Xác nhận nộp bài?");
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Nộp bài Quiz?")
                .setMessage(msg.toString())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Nộp bài", (d, w) -> performSubmit(false))
                .show();
    }

    private void performSubmit(boolean autoDueToTimer) {
        if (submittedOrLeaving || session == null || session.getAttemptId() == null) return;
        submittedOrLeaving = true;
        if (timer != null) timer.cancel();

        flushPendingShortAnswer();
        submitFlushRetries = 0;
        if (!pendingQueue.isEmpty() || !inFlightKeys.isEmpty()) {
            pendingSubmitAfterFlush = true;
            pendingSubmitAuto = autoDueToTimer;
            flushQueue();
            return;
        }
        sendSubmitRequest(autoDueToTimer);
    }

    private void sendSubmitRequest(boolean autoDueToTimer) {
        if (session == null || session.getAttemptId() == null) return;
        Call<ApiResponse<QuizResultDto>> call = ApiClient.get(requireContext()).submitQuiz(session.getAttemptId());
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<QuizResultDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizResultDto>> call,
                                   @NonNull Response<ApiResponse<QuizResultDto>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    flowVm.setLastResult(res.body().getData());
                    openResultScreen(session.getAttemptId());
                } else if (res.code() == 409) {
                    openResultScreen(session.getAttemptId());
                } else if (autoDueToTimer && res.code() >= 500 && submitAutoRetries < MAX_AUTO_SUBMIT_RETRIES) {
                    scheduleAutoSubmitRetry();
                } else {
                    submittedOrLeaving = false;
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Chưa nộp được bài"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizResultDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded()) return;
                if (autoDueToTimer && submitAutoRetries < MAX_AUTO_SUBMIT_RETRIES) {
                    scheduleAutoSubmitRetry();
                    return;
                }
                submittedOrLeaving = false;
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
            private void scheduleAutoSubmitRetry() {
                submitAutoRetries++;
                setSaveStatus("Đang nộp bài, vui lòng giữ kết nối mạng...");
                handler.postDelayed(() -> {
                    if (isAdded() && getView() != null) sendSubmitRequest(true);
                }, RETRY_SAVE_DELAY_MS);
            }
        });
    }

    private void openResultScreen(@Nullable Long attemptId) {
        if (!isAdded() || attemptId == null || getParentFragmentManager().isStateSaved()) return;
        flaggedIds.clear();
        flowVm.setActiveSession(null);
        getParentFragmentManager().popBackStack();
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer,
                        QuizResultFragment.newInstance(attemptId, quizId, flowVm.getActiveQuizEndTime()))
                .addToBackStack(null)
                .commit();
    }

    private boolean isAnswered(@Nullable QuizQuestionDto q) {
        if (q == null || q.getId() == null) return false;
        LocalAnswer a = answers.get(q.getId());
        if (a == null) return false;
        String type = q.getType() != null ? q.getType() : "MCQ";
        if ("TRUE_FALSE".equals(type)) {
            int expected = (q.getOptions() != null && !q.getOptions().isEmpty()) ? q.getOptions().size() : 4;
            return a.tfChoices.size() >= expected;
        }
        if ("SHORT_ANSWER".equals(type)) {
            return a.answerText != null && !a.answerText.trim().isEmpty();
        }
        return a.selectedOptionId != null;
    }

    private boolean isPartiallyAnswered(@Nullable QuizQuestionDto q) {
        if (q == null || q.getId() == null) return false;
        if (!"TRUE_FALSE".equals(q.getType())) return false;
        LocalAnswer a = answers.get(q.getId());
        if (a == null) return false;
        int expected = (q.getOptions() != null && !q.getOptions().isEmpty()) ? q.getOptions().size() : 4;
        return !a.tfChoices.isEmpty() && a.tfChoices.size() < expected;
    }

    private int getMaxExits(@Nullable QuizSessionDto s) {
        return (s != null && s.getMaxExits() > 0) ? s.getMaxExits() : DEFAULT_MAX_EXITS;
    }

    private LocalAnswer getOrCreateAnswer(long qId) {
        LocalAnswer la = answers.get(qId);
        if (la == null) {
            la = new LocalAnswer();
            answers.put(qId, la);
        }
        return la;
    }

    private void openZoomImage(String url) {
        lastImageClickMs = SystemClock.uptimeMillis();
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        openingImageViewer = true;
        ImageViewerDialogFragment.newInstance(url).show(getParentFragmentManager(), "image_viewer");
    }

    private void clearDynamicWebViews() {
        for (WebView wv : dynamicWebViews) {
            KatexViewHelper.destroy(wv);
        }
        dynamicWebViews.clear();
    }

    private static String typeLabel(String type) {
        if ("TRUE_FALSE".equals(type)) return "Đúng / Sai";
        if ("SHORT_ANSWER".equals(type)) return "Trả lời ngắn";
        return "Trắc nghiệm";
    }

    private static class LocalAnswer {
        Long selectedOptionId;
        final Map<Long, Boolean> tfChoices = new HashMap<>();
        String answerText;
    }

    private static class McqRowHolder {
        final MaterialCardView card;
        final TextView badge;

        McqRowHolder(MaterialCardView card, TextView badge) {
            this.card = card;
            this.badge = badge;
        }
    }

    private static class TfRowHolder {
        final MaterialButton btnTrue;
        final MaterialButton btnFalse;

        TfRowHolder(MaterialButton btnTrue, MaterialButton btnFalse) {
            this.btnTrue = btnTrue;
            this.btnFalse = btnFalse;
        }
    }

    interface OnGridPick { void onPick(int index); }

    private class GridAdapter extends RecyclerView.Adapter<GridAdapter.VH> {
        private final List<Integer> indices = new ArrayList<>();
        private final OnGridPick onPick;

        GridAdapter(OnGridPick onPick) { this.onPick = onPick; }

        void submit(List<Integer> list) {
            indices.clear();
            indices.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            float d = parent.getResources().getDisplayMetrics().density;
            MaterialCardView card = new MaterialCardView(parent.getContext());
            int height = Math.round(52 * d);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height);
            int m = Math.round(4 * d);
            lp.setMargins(m, m, m, m);
            card.setLayoutParams(lp);
            card.setRadius(12 * d);
            card.setCardElevation(0f);

            TextView tv = new TextView(parent.getContext());
            tv.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(13f);
            tv.setLineSpacing(0f, 0.95f);
            card.addView(tv);
            return new VH(card, tv);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            int idx = indices.get(position);
            QuizQuestionDto q = questions.get(idx);
            Long qId = q.getId();
            boolean answered = isAnswered(q);
            boolean partial = isPartiallyAnswered(q);
            boolean flagged = flaggedIds.contains(qId);
            boolean showDiff = session != null && session.isShowDifficultyToStudents()
                    && q.getDifficulty() != null && !q.getDifficulty().trim().isEmpty();
            String label = (idx + 1) + (flagged ? " ★" : "");
            if (showDiff) {
                label = label + "\n" + q.getDifficulty().trim();
            }
            h.tv.setText(label);

            android.content.Context ctx = h.card.getContext();
            if (idx == currentIndex) {
                h.card.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.color_primary));
                h.tv.setTextColor(ContextCompat.getColor(ctx, R.color.white));
            } else if (answered) {
                h.card.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.color_primary_container));
                h.tv.setTextColor(ContextCompat.getColor(ctx, R.color.color_on_surface));
            } else if (partial) {
                h.card.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.color_warning_container));
                h.tv.setTextColor(ContextCompat.getColor(ctx, R.color.color_warning));
            } else {
                h.card.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.white));
                h.tv.setTextColor(ContextCompat.getColor(ctx, R.color.color_on_surface));
            }

            float d = ctx.getResources().getDisplayMetrics().density;
            if (showDiff) {
                h.card.setStrokeWidth(Math.round(2 * d));
                h.card.setStrokeColor(diffStrokeColor(ctx, q.getDifficulty().trim()));
            } else {
                h.card.setStrokeWidth(idx == currentIndex ? 0 : Math.round(1 * d));
                h.card.setStrokeColor(ContextCompat.getColor(ctx, R.color.color_outline));
            }
            h.card.setOnClickListener(v -> onPick.onPick(idx));
        }

        private int diffStrokeColor(android.content.Context ctx, String diff) {
            if ("NB".equals(diff)) return ContextCompat.getColor(ctx, R.color.color_info);
            if ("TH".equals(diff)) return ContextCompat.getColor(ctx, R.color.color_success);
            if ("VD".equals(diff)) return ContextCompat.getColor(ctx, R.color.color_warning);
            if ("VDC".equals(diff)) return ContextCompat.getColor(ctx, R.color.color_danger);
            return ContextCompat.getColor(ctx, R.color.color_outline);
        }

        @Override
        public int getItemCount() { return indices.size(); }

        class VH extends RecyclerView.ViewHolder {
            final MaterialCardView card;
            final TextView tv;
            VH(@NonNull MaterialCardView card, @NonNull TextView v) {
                super(card);
                this.card = card;
                this.tv = v;
            }
        }
    }
}