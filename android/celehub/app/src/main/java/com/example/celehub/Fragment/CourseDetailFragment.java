package com.example.celehub.Fragment;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.LessonItem;
import com.example.celehub.Model.MaterialItem;
import com.example.celehub.Model.StudentItem;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.NotificationRouter;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Chi tiết một lớp. Học viên xem tài liệu; giảng viên thấy thêm số liệu, nút thao tác và danh sách học viên. */
public class CourseDetailFragment extends Fragment {

    private static final String ARG_ID = "course_id";
    private static final String ARG_NAME = "course_name";

    private final List<Call<?>> activeCalls = new ArrayList<>();
    private long courseId;
    private boolean isTeacher;
    private boolean notFoundHandled = false;
    private boolean showLessonsTab = false;

    public static CourseDetailFragment newInstance(long courseId, String courseName) {
        CourseDetailFragment f = new CourseDetailFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_ID, courseId);
        args.putString(ARG_NAME, courseName);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_course_detail, container, false);

        courseId = getArguments() != null ? getArguments().getLong(ARG_ID, 0L) : 0L;
        String name = getArguments() != null ? getArguments().getString(ARG_NAME, "") : "";
        if (courseId <= 0) {
            if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
            return view;
        }
        isTeacher = "TEACHER".equals(SessionManager.get(requireContext()).getRole());

        ChildHeader.bind(this, view, isTeacher && !name.isEmpty() ? name : "Chi tiết môn học");
        text(view, R.id.tvDetailName).setText(name);

        if (isTeacher) {
            view.findViewById(R.id.llDetailStats).setVisibility(View.VISIBLE);
            view.findViewById(R.id.llTeacherActions).setVisibility(View.VISIBLE);
            view.findViewById(R.id.llStudentsSection).setVisibility(View.VISIBLE);


            view.findViewById(R.id.btnAddMaterial).setOnClickListener(v -> {
                if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                getParentFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragmentContainer,
                                CreateMaterialFragment.newInstance(courseId, name))
                        .addToBackStack(null)
                        .commit();
            });

            view.findViewById(R.id.btnAddAssignment).setOnClickListener(v -> {
                if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                getParentFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragmentContainer,
                                CreateAssignmentFragment.newInstance(
                                        new long[]{courseId}, new String[]{name}, 0))
                        .addToBackStack(null)
                        .commit();
            });

            view.findViewById(R.id.btnAttendanceStats).setOnClickListener(v -> {
                if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                getParentFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragmentContainer,
                                TeacherAttendanceFragment.newInstance(
                                        courseId, TeacherAttendanceFragment.TAB_STATS))
                        .addToBackStack(null)
                        .commit();
            });
        }

        view.findViewById(R.id.tabMaterials).setOnClickListener(v -> { showLessonsTab = false; applySectionTabs(view); });
        view.findViewById(R.id.tabLessons).setOnClickListener(v -> { showLessonsTab = true; applySectionTabs(view); });
        applySectionTabs(view);

        loadCourse();
        loadMaterials();
        loadLessons();
        if (isTeacher) loadStudents();
        return view;
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) {
            c.cancel();
        }
        activeCalls.clear();
        super.onDestroyView();
    }

    // ===================== Gọi API =====================

    private void applySectionTabs(View root) {
        TextView tabM = root.findViewById(R.id.tabMaterials);
        TextView tabL = root.findViewById(R.id.tabLessons);
        styleTabPill(tabM, !showLessonsTab);
        styleTabPill(tabL, showLessonsTab);
        root.findViewById(R.id.llMaterialsSection).setVisibility(showLessonsTab ? View.GONE : View.VISIBLE);
        root.findViewById(R.id.llLessonsSection).setVisibility(showLessonsTab ? View.VISIBLE : View.GONE);
    }

    private void styleTabPill(TextView tab, boolean active) {
        if (active) {
            tab.setBackgroundResource(R.drawable.bg_round_12);
            tab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.WHITE));
            tab.setTextColor(0xFF18181B);
        } else {
            tab.setBackground(null);
            tab.setTextColor(0xFF6B7280);
        }
    }

    private void loadLessons() {
        Call<ApiResponse<List<LessonItem>>> call = ApiClient.get(requireContext()).getCourseLessons(courseId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<LessonItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<LessonItem>>> call,
                                   @NonNull Response<ApiResponse<List<LessonItem>>> res) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    bindLessons(res.body().getData());
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<LessonItem>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
            }
        });
    }

    private void bindLessons(List<LessonItem> list) {
        View view = getView();
        if (view == null) return;
        LinearLayout container = view.findViewById(R.id.llLessons);
        container.removeAllViews();
        view.findViewById(R.id.tvLessonsEmpty).setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);

        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(14 * density);
        for (int i = 0; i < list.size(); i++) {
            LessonItem l = list.get(i);
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Math.round(8 * density);
            card.setLayoutParams(lp);
            card.setRadius(16 * density);
            card.setCardElevation(0f);
            card.setStrokeWidth(Math.round(1 * density));
            card.setStrokeColor(0xFFE5E7EB);
            card.setCardBackgroundColor(android.graphics.Color.WHITE);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(pad, pad, pad, pad);

            LinearLayout col = new LinearLayout(requireContext());
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvTitle = new TextView(requireContext());
            String topic = l.getTopic() != null && !l.getTopic().trim().isEmpty() ? l.getTopic() : "Buổi " + (i + 1);
            tvTitle.setText(topic);
            tvTitle.setTextSize(14f);
            tvTitle.setTextColor(0xFF18181B);
            col.addView(tvTitle);

            String room = l.getRoom() != null && !l.getRoom().trim().isEmpty() ? " · Phòng " + l.getRoom() : "";
            TextView tvMeta = new TextView(requireContext());
            tvMeta.setText(HomeFormat.dateTime(l.getStartTime()) + room);
            tvMeta.setTextSize(12f);
            tvMeta.setTextColor(0xFF6B7280);
            col.addView(tvMeta);
            row.addView(col);

            TextView chip = new TextView(requireContext());
            chip.setPadding(Math.round(8 * density), Math.round(3 * density),
                    Math.round(8 * density), Math.round(3 * density));
            chip.setTextSize(11f);
            String st = l.getStatus() == null ? "SCHEDULED" : l.getStatus();
            if ("DONE".equals(st)) StatusChip.apply(chip, "Đã dạy", StatusChip.Variant.SUCCESS);
            else if ("CANCELED".equals(st)) StatusChip.apply(chip, "Đã hủy", StatusChip.Variant.DANGER);
            else StatusChip.apply(chip, "Sắp học", StatusChip.Variant.PRIMARY);
            row.addView(chip);

            card.addView(row);
            container.addView(card);
        }
    }

    private void loadCourse() {
        Call<ApiResponse<CourseItem>> call = ApiClient.get(requireContext()).getCourse(courseId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<CourseItem>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<CourseItem>> call,
                                           Response<ApiResponse<CourseItem>> res) {
                        activeCalls.remove(call);
                        if (call.isCanceled()) return;
                        CourseItem c = dataOrToast(res, "Không tải được thông tin lớp");
                        if (c != null) bindCourse(c);
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<CourseItem>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled()) return;
                        networkError();
                    }
                });
    }

    private void loadMaterials() {
        Call<ApiResponse<List<MaterialItem>>> call = ApiClient.get(requireContext()).getMaterials(courseId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<MaterialItem>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<MaterialItem>>> call,
                                           Response<ApiResponse<List<MaterialItem>>> res) {
                        activeCalls.remove(call);
                        if (call.isCanceled()) return;
                        List<MaterialItem> list = dataOrToast(res, "Không tải được tài liệu");
                        if (list != null) bindMaterials(list);
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<MaterialItem>>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled()) return;
                        networkError();
                    }
                });
    }

    private void loadStudents() {
        Call<ApiResponse<List<StudentItem>>> call = ApiClient.get(requireContext()).getCourseStudents(courseId);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<StudentItem>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<StudentItem>>> call,
                                           Response<ApiResponse<List<StudentItem>>> res) {
                        activeCalls.remove(call);
                        if (call.isCanceled()) return;
                        List<StudentItem> list = dataOrToast(res, "Không tải được danh sách học viên");
                        if (list != null) bindStudents(list);
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<StudentItem>>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled()) return;
                        networkError();
                    }
                });
    }

    /** Trả dữ liệu nếu hợp lệ; ngược lại báo lỗi và trả null. Cũng trả null nếu người dùng đã rời màn hình. */
    private <T> T dataOrToast(Response<ApiResponse<T>> res, String fallback) {
        if (!isAdded() || getView() == null) return null;
        if (NotificationRouter.isNotFound(res)) {
            if (!notFoundHandled) {
                notFoundHandled = true;
                Toast.makeText(requireContext(), NotificationRouter.NOT_FOUND_MESSAGE, Toast.LENGTH_SHORT).show();
                FragmentManager fm = getParentFragmentManager();
                if (!fm.isStateSaved()) {
                    fm.popBackStack();
                }
            }
            return null;
        }
        if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
            return res.body().getData();
        }
        Toast.makeText(requireContext(), ApiErrors.messageOf(res, fallback), Toast.LENGTH_SHORT).show();
        return null;
    }

    private void networkError() {
        if (!isAdded() || getView() == null) return;
        Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
    }

    // ===================== Hiển thị =====================

    private void bindCourse(CourseItem c) {
        View view = getView();
        if (view == null) return;

        text(view, R.id.tvDetailName).setText(c.getCourseName());
        if (c.getTeacherName() != null && !c.getTeacherName().isEmpty()) {
            text(view, R.id.tvDetailTeacher).setText("Giáo viên: " + c.getTeacherName());
        }

        long total = c.getTotalSessions();
        String sessions = total > 0 ? c.getHeldCount() + "/" + total : String.valueOf(c.getHeldCount());
        text(view, R.id.tvDetailMeta).setText(isTeacher
                ? c.getStudentCount() + " học viên • " + sessions + " buổi"
                : sessions + " buổi đã học");

        if (isTeacher) {
            text(view, R.id.tvDetailStudents).setText(String.valueOf(c.getStudentCount()));
            text(view, R.id.tvDetailSessions).setText(sessions);
        }

        // Mô tả lớp hiện dưới tiêu đề "Tài liệu môn học" như Figma
        String desc = c.getDescription();
        TextView sub = text(view, R.id.tvMaterialsSub);
        if (desc != null && !desc.trim().isEmpty()) {
            sub.setText(desc);
            sub.setVisibility(View.VISIBLE);
        }
    }

    private void bindMaterials(List<MaterialItem> list) {
        View view = getView();
        if (view == null) return;
        LinearLayout container = view.findViewById(R.id.llMaterials);
        container.removeAllViews();
        view.findViewById(R.id.tvMaterialsEmpty).setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (MaterialItem m : list) {
            View row = inflater.inflate(R.layout.item_material, container, false);
            text(row, R.id.tvMaterialTitle).setText(m.getTitle());

            TextView desc = text(row, R.id.tvMaterialDesc);
            if (m.getDescription() == null || m.getDescription().trim().isEmpty()) {
                desc.setVisibility(View.GONE);
            } else {
                desc.setText(m.getDescription());
            }

            String by = m.getUploadedByName() == null ? "" : m.getUploadedByName();
            String date = HomeFormat.date(m.getCreatedAt());
            String meta = by.isEmpty() ? date : (date.isEmpty() ? by : by + " • " + date);
            TextView metaView = text(row, R.id.tvMaterialMeta);
            if (meta.isEmpty()) {
                metaView.setVisibility(View.GONE);
            } else {
                metaView.setText(meta);
            }
            if (isTeacher) {
                row.findViewById(R.id.ivChevron).setVisibility(View.GONE);
                View delete = row.findViewById(R.id.btnDeleteMaterial);
                delete.setVisibility(View.VISIBLE);
                delete.setOnClickListener(v -> confirmDeleteMaterial(m));
            }

            row.setOnClickListener(v -> openFile(m.getFileUrl()));
            container.addView(row);
        }
    }
    private void confirmDeleteMaterial(MaterialItem m) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Xóa tài liệu?")
                .setMessage("Tài liệu \"" + m.getTitle() + "\" sẽ bị xóa khỏi lớp và học viên không còn thấy nữa.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", (dialog, which) -> deleteMaterial(m))
                .show();
    }
    private void deleteMaterial(MaterialItem m) {
        if (m.getId() == null) return;
        Call<ApiResponse<Void>> call = ApiClient.get(requireContext()).deleteMaterial(m.getId());
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<Void>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Void>> call, Response<ApiResponse<Void>> res) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded() || getView() == null) return;
                        if (res.isSuccessful()) {
                            Toast.makeText(requireContext(), "Đã xóa tài liệu", Toast.LENGTH_SHORT).show();
                            loadMaterials();   // tải lại danh sách
                        } else {
                            Toast.makeText(requireContext(),
                                    ApiErrors.messageOf(res, "Xóa tài liệu thất bại"),
                                    Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Void>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded() || getView() == null) return;
                        Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void bindStudents(List<StudentItem> list) {
        View view = getView();
        if (view == null) return;
        LinearLayout container = view.findViewById(R.id.llStudents);
        container.removeAllViews();
        view.findViewById(R.id.tvStudentsEmpty).setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        text(view, R.id.tvStudentsTitle).setText("Học viên của lớp (" + list.size() + ")");

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (StudentItem s : list) {
            View row = inflater.inflate(R.layout.item_student, container, false);
            text(row, R.id.tvStudentAvatar).setText(initials(s.getFullName()));
            text(row, R.id.tvStudentName).setText(s.getFullName());

            StringBuilder contact = new StringBuilder();
            if (s.getEmail() != null && !s.getEmail().isEmpty()) contact.append(s.getEmail());
            if (s.getPhone() != null && !s.getPhone().isEmpty()) {
                if (contact.length() > 0) contact.append(" • ");
                contact.append(s.getPhone());
            }
            text(row, R.id.tvStudentContact).setText(contact.toString());
            container.addView(row);
        }
    }

    /** Mở tệp tài liệu bằng trình duyệt hoặc ứng dụng phù hợp. */
    private void openFile(String url) {
        if (url == null || url.isEmpty()) {
            Toast.makeText(requireContext(), "Tài liệu này chưa có tệp", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), "Không có ứng dụng nào mở được tệp này",
                    Toast.LENGTH_SHORT).show();
        }
    }

    /** "Gia Huy" -> "GH" (chữ cái đầu của từ đầu và từ cuối). */
    private static String initials(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) return "?";
        String[] parts = fullName.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase();
    }

    private TextView text(View root, int id) {
        return root.findViewById(id);
    }
}