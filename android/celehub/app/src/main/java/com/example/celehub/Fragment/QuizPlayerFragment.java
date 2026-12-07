package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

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
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Model.AnswerRequest;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.QuizOptionDto;
import com.example.celehub.Model.QuizQuestionDto;
import com.example.celehub.Model.QuizResultDto;
import com.example.celehub.Model.QuizSessionDto;
import com.example.celehub.Model.SavedAnswerDto;
import com.example.celehub.R;
import com.example.celehub.Util.InsetsUtil;
import com.example.celehub.Util.KatexViewHelper;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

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

    private long quizId;
    private QuizFlowViewModel flowVm;
    private QuizSessionDto session;
    private final List<QuizQuestionDto> questions = new ArrayList<>();
    private final Map<Long, LocalAnswer> answers = new HashMap<>();
    private final Set<Long> flaggedIds = new HashSet<>();
    private final Map<String, AnswerRequest> pendingQueue = new LinkedHashMap<>();
    private final List<WebView> dynamicWebViews = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Call<?>> activeCalls = new ArrayList<>();

    private int currentIndex = 0;
    private boolean bindingQuestion;
    private boolean submittedOrLeaving;
    private int inFlightSaves = 0;
    private boolean pendingSubmitAfterFlush;
    private boolean pendingSubmitAuto;
    private Runnable shortAnswerDebounce;
    private CountDownTimer timer;
    private BottomSheetDialog gridDialog;

    private TextView tvQuizTitle, tvExitBadge, tvTimer, tvQuestionIndex, tvSaveStatus, btnFlag;
    private WebView wvQuestion;
    private LinearLayout llMcqOptions, llTrueFalseStatements, llShortAnswer;
    private EditText etShortAnswer;
    private MaterialButton btnPrev, btnNext;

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

        root.findViewById(R.id.btnBack).setOnClickListener(v -> confirmExit());
        root.findViewById(R.id.btnSubmitTop).setOnClickListener(v -> confirmSubmit());
        root.findViewById(R.id.btnQuestionList).setOnClickListener(v -> showQuestionGridSheet());
        btnFlag.setOnClickListener(v -> toggleFlagCurrent());
        btnPrev.setOnClickListener(v -> {
            if (currentIndex > 0) {
                currentIndex--;
                renderCurrentQuestion();
            }
        });
        btnNext.setOnClickListener(v -> {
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
                if (!filtered.equals(raw)) {
                    bindingQuestion = true;
                    etShortAnswer.setText(filtered);
                    etShortAnswer.setSelection(filtered.length());
                    bindingQuestion = false;
                }
                LocalAnswer ans = getOrCreateAnswer(q.getId());
                ans.answerText = filtered;
                if (shortAnswerDebounce != null) handler.removeCallbacks(shortAnswerDebounce);
                final long qId = q.getId();
                shortAnswerDebounce = () -> enqueueSave(new AnswerRequest(qId, null, null, filtered));
                handler.postDelayed(shortAnswerDebounce, 450L);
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
        session = flowVm.getActiveSession();
        if (session != null && (quizId <= 0 || Long.valueOf(quizId).equals(session.getQuizId()))) {
            initFromSession(session);
        } else {
            reloadSession();
        }
    }

    @Override
    public void onDestroyView() {
        if (timer != null) { timer.cancel(); timer = null; }
        handler.removeCallbacksAndMessages(null);
        for (Call<?> c : activeCalls) c.cancel();
        activeCalls.clear();
        if (gridDialog != null && gridDialog.isShowing()) gridDialog.dismiss();
        gridDialog = null;
        clearDynamicWebViews();
        KatexViewHelper.destroy(wvQuestion);
        wvQuestion = null;
        tvQuizTitle = null;
        tvExitBadge = null;
        tvTimer = null;
        tvQuestionIndex = null;
        tvSaveStatus = null;
        btnFlag = null;
        llMcqOptions = null;
        llTrueFalseStatements = null;
        llShortAnswer = null;
        etShortAnswer = null;
        btnPrev = null;
        btnNext = null;
        super.onDestroyView();
    }

    private void reloadSession() {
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
                        openResultScreen(session.getAttemptId());
                        return;
                    }
                    initFromSession(session);
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được phiên làm bài"), Toast.LENGTH_LONG).show();
                    if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizSessionDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded()) return;
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void initFromSession(QuizSessionDto s) {
        tvQuizTitle.setText(s.getTitle());
        int maxExits = s.getMaxExits() > 0 ? s.getMaxExits() : 2;
        tvExitBadge.setText("Thoát: " + s.getExitCount() + "/" + maxExits);
        if (s.getExitCount() > 0) {
            Toast.makeText(requireContext(),
                    "Cảnh báo: bạn đã thoát " + s.getExitCount() + "/" + maxExits + " lần!",
                    Toast.LENGTH_LONG).show();
        }

        questions.clear();
        if (s.getQuestions() != null) questions.addAll(s.getQuestions());

        answers.clear();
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

        startCountdown(Math.max(1L, s.getRemainingSeconds()));
        if (!questions.isEmpty()) {
            currentIndex = 0;
            renderCurrentQuestion();
        }
    }

    private void startCountdown(long secondsLeft) {
        if (timer != null) timer.cancel();
        timer = new CountDownTimer(secondsLeft * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (!isAdded() || tvTimer == null) return;
                long sec = millisUntilFinished / 1000L;
                long min = sec / 60L;
                long rem = sec % 60L;
                tvTimer.setText(String.format(Locale.US, "%02d:%02d", min, rem));
                if (sec <= 60) {
                    tvTimer.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_danger));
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

        if ("MCQ".equals(type) && q.getOptions() != null) {
            renderMcqOptions(q, currentAns);
        } else if ("TRUE_FALSE".equals(type) && q.getOptions() != null) {
            renderTrueFalseOptions(q, currentAns);
        } else if ("SHORT_ANSWER".equals(type)) {
            etShortAnswer.setText(currentAns != null && currentAns.answerText != null ? currentAns.answerText : "");
        }
        bindingQuestion = false;
    }

    private void renderMcqOptions(QuizQuestionDto q, @Nullable LocalAnswer ans) {
        Long selectedOpt = ans != null ? ans.selectedOptionId : null;
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(12 * density);

        for (QuizOptionDto opt : q.getOptions()) {
            boolean isSelected = selectedOpt != null && selectedOpt.equals(opt.getId());
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = Math.round(10 * density);
            card.setLayoutParams(cardLp);
            card.setRadius(14 * density);
            card.setCardElevation(0f);
            card.setStrokeWidth(Math.round((isSelected ? 2f : 1f) * density));
            card.setStrokeColor(ContextCompat.getColor(requireContext(),
                    isSelected ? R.color.color_primary : R.color.color_outline));
            card.setCardBackgroundColor(isSelected ? Color.parseColor("#F5F2FF") : Color.WHITE);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(pad, pad, pad, pad);

            TextView badge = new TextView(requireContext());
            int badgeSize = Math.round(30 * density);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(badgeSize, badgeSize);
            badge.setLayoutParams(bLp);
            badge.setGravity(android.view.Gravity.CENTER);
            badge.setText(opt.getLabel() != null ? opt.getLabel() : "•");
            badge.setTextSize(13f);
            badge.setBackgroundResource(R.drawable.bg_circle);
            badge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    isSelected ? ContextCompat.getColor(requireContext(), R.color.color_primary) : Color.parseColor("#F4F4F6")));
            badge.setTextColor(isSelected ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_on_surface));
            row.addView(badge);

            WebView wvOpt = new WebView(requireContext());
            LinearLayout.LayoutParams wvLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            wvLp.setMarginStart(Math.round(10 * density));
            wvOpt.setLayoutParams(wvLp);
            dynamicWebViews.add(wvOpt);
            KatexViewHelper.bindCompact(wvOpt, opt.getContent(), opt.getImageUrl(), opt.getImageWidth(), this::openZoomImage);
            row.addView(wvOpt);

            // Overlay click so tapping anywhere on card selects option cleanly
            card.setOnClickListener(v -> {
                if (q.getId() == null || opt.getId() == null) return;
                LocalAnswer la = getOrCreateAnswer(q.getId());
                la.selectedOptionId = opt.getId().equals(la.selectedOptionId) ? null : opt.getId();
                enqueueSave(new AnswerRequest(q.getId(), la.selectedOptionId, null, null));
                renderCurrentQuestion();
            });
            card.addView(row);
            llMcqOptions.addView(card);
        }
    }

    private void renderTrueFalseOptions(QuizQuestionDto q, @Nullable LocalAnswer ans) {
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(12 * density);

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
            headerRow.setGravity(android.view.Gravity.CENTER_VERTICAL);

            TextView lbl = new TextView(requireContext());
            lbl.setText((opt.getLabel() != null ? opt.getLabel() : "") + ")");
            lbl.setTextSize(14f);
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
            LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, Math.round(38 * density), 1f);
            LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, Math.round(38 * density), 1f);
            b2Lp.setMarginStart(Math.round(8 * density));
            btnRow.addView(btnTrue, b1Lp);
            btnRow.addView(btnFalse, b2Lp);

            btnTrue.setOnClickListener(v -> toggleTfChoice(q.getId(), opt.getId(), true));
            btnFalse.setOnClickListener(v -> toggleTfChoice(q.getId(), opt.getId(), false));

            box.addView(btnRow);
            card.addView(box);
            llTrueFalseStatements.addView(card);
        }
    }

    private MaterialButton createTfButton(String text, boolean selected, float density) {
        MaterialButton btn = new MaterialButton(requireContext());
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setInsetTop(0);
        btn.setInsetBottom(0);
        btn.setCornerRadius(Math.round(10 * density));
        if (selected) {
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_primary)));
            btn.setTextColor(Color.WHITE);
        } else {
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#F4F4F6")));
            btn.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        }
        return btn;
    }

    private void toggleTfChoice(@Nullable Long qId, @Nullable Long optId, boolean value) {
        if (qId == null || optId == null) return;
        LocalAnswer la = getOrCreateAnswer(qId);
        Boolean prev = la.tfChoices.get(optId);
        Boolean next = (prev != null && prev == value) ? null : value;
        if (next == null) la.tfChoices.remove(optId);
        else la.tfChoices.put(optId, next);
        enqueueSave(new AnswerRequest(qId, optId, next, null));
        renderCurrentQuestion();
    }

    private void enqueueSave(AnswerRequest req) {
        if (session == null || session.getAttemptId() == null) return;
        pendingQueue.put(reqKey(req), req);
        flushQueue();
    }

    private String reqKey(AnswerRequest r) {
        return r.getQuestionId() + ":" + (r.getOptionId() != null ? r.getOptionId() : "0");
    }

    private void flushQueue() {
        if (session == null || session.getAttemptId() == null || pendingQueue.isEmpty()) return;
        List<Map.Entry<String, AnswerRequest>> snapshot = new ArrayList<>(pendingQueue.entrySet());
        pendingQueue.clear();
        tvSaveStatus.setText("Đang lưu...");

        for (Map.Entry<String, AnswerRequest> item : snapshot) {
            inFlightSaves++;
            Call<ApiResponse<Void>> call = ApiClient.get(requireContext())
                    .saveQuizAnswer(session.getAttemptId(), item.getValue());
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<Void>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<Void>> call, @NonNull Response<ApiResponse<Void>> res) {
                    activeCalls.remove(call);
                    inFlightSaves = Math.max(0, inFlightSaves - 1);
                    if (!isAdded() || getView() == null) return;
                    if (res.isSuccessful()) {
                        if (pendingQueue.isEmpty() && inFlightSaves == 0) {
                            tvSaveStatus.setText("Đã lưu tự động");
                            maybeProceedDeferredSubmit();
                        }
                    } else if (res.code() == 409) {
                        pendingSubmitAfterFlush = false;
                        handleAutoSubmittedConflict(ApiErrors.messageOf(res, "Bài làm đã hết giờ và được tự động nộp"));
                    } else {
                        pendingQueue.put(item.getKey(), item.getValue());
                        tvSaveStatus.setText("Lưu chưa thành công — sẽ thử lại");
                        if (inFlightSaves == 0 && pendingSubmitAfterFlush) maybeProceedDeferredSubmit();
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<Void>> call, @NonNull Throwable t) {
                    activeCalls.remove(call);
                    inFlightSaves = Math.max(0, inFlightSaves - 1);
                    if (call.isCanceled() || !isAdded() || getView() == null) return;
                    pendingQueue.put(item.getKey(), item.getValue());
                    tvSaveStatus.setText("Mất kết nối — sẽ lưu lại khi có mạng");
                    if (inFlightSaves == 0 && pendingSubmitAfterFlush) maybeProceedDeferredSubmit();
                }
            });
        }
    }

    private void maybeProceedDeferredSubmit() {
        if (!pendingSubmitAfterFlush) return;
        pendingSubmitAfterFlush = false;
        sendSubmitRequest(pendingSubmitAuto);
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
                Long qId = questions.get(i).getId();
                boolean answered = isAnswered(qId);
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
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Thoát màn làm bài?")
                .setMessage("Các đáp án đã chọn đã được tự động lưu. Thoát khi chưa nộp sẽ tính 1 lần thoát app khi bạn quay lại làm tiếp.")
                .setNegativeButton("Ở lại làm tiếp", null)
                .setPositiveButton("Thoát ra", (d, w) -> {
                    submittedOrLeaving = true;
                    if (isAdded() && !getParentFragmentManager().isStateSaved()) {
                        getParentFragmentManager().popBackStack();
                    }
                })
                .show();
    }

    private void confirmSubmit() {
        if (!isAdded()) return;
        int unanswered = 0;
        for (QuizQuestionDto q : questions) {
            if (!isAnswered(q.getId())) unanswered++;
        }
        String msg = unanswered > 0
                ? "Bạn còn " + unanswered + " câu chưa hoàn thành. Bạn chắc chắn muốn nộp bài ngay?"
                : "Bạn đã hoàn thành tất cả câu hỏi. Xác nhận nộp bài?";
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Nộp bài Quiz?")
                .setMessage(msg)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Nộp bài", (d, w) -> performSubmit(false))
                .show();
    }

    private void performSubmit(boolean autoDueToTimer) {
        if (submittedOrLeaving || session == null || session.getAttemptId() == null) return;
        submittedOrLeaving = true;
        if (timer != null) timer.cancel();

        // Flush any queued short answer / answer updates and wait before calling submitQuiz
        if (shortAnswerDebounce != null) {
            handler.removeCallbacks(shortAnswerDebounce);
            shortAnswerDebounce.run();
            shortAnswerDebounce = null;
        }
        if (!pendingQueue.isEmpty() || inFlightSaves > 0) {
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
                submittedOrLeaving = false;
                if (!autoDueToTimer) Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openResultScreen(@Nullable Long attemptId) {
        if (!isAdded() || attemptId == null || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager().popBackStack();
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer,
                        QuizResultFragment.newInstance(attemptId, quizId, flowVm.getActiveQuizEndTime()))
                .addToBackStack(null)
                .commit();
    }

    private boolean isAnswered(@Nullable Long qId) {
        if (qId == null) return false;
        LocalAnswer a = answers.get(qId);
        if (a == null) return false;
        if (a.selectedOptionId != null) return true;
        if (!a.tfChoices.isEmpty()) return true;
        return a.answerText != null && !a.answerText.trim().isEmpty();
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
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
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
            TextView tv = new TextView(parent.getContext());
            int size = Math.round(46 * parent.getResources().getDisplayMetrics().density);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, size);
            int m = Math.round(4 * parent.getResources().getDisplayMetrics().density);
            lp.setMargins(m, m, m, m);
            tv.setLayoutParams(lp);
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setTextSize(14f);
            return new VH(tv);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            int idx = indices.get(position);
            Long qId = questions.get(idx).getId();
            boolean answered = isAnswered(qId);
            boolean flagged = flaggedIds.contains(qId);
            h.tv.setText((idx + 1) + (flagged ? " ★" : ""));
            h.tv.setBackgroundResource(R.drawable.bg_round_12);
            if (idx == currentIndex) {
                h.tv.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#3B2A78")));
                h.tv.setTextColor(Color.WHITE);
            } else if (answered) {
                h.tv.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#EFEAFB")));
                h.tv.setTextColor(Color.parseColor("#3B2A78"));
            } else {
                h.tv.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#F4F4F6")));
                h.tv.setTextColor(Color.parseColor("#18181B"));
            }
            h.tv.setOnClickListener(v -> onPick.onPick(idx));
        }

        @Override
        public int getItemCount() { return indices.size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView tv;
            VH(@NonNull TextView v) { super(v); tv = v; }
        }
    }
}
