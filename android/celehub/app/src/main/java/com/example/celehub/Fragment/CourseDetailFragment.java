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
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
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
import com.example.celehub.Model.CourseMaterialTreeDto;
import com.example.celehub.Model.CurriculumSummaryDto;
import com.example.celehub.Model.LessonItem;
import com.example.celehub.Model.MaterialItem;
import com.example.celehub.Model.StudentItem;
import com.example.celehub.Model.UpdateCourseCurriculumRequest;
import com.example.celehub.Model.UpdateMaterialRequest;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.NotificationRouter;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Chi tiết một lớp. Học viên xem tài liệu; giảng viên thấy thêm số liệu, nút thao tác và danh sách học viên. */
public class CourseDetailFragment extends Fragment {

    private static final String ARG_ID = "course_id";
    private static final String ARG_NAME = "course_name";
    private static final String CLASSIFY_TOPIC_KEY = "course_classify_material_topic";

    private final List<Call<?>> activeCalls = new ArrayList<>();
    private long courseId;
    private String courseName = "";
    private Long curriculumRootId;
    private boolean isTeacher;
    private boolean showAllLessons = false;
    private boolean notFoundHandled = false;
    private boolean showLessonsTab = false;
    @Nullable private Long pendingClassifyMaterialId;
    @Nullable private String pendingClassifyPageHint;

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
        courseName = name;
        if (courseId <= 0) {
            if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
            return view;
        }
        isTeacher = "TEACHER".equals(SessionManager.get(requireContext()).getRole());

        ChildHeader.bind(this, view, isTeacher && !name.isEmpty() ? name : "Chi tiết môn học");
        text(view, R.id.tvDetailName).setText(name);

        getParentFragmentManager().setFragmentResultListener(CLASSIFY_TOPIC_KEY, getViewLifecycleOwner(), (k, bundle) -> {
            if (pendingClassifyMaterialId == null) return;
            long tid = bundle.getLong(TopicPickerBottomSheet.RESULT_TOPIC_ID, -1L);
            applyMaterialTopicUpdate(pendingClassifyMaterialId, tid > 0L ? tid : null);
            pendingClassifyMaterialId = null;
        });

        if (isTeacher) {
            view.findViewById(R.id.llDetailStats).setVisibility(View.VISIBLE);
            view.findViewById(R.id.llTeacherActions).setVisibility(View.VISIBLE);
            view.findViewById(R.id.llStudentsSection).setVisibility(View.VISIBLE);

            TextView btnCur = view.findViewById(R.id.btnPickCurriculum);
            btnCur.setVisibility(View.VISIBLE);
            btnCur.setOnClickListener(v -> openCurriculumPicker());

            view.findViewById(R.id.btnAddMaterial).setOnClickListener(v -> {
                if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                getParentFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragmentContainer,
                                CreateMaterialFragment.newInstance(courseId, courseName, curriculumRootId, null, null))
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

        SwitchCompat swAll = view.findViewById(R.id.swShowAllLessons);
        swAll.setOnCheckedChangeListener((buttonView, isChecked) -> {
            showAllLessons = isChecked;
            loadMaterials();
        });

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
        boolean hideEmpty = !isTeacher && !showAllLessons;
        Call<ApiResponse<CourseMaterialTreeDto>> call = ApiClient.get(requireContext())
                .getMaterialTree(courseId, hideEmpty);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<CourseMaterialTreeDto>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<CourseMaterialTreeDto>> call,
                                           Response<ApiResponse<CourseMaterialTreeDto>> res) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded() || getView() == null) return;
                        CourseMaterialTreeDto tree = dataOrToast(res, "Không tải được tài liệu");
                        if (tree != null) bindMaterialTree(tree);
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<CourseMaterialTreeDto>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded() || getView() == null) return;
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

    private void bindMaterialTree(CourseMaterialTreeDto tree) {
        View view = getView();
        if (view == null) return;
        curriculumRootId = tree.getCurriculumRootId();

        TextView tvCurr = view.findViewById(R.id.tvCurriculumLabel);
        View barCurr = view.findViewById(R.id.llCurriculumBar);
        SwitchCompat swAll = view.findViewById(R.id.swShowAllLessons);
        if (tree.isHasCurriculum() && tree.getCurriculumLabel() != null) {
            barCurr.setVisibility(View.VISIBLE);
            tvCurr.setText("Khung: " + tree.getCurriculumLabel());
            swAll.setVisibility(isTeacher ? View.GONE : View.VISIBLE);
        } else {
            barCurr.setVisibility(isTeacher ? View.VISIBLE : View.GONE);
            tvCurr.setText(R.string.topic_no_curriculum);
            swAll.setVisibility(View.GONE);
        }

        LinearLayout container = view.findViewById(R.id.llMaterials);
        container.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int totalRendered = 0;

        for (CourseMaterialTreeDto.ChapterNode ch : tree.getChapters()) {
            View chView = inflater.inflate(R.layout.item_material_chapter_header, container, false);
            text(chView, R.id.tvChapterName).setText(ch.getChapterName() != null ? ch.getChapterName() : "");
            int chTotal = ch.getMaterials().size();
            for (CourseMaterialTreeDto.LessonNode ln : ch.getLessons()) {
                chTotal += ln.getMaterials().size();
            }
            text(chView, R.id.tvChapterCount).setText(chTotal + " tài liệu");
            container.addView(chView);
            totalRendered++;

            if (!ch.getMaterials().isEmpty()) {
                TextView tvChapMat = new TextView(requireContext());
                tvChapMat.setText(R.string.mat_chapter_materials);
                tvChapMat.setTextSize(12f);
                tvChapMat.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
                float d = getResources().getDisplayMetrics().density;
                tvChapMat.setPadding(Math.round(6 * d), Math.round(6 * d), 0, Math.round(2 * d));
                container.addView(tvChapMat);
                for (MaterialItem m : ch.getMaterials()) {
                    container.addView(inflateMaterialRow(inflater, container, m, tree.isHasCurriculum()));
                }
            }

            for (CourseMaterialTreeDto.LessonNode ln : ch.getLessons()) {
                View lnView = inflater.inflate(R.layout.item_material_lesson_group, container, false);
                text(lnView, R.id.tvLessonName).setText(ln.getLessonName() != null ? ln.getLessonName() : "");

                TextView tvPending = lnView.findViewById(R.id.tvLessonPending);
                if ("PENDING".equalsIgnoreCase(ln.getStatus())) {
                    tvPending.setVisibility(View.VISIBLE);
                    StatusChip.apply(tvPending, getString(R.string.topic_pending_badge), StatusChip.Variant.WARNING);
                }

                View btnAdd = lnView.findViewById(R.id.btnAddToLesson);
                if (isTeacher && ln.getLessonId() != null) {
                    btnAdd.setVisibility(View.VISIBLE);
                    String fullTopicName = (ch.getChapterName() != null ? ch.getChapterName() + " › " : "")
                            + (ln.getLessonName() != null ? ln.getLessonName() : "");
                    btnAdd.setOnClickListener(v -> {
                        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                        getParentFragmentManager()
                                .beginTransaction()
                                .replace(R.id.fragmentContainer,
                                        CreateMaterialFragment.newInstance(courseId, courseName,
                                                curriculumRootId, ln.getLessonId(), fullTopicName))
                                .addToBackStack(null)
                                .commit();
                    });
                }

                LinearLayout llLnMats = lnView.findViewById(R.id.llLessonMaterials);
                for (MaterialItem m : ln.getMaterials()) {
                    llLnMats.addView(inflateMaterialRow(inflater, llLnMats, m, tree.isHasCurriculum()));
                }
                container.addView(lnView);
            }
        }

        List<MaterialItem> uncat = tree.getUncategorized();
        if (!uncat.isEmpty()) {
            if (tree.isHasCurriculum()) {
                View uncatHdr = inflater.inflate(R.layout.item_material_chapter_header, container, false);
                text(uncatHdr, R.id.tvChapterName).setText(R.string.topic_uncategorized);
                text(uncatHdr, R.id.tvChapterCount).setText(uncat.size() + " tài liệu");
                container.addView(uncatHdr);
            }
            for (MaterialItem m : uncat) {
                container.addView(inflateMaterialRow(inflater, container, m, tree.isHasCurriculum()));
                totalRendered++;
            }
        }

        TextView tvEmpty = view.findViewById(R.id.tvMaterialsEmpty);
        tvEmpty.setText(tree.isHasCurriculum() && !isTeacher && !showAllLessons
                ? getString(R.string.mat_empty_in_curriculum)
                : "Chưa có tài liệu nào");
        tvEmpty.setVisibility(totalRendered == 0 ? View.VISIBLE : View.GONE);
    }

    private View inflateMaterialRow(LayoutInflater inflater, ViewGroup parent, MaterialItem m, boolean hasCurriculum) {
        View row = inflater.inflate(R.layout.item_material, parent, false);
        text(row, R.id.tvMaterialTitle).setText(m.getTitle());

        TextView desc = text(row, R.id.tvMaterialDesc);
        if (m.getDescription() == null || m.getDescription().trim().isEmpty()) {
            desc.setVisibility(View.GONE);
        } else {
            desc.setText(m.getDescription());
        }

        TextView tvHint = text(row, R.id.tvMaterialPageHint);
        if (m.getPageHint() != null && !m.getPageHint().trim().isEmpty()) {
            tvHint.setVisibility(View.VISIBLE);
            tvHint.setText(m.getPageHint().trim());
        } else {
            tvHint.setVisibility(View.GONE);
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

            if (hasCurriculum && curriculumRootId != null && curriculumRootId > 0L && m.getId() != null) {
                View classify = row.findViewById(R.id.btnClassifyMaterial);
                classify.setVisibility(View.VISIBLE);
                classify.setOnClickListener(v -> {
                    if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                    pendingClassifyMaterialId = m.getId();
                    pendingClassifyPageHint = m.getPageHint();
                    TopicPickerBottomSheet.newInstance(
                            curriculumRootId, m.getTopicId(), true, true, CLASSIFY_TOPIC_KEY)
                            .show(getParentFragmentManager(), "classify_material_topic");
                });
            }
        }

        row.setOnClickListener(v -> openFile(m.getFileUrl()));
        return row;
    }

    private void applyMaterialTopicUpdate(long materialId, @Nullable Long topicId) {
        UpdateMaterialRequest req = new UpdateMaterialRequest();
        if (topicId != null) {
            req.setTopicId(topicId);
        } else {
            req.setClearTopic(true);
        }
        if (pendingClassifyPageHint != null) {
            req.setPageHint(pendingClassifyPageHint);
        }
        Call<ApiResponse<MaterialItem>> call = ApiClient.get(requireContext()).updateMaterial(materialId, req);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<MaterialItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<MaterialItem>> call,
                                   @NonNull Response<ApiResponse<MaterialItem>> res) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (res.isSuccessful()) {
                    Toast.makeText(requireContext(), "Đã phân loại tài liệu", Toast.LENGTH_SHORT).show();
                    loadMaterials();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không phân loại được tài liệu"), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<MaterialItem>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openCurriculumPicker() {
        Call<ApiResponse<List<CurriculumSummaryDto>>> call = ApiClient.get(requireContext()).getCurricula();
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<CurriculumSummaryDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<CurriculumSummaryDto>>> call,
                                   @NonNull Response<ApiResponse<List<CurriculumSummaryDto>>> res) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (!res.isSuccessful() || res.body() == null || res.body().getData() == null) {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được danh sách khung chương trình"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                showCurriculumSheet(res.body().getData());
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<CurriculumSummaryDto>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showCurriculumSheet(List<CurriculumSummaryDto> list) {
        if (!isAdded()) return;
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        float d = getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * d);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));

        TextView title = new TextView(requireContext());
        title.setText(R.string.topic_pick_curriculum);
        title.setTextSize(17f);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        root.addView(title);

        if (curriculumRootId != null) {
            TextView tvClear = new TextView(requireContext());
            tvClear.setText("Bỏ gắn khung chương trình");
            tvClear.setTextSize(14f);
            tvClear.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_danger));
            tvClear.setPadding(0, Math.round(12 * d), 0, Math.round(8 * d));
            tvClear.setOnClickListener(v -> {
                dialog.dismiss();
                saveCourseCurriculum(null);
            });
            root.addView(tvClear);
        }

        for (CurriculumSummaryDto item : list) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(8 * d);
            row.setLayoutParams(lp);
            int rPad = Math.round(12 * d);
            row.setPadding(rPad, rPad, rPad, rPad);
            row.setBackgroundResource(R.drawable.bg_round_12);
            boolean active = item.getGradeTopicId() != null && item.getGradeTopicId().equals(curriculumRootId);
            row.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(),
                    active ? R.color.color_primary : R.color.color_primary_container)));

            TextView tvLbl = new TextView(requireContext());
            tvLbl.setText(item.getLabel() != null ? item.getLabel() : (item.getSubjectName() + " · " + item.getGradeName()));
            tvLbl.setTextSize(14f);
            tvLbl.setTypeface(tvLbl.getTypeface(), android.graphics.Typeface.BOLD);
            tvLbl.setTextColor(ContextCompat.getColor(requireContext(),
                    active ? R.color.white : R.color.color_on_surface));
            row.addView(tvLbl);

            TextView tvMeta = new TextView(requireContext());
            tvMeta.setText(item.getChapterCount() + " chương · " + item.getLessonCount() + " bài");
            tvMeta.setTextSize(12f);
            tvMeta.setTextColor(ContextCompat.getColor(requireContext(),
                    active ? R.color.white : R.color.color_text_muted));
            row.addView(tvMeta);

            row.setOnClickListener(v -> {
                dialog.dismiss();
                saveCourseCurriculum(item.getGradeTopicId());
            });
            root.addView(row);
        }
        dialog.setContentView(root);
        dialog.show();
    }

    private void saveCourseCurriculum(@Nullable Long rootId) {
        Call<ApiResponse<CourseItem>> call = ApiClient.get(requireContext())
                .updateCourseCurriculum(courseId, new UpdateCourseCurriculumRequest(rootId));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<CourseItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<CourseItem>> call,
                                   @NonNull Response<ApiResponse<CourseItem>> res) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                if (res.isSuccessful()) {
                    Toast.makeText(requireContext(), "Đã cập nhật khung chương trình", Toast.LENGTH_SHORT).show();
                    loadCourse();
                    loadMaterials();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không cập nhật được khung chương trình"), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<CourseItem>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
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