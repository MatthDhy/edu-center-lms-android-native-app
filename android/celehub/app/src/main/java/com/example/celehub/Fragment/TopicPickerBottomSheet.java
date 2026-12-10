package com.example.celehub.Fragment;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.ProposeTopicRequest;
import com.example.celehub.Model.TopicNodeDto;
import com.example.celehub.R;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** BottomSheet chọn Chương / Bài từ khung chương trình của lớp (hỗ trợ GV đề xuất bài mới PENDING). */
public class TopicPickerBottomSheet extends BottomSheetDialogFragment {

    public static final String RESULT_TOPIC_ID = "topic_id";
    public static final String RESULT_TOPIC_LABEL = "topic_label";

    private static final String ARG_CURRICULUM_ROOT_ID = "curriculum_root_id";
    private static final String ARG_SELECTED_TOPIC_ID = "selected_topic_id";
    private static final String ARG_ALLOW_UNCATEGORIZED = "allow_uncategorized";
    private static final String ARG_ALLOW_PROPOSE = "allow_propose";
    private static final String ARG_REQUEST_KEY = "request_key";

    public interface OnTopicPickedListener {
        void onTopicPicked(@Nullable Long topicId, @Nullable String topicLabel);
    }

    private OnTopicPickedListener listener;
    private long curriculumRootId;
    private long selectedTopicId;
    private boolean allowUncategorized;
    private boolean allowPropose;
    private String requestKey = "topic_picker_result";
    private String searchQuery = "";

    private final List<TopicNodeDto> chapters = new ArrayList<>();
    private final List<Call<?>> activeCalls = new ArrayList<>();

    private ProgressBar progressLoading;
    private TextView tvEmpty;
    private View scrollTree;
    private LinearLayout llTreeContainer;

    public static TopicPickerBottomSheet newInstance(long curriculumRootId,
                                                     @Nullable Long selectedTopicId,
                                                     boolean allowUncategorized,
                                                     boolean allowPropose,
                                                     @Nullable String requestKey) {
        TopicPickerBottomSheet f = new TopicPickerBottomSheet();
        Bundle args = new Bundle();
        args.putLong(ARG_CURRICULUM_ROOT_ID, curriculumRootId);
        args.putLong(ARG_SELECTED_TOPIC_ID, selectedTopicId != null ? selectedTopicId : -1L);
        args.putBoolean(ARG_ALLOW_UNCATEGORIZED, allowUncategorized);
        args.putBoolean(ARG_ALLOW_PROPOSE, allowPropose);
        if (requestKey != null && !requestKey.trim().isEmpty()) {
            args.putString(ARG_REQUEST_KEY, requestKey.trim());
        }
        f.setArguments(args);
        return f;
    }

    public void setOnTopicPickedListener(@Nullable OnTopicPickedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_topic_picker, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            curriculumRootId = args.getLong(ARG_CURRICULUM_ROOT_ID, 0L);
            selectedTopicId = args.getLong(ARG_SELECTED_TOPIC_ID, -1L);
            allowUncategorized = args.getBoolean(ARG_ALLOW_UNCATEGORIZED, true);
            allowPropose = args.getBoolean(ARG_ALLOW_PROPOSE, false);
            requestKey = args.getString(ARG_REQUEST_KEY, "topic_picker_result");
        }

        progressLoading = view.findViewById(R.id.progressLoading);
        tvEmpty = view.findViewById(R.id.tvEmpty);
        scrollTree = view.findViewById(R.id.scrollTree);
        llTreeContainer = view.findViewById(R.id.llTreeContainer);

        TextView btnClear = view.findViewById(R.id.btnClearTopic);
        btnClear.setVisibility(allowUncategorized ? View.VISIBLE : View.GONE);
        btnClear.setOnClickListener(v -> deliverResult(null, null));

        EditText etSearch = view.findViewById(R.id.etSearchTopic);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                renderTree();
            }
        });

        if (curriculumRootId <= 0L) {
            scrollTree.setVisibility(View.GONE);
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText(R.string.topic_no_curriculum);
            return;
        }
        loadTree();
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) {
            if (c != null) c.cancel();
        }
        activeCalls.clear();
        progressLoading = null;
        tvEmpty = null;
        scrollTree = null;
        llTreeContainer = null;
        super.onDestroyView();
    }

    private void loadTree() {
        if (progressLoading != null) progressLoading.setVisibility(View.VISIBLE);
        if (tvEmpty != null) tvEmpty.setVisibility(View.GONE);
        if (scrollTree != null) scrollTree.setVisibility(View.GONE);

        Call<ApiResponse<List<TopicNodeDto>>> call = ApiClient.get(requireContext())
                .getTopicTree(curriculumRootId, allowPropose);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<TopicNodeDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<TopicNodeDto>>> call,
                                   @NonNull Response<ApiResponse<List<TopicNodeDto>>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    chapters.clear();
                    chapters.addAll(res.body().getData());
                    renderTree();
                } else {
                    tvEmpty.setVisibility(View.VISIBLE);
                    tvEmpty.setText(ApiErrors.messageOf(res, "Không tải được cây chương trình"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<TopicNodeDto>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                tvEmpty.setVisibility(View.VISIBLE);
                tvEmpty.setText(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void renderTree() {
        if (!isAdded() || llTreeContainer == null) return;
        llTreeContainer.removeAllViews();

        float density = getResources().getDisplayMetrics().density;
        int shownChapters = 0;

        for (TopicNodeDto chapter : chapters) {
            String chName = chapter.getName() != null ? chapter.getName() : "";
            boolean chapterMatches = searchQuery.isEmpty() || chName.toLowerCase(Locale.ROOT).contains(searchQuery);

            List<TopicNodeDto> matchedLessons = new ArrayList<>();
            for (TopicNodeDto lesson : chapter.getChildren()) {
                String lName = lesson.getName() != null ? lesson.getName() : "";
                if (chapterMatches || lName.toLowerCase(Locale.ROOT).contains(searchQuery)) {
                    matchedLessons.add(lesson);
                }
            }
            if (!chapterMatches && matchedLessons.isEmpty()) continue;
            shownChapters++;

            LinearLayout chapterCard = new LinearLayout(requireContext());
            chapterCard.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = Math.round(10 * density);
            chapterCard.setLayoutParams(cardLp);
            chapterCard.setBackgroundResource(R.drawable.bg_round_12);
            chapterCard.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_primary_container)));
            int pad = Math.round(12 * density);
            chapterCard.setPadding(pad, pad, pad, pad);

            LinearLayout headerRow = new LinearLayout(requireContext());
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvChapter = new TextView(requireContext());
            tvChapter.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvChapter.setText(chName);
            tvChapter.setTextSize(14f);
            tvChapter.setTypeface(tvChapter.getTypeface(), android.graphics.Typeface.BOLD);
            tvChapter.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
            headerRow.addView(tvChapter);

            if (allowPropose && chapter.getId() != null && "APPROVED".equalsIgnoreCase(chapter.getStatus())) {
                TextView btnPropose = new TextView(requireContext());
                btnPropose.setText(R.string.topic_propose_lesson);
                btnPropose.setTextSize(11f);
                btnPropose.setTypeface(btnPropose.getTypeface(), android.graphics.Typeface.BOLD);
                btnPropose.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_primary));
                btnPropose.setPadding(Math.round(8 * density), Math.round(4 * density),
                        Math.round(8 * density), Math.round(4 * density));
                btnPropose.setBackgroundResource(R.drawable.bg_round_12);
                btnPropose.setBackgroundTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.white)));
                btnPropose.setOnClickListener(v -> showProposeDialog(chapter));
                headerRow.addView(btnPropose);
            }
            chapterCard.addView(headerRow);

            if (matchedLessons.isEmpty()) {
                TextView tvNoLesson = new TextView(requireContext());
                tvNoLesson.setText("Chưa có bài học trong chương này");
                tvNoLesson.setTextSize(12f);
                tvNoLesson.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
                tvNoLesson.setPadding(0, Math.round(6 * density), 0, 0);
                chapterCard.addView(tvNoLesson);
            } else {
                for (TopicNodeDto lesson : matchedLessons) {
                    boolean isSelected = lesson.getId() != null && lesson.getId() == selectedTopicId;
                    LinearLayout row = new LinearLayout(requireContext());
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.topMargin = Math.round(6 * density);
                    row.setLayoutParams(rLp);
                    int rPad = Math.round(10 * density);
                    row.setPadding(rPad, rPad, rPad, rPad);
                    row.setBackgroundResource(R.drawable.bg_round_12);
                    row.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(requireContext(),
                            isSelected ? R.color.color_primary : R.color.white)));

                    TextView tvLesson = new TextView(requireContext());
                    tvLesson.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    tvLesson.setText(lesson.getName() != null ? lesson.getName() : "");
                    tvLesson.setTextSize(13f);
                    tvLesson.setTextColor(ContextCompat.getColor(requireContext(),
                            isSelected ? R.color.white : R.color.color_on_surface));
                    if (isSelected) tvLesson.setTypeface(tvLesson.getTypeface(), android.graphics.Typeface.BOLD);
                    row.addView(tvLesson);

                    if ("PENDING".equalsIgnoreCase(lesson.getStatus())) {
                        TextView badge = new TextView(requireContext());
                        badge.setPadding(Math.round(6 * density), Math.round(2 * density),
                                Math.round(6 * density), Math.round(2 * density));
                        badge.setTextSize(10f);
                        StatusChip.apply(badge, getString(R.string.topic_pending_badge), StatusChip.Variant.WARNING);
                        row.addView(badge);
                    }

                    row.setOnClickListener(v -> {
                        String fullLabel = chName + " › " + (lesson.getName() != null ? lesson.getName() : "");
                        deliverResult(lesson.getId(), fullLabel);
                    });
                    chapterCard.addView(row);
                }
            }

            llTreeContainer.addView(chapterCard);
        }

        if (shownChapters == 0) {
            scrollTree.setVisibility(View.GONE);
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText("Không tìm thấy bài học phù hợp");
        } else {
            tvEmpty.setVisibility(View.GONE);
            scrollTree.setVisibility(View.VISIBLE);
        }
    }

    private void showProposeDialog(TopicNodeDto chapter) {
        if (!isAdded()) return;
        float density = getResources().getDisplayMetrics().density;
        LinearLayout wrapper = new LinearLayout(requireContext());
        wrapper.setOrientation(LinearLayout.VERTICAL);
        int padH = Math.round(20 * density);
        int padV = Math.round(8 * density);
        wrapper.setPadding(padH, padV, padH, padV);

        EditText etName = new EditText(requireContext());
        etName.setHint(R.string.topic_propose_hint);
        etName.setSingleLine(true);
        wrapper.addView(etName);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.topic_propose_title)
                .setMessage(getString(R.string.topic_propose_chapter_label, chapter.getName()))
                .setView(wrapper)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đề xuất", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(requireContext(), "Vui lòng nhập tên bài học", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    submitPropose(chapter, name);
                })
                .show();
    }

    private void submitPropose(TopicNodeDto chapter, String name) {
        Call<ApiResponse<TopicNodeDto>> call = ApiClient.get(requireContext())
                .proposeTopic(new ProposeTopicRequest(chapter.getId(), name));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<TopicNodeDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<TopicNodeDto>> call,
                                   @NonNull Response<ApiResponse<TopicNodeDto>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    TopicNodeDto created = res.body().getData();
                    Toast.makeText(requireContext(), R.string.topic_propose_success, Toast.LENGTH_SHORT).show();
                    String fullLabel = (chapter.getName() != null ? chapter.getName() : "") + " › " + created.getName();
                    deliverResult(created.getId(), fullLabel);
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không thể đề xuất bài học"), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<TopicNodeDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void deliverResult(@Nullable Long topicId, @Nullable String label) {
        if (!isAdded()) return;
        Bundle result = new Bundle();
        result.putLong(RESULT_TOPIC_ID, topicId != null ? topicId : -1L);
        result.putString(RESULT_TOPIC_LABEL, label);
        getParentFragmentManager().setFragmentResult(requestKey, result);
        if (listener != null) {
            listener.onTopicPicked(topicId, label);
        }
        if (!getParentFragmentManager().isStateSaved()) {
            dismiss();
        }
    }
}
