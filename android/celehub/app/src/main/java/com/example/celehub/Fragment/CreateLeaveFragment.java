package com.example.celehub.Fragment;

import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.CreateLeaveRequest;
import com.example.celehub.Model.LeaveRequestItem;
import com.example.celehub.Model.LeaveSuggestionItem;
import com.example.celehub.Model.LessonItem;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Tạo đơn xin nghỉ 2 bước + đính kèm minh chứng + gợi ý lớp học bù cùng môn (không hiển thị số chỗ). */
public class CreateLeaveFragment extends Fragment {

    private final List<CourseItem> courses = new ArrayList<>();
    private final List<LessonItem> lessons = new ArrayList<>();
    private final List<LeaveSuggestionItem> suggestions = new ArrayList<>();
    private final List<Call<?>> activeCalls = new ArrayList<>();

    private CourseItem selectedCourse;
    private LessonItem selectedLesson;
    private LeaveSuggestionItem selectedMakeup;
    private String attachmentUrl;
    private String attachmentName;
    private LeaveRequestItem createdLeave;

    private View llStep1, llStep2, llStep3Success;
    private TextView tvCourseName, tvLessonName, tvAttachmentStatus, tvReviewSummary;
    private EditText etReason;
    private LinearLayout llSuggestions;
    private MaterialButton btnSubmitLeave;

    private final ActivityResultLauncher<String[]> pickAttachmentLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && isAdded()) uploadAttachment(uri);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_create_leave, container, false);
        ChildHeader.bind(this, root, "Tạo đơn xin nghỉ");

        llStep1 = root.findViewById(R.id.llStep1);
        llStep2 = root.findViewById(R.id.llStep2);
        llStep3Success = root.findViewById(R.id.llStep3Success);
        tvCourseName = root.findViewById(R.id.tvCourseName);
        tvLessonName = root.findViewById(R.id.tvLessonName);
        tvAttachmentStatus = root.findViewById(R.id.tvAttachmentStatus);
        tvReviewSummary = root.findViewById(R.id.tvReviewSummary);
        etReason = root.findViewById(R.id.etReason);
        llSuggestions = root.findViewById(R.id.llSuggestions);
        btnSubmitLeave = root.findViewById(R.id.btnSubmitLeave);

        root.findViewById(R.id.boxCourse).setOnClickListener(v -> showCoursePicker());
        root.findViewById(R.id.boxLesson).setOnClickListener(v -> showLessonPicker());
        root.findViewById(R.id.btnPickAttachment).setOnClickListener(v ->
                pickAttachmentLauncher.launch(new String[]{"image/*", "application/pdf"}));
        root.findViewById(R.id.btnNextReview).setOnClickListener(v -> validateAndGoStep2());
        root.findViewById(R.id.btnBackEdit).setOnClickListener(v -> showStep(1));
        btnSubmitLeave.setOnClickListener(v -> submitLeave());
        root.findViewById(R.id.btnViewDetail).setOnClickListener(v -> {
            if (createdLeave != null && isAdded() && !getParentFragmentManager().isStateSaved()) {
                getParentFragmentManager().popBackStack();
                getParentFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragmentContainer, LeaveDetailFragment.newInstance(createdLeave))
                        .addToBackStack(null)
                        .commit();
            }
        });
        root.findViewById(R.id.btnBackList).setOnClickListener(v -> {
            if (isAdded() && !getParentFragmentManager().isStateSaved()) {
                getParentFragmentManager().popBackStack();
            }
        });

        renderSuggestions();
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadCourses();
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) c.cancel();
        activeCalls.clear();
        llStep1 = null;
        llStep2 = null;
        llStep3Success = null;
        tvCourseName = null;
        tvLessonName = null;
        tvAttachmentStatus = null;
        tvReviewSummary = null;
        etReason = null;
        llSuggestions = null;
        btnSubmitLeave = null;
        super.onDestroyView();
    }

    private void loadCourses() {
        Call<ApiResponse<List<CourseItem>>> call = ApiClient.get(requireContext()).getMyCourses();
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<CourseItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<CourseItem>>> call,
                                   @NonNull Response<ApiResponse<List<CourseItem>>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    courses.clear();
                    for (CourseItem c : res.body().getData()) {
                        if (!c.isFinished()) courses.add(c);
                    }
                    if (!courses.isEmpty()) {
                        pickCourse(courses.get(0));
                    } else {
                        tvCourseName.setText("Bạn chưa có lớp học nào");
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<CourseItem>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
            }
        });
    }

    private void showCoursePicker() {
        if (!isAdded() || courses.isEmpty()) return;
        String[] labels = new String[courses.size()];
        for (int i = 0; i < courses.size(); i++) labels[i] = courses.get(i).getCourseName();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chọn lớp học")
                .setItems(labels, (d, which) -> pickCourse(courses.get(which)))
                .show();
    }

    private void pickCourse(CourseItem c) {
        selectedCourse = c;
        selectedLesson = null;
        selectedMakeup = null;
        lessons.clear();
        suggestions.clear();
        tvCourseName.setText(c.getCourseName());
        tvLessonName.setText("Đang tải buổi học...");
        renderSuggestions();

        if (c.getId() == null) return;
        Call<ApiResponse<List<LessonItem>>> call = ApiClient.get(requireContext()).getCourseLessons(c.getId());
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<LessonItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<LessonItem>>> call,
                                   @NonNull Response<ApiResponse<List<LessonItem>>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                lessons.clear();
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    for (LessonItem l : res.body().getData()) {
                        if ("SCHEDULED".equals(l.getStatus())) lessons.add(l);
                    }
                }
                if (lessons.isEmpty()) {
                    tvLessonName.setText("Không có buổi học sắp tới");
                } else {
                    tvLessonName.setText("Chọn buổi học xin nghỉ");
                    tvLessonName.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<LessonItem>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
            }
        });
    }

    private void showLessonPicker() {
        if (!isAdded() || lessons.isEmpty()) {
            toast("Chưa có buổi học sắp tới cho lớp này");
            return;
        }
        String[] labels = new String[lessons.size()];
        for (int i = 0; i < lessons.size(); i++) {
            LessonItem l = lessons.get(i);
            String t = HomeFormat.dateTime(l.getStartTime());
            String topic = l.getTopic() != null && !l.getTopic().isEmpty() ? " · " + l.getTopic() : "";
            labels[i] = t + topic;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chọn buổi học xin nghỉ")
                .setItems(labels, (d, which) -> {
                    selectedLesson = lessons.get(which);
                    selectedMakeup = null;
                    tvLessonName.setText(labels[which]);
                    tvLessonName.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
                    loadMakeupSuggestions();
                })
                .show();
    }

    private void loadMakeupSuggestions() {
        if (selectedLesson == null || selectedLesson.getId() == null) return;
        Call<ApiResponse<List<LeaveSuggestionItem>>> call =
                ApiClient.get(requireContext()).getLeaveSuggestions(selectedLesson.getId());
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<LeaveSuggestionItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<LeaveSuggestionItem>>> call,
                                   @NonNull Response<ApiResponse<List<LeaveSuggestionItem>>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                suggestions.clear();
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    suggestions.addAll(res.body().getData());
                }
                renderSuggestions();
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<LeaveSuggestionItem>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
            }
        });
    }

    private void renderSuggestions() {
        if (llSuggestions == null) return;
        llSuggestions.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(12 * density);

        // Lựa chọn mặc định: Không học bù
        llSuggestions.addView(buildSuggestionCard(null, selectedMakeup == null, pad, density));

        for (LeaveSuggestionItem s : suggestions) {
            boolean picked = selectedMakeup != null
                    && s.getLessonId() != null && s.getLessonId().equals(selectedMakeup.getLessonId());
            llSuggestions.addView(buildSuggestionCard(s, picked, pad, density));
        }
    }

    private MaterialCardView buildSuggestionCard(@Nullable LeaveSuggestionItem s,
                                                 boolean selected, int pad, float density) {
        MaterialCardView card = new MaterialCardView(requireContext());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Math.round(8 * density);
        card.setLayoutParams(lp);
        card.setRadius(14 * density);
        card.setCardElevation(0f);
        card.setStrokeWidth(Math.round((selected ? 2f : 1f) * density));
        card.setStrokeColor(ContextCompat.getColor(requireContext(),
                selected ? R.color.color_primary : R.color.color_outline));
        card.setCardBackgroundColor(selected ? Color.parseColor("#F5F2FF") : Color.WHITE);

        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        TextView tvTitle = new TextView(requireContext());
        TextView tvSub = new TextView(requireContext());
        if (s == null) {
            tvTitle.setText("Không đăng ký học bù");
            tvTitle.setTextSize(14f);
            tvTitle.setTextColor(0xFF18181B);
            tvSub.setText("Chỉ xin phép nghỉ buổi học đã chọn");
            tvSub.setTextSize(12f);
            tvSub.setTextColor(0xFF6B7280);
        } else {
            tvTitle.setText(s.getCourseName() != null ? s.getCourseName() : "Buổi học bù");
            tvTitle.setTextSize(14f);
            tvTitle.setTextColor(0xFF18181B);
            String room = s.getRoom() != null && !s.getRoom().isEmpty() ? " · Phòng " + s.getRoom() : "";
            String teacher = s.getTeacherName() != null && !s.getTeacherName().isEmpty() ? " · GV: " + s.getTeacherName() : "";
            tvSub.setText(HomeFormat.dateTime(s.getStartTime()) + room + teacher);
            tvSub.setTextSize(12f);
            tvSub.setTextColor(0xFF6B7280);
        }
        box.addView(tvTitle);
        box.addView(tvSub);
        card.addView(box);

        card.setOnClickListener(v -> {
            selectedMakeup = s;
            renderSuggestions();
        });
        return card;
    }

    private void uploadAttachment(Uri uri) {
        try {
            String name = resolveName(uri);
            byte[] data;
            try (InputStream is = requireContext().getContentResolver().openInputStream(uri)) {
                if (is == null) return;
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] tmp = new byte[4096];
                int n;
                while ((n = is.read(tmp)) != -1) buf.write(tmp, 0, n);
                data = buf.toByteArray();
            }
            RequestBody rb = RequestBody.create(data, MediaType.parse("application/octet-stream"));
            MultipartBody.Part part = MultipartBody.Part.createFormData("file", name, rb);
            tvAttachmentStatus.setText("Đang tải lên...");

            Call<ApiResponse<Map<String, String>>> call = ApiClient.get(requireContext()).uploadLeaveAttachment(part);
            activeCalls.add(call);
            call.enqueue(new Callback<ApiResponse<Map<String, String>>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<Map<String, String>>> call,
                                       @NonNull Response<ApiResponse<Map<String, String>>> res) {
                    activeCalls.remove(call);
                    if (!isAdded() || getView() == null) return;
                    if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                        attachmentUrl = res.body().getData().get("url");
                        attachmentName = name;
                        tvAttachmentStatus.setText("Đã tải: " + name);
                        toast("Đã tải minh chứng lên");
                    } else {
                        tvAttachmentStatus.setText("Tải lên thất bại");
                        toast(ApiErrors.messageOf(res, "Không tải minh chứng lên được"));
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<Map<String, String>>> call, @NonNull Throwable t) {
                    activeCalls.remove(call);
                    if (!call.isCanceled() && isAdded()) {
                        tvAttachmentStatus.setText("Chưa đính kèm");
                        toast(ApiErrors.NETWORK_ERROR);
                    }
                }
            });
        } catch (Exception e) {
            toast("Không đọc được tệp minh chứng");
        }
    }

    private void validateAndGoStep2() {
        if (selectedLesson == null || selectedLesson.getId() == null) {
            toast("Vui lòng chọn buổi học xin nghỉ");
            return;
        }
        String reason = etReason.getText().toString().trim();
        if (reason.isEmpty()) {
            toast("Vui lòng nhập lý do xin nghỉ");
            return;
        }
        String makeupLine = selectedMakeup != null
                ? selectedMakeup.getCourseName() + " (" + HomeFormat.dateTime(selectedMakeup.getStartTime()) + ")"
                : "Không đăng ký học bù";
        String attLine = attachmentName != null ? attachmentName : "Không có";

        tvReviewSummary.setText("Học viên: " + SessionManager.get(requireContext()).getFullName()
                + "\nLớp học: " + (selectedCourse != null ? selectedCourse.getCourseName() : "")
                + "\nBuổi xin nghỉ: " + HomeFormat.dateTime(selectedLesson.getStartTime())
                + "\nLý do: " + reason
                + "\nMinh chứng: " + attLine
                + "\nLịch học bù: " + makeupLine);
        showStep(2);
    }

    private void submitLeave() {
        if (selectedLesson == null || selectedLesson.getId() == null) return;
        String reason = etReason.getText().toString().trim();
        Long makeupId = selectedMakeup != null ? selectedMakeup.getLessonId() : null;

        btnSubmitLeave.setEnabled(false);
        btnSubmitLeave.setText("Đang gửi đơn...");
        Call<ApiResponse<LeaveRequestItem>> call = ApiClient.get(requireContext())
                .createLeaveRequest(new CreateLeaveRequest(selectedLesson.getId(), reason, makeupId, attachmentUrl));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<LeaveRequestItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<LeaveRequestItem>> call,
                                   @NonNull Response<ApiResponse<LeaveRequestItem>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                btnSubmitLeave.setEnabled(true);
                btnSubmitLeave.setText("Gửi đơn xin nghỉ");
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    createdLeave = res.body().getData();
                    showStep(3);
                } else {
                    toast(ApiErrors.messageOf(res, "Không gửi được đơn xin nghỉ"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<LeaveRequestItem>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                btnSubmitLeave.setEnabled(true);
                btnSubmitLeave.setText("Gửi đơn xin nghỉ");
                toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void showStep(int step) {
        llStep1.setVisibility(step == 1 ? View.VISIBLE : View.GONE);
        llStep2.setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        llStep3Success.setVisibility(step == 3 ? View.VISIBLE : View.GONE);
    }

    private String resolveName(Uri uri) {
        String name = null;
        try (Cursor c = requireContext().getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = c.getString(idx);
            }
        } catch (Exception ignored) { }
        if (name == null || name.trim().isEmpty()) name = "minh_chung";
        if (!name.contains(".")) {
            String mime = requireContext().getContentResolver().getType(uri);
            String ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            name = name + "." + (ext != null && !ext.isEmpty() ? ext : "jpg");
        }
        return name;
    }

    private void toast(String msg) {
        if (isAdded()) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
    }
}
