package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Adapter.QuizQuestionCardAdapter;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.DifficultyStatDto;
import com.example.celehub.Model.QuizQuestionDto;
import com.example.celehub.Model.QuizReviewDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.DifficultyStatsRenderer;
import com.example.celehub.Util.UiStateHelper;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Xem lại đáp án & lời giải chi tiết 3 dạng THPT sau khi hết hạn làm bài. */
public class QuizReviewFragment extends Fragment {

    private static final String ARG_ATTEMPT_ID = "attempt_id";
    private static final String ARG_TITLE = "header_title";
    private static final int FILTER_ALL = 0;
    private static final int FILTER_WRONG = 1;
    private static final int FILTER_CORRECT = 2;

    private long attemptId;
    @Nullable private Long reviewCourseId;
    private int filter = FILTER_ALL;
    private final List<QuizQuestionDto> questions = new ArrayList<>();
    private final List<DifficultyStatDto> difficultyStats = new ArrayList<>();

    private TextView chipAll, chipWrong, chipCorrect;
    private SwipeRefreshLayout swipeRefresh;
    private View viewSkeleton, viewEmptyState, llReviewContentWrap;
    private RecyclerView rvReview;
    private DifficultyStatsHeaderAdapter headerAdapter;
    private QuizQuestionCardAdapter adapter;
    private Call<ApiResponse<QuizReviewDto>> reviewCall;

    public static QuizReviewFragment newInstance(long attemptId) {
        return newInstance(attemptId, null);
    }

    public static QuizReviewFragment newInstance(long attemptId, @Nullable String headerTitle) {
        QuizReviewFragment f = new QuizReviewFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_ATTEMPT_ID, attemptId);
        if (headerTitle != null && !headerTitle.trim().isEmpty()) {
            args.putString(ARG_TITLE, headerTitle.trim());
        }
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_quiz_review, container, false);
        String customTitle = getArguments() != null ? getArguments().getString(ARG_TITLE) : null;
        ChildHeader.bind(this, root, customTitle != null && !customTitle.isEmpty() ? customTitle : "Xem lại đáp án");

        attemptId = getArguments() != null ? getArguments().getLong(ARG_ATTEMPT_ID, 0L) : 0L;
        chipAll = root.findViewById(R.id.chipAll);
        chipWrong = root.findViewById(R.id.chipWrong);
        chipCorrect = root.findViewById(R.id.chipCorrect);
        swipeRefresh = root.findViewById(R.id.swipeRefreshReview);
        viewSkeleton = root.findViewById(R.id.viewSkeleton);
        viewEmptyState = root.findViewById(R.id.viewEmptyState);
        llReviewContentWrap = root.findViewById(R.id.llReviewContentWrap);
        rvReview = root.findViewById(R.id.rvReview);

        headerAdapter = new DifficultyStatsHeaderAdapter();
        adapter = new QuizQuestionCardAdapter(QuizQuestionCardAdapter.Mode.REVIEW,
                new QuizQuestionCardAdapter.Listener() {
                    @Override
                    public void onImageClick(@NonNull String imageUrl) {
                        openZoomImage(imageUrl);
                    }

                    @Override
                    public void onKnowledgeClick(@NonNull QuizQuestionDto question) {
                        if (!isAdded() || question.getId() == null || getParentFragmentManager().isStateSaved()) return;
                        KnowledgeLinksBottomSheet.newInstance(question.getId(), reviewCourseId)
                                .show(getParentFragmentManager(), "knowledge_links_review");
                    }
                });
        rvReview.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvReview.setAdapter(new ConcatAdapter(headerAdapter, adapter));

        swipeRefresh.setColorSchemeResources(R.color.color_primary);
        swipeRefresh.setOnRefreshListener(this::load);

        chipAll.setOnClickListener(v -> { filter = FILTER_ALL; styleChips(); render(); });
        chipWrong.setOnClickListener(v -> { filter = FILTER_WRONG; styleChips(); render(); });
        chipCorrect.setOnClickListener(v -> { filter = FILTER_CORRECT; styleChips(); render(); });
        styleChips();
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onDestroyView() {
        if (reviewCall != null) reviewCall.cancel();
        reviewCall = null;
        if (rvReview != null) rvReview.setAdapter(null);
        headerAdapter = null;
        adapter = null;
        chipAll = null;
        chipWrong = null;
        chipCorrect = null;
        swipeRefresh = null;
        viewSkeleton = null;
        viewEmptyState = null;
        llReviewContentWrap = null;
        rvReview = null;
        super.onDestroyView();
    }

    private void load() {
        if (questions.isEmpty()) {
            UiStateHelper.showSkeleton(viewSkeleton, true);
        }
        UiStateHelper.hideEmpty(viewEmptyState);
        if (reviewCall != null) reviewCall.cancel();
        reviewCall = ApiClient.get(requireContext()).reviewQuiz(attemptId);
        reviewCall.enqueue(new Callback<ApiResponse<QuizReviewDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizReviewDto>> call,
                                   @NonNull Response<ApiResponse<QuizReviewDto>> res) {
                if (!isAdded() || getView() == null) return;
                UiStateHelper.showSkeleton(viewSkeleton, false);
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    reviewCourseId = res.body().getData().getCourseId();
                    questions.clear();
                    if (res.body().getData().getQuestions() != null) {
                        questions.addAll(res.body().getData().getQuestions());
                    }
                    difficultyStats.clear();
                    if (res.body().getData().getDifficultyStats() != null) {
                        difficultyStats.addAll(res.body().getData().getDifficultyStats());
                    }
                    if (headerAdapter != null) {
                        headerAdapter.submit(difficultyStats);
                    }
                    render();
                } else {
                    String msg = ApiErrors.messageOf(res, "Không tải được chi tiết bài làm");
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                    if (questions.isEmpty()) {
                        if (llReviewContentWrap != null) llReviewContentWrap.setVisibility(View.GONE);
                        UiStateHelper.showEmpty(viewEmptyState, msg, null, R.drawable.ic_description, QuizReviewFragment.this::load);
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizReviewDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                UiStateHelper.showSkeleton(viewSkeleton, false);
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                if (questions.isEmpty()) {
                    if (llReviewContentWrap != null) llReviewContentWrap.setVisibility(View.GONE);
                    UiStateHelper.showEmpty(viewEmptyState, "Không có kết nối mạng",
                            ApiErrors.NETWORK_ERROR, R.drawable.ic_description, QuizReviewFragment.this::load);
                } else {
                    Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void styleChips() {
        styleChip(chipAll, filter == FILTER_ALL);
        styleChip(chipWrong, filter == FILTER_WRONG);
        styleChip(chipCorrect, filter == FILTER_CORRECT);
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chip.setTextColor(active ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
    }

    private void render() {
        if (adapter == null) return;
        List<QuizQuestionDto> shown = new ArrayList<>();
        for (QuizQuestionDto q : questions) {
            boolean isCorrect = Boolean.TRUE.equals(q.getCorrect());
            if (filter == FILTER_WRONG && isCorrect) continue;
            if (filter == FILTER_CORRECT && !isCorrect) continue;
            shown.add(q);
        }
        adapter.submit(shown);

        if (shown.isEmpty()) {
            if (llReviewContentWrap != null) llReviewContentWrap.setVisibility(View.GONE);
            String title;
            String sub;
            if (filter == FILTER_WRONG) {
                title = "Không có câu sai nào!";
                sub = "Xuất sắc! Bạn đã trả lời đúng toàn bộ bài quiz này.";
            } else if (filter == FILTER_CORRECT) {
                title = "Chưa có câu trả lời đúng";
                sub = "Bạn chưa trả lời đúng câu nào trong lần làm bài này.";
            } else {
                title = "Không có dữ liệu câu hỏi";
                sub = null;
            }
            UiStateHelper.showEmpty(viewEmptyState, title, sub, R.drawable.ic_check_circle, null);
        } else {
            UiStateHelper.hideEmpty(viewEmptyState);
            if (llReviewContentWrap != null) llReviewContentWrap.setVisibility(View.VISIBLE);
        }
    }

    private void openZoomImage(String url) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        ImageViewerDialogFragment.newInstance(url).show(getParentFragmentManager(), "image_viewer");
    }

    /** Header thống kê độ khó cuộn chung trong RecyclerView để không che câu hỏi phía dưới. */
    private static class DifficultyStatsHeaderAdapter
            extends RecyclerView.Adapter<DifficultyStatsHeaderAdapter.HeaderHolder> {

        private final List<DifficultyStatDto> stats = new ArrayList<>();

        void submit(@NonNull List<DifficultyStatDto> next) {
            stats.clear();
            stats.addAll(next);
            notifyDataSetChanged();
        }

        @Override
        public int getItemCount() {
            return stats.isEmpty() ? 0 : 1;
        }

        @NonNull
        @Override
        public HeaderHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_quiz_difficulty_header, parent, false);
            return new HeaderHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull HeaderHolder holder, int position) {
            DifficultyStatsRenderer.bind(holder.llStats, holder.section, stats);
        }

        static class HeaderHolder extends RecyclerView.ViewHolder {
            final View section;
            final LinearLayout llStats;

            HeaderHolder(@NonNull View itemView) {
                super(itemView);
                section = itemView.findViewById(R.id.llReviewDifficultySection);
                llStats = itemView.findViewById(R.id.llReviewDifficultyStats);
            }
        }
    }
}
