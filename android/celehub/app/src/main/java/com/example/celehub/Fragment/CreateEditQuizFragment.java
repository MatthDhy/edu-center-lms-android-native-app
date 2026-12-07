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
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.CreateQuizRequest;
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

    private long courseId;
    private String courseName;
    private long quizId;
    private boolean isPublished;
    private boolean hasAttempts;
    private QuizFlowViewModel flowVm;

    private String startIso;
    private String endIso;
    private boolean hasLocalEdits;
    private String draftTitle, draftDesc, draftDur, draftGrade, draftSubject, draftMcq, draftTf, draftSa;
    private boolean draftNormalize = true;

    private TextView tvExtendNotice, tvCourseName, tvStartTime, tvEndTime;
    private EditText etTitle, etDescription, etDuration, etGradeLevel, etSubject;
    private EditText etMcqPoints, etTfPoints, etSaPoints;
    private SwitchCompat swNormalize;
    private View boxStartTime, boxEndTime, boxScoringConfig;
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
        tvStartTime = root.findViewById(R.id.tvStartTime);
        tvEndTime = root.findViewById(R.id.tvEndTime);
        etTitle = root.findViewById(R.id.etTitle);
        etDescription = root.findViewById(R.id.etDescription);
        etDuration = root.findViewById(R.id.etDuration);
        etGradeLevel = root.findViewById(R.id.etGradeLevel);
        etSubject = root.findViewById(R.id.etSubject);
        etMcqPoints = root.findViewById(R.id.etMcqPoints);
        etTfPoints = root.findViewById(R.id.etTfPoints);
        etSaPoints = root.findViewById(R.id.etSaPoints);
        swNormalize = root.findViewById(R.id.swNormalize);
        boxStartTime = root.findViewById(R.id.boxStartTime);
        boxEndTime = root.findViewById(R.id.boxEndTime);
        boxScoringConfig = root.findViewById(R.id.boxScoringConfig);
        btnManageQuestions = root.findViewById(R.id.btnManageQuestions);
        btnPreview = root.findViewById(R.id.btnPreview);
        btnSaveQuiz = root.findViewById(R.id.btnSaveQuiz);
        btnPublishQuiz = root.findViewById(R.id.btnPublishQuiz);

        tvCourseName.setText(courseName);

        boxStartTime.setOnClickListener(v -> { if (!hasAttempts) pickDateTime(true); });
        boxEndTime.setOnClickListener(v -> pickDateTime(false));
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
        tvStartTime.setText(startIso != null ? HomeFormat.dateTime(startIso) : "Mở ngay");
        tvEndTime.setText(endIso != null ? HomeFormat.dateTime(endIso) : "Không giới hạn");
    }

    @Override
    public void onResume() {
        super.onResume();
        if (btnManageQuestions != null) {
            btnManageQuestions.setText("Quản lý câu hỏi (" + flowVm.getQuestions().size() + " câu)");
        }
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) c.cancel();
        activeCalls.clear();
        tvExtendNotice = null;
        tvCourseName = null;
        tvStartTime = null;
        tvEndTime = null;
        etTitle = null;
        etDescription = null;
        etDuration = null;
        etGradeLevel = null;
        etSubject = null;
        etMcqPoints = null;
        etTfPoints = null;
        etSaPoints = null;
        swNormalize = null;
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
            if (q.getCourseName() != null && !q.getCourseName().isEmpty()) {
                tvCourseName.setText(q.getCourseName());
            }
            etTitle.setText(q.getTitle() != null ? q.getTitle() : "");
            etDescription.setText(q.getDescription() != null ? q.getDescription() : "");
            etDuration.setText(q.getDurationMinutes() != null ? String.valueOf(q.getDurationMinutes()) : "45");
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
        } else {
            isPublished = false;
        }

        boolean lockCore = hasAttempts;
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
    }

    private void pickDateTime(boolean isStart) {
        Calendar cal = Calendar.getInstance(VN_TZ);
        Date parsed = HomeFormat.parse(isStart ? startIso : endIso);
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
                if (isStart) {
                    startIso = iso;
                    tvStartTime.setText(HomeFormat.dateTime(iso));
                } else {
                    endIso = iso;
                    tvEndTime.setText(HomeFormat.dateTime(iso));
                }
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void save(boolean publishAfter) {
        String desc = etDescription.getText().toString().trim();
        String grade = etGradeLevel.getText().toString().trim();
        String subj = etSubject.getText().toString().trim();
        if (hasAttempts) {
            if (endIso != null) {
                Date endDate = HomeFormat.parse(endIso);
                if (endDate != null && !endDate.after(new Date())) {
                    toast("Thời gian đóng phải ở tương lai");
                    return;
                }
            }
            // Đã có học viên làm bài: truyền null cho 4 trường lõi (title/duration/startTime/scoringConfig), giữ endTime/description/gradeLevel/subject
            UpdateQuizRequest req = new UpdateQuizRequest(
                    null, desc.isEmpty() ? null : desc, null, null, endIso, null,
                    grade.isEmpty() ? null : grade, subj.isEmpty() ? null : subj);
            btnSaveQuiz.setEnabled(false);
            Call<ApiResponse<QuizDto>> call = ApiClient.get(requireContext()).updateQuiz(quizId, req);
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<QuizDto>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                    activeCalls.remove(call);
                    if (!isAdded() || getView() == null) return;
                    btnSaveQuiz.setEnabled(true);
                    if (res.isSuccessful()) {
                        flowVm.markRefreshQuizList();
                        toast("Đã cập nhật gia hạn & mô tả");
                        if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
                    } else {
                        toast(ApiErrors.messageOf(res, "Không cập nhật được"));
                    }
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
        int dur;
        try {
            dur = Integer.parseInt(etDuration.getText().toString().trim());
        } catch (Exception e) {
            toast("Thời lượng làm bài không hợp lệ");
            return;
        }
        if (dur < 1 || dur > 600) {
            toast("Thời lượng từ 1 đến 600 phút");
            return;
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
                    flowVm.getQuestions());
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
                    grade.isEmpty() ? null : grade, subj.isEmpty() ? null : subj);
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
