package com.example.celehub.Fragment;

import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.BatchImagesUploadResponse;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.QuizDto;
import com.example.celehub.Model.QuizImportResponse;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Import đề Quiz từ điện thoại (.xlsx, .tex, .docx) + upload batch ảnh/.zip khớp pendingImage. */
public class QuizImportFragment extends Fragment {

    private static final String ARG_COURSE_ID = "course_id";
    private static final String ARG_COURSE_NAME = "course_name";
    private static final int DEFAULT_IMPORT_DURATION = 30;

    private long courseId;
    private String courseName;
    @Nullable private Long curriculumRootId;
    @Nullable private Long defaultTopicId;
    @Nullable private String defaultTopicLabel;
    private Uri pickedFileUri;
    private String pickedFileName = "";
    private Long importedQuizId;
    private String quizMode = "EXAM";
    private QuizFlowViewModel flowVm;

    private EditText etTitle, etDescription, etDuration;
    private TextView tvPickedFile, tvImportSummary, tvWarnings, tvMissingImages;
    private TextView btnModeExam, btnModePractice, tvDurationLabel;
    private TextView tvDefaultTopic, btnClearDefaultTopic;
    private SwitchMaterial swInheritTopic;
    private View boxImportResult;
    private MaterialButton btnImport, btnUploadImages;

    private final List<Call<?>> activeCalls = new ArrayList<>();

    private final ActivityResultLauncher<String[]> pickDocLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && isAdded()) {
                    pickedFileUri = uri;
                    pickedFileName = resolveDisplayName(uri);
                    tvPickedFile.setText("Đã chọn: " + pickedFileName);
                }
            });

    private final ActivityResultLauncher<String[]> pickBatchImagesLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty() && isAdded() && importedQuizId != null) {
                    uploadBatch(uris);
                }
            });

    public static QuizImportFragment newInstance(long courseId, @NonNull String courseName) {
        QuizImportFragment f = new QuizImportFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_COURSE_ID, courseId);
        args.putString(ARG_COURSE_NAME, courseName);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_quiz_import, container, false);
        ChildHeader.bind(this, root, "Nhập đề từ file");
        flowVm = new ViewModelProvider(requireActivity()).get(QuizFlowViewModel.class);

        if (getArguments() != null) {
            courseId = getArguments().getLong(ARG_COURSE_ID, 0L);
            courseName = getArguments().getString(ARG_COURSE_NAME, "");
        }

        TextView tvCourseName = root.findViewById(R.id.tvCourseName);
        tvCourseName.setText(courseName);
        etTitle = root.findViewById(R.id.etTitle);
        etDescription = root.findViewById(R.id.etDescription);
        etDuration = root.findViewById(R.id.etDuration);
        btnModeExam = root.findViewById(R.id.btnModeExam);
        btnModePractice = root.findViewById(R.id.btnModePractice);
        tvDurationLabel = root.findViewById(R.id.tvDurationLabel);
        tvPickedFile = root.findViewById(R.id.tvPickedFile);
        tvDefaultTopic = root.findViewById(R.id.tvDefaultTopic);
        btnClearDefaultTopic = root.findViewById(R.id.btnClearDefaultTopic);
        swInheritTopic = root.findViewById(R.id.swInheritTopic);

        btnModeExam.setOnClickListener(v -> { quizMode = "EXAM"; styleMode(); });
        btnModePractice.setOnClickListener(v -> { quizMode = "PRACTICE"; styleMode(); });
        styleMode();
        tvDefaultTopic.setOnClickListener(v -> openTopicPicker());
        btnClearDefaultTopic.setOnClickListener(v -> {
            defaultTopicId = null;
            defaultTopicLabel = null;
            refreshDefaultTopicUi();
        });
        refreshDefaultTopicUi();
        loadCourseCurriculum();
        btnImport = root.findViewById(R.id.btnImport);
        boxImportResult = root.findViewById(R.id.boxImportResult);
        tvImportSummary = root.findViewById(R.id.tvImportSummary);
        tvWarnings = root.findViewById(R.id.tvWarnings);
        tvMissingImages = root.findViewById(R.id.tvMissingImages);
        btnUploadImages = root.findViewById(R.id.btnUploadImages);

        root.findViewById(R.id.btnDownloadTemplate).setOnClickListener(v -> downloadTemplate());
        root.findViewById(R.id.boxPickFile).setOnClickListener(v ->
                pickDocLauncher.launch(new String[]{
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "text/*",
                        "application/octet-stream"
                }));
        btnImport.setOnClickListener(v -> submitImport());
        btnUploadImages.setOnClickListener(v ->
                pickBatchImagesLauncher.launch(new String[]{"image/*", "application/zip", "application/x-zip-compressed"}));
        root.findViewById(R.id.btnGoEditQuiz).setOnClickListener(v -> {
            if (importedQuizId == null || !isAdded() || getParentFragmentManager().isStateSaved()) return;
            flowVm.setActiveQuizId(null);
            getParentFragmentManager().popBackStack();
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, CreateEditQuizFragment.newInstance(courseId, courseName, importedQuizId))
                    .addToBackStack(null)
                    .commit();
        });

        return root;
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) c.cancel();
        activeCalls.clear();
        etTitle = null;
        etDescription = null;
        etDuration = null;
        btnModeExam = null;
        btnModePractice = null;
        tvDurationLabel = null;
        tvPickedFile = null;
        tvDefaultTopic = null;
        btnClearDefaultTopic = null;
        swInheritTopic = null;
        tvImportSummary = null;
        tvWarnings = null;
        tvMissingImages = null;
        boxImportResult = null;
        btnImport = null;
        btnUploadImages = null;
        super.onDestroyView();
    }

    private void loadCourseCurriculum() {
        if (courseId <= 0) return;
        Call<ApiResponse<CourseItem>> call = ApiClient.get(requireContext()).getCourse(courseId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<CourseItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<CourseItem>> call,
                                   @NonNull Response<ApiResponse<CourseItem>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    curriculumRootId = res.body().getData().getCurriculumRootId();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<CourseItem>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
            }
        });
    }

    private void openTopicPicker() {
        if (!isAdded()) return;
        long rootId = curriculumRootId != null ? curriculumRootId : 0L;
        if (rootId <= 0L) {
            toast(getString(R.string.topic_no_curriculum));
            return;
        }
        TopicPickerBottomSheet sheet = TopicPickerBottomSheet.newInstance(
                rootId, defaultTopicId, true, true, "quiz_import_c0");
        sheet.setOnTopicPickedListener((topicId, label) -> {
            defaultTopicId = topicId;
            defaultTopicLabel = label;
            refreshDefaultTopicUi();
        });
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        sheet.show(getParentFragmentManager(), "topic_picker_c0");
    }

    private void refreshDefaultTopicUi() {
        if (tvDefaultTopic == null || btnClearDefaultTopic == null) return;
        if (defaultTopicId != null && defaultTopicLabel != null && !defaultTopicLabel.isEmpty()) {
            tvDefaultTopic.setText(defaultTopicLabel);
            tvDefaultTopic.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
            btnClearDefaultTopic.setVisibility(View.VISIBLE);
        } else {
            tvDefaultTopic.setText(R.string.quiz_import_c0_hint);
            tvDefaultTopic.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
            btnClearDefaultTopic.setVisibility(View.GONE);
        }
    }

    private void downloadTemplate() {
        Call<ResponseBody> call = ApiClient.get(requireContext()).downloadQuizTemplate();
        activeCalls.add(call);
        call.enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(@NonNull Call<ResponseBody> call, @NonNull Response<ResponseBody> res) {
                activeCalls.remove(call);
                if (!isAdded()) return;
                if (res.isSuccessful() && res.body() != null) {
                    saveTemplateToDownloads(res.body());
                } else {
                    toast("Không tải được file mẫu");
                }
            }

            @Override
            public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (!call.isCanceled() && isAdded()) toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void saveTemplateToDownloads(ResponseBody body) {
        try {
            byte[] bytes = body.bytes();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, "quiz_template.xlsx");
                cv.put(MediaStore.Downloads.MIME_TYPE,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                Uri uri = requireContext().getContentResolver()
                        .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri != null) {
                    try (OutputStream os = requireContext().getContentResolver().openOutputStream(uri)) {
                        if (os != null) os.write(bytes);
                    }
                    toast("Đã lưu quiz_template.xlsx vào Downloads");
                }
            } else {
                File dir = requireContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir != null) {
                    File f = new File(dir, "quiz_template.xlsx");
                    try (FileOutputStream fos = new FileOutputStream(f)) {
                        fos.write(bytes);
                    }
                    toast("Đã lưu: " + f.getName());
                }
            }
        } catch (Exception e) {
            toast("Lỗi lưu file mẫu");
        }
    }

    private void submitImport() {
        String title = etTitle.getText().toString().trim();
        if (title.isEmpty()) {
            toast("Vui lòng nhập tên đề kiểm tra");
            return;
        }
        if (pickedFileUri == null) {
            toast("Vui lòng chọn file đề (.xlsx, .tex hoặc .docx)");
            return;
        }
        byte[] bytes = readBytes(pickedFileUri);
        if (bytes == null || bytes.length == 0) {
            toast("Không đọc được file đã chọn");
            return;
        }
        String fileName = pickedFileName.isEmpty() ? "quiz.xlsx" : pickedFileName;
        String desc = etDescription.getText().toString().trim();
        String durRaw = etDuration != null ? etDuration.getText().toString().trim() : "";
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
            if (durRaw.isEmpty()) {
                dur = DEFAULT_IMPORT_DURATION;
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
        }

        RequestBody rb = RequestBody.create(bytes, MediaType.parse("application/octet-stream"));
        MultipartBody.Part part = MultipartBody.Part.createFormData("file", fileName, rb);

        btnImport.setEnabled(false);
        btnImport.setText("Đang xử lý file...");

        boolean inheritPrevious = swInheritTopic == null || swInheritTopic.isChecked();
        Call<ApiResponse<QuizImportResponse>> call = ApiClient.get(requireContext()).importQuiz(
                courseId, title, desc.isEmpty() ? null : desc, dur, null, null, quizMode,
                defaultTopicId, inheritPrevious, part);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<QuizImportResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizImportResponse>> call,
                                   @NonNull Response<ApiResponse<QuizImportResponse>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                btnImport.setEnabled(true);
                btnImport.setText("Import thành bản nháp");

                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    flowVm.markRefreshQuizList();
                    bindImportResult(res.body().getData());
                } else {
                    toast(ApiErrors.messageOf(res, "Không import được file"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizImportResponse>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                btnImport.setEnabled(true);
                btnImport.setText("Import thành bản nháp");
                toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void styleMode() {
        if (btnModeExam == null || btnModePractice == null) return;
        boolean practice = "PRACTICE".equals(quizMode);
        stylePill(btnModeExam, !practice);
        stylePill(btnModePractice, practice);
        if (tvDurationLabel != null) {
            tvDurationLabel.setText(practice ? "Thời lượng (phút, tùy chọn)" : "Thời lượng (phút) *");
        }
    }

    private void stylePill(TextView pill, boolean active) {
        if (active) {
            pill.setBackgroundResource(R.drawable.bg_round_12);
            pill.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
            pill.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        } else {
            pill.setBackground(null);
            pill.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
        }
    }

    private void bindImportResult(QuizImportResponse r) {
        boxImportResult.setVisibility(View.VISIBLE);
        QuizDto q = r.getQuiz();
        importedQuizId = q != null ? q.getId() : null;
        long qCount = q != null ? q.getQuestionCount() : 0;
        tvImportSummary.setText("Đã nhập thành công " + qCount + " câu hỏi (Bản nháp)!");

        if (r.getWarnings() != null && !r.getWarnings().isEmpty()) {
            tvWarnings.setVisibility(View.VISIBLE);
            StringBuilder sb = new StringBuilder("Cảnh báo:\n");
            for (String w : r.getWarnings()) sb.append("• ").append(w).append("\n");
            tvWarnings.setText(sb.toString().trim());
        } else {
            tvWarnings.setVisibility(View.GONE);
        }

        renderMissingImages(r.getMissingImages());
    }

    private void renderMissingImages(@Nullable List<String> missing) {
        if (missing != null && !missing.isEmpty()) {
            tvMissingImages.setVisibility(View.VISIBLE);
            btnUploadImages.setVisibility(View.VISIBLE);
            StringBuilder sb = new StringBuilder("Cần bổ sung " + missing.size() + " ảnh:\n");
            for (String m : missing) sb.append("• ").append(m).append("\n");
            tvMissingImages.setText(sb.toString().trim());
        } else {
            tvMissingImages.setVisibility(View.GONE);
            btnUploadImages.setVisibility(View.GONE);
        }
    }

    private void uploadBatch(List<Uri> uris) {
        if (importedQuizId == null) return;
        List<MultipartBody.Part> fileParts = new ArrayList<>();
        MultipartBody.Part zipPart = null;

        for (Uri u : uris) {
            String name = resolveDisplayName(u);
            byte[] data = readBytes(u);
            if (data == null) continue;
            if (name.toLowerCase().endsWith(".zip")) {
                RequestBody rb = RequestBody.create(data, MediaType.parse("application/zip"));
                zipPart = MultipartBody.Part.createFormData("zip", name, rb);
            } else {
                RequestBody rb = RequestBody.create(data, MediaType.parse("image/*"));
                fileParts.add(MultipartBody.Part.createFormData("files", name, rb));
            }
        }
        if (fileParts.isEmpty() && zipPart == null) return;

        btnUploadImages.setEnabled(false);
        btnUploadImages.setText("Đang tải ảnh lên...");
        Call<ApiResponse<BatchImagesUploadResponse>> call = ApiClient.get(requireContext())
                .uploadQuizBatchImages(importedQuizId, fileParts.isEmpty() ? null : fileParts, zipPart);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<BatchImagesUploadResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<BatchImagesUploadResponse>> call,
                                   @NonNull Response<ApiResponse<BatchImagesUploadResponse>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                btnUploadImages.setEnabled(true);
                btnUploadImages.setText("Chọn nhiều ảnh hoặc file .zip khớp tên");
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    BatchImagesUploadResponse b = res.body().getData();
                    toast("Đã khớp " + b.getMatched() + " ảnh!");
                    renderMissingImages(b.getStillMissing());
                } else {
                    toast(ApiErrors.messageOf(res, "Không upload được gói ảnh"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<BatchImagesUploadResponse>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                btnUploadImages.setEnabled(true);
                btnUploadImages.setText("Chọn nhiều ảnh hoặc file .zip khớp tên");
                toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private byte[] readBytes(Uri uri) {
        try (InputStream is = requireContext().getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] tmp = new byte[4096];
            int n;
            while ((n = is.read(tmp)) != -1) buf.write(tmp, 0, n);
            return buf.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private String resolveDisplayName(Uri uri) {
        String name = null;
        try (Cursor c = requireContext().getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = c.getString(idx);
            }
        } catch (Exception ignored) { }
        if (name == null || name.trim().isEmpty()) name = "file";
        if (!name.contains(".")) {
            String mime = requireContext().getContentResolver().getType(uri);
            String ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            if (ext != null && !ext.isEmpty()) name = name + "." + ext;
        }
        return name;
    }

    private void toast(String msg) {
        if (isAdded()) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
    }
}
