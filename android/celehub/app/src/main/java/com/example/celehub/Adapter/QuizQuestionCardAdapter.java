package com.example.celehub.Adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Model.QuizOptionDto;
import com.example.celehub.Model.QuizQuestionDto;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.KatexViewHelper;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Adapter dùng chung cho Xem lại (Review) và Xem trước đề (Preview).
 * Mỗi câu hỏi chỉ dùng 1 WebView KaTeX duy nhất và tái chế qua RecyclerView để tránh OOM.
 */
public class QuizQuestionCardAdapter extends RecyclerView.Adapter<QuizQuestionCardAdapter.Holder> {

    public enum Mode { REVIEW, PREVIEW }

    public interface Listener {
        void onImageClick(@NonNull String imageUrl);
        void onKnowledgeClick(@NonNull QuizQuestionDto question);
    }

    private static final String CARD_CSS =
            ".opt { margin-top: 8px; padding: 10px 12px; border-radius: 10px; font-size: 17px; line-height: 1.55; }\n"
            + ".opt-ok { background: #CDEFD7; color: #1F2A5C; }\n"
            + ".opt-bad { background: #FDE0E0; color: #1F2A5C; }\n"
            + ".opt-neu { background: #EFEAFB; color: #1F2A5C; }\n"
            + ".sa { margin-top: 10px; padding: 10px 12px; border-radius: 10px; font-size: 16px; font-weight: 600; }\n"
            + ".exp { margin-top: 10px; padding: 10px 12px; border-radius: 10px; background: #EFEAFB; font-size: 17px; line-height: 1.55; }\n"
            + ".exp-title { font-weight: 700; margin-bottom: 4px; color: #1F2A5C; }\n";

    private final Mode mode;
    private final Listener listener;
    private final List<QuizQuestionDto> items = new ArrayList<>();

    public QuizQuestionCardAdapter(@NonNull Mode mode, @NonNull Listener listener) {
        this.mode = mode;
        this.listener = listener;
    }

    public void submit(@Nullable List<QuizQuestionDto> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_quiz_question_card, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        QuizQuestionDto q = items.get(position);
        int displayIdx = q.getOrderIndex() > 0 ? q.getOrderIndex() : (position + 1);

        if (mode == Mode.PREVIEW) {
            String pts = q.getPoints() != null ? " (" + HomeFormat.score(q.getPoints()) + "đ)" : "";
            h.tvQuestionNum.setText("Câu " + displayIdx + pts);
            h.tvDiffBadge.setVisibility(View.GONE);
            h.tvResultBadge.setVisibility(View.GONE);
        } else {
            h.tvQuestionNum.setText("Câu " + displayIdx);
            if (q.getDifficulty() != null && !q.getDifficulty().trim().isEmpty()) {
                String diff = q.getDifficulty().trim();
                h.tvDiffBadge.setVisibility(View.VISIBLE);
                StatusChip.Variant v = "TH".equals(diff) ? StatusChip.Variant.SUCCESS
                        : ("VD".equals(diff) ? StatusChip.Variant.WARNING
                        : ("VDC".equals(diff) ? StatusChip.Variant.DANGER : StatusChip.Variant.PRIMARY));
                StatusChip.apply(h.tvDiffBadge, diff, v);
            } else {
                h.tvDiffBadge.setVisibility(View.GONE);
            }

            h.tvResultBadge.setVisibility(View.VISIBLE);
            boolean isCorrect = Boolean.TRUE.equals(q.getCorrect());
            if (q.getCorrect() == null) {
                StatusChip.apply(h.tvResultBadge, "Bỏ trống", StatusChip.Variant.NEUTRAL);
            } else if (isCorrect) {
                String pts = q.getEarnedPoints() != null ? " (+" + HomeFormat.score(q.getEarnedPoints()) + "đ)" : "";
                StatusChip.applyWithIcon(h.tvResultBadge, "Đúng" + pts, R.drawable.ic_check_circle, StatusChip.Variant.SUCCESS);
            } else {
                StatusChip.apply(h.tvResultBadge, "Sai", StatusChip.Variant.DANGER);
            }
        }

        if (mode == Mode.REVIEW && q.getTopicPath() != null && !q.getTopicPath().trim().isEmpty()) {
            h.tvTopicPath.setVisibility(View.VISIBLE);
            h.tvTopicPath.setText(q.getTopicPath().trim());
        } else {
            h.tvTopicPath.setVisibility(View.GONE);
        }

        h.bindWebContent(buildQuestionHtml(q), listener::onImageClick);

        if (mode == Mode.REVIEW && q.getId() != null) {
            h.btnKnowledge.setVisibility(View.VISIBLE);
            h.btnKnowledge.setOnClickListener(v -> listener.onKnowledgeClick(q));
        } else {
            h.btnKnowledge.setVisibility(View.GONE);
            h.btnKnowledge.setOnClickListener(null);
        }
    }

    @Override
    public void onViewRecycled(@NonNull Holder holder) {
        holder.destroyWebView();
        super.onViewRecycled(holder);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String buildQuestionHtml(QuizQuestionDto q) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div>").append(KatexViewHelper.escapeHtml(q.getContent())).append("</div>");
        sb.append(KatexViewHelper.clickableImgHtml(q.getImageUrl(), q.getImageWidth()));

        String type = q.getType() != null ? q.getType() : "MCQ";
        if ("SHORT_ANSWER".equals(type)) {
            if (mode == Mode.PREVIEW) {
                sb.append("<div class=\"sa opt-ok\">Đáp án chuẩn: ")
                        .append(KatexViewHelper.escapeHtml(q.getCorrectAnswer()))
                        .append("</div>");
            } else {
                boolean isCorrect = Boolean.TRUE.equals(q.getCorrect());
                String cls = isCorrect ? "opt-ok" : "opt-bad";
                sb.append("<div class=\"sa ").append(cls).append("\">Bài làm: ")
                        .append(KatexViewHelper.escapeHtml(q.getAnswerText() != null ? q.getAnswerText() : "Bỏ trống"))
                        .append(" &nbsp;|&nbsp; Đáp án chuẩn: ")
                        .append(KatexViewHelper.escapeHtml(q.getCorrectAnswer()))
                        .append("</div>");
            }
        } else if (q.getOptions() != null) {
            Map<Long, Boolean> tfChoices = q.getTfChoices();
            for (QuizOptionDto opt : q.getOptions()) {
                if ("TRUE_FALSE".equals(type)) {
                    boolean rightVal = opt.isCorrect();
                    if (mode == Mode.PREVIEW) {
                        String cls = rightVal ? "opt-ok" : "opt-neu";
                        String prefix = (opt.getLabel() != null ? opt.getLabel() : "")
                                + (rightVal ? " [Đúng] " : " [Sai] ");
                        sb.append("<div class=\"opt ").append(cls).append("\">")
                                .append(KatexViewHelper.escapeHtml(prefix + (opt.getContent() != null ? opt.getContent() : "")))
                                .append(KatexViewHelper.clickableImgHtml(opt.getImageUrl(), opt.getImageWidth()))
                                .append("</div>");
                    } else {
                        Boolean userChoice = (tfChoices != null && opt.getId() != null) ? tfChoices.get(opt.getId()) : null;
                        boolean match = userChoice != null && userChoice == rightVal;
                        String cls = match ? "opt-ok" : "opt-bad";
                        String summary = (opt.getLabel() != null ? opt.getLabel() + ") " : "")
                                + (opt.getContent() != null ? opt.getContent() : "")
                                + "\n→ Chọn: " + (userChoice == null ? "Bỏ trống" : (userChoice ? "Đúng" : "Sai"))
                                + " · Đáp án: " + (rightVal ? "Đúng" : "Sai");
                        sb.append("<div class=\"opt ").append(cls).append("\">")
                                .append(KatexViewHelper.escapeHtml(summary))
                                .append(KatexViewHelper.clickableImgHtml(opt.getImageUrl(), opt.getImageWidth()))
                                .append("</div>");
                    }
                } else {
                    boolean right = opt.isCorrect();
                    boolean picked = mode == Mode.REVIEW && opt.getId() != null && opt.getId().equals(q.getSelectedOptionId());
                    String cls = right ? "opt-ok" : (picked ? "opt-bad" : "opt-neu");
                    String prefix = (opt.getLabel() != null ? opt.getLabel() + ". " : "")
                            + (right ? "✓ " : (picked ? "✗ " : ""));
                    sb.append("<div class=\"opt ").append(cls).append("\">")
                            .append(KatexViewHelper.escapeHtml(prefix + (opt.getContent() != null ? opt.getContent() : "")))
                            .append(KatexViewHelper.clickableImgHtml(opt.getImageUrl(), opt.getImageWidth()))
                            .append("</div>");
                }
            }
        }

        if (q.getExplanation() != null && !q.getExplanation().trim().isEmpty()) {
            sb.append("<div class=\"exp\"><div class=\"exp-title\">Lời giải chi tiết:</div>")
                    .append(KatexViewHelper.escapeHtml(q.getExplanation()))
                    .append("</div>");
        }
        return sb.toString();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView tvQuestionNum, tvDiffBadge, tvResultBadge, tvTopicPath;
        final FrameLayout flWebContainer;
        final MaterialButton btnKnowledge;
        @Nullable WebView webView;

        Holder(@NonNull View v) {
            super(v);
            tvQuestionNum = v.findViewById(R.id.tvQuestionNum);
            tvDiffBadge = v.findViewById(R.id.tvDiffBadge);
            tvResultBadge = v.findViewById(R.id.tvResultBadge);
            tvTopicPath = v.findViewById(R.id.tvTopicPath);
            flWebContainer = v.findViewById(R.id.flWebContainer);
            btnKnowledge = v.findViewById(R.id.btnKnowledge);
        }

        void bindWebContent(String bodyHtml, KatexViewHelper.OnImageClickListener imgListener) {
            destroyWebView();
            webView = new WebView(flWebContainer.getContext());
            flWebContainer.addView(webView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            KatexViewHelper.bindCompositeHtml(webView, bodyHtml, CARD_CSS, 18, imgListener);
        }

        void destroyWebView() {
            if (webView != null) {
                KatexViewHelper.destroy(webView);
                webView = null;
            }
            flWebContainer.removeAllViews();
        }
    }
}
