package com.example.celehub.Fragment;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.QuizOptionInput;
import com.example.celehub.Model.QuizQuestionInput;
import com.example.celehub.Model.UploadedImageDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.button.MaterialButton;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Soạn 1 câu hỏi (Trắc nghiệm / Đúng-Sai / Trả lời ngắn) + chèn công thức & ảnh. */
public class QuizQuestionEditorFragment extends Fragment {

    private static final String ARG_QUIZ_ID = "quiz_id";
    private static final String ARG_INDEX = "question_index";
    private static final String ARG_TYPE = "question_type";

    private static final String TOPIC_PICKER_KEY = "quiz_question_editor_topic";

    private long quizId;
    private int editIndex;
    private String type;
    private QuizFlowViewModel flowVm;

    private String imageUrl;
    private Integer imageWidth;
    private Integer imageHeight;
    @Nullable private String selectedDifficulty;
    @Nullable private Long selectedTopicId;
    @Nullable private String selectedTopicName;
    private int mcqCorrectIdx = 0;
    private final boolean[] tfCorrect = new boolean[]{true, false, true, false};

    private EditText etContent, etShortCorrect, etPoints, etExplanation, etKnowledgeNote;
    private TextView tvQuestionTopicValue;
    private TextView chipDiffNone, chipDiffNb, chipDiffTh, chipDiffVd, chipDiffVdc;
    private final EditText[] optInputs = new EditText[4];
    private final RadioButton[] mcqRadios = new RadioButton[4];
    private final MaterialButton[] tfTrueBtns = new MaterialButton[4];
    private final MaterialButton[] tfFalseBtns = new MaterialButton[4];
    private View boxQuestionImage;
    private ImageView ivQuestionImage;
    private Call<ApiResponse<UploadedImageDto>> uploadCall;
    private Call<ApiResponse<CourseItem>> courseCall;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && isAdded()) uploadQuestionImage(uri);
            });

    public static QuizQuestionEditorFragment newInstance(long quizId, int editIndex, @NonNull String type) {
        QuizQuestionEditorFragment f = new QuizQuestionEditorFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_QUIZ_ID, quizId);
        args.putInt(ARG_INDEX, editIndex);
        args.putString(ARG_TYPE, type);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_quiz_question_editor, container, false);
        flowVm = new ViewModelProvider(requireActivity()).get(QuizFlowViewModel.class);

        if (getArguments() != null) {
            quizId = getArguments().getLong(ARG_QUIZ_ID, 0L);
            editIndex = getArguments().getInt(ARG_INDEX, -1);
            type = getArguments().getString(ARG_TYPE, "MCQ");
        }
        ChildHeader.bind(this, root, editIndex >= 0 ? "Sửa câu hỏi" : "Thêm câu hỏi");

        TextView tvTypeBadge = root.findViewById(R.id.tvTypeBadge);
        etContent = root.findViewById(R.id.etContent);
        etShortCorrect = root.findViewById(R.id.etShortCorrect);
        etPoints = root.findViewById(R.id.etPoints);
        etExplanation = root.findViewById(R.id.etExplanation);
        etKnowledgeNote = root.findViewById(R.id.etKnowledgeNote);
        tvQuestionTopicValue = root.findViewById(R.id.tvQuestionTopicValue);
        chipDiffNone = root.findViewById(R.id.chipDiffNone);
        chipDiffNb = root.findViewById(R.id.chipDiffNb);
        chipDiffTh = root.findViewById(R.id.chipDiffTh);
        chipDiffVd = root.findViewById(R.id.chipDiffVd);
        chipDiffVdc = root.findViewById(R.id.chipDiffVdc);
        boxQuestionImage = root.findViewById(R.id.boxQuestionImage);
        ivQuestionImage = root.findViewById(R.id.ivQuestionImage);

        chipDiffNone.setOnClickListener(v -> { selectedDifficulty = null; refreshDifficultyChips(); });
        chipDiffNb.setOnClickListener(v -> { selectedDifficulty = "NB"; refreshDifficultyChips(); });
        chipDiffTh.setOnClickListener(v -> { selectedDifficulty = "TH"; refreshDifficultyChips(); });
        chipDiffVd.setOnClickListener(v -> { selectedDifficulty = "VD"; refreshDifficultyChips(); });
        chipDiffVdc.setOnClickListener(v -> { selectedDifficulty = "VDC"; refreshDifficultyChips(); });

        getParentFragmentManager().setFragmentResultListener(TOPIC_PICKER_KEY, getViewLifecycleOwner(), (k, bundle) -> {
            long tid = bundle.getLong(TopicPickerBottomSheet.RESULT_TOPIC_ID, -1L);
            selectedTopicId = tid > 0L ? tid : null;
            selectedTopicName = bundle.getString(TopicPickerBottomSheet.RESULT_TOPIC_LABEL);
            refreshTopicLabel();
        });
        root.findViewById(R.id.boxQuestionTopic).setOnClickListener(v -> openTopicPicker());

        if ("TRUE_FALSE".equals(type)) {
            StatusChip.apply(tvTypeBadge, "Đúng / Sai (4 ý)", StatusChip.Variant.WARNING);
            etPoints.setText("1.0");
        } else if ("SHORT_ANSWER".equals(type)) {
            StatusChip.apply(tvTypeBadge, "Trả lời ngắn", StatusChip.Variant.PRIMARY);
            etPoints.setText("0.5");
        } else {
            StatusChip.apply(tvTypeBadge, "Trắc nghiệm (A/B/C/D)", StatusChip.Variant.SUCCESS);
            etPoints.setText("0.25");
        }

        LinearLayout llMcq = root.findViewById(R.id.llMcqEditor);
        LinearLayout llTf = root.findViewById(R.id.llTfEditor);
        LinearLayout llSa = root.findViewById(R.id.llSaEditor);

        llMcq.setVisibility("MCQ".equals(type) ? View.VISIBLE : View.GONE);
        llTf.setVisibility("TRUE_FALSE".equals(type) ? View.VISIBLE : View.GONE);
        llSa.setVisibility("SHORT_ANSWER".equals(type) ? View.VISIBLE : View.GONE);

        if ("MCQ".equals(type)) buildMcqRows(llMcq);
        else if ("TRUE_FALSE".equals(type)) buildTfRows(llTf);

        prefillIfEditing();
        refreshDifficultyChips();
        refreshTopicLabel();
        ensureCourseCurriculumLoaded();

        root.findViewById(R.id.btnInsertFormula).setOnClickListener(v -> {
            int pos = Math.max(0, etContent.getSelectionStart());
            etContent.getText().insert(pos, "$\\frac{a}{b}$");
        });
        root.findViewById(R.id.btnPickQuestionImage).setOnClickListener(v -> {
            if (quizId <= 0) {
                Toast.makeText(requireContext(), "Hãy lưu bản nháp đề trước khi tải ảnh lên", Toast.LENGTH_SHORT).show();
                return;
            }
            pickImageLauncher.launch("image/*");
        });
        root.findViewById(R.id.btnRemoveImage).setOnClickListener(v -> {
            imageUrl = null;
            imageWidth = null;
            imageHeight = null;
            boxQuestionImage.setVisibility(View.GONE);
        });
        root.findViewById(R.id.btnCancel).setOnClickListener(v -> {
            if (isAdded() && !getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
        });
        root.findViewById(R.id.btnSaveQuestion).setOnClickListener(v -> saveQuestion());

        return root;
    }

    @Override
    public void onDestroyView() {
        if (uploadCall != null) uploadCall.cancel();
        uploadCall = null;
        if (courseCall != null) courseCall.cancel();
        courseCall = null;
        etContent = null;
        etShortCorrect = null;
        etPoints = null;
        etExplanation = null;
        etKnowledgeNote = null;
        tvQuestionTopicValue = null;
        chipDiffNone = null;
        chipDiffNb = null;
        chipDiffTh = null;
        chipDiffVd = null;
        chipDiffVdc = null;
        boxQuestionImage = null;
        ivQuestionImage = null;
        for (int i = 0; i < 4; i++) {
            optInputs[i] = null;
            mcqRadios[i] = null;
            tfTrueBtns[i] = null;
            tfFalseBtns[i] = null;
        }
        super.onDestroyView();
    }

    private void buildMcqRows(LinearLayout container) {
        String[] letters = {"A", "B", "C", "D"};
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(8 * density);
            row.setLayoutParams(lp);

            RadioButton rb = new RadioButton(requireContext());
            rb.setText(letters[i]);
            rb.setChecked(i == mcqCorrectIdx);
            rb.setOnClickListener(v -> {
                mcqCorrectIdx = idx;
                for (int k = 0; k < 4; k++) mcqRadios[k].setChecked(k == idx);
            });
            mcqRadios[i] = rb;
            row.addView(rb);

            EditText et = new EditText(requireContext());
            et.setHint("Đáp án " + letters[i]);
            et.setBackgroundResource(R.drawable.bg_round_12);
            et.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFF4F4F6));
            int pad = Math.round(10 * density);
            et.setPadding(pad, pad, pad, pad);
            et.setTextSize(14f);
            LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            etLp.setMarginStart(Math.round(6 * density));
            row.addView(et, etLp);
            optInputs[i] = et;

            container.addView(row);
        }
    }

    private void buildTfRows(LinearLayout container) {
        String[] letters = {"a", "b", "c", "d"};
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(8 * density);
            row.setLayoutParams(lp);

            EditText et = new EditText(requireContext());
            et.setHint("Ý " + letters[i] + ")");
            et.setBackgroundResource(R.drawable.bg_round_12);
            et.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFF4F4F6));
            int pad = Math.round(10 * density);
            et.setPadding(pad, pad, pad, pad);
            et.setTextSize(13f);
            row.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            optInputs[i] = et;

            MaterialButton bT = new MaterialButton(requireContext());
            bT.setText("Đ");
            bT.setAllCaps(false);
            bT.setTextSize(14f);
            bT.setGravity(android.view.Gravity.CENTER);
            bT.setPadding(0, 0, 0, 0);
            bT.setInsetTop(0);
            bT.setInsetBottom(0);
            bT.setMinWidth(0);
            bT.setMinimumWidth(0);
            bT.setIconPadding(0);
            tfTrueBtns[i] = bT;

            MaterialButton bF = new MaterialButton(requireContext());
            bF.setText("S");
            bF.setAllCaps(false);
            bF.setTextSize(14f);
            bF.setGravity(android.view.Gravity.CENTER);
            bF.setPadding(0, 0, 0, 0);
            bF.setInsetTop(0);
            bF.setInsetBottom(0);
            bF.setMinWidth(0);
            bF.setMinimumWidth(0);
            bF.setIconPadding(0);
            tfFalseBtns[i] = bF;

            int btnW = Math.round(44 * density);
            int btnH = Math.round(40 * density);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(btnW, btnH);
            tLp.setMarginStart(Math.round(6 * density));
            LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(btnW, btnH);
            fLp.setMarginStart(Math.round(4 * density));
            row.addView(bT, tLp);
            row.addView(bF, fLp);

            bT.setOnClickListener(v -> { tfCorrect[idx] = true; refreshTfButtons(idx); });
            bF.setOnClickListener(v -> { tfCorrect[idx] = false; refreshTfButtons(idx); });
            refreshTfButtons(i);

            container.addView(row);
        }
    }

    private void refreshTfButtons(int idx) {
        boolean isT = tfCorrect[idx];
        tfTrueBtns[idx].setBackgroundTintList(android.content.res.ColorStateList.valueOf(isT ? 0xFF7E65DC : 0xFFE5E7EB));
        tfTrueBtns[idx].setTextColor(isT ? 0xFFFFFFFF : 0xFF18181B);
        tfFalseBtns[idx].setBackgroundTintList(android.content.res.ColorStateList.valueOf(!isT ? 0xFF7E65DC : 0xFFE5E7EB));
        tfFalseBtns[idx].setTextColor(!isT ? 0xFFFFFFFF : 0xFF18181B);
    }

    private void prefillIfEditing() {
        List<QuizQuestionInput> list = flowVm.getQuestions();
        if (editIndex < 0 || editIndex >= list.size()) return;
        QuizQuestionInput q = list.get(editIndex);
        etContent.setText(q.getContent() != null ? q.getContent() : "");
        if (q.getPoints() != null) etPoints.setText(String.valueOf(q.getPoints()));
        etExplanation.setText(q.getExplanation() != null ? q.getExplanation() : "");
        etKnowledgeNote.setText(q.getKnowledgeNote() != null ? q.getKnowledgeNote() : "");
        selectedDifficulty = q.getDifficulty();
        selectedTopicId = q.getTopicId();
        selectedTopicName = q.getTopicName();
        imageUrl = q.getImageUrl();
        imageWidth = q.getImageWidth();
        imageHeight = q.getImageHeight();
        if (imageUrl != null && !imageUrl.isEmpty()) {
            boxQuestionImage.setVisibility(View.VISIBLE);
            Glide.with(this).load(imageUrl).into(ivQuestionImage);
        }

        if ("SHORT_ANSWER".equals(type)) {
            etShortCorrect.setText(q.getCorrectAnswer() != null ? q.getCorrectAnswer() : "");
        } else if (q.getOptions() != null) {
            for (int i = 0; i < Math.min(4, q.getOptions().size()); i++) {
                QuizOptionInput o = q.getOptions().get(i);
                if (optInputs[i] != null) optInputs[i].setText(o.getContent() != null ? o.getContent() : "");
                if ("MCQ".equals(type) && o.isCorrect()) {
                    mcqCorrectIdx = i;
                    for (int k = 0; k < 4; k++) if (mcqRadios[k] != null) mcqRadios[k].setChecked(k == i);
                } else if ("TRUE_FALSE".equals(type)) {
                    tfCorrect[i] = o.isCorrect();
                    refreshTfButtons(i);
                }
            }
        }
    }

    private void uploadQuestionImage(Uri uri) {
        try {
            InputStream is = requireContext().getContentResolver().openInputStream(uri);
            if (is == null) return;
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] tmp = new byte[4096];
            int n;
            while ((n = is.read(tmp)) != -1) buf.write(tmp, 0, n);
            is.close();

            RequestBody rb = RequestBody.create(buf.toByteArray(), MediaType.parse("image/*"));
            MultipartBody.Part part = MultipartBody.Part.createFormData("file", "question.jpg", rb);

            if (uploadCall != null) uploadCall.cancel();
            uploadCall = ApiClient.get(requireContext()).uploadQuizImage(quizId, part);
            uploadCall.enqueue(new Callback<ApiResponse<UploadedImageDto>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<UploadedImageDto>> call,
                                       @NonNull Response<ApiResponse<UploadedImageDto>> res) {
                    if (!isAdded() || getView() == null) return;
                    if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                        UploadedImageDto img = res.body().getData();
                        imageUrl = img.getUrl();
                        imageWidth = img.getWidth();
                        imageHeight = img.getHeight();
                        boxQuestionImage.setVisibility(View.VISIBLE);
                        Glide.with(QuizQuestionEditorFragment.this).load(imageUrl).into(ivQuestionImage);
                        toast("Đã tải ảnh lên");
                    } else {
                        toast(ApiErrors.messageOf(res, "Không tải ảnh lên được"));
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<UploadedImageDto>> call, @NonNull Throwable t) {
                    if (!call.isCanceled() && isAdded()) toast(ApiErrors.NETWORK_ERROR);
                }
            });
        } catch (Exception e) {
            toast("Không đọc được tệp ảnh");
        }
    }

    private void saveQuestion() {
        String content = etContent.getText().toString().trim();
        if (content.isEmpty()) {
            toast("Vui lòng nhập nội dung câu hỏi");
            return;
        }
        QuizQuestionInput input = new QuizQuestionInput();
        input.setType(type);
        input.setContent(content);
        String exp = etExplanation.getText().toString().trim();
        input.setExplanation(exp.isEmpty() ? null : exp);
        String kNote = etKnowledgeNote.getText().toString().trim();
        input.setKnowledgeNote(kNote.isEmpty() ? null : kNote);
        input.setDifficulty(selectedDifficulty);
        input.setTopicId(selectedTopicId);
        input.setTopicName(selectedTopicName);
        input.setImageUrl(imageUrl);
        input.setImageWidth(imageWidth);
        input.setImageHeight(imageHeight);
        try {
            input.setPoints(Double.parseDouble(etPoints.getText().toString().trim().replace(',', '.')));
        } catch (Exception ignored) { }

        if ("SHORT_ANSWER".equals(type)) {
            String ans = etShortCorrect.getText().toString().trim();
            if (ans.isEmpty()) {
                toast("Vui lòng nhập đáp án chuẩn");
                return;
            }
            input.setCorrectAnswer(ans);
        } else {
            String[] labels = "TRUE_FALSE".equals(type)
                    ? new String[]{"a", "b", "c", "d"}
                    : new String[]{"A", "B", "C", "D"};
            List<QuizOptionInput> oldOpts = (editIndex >= 0 && editIndex < flowVm.getQuestions().size())
                    ? flowVm.getQuestions().get(editIndex).getOptions() : null;
            List<QuizOptionInput> opts = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                String txt = optInputs[i].getText().toString().trim();
                if (txt.isEmpty()) {
                    toast("Vui lòng nhập đủ 4 phương án/ý");
                    return;
                }
                boolean isCorr = "TRUE_FALSE".equals(type) ? tfCorrect[i] : (i == mcqCorrectIdx);
                QuizOptionInput prev = (oldOpts != null && i < oldOpts.size()) ? oldOpts.get(i) : null;
                opts.add(new QuizOptionInput(
                        labels[i], txt, isCorr,
                        prev != null ? prev.getImageUrl() : null,
                        prev != null ? prev.getImageWidth() : null,
                        prev != null ? prev.getImageHeight() : null,
                        prev != null ? prev.getPendingImage() : null));
            }
            if (oldOpts != null && oldOpts.size() > 4 && "MCQ".equals(type)) {
                for (int i = 4; i < oldOpts.size(); i++) opts.add(oldOpts.get(i));
            }
            input.setOptions(opts);
        }

        List<QuizQuestionInput> list = flowVm.getQuestions();
        if (editIndex >= 0 && editIndex < list.size()) {
            list.set(editIndex, input);
        } else {
            list.add(input);
        }
        if (isAdded() && !getParentFragmentManager().isStateSaved()) {
            getParentFragmentManager().popBackStack();
        }
    }

    private void ensureCourseCurriculumLoaded() {
        if (flowVm.getActiveCourseCurriculumRootId() != null) return;
        Long cid = flowVm.getActiveCourseId();
        if (cid == null || cid <= 0L) return;
        courseCall = ApiClient.get(requireContext()).getCourse(cid);
        courseCall.enqueue(new Callback<ApiResponse<CourseItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<CourseItem>> call,
                                   @NonNull Response<ApiResponse<CourseItem>> res) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null
                        && res.body().getData().getCurriculumRootId() != null) {
                    flowVm.setActiveCourseCurriculumRootId(res.body().getData().getCurriculumRootId());
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<CourseItem>> call, @NonNull Throwable t) { }
        });
    }

    private void openTopicPicker() {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        Long rootId = flowVm.getActiveCourseCurriculumRootId();
        if (rootId == null || rootId <= 0L) {
            toast(getString(R.string.topic_no_curriculum));
            return;
        }
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        TopicPickerBottomSheet.newInstance(rootId, selectedTopicId, true, true, TOPIC_PICKER_KEY)
                .show(getParentFragmentManager(), "quiz_question_topic");
    }

    private void refreshTopicLabel() {
        if (tvQuestionTopicValue == null) return;
        if (selectedTopicId != null && selectedTopicName != null && !selectedTopicName.trim().isEmpty()) {
            tvQuestionTopicValue.setText(selectedTopicName.trim());
        } else if (selectedTopicId != null) {
            tvQuestionTopicValue.setText("Bài #" + selectedTopicId);
        } else {
            tvQuestionTopicValue.setText(R.string.topic_uncategorized);
        }
    }

    private void refreshDifficultyChips() {
        styleDiffChip(chipDiffNone, selectedDifficulty == null, R.color.color_text_secondary, R.color.color_primary_container);
        styleDiffChip(chipDiffNb, "NB".equals(selectedDifficulty), R.color.color_info, R.color.color_primary_container);
        styleDiffChip(chipDiffTh, "TH".equals(selectedDifficulty), R.color.color_success, R.color.color_success_container);
        styleDiffChip(chipDiffVd, "VD".equals(selectedDifficulty), R.color.color_warning, R.color.color_warning_container);
        styleDiffChip(chipDiffVdc, "VDC".equals(selectedDifficulty), R.color.color_danger, R.color.color_danger_container);
    }

    private void styleDiffChip(TextView tv, boolean active, int activeFgRes, int activeBgRes) {
        if (tv == null || !isAdded()) return;
        tv.setBackgroundResource(R.drawable.bg_round_12);
        if (active) {
            tv.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), activeFgRes)));
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
        } else {
            tv.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), activeBgRes)));
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        }
    }

    private void toast(String msg) {
        if (isAdded()) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
    }
}
