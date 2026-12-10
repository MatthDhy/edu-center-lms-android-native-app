package com.example.celehub.Adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Model.AssignmentItem;
import com.example.celehub.Model.SubmissionItem;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AssignmentAdapter extends RecyclerView.Adapter<AssignmentAdapter.Holder> {

    public interface Listener {
        void onAssignmentClick(AssignmentItem assignment);
    }

    private final List<AssignmentItem> items = new ArrayList<>();
    private Map<Long, String> teachers = new HashMap<>();   // courseId -> tên giảng viên
    private final Listener listener;
    private final boolean teacherMode;

    public AssignmentAdapter(Listener listener) {
        this(false, listener);
    }
    public AssignmentAdapter(boolean teacherMode, Listener listener) {
        this.teacherMode = teacherMode;
        this.listener = listener;
    }

    public void submit(List<AssignmentItem> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    /** Tên giảng viên lấy từ danh sách khóa học, về sau cùng API bài tập. */
    public void setTeachers(Map<Long, String> map) {
        teachers = map;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_assignment, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        AssignmentItem a = items.get(position);
        if (teacherMode) {
            h.title.setText(a.getTitle());
            h.course.setText(a.getCourseName());
            h.deadline.setText("Hạn nộp: " + HomeFormat.dateTime(a.getDeadline()));
            StatusChip.forTeacherAssignment(h.chip, a);

            long submitted = a.getSubmittedCount() == null ? 0 : a.getSubmittedCount();
            long graded = a.getGradedCount() == null ? 0 : a.getGradedCount();
            long total = a.getTotalStudents() == null ? 0 : a.getTotalStudents();
            String prefix = "";
            if (a.isQuiz()) {
                prefix = (a.isPracticeQuiz() ? "Ôn tập" : "Kiểm tra") + " • ";
            } else if (!a.isAllowLate() && !a.isLocked()) {
                prefix = "Không nộp trễ • ";
            }
            String extra = prefix + submitted + "/" + total + " đã nộp";
            if (!a.isQuiz() && a.isGradedAssignment() && submitted - graded > 0) {
                extra += " • " + (submitted - graded) + " chờ chấm";
            }
            if (!a.isLocked() && a.getMinutesLeft() != null && a.getMinutesLeft() > 0) {
                extra += " • " + HomeFormat.urgencyBadgeText(a.getUrgencyLevel(), a.getMinutesLeft());
            }
            h.extra.setText(extra);
            h.extra.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.color_text_muted));
            h.extra.setVisibility(View.VISIBLE);

            h.card.setOnClickListener(v -> listener.onAssignmentClick(a));
            return;
        }

        h.title.setText(a.getTitle());

        String teacher = a.getCourseId() == null ? null : teachers.get(a.getCourseId());
        h.course.setText(teacher == null || teacher.isEmpty()
                ? a.getCourseName()
                : a.getCourseName() + " • GV: " + teacher);

        h.deadline.setText("Hạn nộp: " + HomeFormat.dateTime(a.getDeadline()));
        if (a.isQuiz()) {
            String qs = a.getQuizStatus() == null ? "NOT_STARTED" : a.getQuizStatus();
            switch (qs) {
                case "SUBMITTED":
                    StatusChip.apply(h.chip, "Đã làm", StatusChip.Variant.SUCCESS);
                    break;
                case "IN_PROGRESS":
                    StatusChip.apply(h.chip, "Đang làm", StatusChip.Variant.WARNING);
                    break;
                case "MISSED":
                    StatusChip.apply(h.chip, "Quá hạn", StatusChip.Variant.DANGER);
                    break;
                default:
                    StatusChip.apply(h.chip, "Chưa làm", StatusChip.Variant.PRIMARY);
                    break;
            }
            String modeLabel = a.isPracticeQuiz() ? "Ôn tập" : "Kiểm tra";
            String dur = a.getDurationMinutes() != null ? a.getDurationMinutes() + " phút" : "Không giới hạn";
            String extra = modeLabel + " • " + dur;
            if (a.isPracticeQuiz()) {
                int attempts = a.getAttemptCount() != null ? a.getAttemptCount() : 0;
                if (attempts > 0) {
                    extra += " • Đã làm " + attempts + " lượt";
                }
                if (a.getBestScore() != null) {
                    extra += " • Cao nhất: " + HomeFormat.score(a.getBestScore());
                } else if (a.getQuizScore() != null) {
                    extra += " • Điểm: " + HomeFormat.score(a.getQuizScore());
                }
            } else {
                if ("SUBMITTED".equals(qs) && a.getQuizScore() != null) {
                    extra += " • Điểm: " + HomeFormat.score(a.getQuizScore());
                } else if ("IN_PROGRESS".equals(qs) && a.getExitCount() != null) {
                    extra += " • Thoát: " + a.getExitCount() + "/2";
                }
            }
            h.extra.setText(extra);
            h.extra.setTextColor(urgencyColor(h.itemView.getContext(), a.getUrgencyLevel(),
                    "SUBMITTED".equals(qs) || "MISSED".equals(qs)));
            h.extra.setVisibility(View.VISIBLE);
            if (("NOT_STARTED".equals(qs) || "IN_PROGRESS".equals(qs)) && a.getMinutesLeft() != null) {
                h.extra.setText(extra + " • " + HomeFormat.urgencyBadgeText(a.getUrgencyLevel(), a.getMinutesLeft()));
            }
            h.card.setOnClickListener(v -> listener.onAssignmentClick(a));
            return;
        }
        StatusChip.forAssignment(h.chip, a);

        Context ctx = h.itemView.getContext();
        String extra = "";
        int extraColor = ContextCompat.getColor(ctx, R.color.color_text_muted);
        SubmissionItem s = a.getMySubmission();
        if ((a.isSubmitted() || a.isGraded()) && s != null) {
            extra = "Nộp: " + HomeFormat.dateTime(s.getSubmittedAt()) + (s.isLate() ? " • Nộp muộn" : "");
            if (a.isStatusClosed() || !a.canSubmitNow()) {
                extra += " • Đã khóa chỉnh sửa";
            }
        } else if (a.isStatusClosed()) {
            String reason = a.getClosedReason() != null && !a.getClosedReason().isEmpty()
                    ? a.getClosedReason()
                    : "Đã đóng nộp bài";
            extra = "Đã khóa • " + reason;
            extraColor = ContextCompat.getColor(ctx, R.color.color_text_secondary);
        } else if (a.isOverdue()) {
            if (a.isAllowLate() && !a.isLocked()) {
                String timePart = a.getMinutesLeft() != null
                        ? HomeFormat.remainingDetailed(a.getMinutesLeft()) : "";
                extra = "Quá hạn • Còn nộp được" + (timePart.isEmpty() ? "" : " (" + timePart + ")");
                extraColor = ContextCompat.getColor(ctx, R.color.color_warning);
            } else {
                extra = "Đã khóa • Hết hạn nộp";
                extraColor = ContextCompat.getColor(ctx, R.color.color_text_secondary);
            }
        } else if (a.getMinutesLeft() != null) {
            extra = HomeFormat.urgencyBadgeText(a.getUrgencyLevel(), a.getMinutesLeft());
            extraColor = urgencyColor(ctx, a.getUrgencyLevel(), false);
        }
        h.extra.setText(extra);
        h.extra.setTextColor(extraColor);
        h.extra.setVisibility(extra.isEmpty() ? View.GONE : View.VISIBLE);

        h.card.setOnClickListener(v -> listener.onAssignmentClick(a));
    }

    private static int urgencyColor(Context ctx, String level, boolean muted) {
        if (muted || level == null) {
            return ContextCompat.getColor(ctx, R.color.color_text_muted);
        }
        switch (level) {
            case "URGENT":
                return ContextCompat.getColor(ctx, R.color.color_danger);
            case "SOON":
            case "OVERDUE":
                return ContextCompat.getColor(ctx, R.color.color_warning);
            case "CLOSED":
                return ContextCompat.getColor(ctx, R.color.color_text_secondary);
            case "NORMAL":
                return ContextCompat.getColor(ctx, R.color.color_info);
            default:
                return ContextCompat.getColor(ctx, R.color.color_text_muted);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final View card;
        final TextView title, course, deadline, chip, extra;

        Holder(@NonNull View v) {
            super(v);
            card = v.findViewById(R.id.cardAssignment);
            title = v.findViewById(R.id.tvAssignmentTitle);
            course = v.findViewById(R.id.tvAssignmentCourse);
            deadline = v.findViewById(R.id.tvAssignmentDeadline);
            chip = v.findViewById(R.id.tvAssignmentChip);
            extra = v.findViewById(R.id.tvAssignmentExtra);
        }
    }
}