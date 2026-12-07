package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.QuizDetailDto;
import com.example.celehub.Model.QuizOptionDto;
import com.example.celehub.Model.QuizQuestionDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.KatexViewHelper;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Xem trước đề Quiz + đáp án đúng & KaTeX (Giảng viên). */
public class QuizPreviewFragment extends Fragment {

    private static final String ARG_QUIZ_ID = "quiz_id";

    private long quizId;
    private ProgressBar progressLoading;
    private LinearLayout llPreviewContainer;
    private final List<WebView> webViews = new ArrayList<>();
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
        progressLoading = root.findViewById(R.id.progressLoading);
        llPreviewContainer = root.findViewById(R.id.llPreviewContainer);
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
        for (WebView wv : webViews) KatexViewHelper.destroy(wv);
        webViews.clear();
        progressLoading = null;
        llPreviewContainer = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        if (call != null) call.cancel();
        call = ApiClient.get(requireContext()).previewQuiz(quizId);
        call.enqueue(new Callback<ApiResponse<QuizDetailDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDetailDto>> call,
                                   @NonNull Response<ApiResponse<QuizDetailDto>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    render(res.body().getData());
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được đề xem trước"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDetailDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void render(QuizDetailDto detail) {
        if (llPreviewContainer == null) return;
        for (WebView wv : webViews) KatexViewHelper.destroy(wv);
        webViews.clear();
        llPreviewContainer.removeAllViews();

        List<QuizQuestionDto> qs = detail.getQuestions();
        if (qs == null || qs.isEmpty()) {
            TextView tv = new TextView(requireContext());
            tv.setText("Đề này chưa có câu hỏi nào.");
            tv.setTextColor(0xFF6B7280);
            llPreviewContainer.addView(tv);
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(14 * density);

        for (QuizQuestionDto q : qs) {
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Math.round(12 * density);
            card.setLayoutParams(lp);
            card.setRadius(16 * density);
            card.setCardElevation(0f);
            card.setStrokeWidth(Math.round(1 * density));
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.color_outline));
            card.setCardBackgroundColor(Color.WHITE);

            LinearLayout box = new LinearLayout(requireContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(pad, pad, pad, pad);

            String pts = q.getPoints() != null ? " (" + HomeFormat.score(q.getPoints()) + "đ)" : "";
            TextView tvH = new TextView(requireContext());
            int displayIdx = q.getOrderIndex() > 0 ? q.getOrderIndex() : (llPreviewContainer.getChildCount() + 1);
            tvH.setText("Câu " + displayIdx + pts);
            tvH.setTextColor(Color.parseColor("#3B2A78"));
            tvH.setTextSize(14f);
            box.addView(tvH);

            WebView wvQ = new WebView(requireContext());
            webViews.add(wvQ);
            KatexViewHelper.bind(wvQ, q.getContent(), q.getImageUrl(), q.getImageWidth(), this::zoomImage);
            box.addView(wvQ);

            String type = q.getType() != null ? q.getType() : "MCQ";
            if ("SHORT_ANSWER".equals(type)) {
                TextView tvAns = new TextView(requireContext());
                tvAns.setText("Đáp án chuẩn: " + (q.getCorrectAnswer() != null ? q.getCorrectAnswer() : ""));
                tvAns.setTextColor(Color.parseColor("#166534"));
                tvAns.setTextSize(13f);
                box.addView(tvAns);
            } else if (q.getOptions() != null) {
                for (QuizOptionDto o : q.getOptions()) {
                    LinearLayout row = new LinearLayout(requireContext());
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.topMargin = Math.round(6 * density);
                    row.setLayoutParams(rLp);
                    int rPad = Math.round(8 * density);
                    row.setPadding(rPad, rPad, rPad, rPad);
                    row.setBackgroundResource(R.drawable.bg_round_12);
                    row.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                            o.isCorrect() ? Color.parseColor("#E6F7EE") : Color.parseColor("#F9F8FE")));

                    String prefix = (o.getLabel() != null ? o.getLabel() : "")
                            + ("TRUE_FALSE".equals(type) ? (o.isCorrect() ? " [Đúng] " : " [Sai] ") : (o.isCorrect() ? " ✓ " : ". "));
                    WebView wvO = new WebView(requireContext());
                    webViews.add(wvO);
                    KatexViewHelper.bindCompact(wvO, prefix + (o.getContent() != null ? o.getContent() : ""),
                            o.getImageUrl(), o.getImageWidth(), this::zoomImage);
                    row.addView(wvO);
                    box.addView(row);
                }
            }

            if (q.getExplanation() != null && !q.getExplanation().trim().isEmpty()) {
                TextView tvE = new TextView(requireContext());
                tvE.setText("Lời giải:");
                tvE.setTextColor(Color.parseColor("#3B2A78"));
                tvE.setTextSize(12f);
                tvE.setPadding(0, Math.round(8 * density), 0, 0);
                box.addView(tvE);

                WebView wvE = new WebView(requireContext());
                webViews.add(wvE);
                KatexViewHelper.bindCompact(wvE, q.getExplanation(), null, null, null);
                box.addView(wvE);
            }

            card.addView(box);
            llPreviewContainer.addView(card);
        }
    }

    private void zoomImage(String url) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        ImageViewerDialogFragment.newInstance(url).show(getParentFragmentManager(), "image_viewer");
    }
}
