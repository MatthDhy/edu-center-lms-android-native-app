package com.example.celehub.Fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
import com.example.celehub.Util.FileUtils;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.NotificationRouter;
import com.example.celehub.Util.StatusChip;
import com.example.celehub.Util.UiStateHelper;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Chi tiết một lớp. Học viên xem tài liệu; giảng viên thấy thêm số liệu, nút thao tác và danh sách học viên. */
public class CourseDetailFragment extends Fragment {

    private static final String ARG_ID = "course_id";
    private static final String ARG_NAME = "course_name";
    private static final String ARG_TARGET_TOPIC_ID = "target_topic_id";
    private static final String CLASSIFY_TOPIC_KEY = "course_classify_material_topic";

    private final List<Call<?>> activeCalls = new ArrayList<>();
    private final Set<Long> expandedChapters = new HashSet<>();
    private long courseId;
    private String courseName = "";
    @Nullable private Long targetTopicId;
    private Long curriculumRootId;
    private boolean isTeacher;
    private boolean showAllLessons = false;
    private boolean notFoundHandled = false;
    private boolean showLessonsTab = false;
    private boolean hasInitializedExpanded = false;
    private String materialSearchQuery = "";
    @Nullable private CourseMaterialTreeDto lastMaterialTree;
    @Nullable private Long pendingClassifyMaterialId;
    @Nullable private String pendingClassifyPageHint;

    private SwipeRefreshLayout swipeRefresh;
    private NestedScrollView nsvCourseDetail;
    private View viewSkeletonMaterials, viewEmptyMaterials;
    private EditText etSearchMaterials;

    public static CourseDetailFragment newInstance(long courseId, String courseName) {
        return newInstance(courseId, courseName, null);
    }

    public static CourseDetailFragment newInstance(long courseId,
                                                   String courseName,
                                                   @Nullable Long targetTopicId) {
        CourseDetailFragment f = new CourseDetailFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_ID, courseId);
        args.putString(ARG_NAME, courseName);
        if (targetTopicId != null && targetTopicId > 0L) {
            args.putLong(ARG_TARGET_TOPIC_ID, targetTopicId);
        }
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
        long tidArg = getArguments() != null ? getArguments().getLong(ARG_TARGET_TOPIC_ID, -1L) : -1L;
        targetTopicId = tidArg > 0L ? tidArg : null;
        courseName = name;
        if (courseId <= 0) {
            if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
            return view;
        }
        isTeacher = "TEACHER".equals(SessionManager.get(requireContext()).getRole());

        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        nsvCourseDetail = view.findViewById(R.id.nsvCourseDetail);
        viewSkeletonMaterials = view.findViewById(R.id.viewSkeletonMaterials);
        viewEmptyMaterials = view.findViewById(R.id.viewEmptyMaterials);
        etSearchMaterials = view.findViewById(R.id.etSearchMaterials);

        if (swipeRefresh != null) {
            swipeRefresh.setColorSchemeResources(R.color.color_primary);
            swipeRefresh.setOnRefreshListener(this::reloadAll);
        }
        if (etSearchMaterials != null) {
            etSearchMaterials.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
                @Override public void afterTextChanged(Editable s) {
                    materialSearchQuery = s != null ? s.toString() : "";
                    if (lastMaterialTree != null) {
                        bindMaterialTree(lastMaterialTree);
                    }
                }
            });
        }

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

        reloadAll();
        return view;
    }

    private void reloadAll() {
        loadCourse();
        loadMaterials();
        loadLessons();
        if (isTeacher) loadStudents();
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) {
            c.cancel();
        }
        activeCalls.clear();
        UiStateHelper.showSkeleton(viewSkeletonMaterials, false);
        swipeRefresh = null;
        nsvCourseDetail = null;
        viewSkeletonMaterials = null;
        viewEmptyMaterials = null;
        etSearchMaterials = null;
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
            tab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.white)));
            tab.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        } else {
            tab.setBackground(null);
            tab.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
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
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.color_outline));
            card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));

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
            tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
            col.addView(tvTitle);

            String room = l.getRoom() != null && !l.getRoom().trim().isEmpty() ? " · Phòng " + l.getRoom() : "";
            TextView tvMeta = new TextView(requireContext());
            tvMeta.setText(HomeFormat.dateTime(l.getStartTime()) + room);
            tvMeta.setTextSize(12f);
            tvMeta.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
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
        if (lastMaterialTree == null) {
            UiStateHelper.showSkeleton(viewSkeletonMaterials, true);
            UiStateHelper.hideEmpty(viewEmptyMaterials);
        }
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
                        if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                        UiStateHelper.showSkeleton(viewSkeletonMaterials, false);
                        CourseMaterialTreeDto tree = dataOrToast(res, "Không tải được tài liệu");
                        if (tree != null) {
                            bindMaterialTree(tree);
                        } else if (lastMaterialTree == null) {
                            UiStateHelper.showEmpty(viewEmptyMaterials,
                                    "Không tải được tài liệu",
                                    "Vui lòng thử lại sau.",
                                    R.drawable.ic_description,
                                    CourseDetailFragment.this::loadMaterials);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<CourseMaterialTreeDto>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || !isAdded() || getView() == null) return;
                        if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                        UiStateHelper.showSkeleton(viewSkeletonMaterials, false);
                        if (lastMaterialTree == null) {
                            UiStateHelper.showEmpty(viewEmptyMaterials,
                                    "Chưa kết nối được máy chủ",
                                    ApiErrors.NETWORK_ERROR,
                                    R.drawable.ic_description,
                                    CourseDetailFragment.this::loadMaterials);
                        } else {
                            networkError();
                        }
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
        this.lastMaterialTree = tree;
        curriculumRootId = tree.getCurriculumRootId();

        TextView tvCurr = view.findViewById(R.id.tvCurriculumLabel);
        View barCurr = view.findViewById(R.id.llCurriculumBar);
        SwitchCompat swAll = view.findViewById(R.id.swShowAllLessons);
        if (!isTeacher) {
            barCurr.setVisibility(View.GONE);
            swAll.setVisibility(View.GONE);
        } else if (tree.isHasCurriculum() && tree.getCurriculumLabel() != null) {
            barCurr.setVisibility(View.VISIBLE);
            tvCurr.setText("Khung: " + tree.getCurriculumLabel());
            swAll.setVisibility(View.GONE);
        } else {
            barCurr.setVisibility(View.VISIBLE);
            tvCurr.setText(R.string.topic_no_curriculum);
            swAll.setVisibility(View.GONE);
        }

        List<CourseMaterialTreeDto.ChapterNode> chapters = tree.getChapters();
        if (!hasInitializedExpanded && !chapters.isEmpty()) {
            Long matchedChapterKey = null;
            if (targetTopicId != null) {
                for (int i = 0; i < chapters.size(); i++) {
                    CourseMaterialTreeDto.ChapterNode ch = chapters.get(i);
                    long key = ch.getChapterId() != null ? ch.getChapterId() : -(i + 1L);
                    if (targetTopicId.equals(ch.getChapterId())) {
                        matchedChapterKey = key;
                        break;
                    }
                    for (CourseMaterialTreeDto.LessonNode ln : ch.getLessons()) {
                        if (targetTopicId.equals(ln.getLessonId())) {
                            matchedChapterKey = key;
                            break;
                        }
                    }
                    if (matchedChapterKey != null) break;
                }
            }
            expandedChapters.clear();
            if (matchedChapterKey != null) {
                expandedChapters.add(matchedChapterKey);
            } else {
                for (int i = 0; i < chapters.size(); i++) {
                    CourseMaterialTreeDto.ChapterNode ch = chapters.get(i);
                    expandedChapters.add(ch.getChapterId() != null ? ch.getChapterId() : -(i + 1L));
                }
            }
            hasInitializedExpanded = true;
        }

        LinearLayout container = view.findViewById(R.id.llMaterials);
        container.removeAllViews();

        String q = materialSearchQuery.trim().toLowerCase(Locale.ROOT);
        boolean filtering = !q.isEmpty();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int totalRendered = 0;
        View targetScrollView = null;

        for (int i = 0; i < chapters.size(); i++) {
            CourseMaterialTreeDto.ChapterNode ch = chapters.get(i);
            long chapKey = ch.getChapterId() != null ? ch.getChapterId() : -(i + 1L);

            List<MaterialItem> filteredChapMats = filterMaterials(ch.getMaterials(), q);
            List<CourseMaterialTreeDto.LessonNode> lessons = ch.getLessons();
            int filteredCount = filteredChapMats.size();
            for (CourseMaterialTreeDto.LessonNode ln : lessons) {
                filteredCount += filterMaterials(ln.getMaterials(), q).size();
            }
            if (filtering && filteredCount == 0) {
                continue;
            }

            View chView = inflater.inflate(R.layout.item_material_chapter_header, container, false);
            text(chView, R.id.tvChapterName).setText(ch.getChapterName() != null ? ch.getChapterName() : "");
            text(chView, R.id.tvChapterCount).setText(filteredCount + " tài liệu");
            ImageView ivExpand = chView.findViewById(R.id.ivChapterExpand);

            LinearLayout chContent = new LinearLayout(requireContext());
            chContent.setOrientation(LinearLayout.VERTICAL);
            chContent.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            boolean expanded = filtering || expandedChapters.contains(chapKey);
            chContent.setVisibility(expanded ? View.VISIBLE : View.GONE);
            if (ivExpand != null) {
                ivExpand.setRotation(expanded ? 180f : 0f);
            }
            chView.setOnClickListener(v -> {
                boolean nowOpen = chContent.getVisibility() != View.VISIBLE;
                chContent.setVisibility(nowOpen ? View.VISIBLE : View.GONE);
                if (nowOpen) expandedChapters.add(chapKey);
                else expandedChapters.remove(chapKey);
                if (ivExpand != null) {
                    ivExpand.setRotation(nowOpen ? 180f : 0f);
                }
            });

            container.addView(chView);
            if (targetTopicId != null && targetTopicId.equals(ch.getChapterId())) {
                targetScrollView = chView;
            }
            totalRendered++;

            if (!filteredChapMats.isEmpty()) {
                TextView tvChapMat = new TextView(requireContext());
                tvChapMat.setText(R.string.mat_chapter_materials);
                tvChapMat.setTextSize(12f);
                tvChapMat.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
                float d = getResources().getDisplayMetrics().density;
                tvChapMat.setPadding(Math.round(6 * d), Math.round(6 * d), 0, Math.round(2 * d));
                chContent.addView(tvChapMat);
                for (MaterialItem m : filteredChapMats) {
                    chContent.addView(inflateMaterialRow(inflater, chContent, m, tree.isHasCurriculum()));
                }
            }

            for (CourseMaterialTreeDto.LessonNode ln : lessons) {
                List<MaterialItem> filteredLnMats = filterMaterials(ln.getMaterials(), q);
                if (filtering && filteredLnMats.isEmpty()) {
                    continue;
                }
                View lnView = inflater.inflate(R.layout.item_material_lesson_group, chContent, false);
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
                for (MaterialItem m : filteredLnMats) {
                    llLnMats.addView(inflateMaterialRow(inflater, llLnMats, m, tree.isHasCurriculum()));
                }
                chContent.addView(lnView);
                if (targetTopicId != null && targetTopicId.equals(ln.getLessonId())) {
                    targetScrollView = lnView;
                }
            }
            container.addView(chContent);
        }

        List<MaterialItem> uncat = filterMaterials(tree.getUncategorized(), q);
        if (!uncat.isEmpty()) {
            if (tree.isHasCurriculum()) {
                View uncatHdr = inflater.inflate(R.layout.item_material_chapter_header, container, false);
                text(uncatHdr, R.id.tvChapterName).setText(R.string.topic_uncategorized);
                text(uncatHdr, R.id.tvChapterCount).setText(uncat.size() + " tài liệu");
                View ivExp = uncatHdr.findViewById(R.id.ivChapterExpand);
                if (ivExp != null) ivExp.setVisibility(View.GONE);
                container.addView(uncatHdr);
            }
            for (MaterialItem m : uncat) {
                container.addView(inflateMaterialRow(inflater, container, m, tree.isHasCurriculum()));
                totalRendered++;
            }
        }

        if (totalRendered == 0) {
            String emptyMsg = filtering
                    ? "Không tìm thấy tài liệu khớp từ khóa"
                    : (tree.isHasCurriculum() && !isTeacher && !showAllLessons
                            ? getString(R.string.mat_empty_in_curriculum)
                            : "Chưa có tài liệu nào");
            UiStateHelper.showEmpty(viewEmptyMaterials, emptyMsg, null,
                    R.drawable.ic_description, filtering ? null : this::loadMaterials);
        } else {
            UiStateHelper.hideEmpty(viewEmptyMaterials);
        }

        if (targetScrollView != null && nsvCourseDetail != null) {
            final View scrollAnchor = targetScrollView;
            targetTopicId = null;
            nsvCourseDetail.post(() -> {
                if (!isAdded() || nsvCourseDetail == null) return;
                int y = computeTopInScroll(scrollAnchor, nsvCourseDetail);
                nsvCourseDetail.smoothScrollTo(0, Math.max(0, y - 24));
            });
        }
    }

    private static List<MaterialItem> filterMaterials(List<MaterialItem> source, String q) {
        if (q.isEmpty()) return source;
        List<MaterialItem> out = new ArrayList<>();
        for (MaterialItem m : source) {
            String title = m.getTitle() != null ? m.getTitle().toLowerCase(Locale.ROOT) : "";
            String desc = m.getDescription() != null ? m.getDescription().toLowerCase(Locale.ROOT) : "";
            String hint = m.getPageHint() != null ? m.getPageHint().toLowerCase(Locale.ROOT) : "";
            if (title.contains(q) || desc.contains(q) || hint.contains(q)) {
                out.add(m);
            }
        }
        return out;
    }

    private static int computeTopInScroll(View target, ViewGroup scrollRoot) {
        int top = 0;
        View current = target;
        while (current != null && current != scrollRoot) {
            top += current.getTop();
            if (current.getParent() instanceof View) {
                current = (View) current.getParent();
            } else {
                break;
            }
        }
        return top;
    }

    private View inflateMaterialRow(LayoutInflater inflater, ViewGroup parent, MaterialItem m, boolean hasCurriculum) {
        View row = inflater.inflate(R.layout.item_material, parent, false);
        String resolvedUrl = FileUtils.resolveUrl(m.getFileUrl());
        ImageView ivIcon = row.findViewById(R.id.ivMaterialIcon);
        if (ivIcon != null) {
            ivIcon.setImageResource(FileUtils.isImageUrl(resolvedUrl) ? R.drawable.ic_image : R.drawable.ic_description);
        }
        text(row, R.id.tvMaterialTitle).setText(m.getTitle());

        TextView desc = text(row, R.id.tvMaterialDesc);
        if (m.getDescription() == null || m.getDescription().trim().isEmpty()) {
            desc.setVisibility(View.GONE);
        } else {
            desc.setText(m.getDescription().trim());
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
            View actionsBar = row.findViewById(R.id.llMaterialTeacherActions);
            if (actionsBar != null) actionsBar.setVisibility(View.VISIBLE);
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

        row.setOnClickListener(v -> openMaterial(m));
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

    /** Mở PDF hoặc ảnh ngay trong app; các định dạng khác mở bằng ứng dụng ngoài. */
    private void openMaterial(MaterialItem m) {
        if (!isAdded()) return;
        String url = FileUtils.resolveUrl(m.getFileUrl());
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "Tài liệu này chưa có tệp", Toast.LENGTH_SHORT).show();
            return;
        }
        FragmentManager fm = getParentFragmentManager();
        if (FileUtils.isPdfUrl(url)) {
            if (!fm.isStateSaved()) {
                PdfViewerDialogFragment.newInstance(url, m.getTitle(), m.getPageHint())
                        .show(fm, "pdf_viewer");
            }
            return;
        }
        if (FileUtils.isImageUrl(url)) {
            if (!fm.isStateSaved()) {
                ImageViewerDialogFragment.newInstance(url).show(fm, "material_image_viewer");
            }
            return;
        }
        FileUtils.open(requireContext(), url);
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