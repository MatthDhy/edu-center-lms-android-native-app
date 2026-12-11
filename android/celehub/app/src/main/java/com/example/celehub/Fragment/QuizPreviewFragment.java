package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Adapter.QuizQuestionCardAdapter;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.QuizDetailDto;
import com.example.celehub.Model.QuizQuestionDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.UiStateHelper;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Xem trước đề Quiz + đáp án đúng & KaTeX (Giảng viên). */
public class QuizPreviewFragment extends Fragment {

    private static final String ARG_QUIZ_ID = "quiz_id";

    private long quizId;
    private SwipeRefreshLayout swipeRefresh;
    private View viewSkeleton, viewEmptyState;
    private RecyclerView rvPreview;
    private QuizQuestionCardAdapter adapter;
    private Call<ApiResponse<QuizDetailDto>> call;

    public static QuizPreviewFragment newInstance(long quizId) {
        QuizPreviewFragment f = new QuizPreviewFragment();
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
        View root = inflater.inflate(R.layout.fragment_quiz_preview, container, false);
        ChildHeader.bind(this, root, "Xem trước đề Quiz");
        quizId = getArguments() != null ? getArguments().getLong(ARG_QUIZ_ID, 0L) : 0L;
        swipeRefresh = root.findViewById(R.id.swipeRefreshPreview);
        viewSkeleton = root.findViewById(R.id.viewSkeleton);
        viewEmptyState = root.findViewById(R.id.viewEmptyState);
        rvPreview = root.findViewById(R.id.rvPreview);

        adapter = new QuizQuestionCardAdapter(QuizQuestionCardAdapter.Mode.PREVIEW,
                new QuizQuestionCardAdapter.Listener() {
                    @Override
                    public void onImageClick(@NonNull String imageUrl) {
                        zoomImage(imageUrl);
                    }

                    @Override
                    public void onKnowledgeClick(@NonNull QuizQuestionDto question) { }
                });
        rvPreview.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvPreview.setAdapter(adapter);

        swipeRefresh.setColorSchemeResources(R.color.color_primary);
        swipeRefresh.setOnRefreshListener(this::load);
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onDestroyView() {
        if (call != null) call.cancel();
        call = null;
        if (rvPreview != null) rvPreview.setAdapter(null);
        adapter = null;
        swipeRefresh = null;
        viewSkeleton = null;
        viewEmptyState = null;
        rvPreview = null;
        super.onDestroyView();
    }

    private void load() {
        if (adapter != null && adapter.getItemCount() == 0) {
            UiStateHelper.showSkeleton(viewSkeleton, true);
        }
        UiStateHelper.hideEmpty(viewEmptyState);
        if (call != null) call.cancel();
        call = ApiClient.get(requireContext()).previewQuiz(quizId);
        call.enqueue(new Callback<ApiResponse<QuizDetailDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDetailDto>> call,
                                   @NonNull Response<ApiResponse<QuizDetailDto>> res) {
                if (!isAdded() || getView() == null) return;
                UiStateHelper.showSkeleton(viewSkeleton, false);
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    List<QuizQuestionDto> qs = res.body().getData().getQuestions();
                    if (adapter != null) adapter.submit(qs);
                    if (qs == null || qs.isEmpty()) {
                        UiStateHelper.showEmpty(viewEmptyState, "Đề này chưa có câu hỏi nào",
                                null, R.drawable.ic_home_quiz, null);
                    } else {
                        UiStateHelper.hideEmpty(viewEmptyState);
                    }
                } else {
                    String msg = ApiErrors.messageOf(res, "Không tải được đề xem trước");
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                    if (adapter != null && adapter.getItemCount() == 0) {
                        UiStateHelper.showEmpty(viewEmptyState, msg, null, R.drawable.ic_home_quiz, QuizPreviewFragment.this::load);
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDetailDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                UiStateHelper.showSkeleton(viewSkeleton, false);
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                if (adapter != null && adapter.getItemCount() == 0) {
                    UiStateHelper.showEmpty(viewEmptyState, "Không có kết nối mạng",
                            ApiErrors.NETWORK_ERROR, R.drawable.ic_home_quiz, QuizPreviewFragment.this::load);
                } else {
                    Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void zoomImage(String url) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        ImageViewerDialogFragment.newInstance(url).show(getParentFragmentManager(), "image_viewer");
    }
}
