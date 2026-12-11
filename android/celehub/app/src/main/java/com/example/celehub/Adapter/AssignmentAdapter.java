package com.example.celehub.Adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.Model.AssignmentItem;
import com.example.celehub.R;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter hiển thị thẻ Bài tập / Quiz gọn tối đa 3 dòng thông tin chính + viền trái phân loại.
 * Khi sort mặc định (deadline_asc) ở chế độ học viên sẽ nhóm theo mốc thời gian (Hôm nay / Tuần này / Muộn hơn).
 */
public class AssignmentAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface Listener {
        void onAssignmentClick(AssignmentItem assignment);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ITEM = 1;

    private static class Row {
        final String header;
        final AssignmentItem item;

        private Row(String header, AssignmentItem item) {
            this.header = header;
            this.item = item;
        }

        static Row header(String title) { return new Row(title, null); }
        static Row item(AssignmentItem a) { return new Row(null, a); }
    }

    private final List<Row> rows = new ArrayList<>();
    private Map<Long, String> teachers = new HashMap<>();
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
        submit(list, false);
    }

    public void submit(List<AssignmentItem> list, boolean groupByTimeline) {
        rows.clear();
        if (list == null || list.isEmpty()) {
            notifyDataSetChanged();
            return;
        }
        if (!groupByTimeline || teacherMode) {
            for (AssignmentItem a : list) rows.add(Row.item(a));
            notifyDataSetChanged();
            return;
        }

        List<AssignmentItem> urgent = new ArrayList<>();
        List<AssignmentItem> today = new ArrayList<>();
        List<AssignmentItem> week = new ArrayList<>();
        List<AssignmentItem> later = new ArrayList<>();

        Calendar calNow = Calendar.getInstance(HomeFormat.vnTimeZone());
        int todayDay = calNow.get(Calendar.DAY_OF_YEAR);
        int todayYear = calNow.get(Calendar.YEAR);
        Calendar calEndWeek = (Calendar) calNow.clone();
        calEndWeek.add(Calendar.DAY_OF_YEAR, 7);
        long endWeekMs = calEndWeek.getTimeInMillis();

        for (AssignmentItem a : list) {
            String qs = a.getQuizStatus() == null ? "NOT_STARTED" : a.getQuizStatus();
            boolean isUrgentOrOverdue = a.isQuiz()
                    ? ("MISSED".equals(qs) || "URGENT".equals(a.getUrgencyLevel()))
                    : (a.isOverdue() || "URGENT".equals(a.getUrgencyLevel()));
            if (isUrgentOrOverdue) {
                urgent.add(a);
                continue;
            }
            Date d = HomeFormat.parse(a.getDeadline());
            if (d == null) {
                later.add(a);
                continue;
            }
            Calendar c = Calendar.getInstance(HomeFormat.vnTimeZone());
            c.setTime(d);
            if (c.get(Calendar.YEAR) == todayYear && c.get(Calendar.DAY_OF_YEAR) == todayDay) {
                today.add(a);
            } else if (d.getTime() <= endWeekMs) {
                week.add(a);
            } else {
                later.add(a);
            }
        }

        appendBucket("Cần xử lý / Quá hạn", urgent);
        appendBucket("Hôm nay", today);
        appendBucket("Tuần này", week);
        appendBucket("Muộn hơn", later);
        notifyDataSetChanged();
    }

    private void appendBucket(String label, List<AssignmentItem> items) {
        if (items.isEmpty()) return;
        rows.add(Row.header(label + " (" + items.size() + ")"));
        for (AssignmentItem a : items) rows.add(Row.item(a));
    }

    public void setTeachers(Map<Long, String> map) {
        teachers = map != null ? map : new HashMap<>();
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).header != null ? TYPE_HEADER : TYPE_ITEM;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(inf.inflate(R.layout.item_assignment_section_header, parent, false));
        }
        return new Holder(inf.inflate(R.layout.item_assignment, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder vh, int position) {
        Row row = rows.get(position);
        if (vh instanceof HeaderHolder) {
            ((HeaderHolder) vh).tvTitle.setText(row.header);
            return;
        }
        Holder h = (Holder) vh;
        AssignmentItem a = row.item;
        Context ctx = h.itemView.getContext();

        h.title.setText(a.getTitle());
        bindTypeAccentAndIcon(ctx, h, a);

        if (teacherMode) {
            String typeLabel = a.isQuiz()
                    ? (a.isPracticeQuiz() ? "Ôn tập" : "Kiểm tra")
                    : "Bài tập";
            h.course.setText((a.getCourseName() != null ? a.getCourseName() : "") + " · " + typeLabel);
            StatusChip.forTeacherAssignment(h.chip, a);

            long submitted = a.getSubmittedCount() == null ? 0 : a.getSubmittedCount();
            long graded = a.getGradedCount() == null ? 0 : a.getGradedCount();
            long total = a.getTotalStudents() == null ? 0 : a.getTotalStudents();
            String dl = HomeFormat.dateTime(a.getDeadline());
            StringBuilder meta = new StringBuilder();
            if (!dl.isEmpty()) meta.append("Hạn: ").append(dl).append(" · ");
            meta.append(submitted).append("/").append(total).append(" đã nộp");
            if (!a.isQuiz() && a.isGradedAssignment() && submitted - graded > 0) {
                meta.append(" · ").append(submitted - graded).append(" chờ chấm");
            }
            h.deadline.setText(meta.toString());
            h.deadline.setTextColor(ContextCompat.getColor(ctx, R.color.color_text_muted));
            h.card.setOnClickListener(v -> listener.onAssignmentClick(a));
            return;
        }

        // Dòng 2 (Học viên): Tên lớp · Loại (Bài tập / Ôn tập / Kiểm tra)
        String typeLabel = a.isQuiz()
                ? (a.isPracticeQuiz() ? ctx.getString(R.string.assign_type_practice) : ctx.getString(R.string.assign_type_exam))
                : ctx.getString(R.string.assign_type_essay);
        String courseName = a.getCourseName() != null ? a.getCourseName() : "";
        h.course.setText(courseName.isEmpty() ? typeLabel : courseName + " · " + typeLabel);

        // Dòng 1 Chip + Dòng 3 Hạn
        if (a.isQuiz()) {
            String qs = a.getQuizStatus() == null ? "NOT_STARTED" : a.getQuizStatus();
            switch (qs) {
                case "SUBMITTED":
                    StatusChip.applyWithIcon(h.chip, "Đã làm", R.drawable.ic_check_circle, StatusChip.Variant.SUCCESS);
                    break;
                case "IN_PROGRESS":
                    StatusChip.applyWithIcon(h.chip, "Đang làm", R.drawable.ic_timer, StatusChip.Variant.WARNING);
                    break;
                case "MISSED":
                    StatusChip.applyWithIcon(h.chip, "Quá hạn", R.drawable.ic_timer, StatusChip.Variant.DANGER);
                    break;
                default:
                    StatusChip.apply(h.chip, "Chưa làm", StatusChip.Variant.PRIMARY);
                    break;
            }

            String dl = HomeFormat.dateTime(a.getDeadline());
            StringBuilder line3 = new StringBuilder();
            if (!dl.isEmpty()) {
                line3.append("Hạn: ").append(dl);
            } else if (a.getDurationMinutes() != null) {
                line3.append("Thời lượng: ").append(a.getDurationMinutes()).append(" phút");
            } else {
                line3.append("Tự luyện không giới hạn");
            }
            if (("NOT_STARTED".equals(qs) || "IN_PROGRESS".equals(qs)) && a.getMinutesLeft() != null) {
                line3.append(" · ").append(HomeFormat.urgencyBadgeText(a.getUrgencyLevel(), a.getMinutesLeft()));
            }
            h.deadline.setText(line3.toString());
            h.deadline.setTextColor(urgencyColor(ctx, a.getUrgencyLevel(), "SUBMITTED".equals(qs) || "MISSED".equals(qs)));
        } else {
            StatusChip.forAssignment(h.chip, a);
            String dl = HomeFormat.dateTime(a.getDeadline());
            String line3 = dl.isEmpty() ? "Không có hạn nộp" : "Hạn: " + dl;
            boolean muted = a.isSubmitted() || a.isGraded() || a.isStatusClosed();
            if (!muted && a.getMinutesLeft() != null) {
                line3 += " · " + HomeFormat.urgencyBadgeText(a.getUrgencyLevel(), a.getMinutesLeft());
            } else if (a.isStatusClosed()) {
                line3 += " · Đã khóa";
            }
            h.deadline.setText(line3);
            h.deadline.setTextColor(urgencyColor(ctx, a.getUrgencyLevel(), muted));
        }

        h.card.setOnClickListener(v -> listener.onAssignmentClick(a));
    }

    private static void bindTypeAccentAndIcon(Context ctx, Holder h, AssignmentItem a) {
        int colorRes;
        int iconRes;
        if (a.isQuiz()) {
            if (a.isPracticeQuiz()) {
                colorRes = R.color.color_success;
                iconRes = R.drawable.ic_menu_book;
            } else {
                colorRes = R.color.color_primary;
                iconRes = R.drawable.ic_timer;
            }
        } else {
            colorRes = R.color.color_info;
            iconRes = R.drawable.ic_description;
        }
        int color = ContextCompat.getColor(ctx, colorRes);
        h.accent.setBackgroundColor(color);
        h.icon.setImageResource(iconRes);
        ImageViewCompat.setImageTintList(h.icon, ColorStateList.valueOf(color));
    }

    private static int urgencyColor(Context ctx, String level, boolean muted) {
        if (muted || level == null) {
            return ContextCompat.getColor(ctx, R.color.color_text_muted);
        }
        switch (level) {
            case "URGENT":
            case "OVERDUE":
                return ContextCompat.getColor(ctx, R.color.color_danger);
            case "SOON":
                return ContextCompat.getColor(ctx, R.color.color_warning);
            default:
                return ContextCompat.getColor(ctx, R.color.color_text_muted);
        }
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class HeaderHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle;

        HeaderHolder(@NonNull View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tvSectionHeader);
        }
    }

    static class Holder extends RecyclerView.ViewHolder {
        final View card, accent;
        final ImageView icon;
        final TextView title, course, deadline, chip;

        Holder(@NonNull View v) {
            super(v);
            card = v.findViewById(R.id.cardAssignment);
            accent = v.findViewById(R.id.viewTypeAccent);
            icon = v.findViewById(R.id.ivTypeIcon);
            title = v.findViewById(R.id.tvAssignmentTitle);
            course = v.findViewById(R.id.tvAssignmentCourse);
            deadline = v.findViewById(R.id.tvAssignmentDeadline);
            chip = v.findViewById(R.id.tvAssignmentChip);
        }
    }
}
