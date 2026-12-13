package com.example.celehub.Fragment;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.CreateQuizRequest;
import com.example.celehub.Model.QuizBlueprintDto;
import com.example.celehub.Model.QuizDetailDto;
import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizQuestionDto;
import com.example.celehub.Model.QuizQuestionInput;
import com.example.celehub.Model.ReplaceQuestionsRequest;
import com.example.celehub.Model.ScoringConfig;
import com.example.celehub.Model.UpdateQuizRequest;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Tạo mới hoặc Chỉnh sửa / Gia hạn đề Quiz cho Giảng viên. */
public class CreateEditQuizFragment extends Fragment {

    private static final String ARG_COURSE_ID = "course_id";
    private static final String ARG_COURSE_NAME = "course_name";
    private static final String ARG_QUIZ_ID = "quiz_id";
    private static final String ARG_HAS_ATTEMPTS = "has_attempts";
    private static final TimeZone VN_TZ = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final String[] REVEAL_VALUES = {"AFTER_END", "AFTER_SUBMIT", "AT_TIME", "MANUAL"};
    private static final String[] REVEAL_LABELS = {
            "Sau khi đóng đề",
            "Ngay sau khi nộp bài",
            "Tại thời điểm cụ thể",
            "Giáo viên tự công bố"
    };

    private long courseId;
    private String courseName;
    private long quizId;
    private boolean isPublished;
    private boolean hasAttempts;
    private boolean answersReleased;
    private QuizFlowViewModel flowVm;

    private String quizMode = "EXAM";
    private String revealPolicy = "AFTER_END";
    private String startIso;
    private String endIso;
    private String revealAtIso;
    private boolean hasLocalEdits;
    private String draftTitle, draftDesc, draftDur, draftGrade, draftSubject, draftMcq, draftTf, draftSa;
    private boolean draftNormalize = true;
    private boolean draftShowDifficulty = false;
    private boolean draftShuffleEnabled = false;
    private boolean showDifficultyTouched = false;
    private String draftTargetNb = "", draftTargetTh = "", draftTargetVd = "", draftTargetVdc = "";

    private TextView tvExtendNotice, tvCourseName, tvStartTime, tvEndTime, tvDurationLabel;
    private TextView btnModeExam, btnModePractice, tvRevealPolicy, tvRevealAt;
    private TextView tvShowDifficultyLocked, tvActualNb, tvActualTh, tvActualVd, tvActualVdc;
    private EditText etTitle, etDescription, etDuration, etGradeLevel, etSubject;
    private EditText etMcqPoints, etTfPoints, etSaPoints;
    private EditText etTargetNb, etTargetTh, etTargetVd, etTargetVdc;
    private SwitchCompat swNormalize, swShowDifficulty, swShuffleEnabled;
    private View boxStartTime, boxEndTime, boxRevealPolicy, boxRevealAt, boxScoringConfig;
    private MaterialButton btnManageQuestions, btnPreview, btnSaveQuiz, btnPublishQuiz;

    private final List<Call<?>> activeCalls = new ArrayList<>();

    public static CreateEditQuizFragment newInstance(long courseId, @NonNull String courseName, long quizId) {
        return newInstance(courseId, courseName, quizId, false);
    }

    public static CreateEditQuizFragment newInstance(long courseId, @NonNull String courseName,
                                                     long quizId, boolean hasAttempts) {
        CreateEditQuizFragment f = new CreateEditQuizFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_COURSE_ID, courseId);
        args.putString(ARG_COURSE_NAME, courseName);
        args.putLong(ARG_QUIZ_ID, quizId);
        args.putBoolean(ARG_HAS_ATTEMPTS, hasAttempts);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_create_edit_quiz, container, false);
        flowVm = new ViewModelProvider(requireActivity()).get(QuizFlowViewModel.class);

        if (getArguments() != null) {
            courseId = getArguments().getLong(ARG_COURSE_ID, 0L);
            courseName = getArguments().getString(ARG_COURSE_NAME, "");
            quizId = getArguments().getLong(ARG_QUIZ_ID, 0L);
            hasAttempts = getArguments().getBoolean(ARG_HAS_ATTEMPTS, false);
        }
        ChildHeader.bind(this, root, quizId > 0 ? "Chỉnh sửa Quiz" : "Tạo đề Quiz");

        tvExtendNotice = root.findViewById(R.id.tvExtendNotice);
        tvCourseName = root.findViewById(R.id.tvCourseName);
        tvDurationLabel = root.findViewById(R.id.tvDurationLabel);
        btnModeExam = root.findViewById(R.id.btnModeExam);
        btnModePractice = root.findViewById(R.id.btnModePractice);
        tvStartTime = root.findViewById(R.id.tvStartTime);
        tvEndTime = root.findViewById(R.id.tvEndTime);
        tvRevealPolicy = root.findViewById(R.id.tvRevealPolicy);
        tvRevealAt = root.findViewById(R.id.tvRevealAt);
        boxRevealPolicy = root.findViewById(R.id.boxRevealPolicy);
        boxRevealAt = root.findViewById(R.id.boxRevealAt);
        etTitle = root.findViewById(R.id.etTitle);
        etDescription = root.findViewById(R.id.etDescription);
        etDuration = root.findViewById(R.id.etDuration);
        etGradeLevel = root.findViewById(R.id.etGradeLevel);
        etSubject = root.findViewById(R.id.etSubject);
        etMcqPoints = root.findViewById(R.id.etMcqPoints);
        etTfPoints = root.findViewById(R.id.etTfPoints);
        etSaPoints = root.findViewById(R.id.etSaPoints);
        swNormalize = root.findViewById(R.id.swNormalize);
        swShowDifficulty = root.findViewById(R.id.swShowDifficulty);
        swShuffleEnabled = root.findViewById(R.id.swShuffleEnabled);
        tvShowDifficultyLocked = root.findViewById(R.id.tvShowDifficultyLocked);
        tvActualNb = root.findViewById(R.id.tvActualNb);
        tvActualTh = root.findViewById(R.id.tvActualTh);
        tvActualVd = root.findViewById(R.id.tvActualVd);
        tvActualVdc = root.findViewById(R.id.tvActualVdc);
        etTargetNb = root.findViewById(R.id.etTargetNb);
        etTargetTh = root.findViewById(R.id.etTargetTh);
        etTargetVd = root.findViewById(R.id.etTargetVd);
        etTargetVdc = root.findViewById(R.id.etTargetVdc);
        swShowDifficulty.setOnClickListener(v -> showDifficultyTouched = true);
        root.findViewById(R.id.btnClearBlueprint).setOnClickListener(v -> {
            if (etTargetNb != null) etTargetNb.setText("");
            if (etTargetTh != null) etTargetTh.setText("");
            if (etTargetVd != null) etTargetVd.setText("");
            if (etTargetVdc != null) etTargetVdc.setText("");
        });
        boxStartTime = root.findViewById(R.id.boxStartTime);
        boxEndTime = root.findViewById(R.id.boxEndTime);
        boxScoringConfig = root.findViewById(R.id.boxScoringConfig);
        btnManageQuestions = root.findViewById(R.id.btnManageQuestions);
        btnPreview = root.findViewById(R.id.btnPreview);
        btnSaveQuiz = root.findViewById(R.id.btnSaveQuiz);
        btnPublishQuiz = root.findViewById(R.id.btnPublishQuiz);

        tvCourseName.setText(courseName);

        boxStartTime.setOnClickListener(v -> { if (!hasAttempts) pickDateTime(0); });
        boxEndTime.setOnClickListener(v -> pickDateTime(1));
        boxStartTime.setOnLongClickListener(v -> {
            if (!hasAttempts) { startIso = null; tvStartTime.setText("Mở ngay"); }
            return true;
        });
        boxEndTime.setOnLongClickListener(v -> {
            if (hasAttempts) {
                toast("Không thể xóa giờ đóng khi đã có học viên làm bài");
                return true;
            }
            endIso = null;
            tvEndTime.setText("Không giới hạn");
            return true;
        });
        btnModeExam.setOnClickListener(v -> switchQuizMode("EXAM"));
        btnModePractice.setOnClickListener(v -> switchQuizMode("PRACTICE"));
        boxRevealPolicy.setOnClickListener(v -> pickRevealPolicy());
        boxRevealAt.setOnClickListener(v -> {
            if (!answersReleased) pickDateTime(2);
        });

        btnManageQuestions.setOnClickListener(v -> {
            captureLocalForm();
            flowVm.setActiveQuizId(quizId > 0 ? quizId : null);
            flowVm.setActiveCourseId(courseId);
            openChild(QuizQuestionListFragment.newInstance(quizId));
        });
        btnPreview.setOnClickListener(v -> {
            if (quizId <= 0) {
                toast("Hãy lưu bản nháp trước khi xem trước");
                return;
            }
            openChild(QuizPreviewFragment.newInstance(quizId));
        });
        btnSaveQuiz.setOnClickListener(v -> save(false));
        btnPublishQuiz.setOnClickListener(v -> save(true));

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        flowVm.setActiveCourseId(courseId);
        loadCourseCurriculumIfNeeded();
        if (hasLocalEdits) {
            restoreLocalForm();
            return;
        }
        if (quizId > 0) {
            if (!quizIdMatchesVm()) {
                flowVm.setActiveQuizId(quizId);
                loadExistingQuiz();
            } else {
                refreshUiFromVm();
            }
        } else {
            if (flowVm.getActiveQuizId() != null) {
                flowVm.setActiveQuizId(null);
                flowVm.setActiveQuiz(null);
                flowVm.setQuestions(new ArrayList<>());
            }
            refreshUiFromVm();
        }
    }

    private void captureLocalForm() {
        hasLocalEdits = true;
        draftTitle = etTitle.getText().toString();
        draftDesc = etDescription.getText().toString();
        draftDur = etDuration.getText().toString();
        draftGrade = etGradeLevel.getText().toString();
        draftSubject = etSubject.getText().toString();
        draftMcq = etMcqPoints.getText().toString();
        draftTf = etTfPoints.getText().toString();
        draftSa = etSaPoints.getText().toString();
        draftNormalize = swNormalize.isChecked();
        draftShowDifficulty = swShowDifficulty.isChecked();
        draftShuffleEnabled = swShuffleEnabled != null && swShuffleEnabled.isChecked();
        draftTargetNb = etTargetNb.getText().toString();
        draftTargetTh = etTargetTh.getText().toString();
        draftTargetVd = etTargetVd.getText().toString();
        draftTargetVdc = etTargetVdc.getText().toString();
    }

    private void restoreLocalForm() {
        refreshUiFromVm();
        etTitle.setText(draftTitle != null ? draftTitle : "");
        etDescription.setText(draftDesc != null ? draftDesc : "");
        etDuration.setText(draftDur != null ? draftDur : "45");
        etGradeLevel.setText(draftGrade != null ? draftGrade : "");
        etSubject.setText(draftSubject != null ? draftSubject : "");
        etMcqPoints.setText(draftMcq != null ? draftMcq : "0.25");
        etTfPoints.setText(draftTf != null ? draftTf : "1.0");
        etSaPoints.setText(draftSa != null ? draftSa : "0.5");
        swNormalize.setChecked(draftNormalize);
        swShowDifficulty.setChecked(draftShowDifficulty);
        if (swShuffleEnabled != null) swShuffleEnabled.setChecked(draftShuffleEnabled);
        etTargetNb.setText(draftTargetNb != null ? draftTargetNb : "");
        etTargetTh.setText(draftTargetTh != null ? draftTargetTh : "");
        etTargetVd.setText(draftTargetVd != null ? draftTargetVd : "");
        etTargetVdc.setText(draftTargetVdc != null ? draftTargetVdc : "");
        tvStartTime.setText(startIso != null ? HomeFormat.dateTime(startIso) : "Mở ngay");
        tvEndTime.setText(endIso != null ? HomeFormat.dateTime(endIso) : "Không giới hạn");
        styleModeAndRevealUi();
        refreshActualDifficultyCounts();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (btnManageQuestions != null) {
            btnManageQuestions.setText("Quản lý câu hỏi (" + flowVm.getQuestions().size() + " câu)");
        }
        refreshActualDifficultyCounts();
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) c.cancel();
        activeCalls.clear();
        tvExtendNotice = null;
        tvCourseName = null;
        tvDurationLabel = null;
        btnModeExam = null;
        btnModePractice = null;
        tvStartTime = null;
        tvEndTime = null;
        tvRevealPolicy = null;
        tvRevealAt = null;
        boxRevealPolicy = null;
        boxRevealAt = null;
        etTitle = null;
        etDescription = null;
        etDuration = null;
        etGradeLevel = null;
        etSubject = null;
        etMcqPoints = null;
        etTfPoints = null;
        etSaPoints = null;
        swNormalize = null;
        swShowDifficulty = null;
        swShuffleEnabled = null;
        tvShowDifficultyLocked = null;
        tvActualNb = null;
        tvActualTh = null;
        tvActualVd = null;
        tvActualVdc = null;
        etTargetNb = null;
        etTargetTh = null;
        etTargetVd = null;
        etTargetVdc = null;
        boxStartTime = null;
        boxEndTime = null;
        boxScoringConfig = null;
        btnManageQuestions = null;
        btnPreview = null;
        btnSaveQuiz = null;
        btnPublishQuiz = null;
        super.onDestroyView();
    }

    private boolean quizIdMatchesVm() {
        return flowVm.getActiveQuizId() != null && flowVm.getActiveQuizId() == quizId
                && flowVm.getActiveQuiz() != null;
    }

    private void loadExistingQuiz() {
        Call<ApiResponse<QuizDetailDto>> call = ApiClient.get(requireContext()).previewQuiz(quizId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<QuizDetailDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDetailDto>> call,
                                   @NonNull Response<ApiResponse<QuizDetailDto>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    QuizDetailDto detail = res.body().getData();
                    flowVm.setActiveQuiz(detail.getQuiz());
                    List<QuizQuestionInput> inputs = new ArrayList<>();
                    if (detail.getQuestions() != null) {
                        for (QuizQuestionDto q : detail.getQuestions()) {
                            inputs.add(QuizQuestionInput.fromDto(q));
                        }
                    }
                    flowVm.setQuestions(inputs);
                    refreshUiFromVm();
                } else {
                    toast(ApiErrors.messageOf(res, "Không tải được chi tiết quiz"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDetailDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (!call.isCanceled() && isAdded()) toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void refreshUiFromVm() {
        QuizDto q = flowVm.getActiveQuiz();
        if (q != null) {
            isPublished = q.isPublished();
            answersReleased = q.isAnswersReleased();
            quizMode = q.getMode() != null ? q.getMode() : "EXAM";
            revealPolicy = q.getRevealPolicy() != null ? q.getRevealPolicy()
                    : ("PRACTICE".equals(quizMode) ? "AFTER_SUBMIT" : "AFTER_END");
            revealAtIso = q.getRevealAt();
            if (q.getCourseName() != null && !q.getCourseName().isEmpty()) {
                tvCourseName.setText(q.getCourseName());
            }
            etTitle.setText(q.getTitle() != null ? q.getTitle() : "");
            etDescription.setText(q.getDescription() != null ? q.getDescription() : "");
            etDuration.setText(q.getDurationMinutes() != null ? String.valueOf(q.getDurationMinutes()) : "");
            etGradeLevel.setText(q.getGradeLevel() != null ? q.getGradeLevel() : "");
            etSubject.setText(q.getSubject() != null ? q.getSubject() : "");
            startIso = q.getStartTime();
            endIso = q.getEndTime();
            tvStartTime.setText(startIso != null ? HomeFormat.dateTime(startIso) : "Mở ngay");
            tvEndTime.setText(endIso != null ? HomeFormat.dateTime(endIso) : "Không giới hạn");

            ScoringConfig sc = q.getScoringConfig() != null ? q.getScoringConfig() : ScoringConfig.defaults();
            etMcqPoints.setText(String.valueOf(sc.getMcqPoints()));
            etTfPoints.setText(String.valueOf(sc.getTrueFalsePoints()));
            etSaPoints.setText(String.valueOf(sc.getShortAnswerPoints()));
            swNormalize.setChecked(sc.isNormalizeToTen());
            swShowDifficulty.setChecked(q.isShowDifficultyToStudents());
            if (swShuffleEnabled != null) swShuffleEnabled.setChecked(q.isShuffleEnabled());
            QuizBlueprintDto bp = q.getBlueprint();
            if (bp != null) {
                etTargetNb.setText(bp.getCount("NB") > 0 ? String.valueOf(bp.getCount("NB")) : "");
                etTargetTh.setText(bp.getCount("TH") > 0 ? String.valueOf(bp.getCount("TH")) : "");
                etTargetVd.setText(bp.getCount("VD") > 0 ? String.valueOf(bp.getCount("VD")) : "");
                etTargetVdc.setText(bp.getCount("VDC") > 0 ? String.valueOf(bp.getCount("VDC")) : "");
            } else {
                etTargetNb.setText("");
                etTargetTh.setText("");
                etTargetVd.setText("");
                etTargetVdc.setText("");
            }
        } else {
            isPublished = false;
            answersReleased = false;
            swShowDifficulty.setChecked("PRACTICE".equals(quizMode));
        }

        boolean lockCore = hasAttempts;
        boolean lockShowDiff = lockCore && !"PRACTICE".equals(quizMode);
        swShowDifficulty.setEnabled(!lockShowDiff);
        tvShowDifficultyLocked.setVisibility(lockShowDiff ? View.VISIBLE : View.GONE);
        if (swShuffleEnabled != null) swShuffleEnabled.setEnabled(!lockCore);
        etTargetNb.setEnabled(!lockCore);
        etTargetTh.setEnabled(!lockCore);
        etTargetVd.setEnabled(!lockCore);
        etTargetVdc.setEnabled(!lockCore);
        btnManageQuestions.setText("Quản lý câu hỏi (" + flowVm.getQuestions().size() + " câu)");
        btnManageQuestions.setVisibility(lockCore ? View.GONE : View.VISIBLE);
        tvExtendNotice.setVisibility(lockCore ? View.VISIBLE : View.GONE);
        btnPublishQuiz.setVisibility(isPublished ? View.GONE : View.VISIBLE);
        btnSaveQuiz.setText(lockCore
                ? "Lưu gia hạn / mô tả"
                : (isPublished ? "Lưu thay đổi" : (quizId > 0 ? "Cập nhật bản nháp" : "Lưu bản nháp")));

        etTitle.setEnabled(!lockCore);
        etDuration.setEnabled(!lockCore);
        etGradeLevel.setEnabled(true);
        etSubject.setEnabled(true);
        etMcqPoints.setEnabled(!lockCore);
        etTfPoints.setEnabled(!lockCore);
        etSaPoints.setEnabled(!lockCore);
        swNormalize.setEnabled(!lockCore);
        styleModeAndRevealUi();
        refreshActualDifficultyCounts();
    }

    private void switchQuizMode(String nextMode) {
        if (hasAttempts) {
            toast("Không thể đổi chế độ đề khi đã có học viên làm bài");
            return;
        }
        if (nextMode.equals(quizMode)) return;
        quizMode = nextMode;
        if ("PRACTICE".equals(quizMode) && "AFTER_END".equals(revealPolicy) && !answersReleased) {
            revealPolicy = "AFTER_SUBMIT";
        }
        if (quizId <= 0 && !showDifficultyTouched && swShowDifficulty != null) {
            swShowDifficulty.setChecked("PRACTICE".equals(quizMode));
        }
        styleModeAndRevealUi();
    }

    private void pickRevealPolicy() {
        if (answersReleased) {
            toast("Đáp án đã được công bố cho học viên");
            return;
        }
        int checked = 0;
        for (int i = 0; i < REVEAL_VALUES.length; i++) {
            if (REVEAL_VALUES[i].equals(revealPolicy)) { checked = i; break; }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chính sách mở đáp án")
                .setSingleChoiceItems(REVEAL_LABELS, checked, (dialog, which) -> {
                    revealPolicy = REVEAL_VALUES[which];
                    dialog.dismiss();
                    styleModeAndRevealUi();
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private void styleModeAndRevealUi() {
        if (btnModeExam == null || btnModePractice == null) return;
        boolean practice = "PRACTICE".equals(quizMode);
        styleModePill(btnModeExam, !practice);
        styleModePill(btnModePractice, practice);
        if (tvDurationLabel != null) {
            tvDurationLabel.setText(practice ? "Thời lượng (phút, tùy chọn)" : "Thời lượng (phút) *");
        }
        if (tvRevealPolicy != null) {
            String lbl = REVEAL_LABELS[0];
            for (int i = 0; i < REVEAL_VALUES.length; i++) {
                if (REVEAL_VALUES[i].equals(revealPolicy)) { lbl = REVEAL_LABELS[i]; break; }
            }
            tvRevealPolicy.setText(answersReleased ? lbl + " (Đã công bố)" : lbl + " ▾");
        }
        if (boxRevealAt != null && tvRevealAt != null) {
            boxRevealAt.setVisibility("AT_TIME".equals(revealPolicy) ? View.VISIBLE : View.GONE);
            tvRevealAt.setText(revealAtIso != null ? HomeFormat.dateTime(revealAtIso) : "Chưa chọn ngày giờ");
        }
    }

    private void styleModePill(TextView pill, boolean active) {
        if (active) {
            pill.setBackgroundResource(R.drawable.bg_round_12);
            pill.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
            pill.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        } else {
            pill.setBackground(null);
            pill.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
        }
        pill.setAlpha(hasAttempts ? 0.6f : 1.0f);
    }

    /** target: 0 = start, 1 = end, 2 = revealAt */
    private void pickDateTime(int target) {
        Calendar cal = Calendar.getInstance(VN_TZ);
        String currentIso = target == 0 ? startIso : (target == 1 ? endIso : revealAtIso);
        Date parsed = HomeFormat.parse(currentIso);
        if (parsed != null) cal.setTime(parsed);

        new DatePickerDialog(requireContext(), (dp, y, m, d) -> {
            cal.set(y, m, d);
            new TimePickerDialog(requireContext(), (tp, h, min) -> {
                cal.set(Calendar.HOUR_OF_DAY, h);
                cal.set(Calendar.MINUTE, min);
                cal.set(Calendar.SECOND, 0);
                SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
                isoFmt.setTimeZone(VN_TZ);
                String iso = isoFmt.format(cal.getTime());
                if (target == 0) {
                    startIso = iso;
                    tvStartTime.setText(HomeFormat.dateTime(iso));
                } else if (target == 1) {
                    endIso = iso;
                    tvEndTime.setText(HomeFormat.dateTime(iso));
                } else {
                    revealAtIso = iso;
                    tvRevealAt.setText(HomeFormat.dateTime(iso));
                }
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void save(boolean publishAfter) {
        String desc = etDescription.getText().toString().trim();
        String grade = etGradeLevel.getText().toString().trim();
        String subj = etSubject.getText().toString().trim();
        if (!answersReleased && "AT_TIME".equals(revealPolicy) && revealAtIso == null) {
            toast("Vui lòng chọn thời điểm mở đáp án");
            return;
        }
        String finalRevealAt = "AT_TIME".equals(revealPolicy) ? revealAtIso : null;

        if (hasAttempts) {
            // Đã có học viên làm bài: dùng endpoint cập nhật hạn nộp riêng để không vướng 409 nếu có thay đổi hạn nộp,
            // sau đó cập nhật mô tả/khối/môn/chính sách (nếu chưa công bố)
            UpdateQuizRequest req = new UpdateQuizRequest(
                    null, desc.isEmpty() ? null : desc, null, null, endIso, null,
                    grade.isEmpty() ? null : grade, subj.isEmpty() ? null : subj,
                    null, answersReleased ? null : revealPolicy, answersReleased ? null : finalRevealAt);
            if ("PRACTICE".equals(quizMode) && swShowDifficulty != null) {
                req.setShowDifficultyToStudents(swShowDifficulty.isChecked());
            }
            btnSaveQuiz.setEnabled(false);
            Call<ApiResponse<QuizDto>> call = ApiClient.get(requireContext()).updateQuiz(quizId, req);
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<QuizDto>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                    activeCalls.remove(call);
                    if (!isAdded() || getView() == null) return;
                    if (!res.isSuccessful()) {
                        btnSaveQuiz.setEnabled(true);
                        toast(ApiErrors.messageOf(res, "Không cập nhật được"));
                        return;
                    }
                    Call<ApiResponse<QuizDto>> dlCall = ApiClient.get(requireContext())
                            .updateQuizDeadline(quizId, new com.example.celehub.Model.UpdateQuizDeadlineRequest(endIso));
                    activeCalls.add(dlCall);
                    dlCall.enqueue(new Callback<ApiResponse<QuizDto>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<QuizDto>> c2, @NonNull Response<ApiResponse<QuizDto>> r2) {
                            activeCalls.remove(c2);
                            if (!isAdded() || getView() == null) return;
                            btnSaveQuiz.setEnabled(true);
                            if (r2.isSuccessful()) {
                                flowVm.markRefreshQuizList();
                                toast("Đã cập nhật hạn nộp & mô tả");
                                if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
                            } else {
                                toast(ApiErrors.messageOf(r2, "Không cập nhật được hạn nộp"));
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<QuizDto>> c2, @NonNull Throwable t) {
                            activeCalls.remove(c2);
                            if (c2.isCanceled() || !isAdded() || getView() == null) return;
                            btnSaveQuiz.setEnabled(true);
                            toast(ApiErrors.NETWORK_ERROR);
                        }
                    });
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                    activeCalls.remove(call);
                    if (call.isCanceled() || !isAdded() || getView() == null) return;
                    btnSaveQuiz.setEnabled(true);
                    toast(ApiErrors.NETWORK_ERROR);
                }
            });
            return;
        }

        String title = etTitle.getText().toString().trim();
        if (title.isEmpty()) {
            toast("Vui lòng nhập tên đề kiểm tra");
            return;
        }
        String durRaw = etDuration.getText().toString().trim();
        Integer dur = null;
        if ("PRACTICE".equals(quizMode)) {
            if (!durRaw.isEmpty()) {
                try {
                    dur = Integer.parseInt(durRaw);
                } catch (Exception e) {
                    toast("Thời lượng làm bài không hợp lệ");
                    return;
                }
                if (dur < 1 || dur > 600) {
                    toast("Thời lượng từ 1 đến 600 phút");
                    return;
                }
            }
        } else {
            try {
                dur = Integer.parseInt(durRaw);
            } catch (Exception e) {
                toast("Thời lượng làm bài không hợp lệ");
                return;
            }
            if (dur < 1 || dur > 600) {
                toast("Thời lượng từ 1 đến 600 phút");
                return;
            }
        }
        if (publishAfter && flowVm.getQuestions().isEmpty()) {
            toast("Đề phải có ít nhất 1 câu hỏi trước khi xuất bản");
            return;
        }
        if (quizId > 0 && isPublished && flowVm.getQuestions().isEmpty()) {
            toast("Quiz đã xuất bản phải có ít nhất 1 câu hỏi");
            return;
        }

        ScoringConfig sc = new ScoringConfig(
                parsePositive(etMcqPoints.getText().toString(), 0.25),
                parsePositive(etTfPoints.getText().toString(), 1.0),
                parsePositive(etSaPoints.getText().toString(), 0.5),
                Arrays.asList(0.1, 0.25, 0.5, 1.0),
                swNormalize.isChecked());

        setButtonsEnabled(false);
        if (quizId <= 0) {
            CreateQuizRequest req = new CreateQuizRequest(
                    title, desc.isEmpty() ? null : desc, dur, startIso, endIso, sc,
                    grade.isEmpty() ? null : grade, subj.isEmpty() ? null : subj,
                    flowVm.getQuestions(), quizMode, revealPolicy, finalRevealAt);
            req.setShowDifficultyToStudents(swShowDifficulty != null && swShowDifficulty.isChecked());
            req.setBlueprint(buildBlueprintFromInputs());
            req.setShuffleEnabled(swShuffleEnabled != null && swShuffleEnabled.isChecked());
            Call<ApiResponse<QuizDto>> call = ApiClient.get(requireContext()).createQuiz(courseId, req);
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<QuizDto>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                    activeCalls.remove(call);
                    if (!isAdded() || getView() == null) return;
                    if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                        QuizDto saved = res.body().getData();
                        quizId = saved.getId() != null ? saved.getId() : 0L;
                        flowVm.setActiveQuizId(quizId);
                        flowVm.setActiveQuiz(saved);
                        flowVm.markRefreshQuizList();
                        if (publishAfter && quizId > 0) {
                            publishNow();
                        } else {
                            setButtonsEnabled(true);
                            toast("Đã lưu bản nháp");
                            refreshUiFromVm();
                        }
                    } else {
                        setButtonsEnabled(true);
                        toast(ApiErrors.messageOf(res, "Không tạo được quiz"));
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                    activeCalls.remove(call);
                    if (call.isCanceled() || !isAdded() || getView() == null) return;
                    setButtonsEnabled(true);
                    toast(ApiErrors.NETWORK_ERROR);
                }
            });
        } else {
            UpdateQuizRequest req = new UpdateQuizRequest(
                    title, desc.isEmpty() ? null : desc, dur, startIso, endIso, sc,
                    grade.isEmpty() ? null : grade, subj.isEmpty() ? null : subj,
                    quizMode, revealPolicy, finalRevealAt);
            req.setShowDifficultyToStudents(swShowDifficulty != null && swShowDifficulty.isChecked());
            req.setBlueprint(buildBlueprintFromInputs());
            req.setShuffleEnabled(swShuffleEnabled != null && swShuffleEnabled.isChecked());
            Call<ApiResponse<QuizDto>> call = ApiClient.get(requireContext()).updateQuiz(quizId, req);
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<QuizDto>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                    activeCalls.remove(call);
                    if (!isAdded() || getView() == null) return;
                    if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                        flowVm.setActiveQuiz(res.body().getData());
                        flowVm.markRefreshQuizList();
                        syncQuestionsThenFinish(publishAfter);
                    } else {
                        setButtonsEnabled(true);
                        toast(ApiErrors.messageOf(res, "Không cập nhật được quiz"));
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                    activeCalls.remove(call);
                    if (call.isCanceled() || !isAdded() || getView() == null) return;
                    setButtonsEnabled(true);
                    toast(ApiErrors.NETWORK_ERROR);
                }
            });
        }
    }

    private void syncQuestionsThenFinish(boolean publishAfter) {
        Call<ApiResponse<QuizDetailDto>> qCall = ApiClient.get(requireContext())
                .replaceQuizQuestions(quizId, new ReplaceQuestionsRequest(flowVm.getQuestions()));
        activeCalls.add(qCall);
        qCall.enqueue(new Callback<ApiResponse<QuizDetailDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDetailDto>> call, @NonNull Response<ApiResponse<QuizDetailDto>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful()) {
                    hasLocalEdits = false;
                    if (publishAfter) {
                        publishNow();
                    } else {
                        setButtonsEnabled(true);
                        toast(isPublished ? "Đã cập nhật Quiz" : "Đã cập nhật bản nháp");
                        refreshUiFromVm();
                    }
                } else {
                    setButtonsEnabled(true);
                    toast(ApiErrors.messageOf(res, "Không đồng bộ được danh sách câu hỏi"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDetailDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                setButtonsEnabled(true);
                toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void publishNow() {
        Call<ApiResponse<QuizDto>> call = ApiClient.get(requireContext()).publishQuiz(quizId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<QuizDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                setButtonsEnabled(true);
                if (res.isSuccessful()) {
                    flowVm.markRefreshQuizList();
                    toast("Đã xuất bản Quiz cho học viên");
                    if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
                } else {
                    toast(ApiErrors.messageOf(res, "Không xuất bản được"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                setButtonsEnabled(true);
                toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        if (btnSaveQuiz != null) btnSaveQuiz.setEnabled(enabled);
        if (btnPublishQuiz != null) btnPublishQuiz.setEnabled(enabled);
    }

    private void loadCourseCurriculumIfNeeded() {
        if (courseId <= 0L || flowVm.getActiveCourseCurriculumRootId() != null) return;
        Call<ApiResponse<CourseItem>> call = ApiClient.get(requireContext()).getCourse(courseId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<CourseItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<CourseItem>> call, @NonNull Response<ApiResponse<CourseItem>> res) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null
                        && res.body().getData().getCurriculumRootId() != null) {
                    flowVm.setActiveCourseCurriculumRootId(res.body().getData().getCurriculumRootId());
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<CourseItem>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
            }
        });
    }

    private void refreshActualDifficultyCounts() {
        if (tvActualNb == null || flowVm == null) return;
        int nb = 0, th = 0, vd = 0, vdc = 0;
        for (QuizQuestionInput q : flowVm.getQuestions()) {
            String d = q.getDifficulty();
            if ("NB".equals(d)) nb++;
            else if ("TH".equals(d)) th++;
            else if ("VD".equals(d)) vd++;
            else if ("VDC".equals(d)) vdc++;
        }
        tvActualNb.setText("NB: " + nb);
        tvActualTh.setText("TH: " + th);
        tvActualVd.setText("VD: " + vd);
        tvActualVdc.setText("VDC: " + vdc);
    }

    @Nullable
    private QuizBlueprintDto buildBlueprintFromInputs() {
        int nb = parseNonNegInt(etTargetNb != null ? etTargetNb.getText().toString() : "");
        int th = parseNonNegInt(etTargetTh != null ? etTargetTh.getText().toString() : "");
        int vd = parseNonNegInt(etTargetVd != null ? etTargetVd.getText().toString() : "");
        int vdc = parseNonNegInt(etTargetVdc != null ? etTargetVdc.getText().toString() : "");
        if (nb == 0 && th == 0 && vd == 0 && vdc == 0) return null;
        java.util.Map<String, Integer> map = new java.util.LinkedHashMap<>();
        if (nb > 0) map.put("NB", nb);
        if (th > 0) map.put("TH", th);
        if (vd > 0) map.put("VD", vd);
        if (vdc > 0) map.put("VDC", vdc);
        return new QuizBlueprintDto(map, null);
    }

    private static int parseNonNegInt(String raw) {
        try {
            int v = Integer.parseInt(raw.trim());
            return Math.max(0, v);
        } catch (Exception e) {
            return 0;
        }
    }

    private static double parsePositive(String raw, double fallback) {
        try {
            double v = Double.parseDouble(raw.trim().replace(',', '.'));
            return v > 0 ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private void openChild(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }

    private void toast(String msg) {
        if (isAdded()) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
    }
}
