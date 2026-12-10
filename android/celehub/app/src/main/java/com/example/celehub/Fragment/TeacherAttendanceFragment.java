package com.example.celehub.Fragment;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Adapter.LiveAttendanceAdapter;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.AttendanceLiveResponse;
import com.example.celehub.Model.AttendanceMatrixResponse;
import com.example.celehub.Model.AttendanceSessionItem;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.CreateSessionRequest;
import com.example.celehub.Model.ExtendSessionRequest;
import com.example.celehub.Model.LessonItem;
import com.example.celehub.Model.LiveStudentItem;
import com.example.celehub.Model.UpdateRecordRequest;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn điểm danh của giảng viên: Mở phiên QR/PIN trực tiếp + Thống kê theo buổi / theo tháng. */
public class TeacherAttendanceFragment extends Fragment {

    public static final int TAB_ATTENDANCE = 0;
    public static final int TAB_STATS = 1;

    private static final String ARG_COURSE_ID = "course_id";
    private static final String ARG_INITIAL_TAB = "initial_tab";
    private static final int LIVE_ALL = 0;
    private static final int LIVE_CHECKED = 1;
    private static final int LIVE_ABSENT = 2;
    private static final int STATS_SESSION = 0;
    private static final int STATS_MONTH = 1;
    private static final long POLL_INTERVAL_MS = 3000L;
    private static final TimeZone VN_TZ = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private final List<CourseItem> courses = new ArrayList<>();
    private final List<LessonItem> courseLessons = new ArrayList<>();
    private final List<AttendanceSessionItem> sessions = new ArrayList<>();
    private final List<LiveStudentItem> liveStudents = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Long selectedCourseId;
    private Long selectedLessonId;
    private int durationMinutes = 10;
    private int currentTab = TAB_ATTENDANCE;
    private int liveFilter = LIVE_ALL;
    private int statsSubTab = STATS_SESSION;
    private String searchQuery = "";
    private AttendanceSessionItem activeSession;
    private Bitmap currentQrBitmap;
    private String lastQrPayload;
    private long expiresAtMillis;
    private int qrSecondsLeft;
    private Calendar statsMonthCal;

    // Views
    private TextView tabAttendance, tabStats, tvCourseName;
    private ProgressBar progressLoading;
    private View llError, llSessionTab, llStatsTab, boxStartSession, boxRecentSessions, boxLiveSession;
    private LinearLayout llRecentSessionsContainer;
    private TextView tvError, tvLessonName, chipDur5, chipDur10, chipDur15, tvRecentSessionsGuide, btnViewAllSessions;
    private TextView tvSessionCountdown, tvQrRefresh, tvPinCode, tvLiveCounter;
    private TextView chipLiveAll, chipLiveChecked, chipLiveAbsent;
    private TextView chipStatsBySession, chipStatsByMonth, tvStatsMonth, tvAvgRate, tvWarningCount, tvEmptyStats;
    private View boxMonthStepper, cardStatsOverview;
    private ImageView ivQrCode;
    private EditText etSearchStudent;
    private LiveAttendanceAdapter liveAdapter;
    private RecyclerView rvStatsList;

    // Fullscreen QR Dialog
    private Dialog qrFullscreenDialog;
    private ImageView dialogQrImage;
    private TextView dialogQrPin, dialogQrCountdown;
    private float originalBrightness = -1f;

    // Calls
    private Call<ApiResponse<List<CourseItem>>> coursesCall;
    private Call<ApiResponse<List<AttendanceSessionItem>>> sessionsCall;
    private Call<ApiResponse<List<LessonItem>>> lessonsCall;
    private Call<ApiResponse<AttendanceLiveResponse>> liveCall;
    private Call<ApiResponse<AttendanceSessionItem>> sessionActionCall;
    private Call<ApiResponse<Void>> voidCall;
    private Call<ApiResponse<AttendanceMatrixResponse>> statsCall;

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAdded() || getView() == null || activeSession == null || !activeSession.isOpen()) return;
            fetchLive(activeSession.getId(), false);
            handler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAdded() || getView() == null || activeSession == null || !activeSession.isOpen()) return;
            long remainMs = expiresAtMillis - System.currentTimeMillis();
            if (remainMs <= 0) {
                tvSessionCountdown.setText("Phiên đã hết giờ — đang cập nhật...");
                fetchSessionsAndAutoSelect();
                return;
            }
            long sec = remainMs / 1000L;
            long min = sec / 60L;
            long remSec = sec % 60L;
            String countdownText = String.format(Locale.US, "Phiên đóng sau %02d:%02d", min, remSec);
            tvSessionCountdown.setText(countdownText);
            if (qrSecondsLeft > 0) qrSecondsLeft--;
            if (tvQrRefresh != null) {
                tvQrRefresh.setText("QR làm mới sau " + Math.max(1, qrSecondsLeft) + "s · Chạm để phóng to");
            }
            if (dialogQrCountdown != null) {
                dialogQrCountdown.setText(countdownText + " · QR làm mới sau " + Math.max(1, qrSecondsLeft) + "s");
            }
            handler.postDelayed(this, 1000L);
        }
    };

    public static TeacherAttendanceFragment newInstance(long courseId, int initialTab) {
        TeacherAttendanceFragment f = new TeacherAttendanceFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_COURSE_ID, courseId);
        args.putInt(ARG_INITIAL_TAB, initialTab);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_teacher_attendance, container, false);
        ChildHeader.bind(this, root, "Điểm danh lớp");

        statsMonthCal = Calendar.getInstance(VN_TZ);
        if (getArguments() != null) {
            if (getArguments().containsKey(ARG_COURSE_ID)) {
                selectedCourseId = getArguments().getLong(ARG_COURSE_ID);
            }
            currentTab = getArguments().getInt(ARG_INITIAL_TAB, TAB_ATTENDANCE);
        }

        bindViews(root);
        setupListeners(root);
        styleMainTabs();
        styleDurationChips();
        styleLiveFilterChips();
        styleStatsSubTabs();
        updateStatsMonthLabel();
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadCourses();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (activeSession != null && activeSession.isOpen() && currentTab == TAB_ATTENDANCE) {
            startLiveTimers();
        }
    }

    @Override
    public void onPause() {
        stopLiveTimers();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        stopLiveTimers();
        cancelAllCalls();
        dismissFullscreenQr();
        tabAttendance = null;
        tabStats = null;
        tvCourseName = null;
        progressLoading = null;
        llError = null;
        llSessionTab = null;
        llStatsTab = null;
        boxStartSession = null;
        boxRecentSessions = null;
        llRecentSessionsContainer = null;
        tvRecentSessionsGuide = null;
        btnViewAllSessions = null;
        boxLiveSession = null;
        tvError = null;
        tvLessonName = null;
        chipDur5 = null;
        chipDur10 = null;
        chipDur15 = null;
        tvSessionCountdown = null;
        tvQrRefresh = null;
        tvPinCode = null;
        tvLiveCounter = null;
        chipLiveAll = null;
        chipLiveChecked = null;
        chipLiveAbsent = null;
        chipStatsBySession = null;
        chipStatsByMonth = null;
        tvStatsMonth = null;
        tvAvgRate = null;
        tvWarningCount = null;
        tvEmptyStats = null;
        boxMonthStepper = null;
        cardStatsOverview = null;
        ivQrCode = null;
        etSearchStudent = null;
        liveAdapter = null;
        rvStatsList = null;
        super.onDestroyView();
    }

    private void bindViews(View root) {
        tabAttendance = root.findViewById(R.id.tabAttendance);
        tabStats = root.findViewById(R.id.tabStats);
        tvCourseName = root.findViewById(R.id.tvCourseName);
        progressLoading = root.findViewById(R.id.progressLoading);
        llError = root.findViewById(R.id.llError);
        tvError = root.findViewById(R.id.tvError);
        llSessionTab = root.findViewById(R.id.llSessionTab);
        llStatsTab = root.findViewById(R.id.llStatsTab);
        boxStartSession = root.findViewById(R.id.boxStartSession);
        boxRecentSessions = root.findViewById(R.id.boxRecentSessions);
        llRecentSessionsContainer = root.findViewById(R.id.llRecentSessionsContainer);
        tvRecentSessionsGuide = root.findViewById(R.id.tvRecentSessionsGuide);
        btnViewAllSessions = root.findViewById(R.id.btnViewAllSessions);
        boxLiveSession = root.findViewById(R.id.boxLiveSession);
        tvLessonName = root.findViewById(R.id.tvLessonName);
        chipDur5 = root.findViewById(R.id.chipDur5);
        chipDur10 = root.findViewById(R.id.chipDur10);
        chipDur15 = root.findViewById(R.id.chipDur15);
        tvSessionCountdown = root.findViewById(R.id.tvSessionCountdown);
        tvQrRefresh = root.findViewById(R.id.tvQrRefresh);
        tvPinCode = root.findViewById(R.id.tvPinCode);
        tvLiveCounter = root.findViewById(R.id.tvLiveCounter);
        ivQrCode = root.findViewById(R.id.ivQrCode);
        etSearchStudent = root.findViewById(R.id.etSearchStudent);
        chipLiveAll = root.findViewById(R.id.chipLiveAll);
        chipLiveChecked = root.findViewById(R.id.chipLiveChecked);
        chipLiveAbsent = root.findViewById(R.id.chipLiveAbsent);

        RecyclerView rvLive = root.findViewById(R.id.rvLiveStudents);
        rvLive.setLayoutManager(new LinearLayoutManager(requireContext()));
        liveAdapter = new LiveAttendanceAdapter(this::showManualStatusDialog);
        rvLive.setAdapter(liveAdapter);

        chipStatsBySession = root.findViewById(R.id.chipStatsBySession);
        chipStatsByMonth = root.findViewById(R.id.chipStatsByMonth);
        boxMonthStepper = root.findViewById(R.id.boxMonthStepper);
        tvStatsMonth = root.findViewById(R.id.tvStatsMonth);
        cardStatsOverview = root.findViewById(R.id.cardStatsOverview);
        tvAvgRate = root.findViewById(R.id.tvAvgRate);
        tvWarningCount = root.findViewById(R.id.tvWarningCount);
        tvEmptyStats = root.findViewById(R.id.tvEmptyStats);
        rvStatsList = root.findViewById(R.id.rvStatsList);
        rvStatsList.setLayoutManager(new LinearLayoutManager(requireContext()));
    }

    private void setupListeners(View root) {
        tabAttendance.setOnClickListener(v -> {
            currentTab = TAB_ATTENDANCE;
            styleMainTabs();
            if (selectedCourseId != null) loadSelectedCourseData();
        });
        tabStats.setOnClickListener(v -> {
            currentTab = TAB_STATS;
            stopLiveTimers();
            styleMainTabs();
            if (selectedCourseId != null) loadSelectedCourseData();
        });

        root.findViewById(R.id.boxCourse).setOnClickListener(v -> showCoursePicker());
        root.findViewById(R.id.boxLesson).setOnClickListener(v -> showLessonPicker());
        root.findViewById(R.id.btnRetry).setOnClickListener(v -> {
            if (courses.isEmpty()) loadCourses();
            else loadSelectedCourseData();
        });

        chipDur5.setOnClickListener(v -> { durationMinutes = 5; styleDurationChips(); });
        chipDur10.setOnClickListener(v -> { durationMinutes = 10; styleDurationChips(); });
        chipDur15.setOnClickListener(v -> { durationMinutes = 15; styleDurationChips(); });
        root.findViewById(R.id.btnStartSession).setOnClickListener(v -> createSession());
        if (btnViewAllSessions != null) {
            btnViewAllSessions.setOnClickListener(v -> {
                currentTab = TAB_STATS;
                statsSubTab = STATS_SESSION;
                stopLiveTimers();
                styleMainTabs();
                styleStatsSubTabs();
                renderStats();
            });
        }

        ivQrCode.setOnClickListener(v -> showFullscreenQr());
        root.findViewById(R.id.btnCopyPin).setOnClickListener(v -> copyPin());
        root.findViewById(R.id.btnExtendSession).setOnClickListener(v -> extendSession());
        root.findViewById(R.id.btnCloseSession).setOnClickListener(v -> confirmCloseSession());

        chipLiveAll.setOnClickListener(v -> { liveFilter = LIVE_ALL; styleLiveFilterChips(); renderLiveStudents(); });
        chipLiveChecked.setOnClickListener(v -> { liveFilter = LIVE_CHECKED; styleLiveFilterChips(); renderLiveStudents(); });
        chipLiveAbsent.setOnClickListener(v -> { liveFilter = LIVE_ABSENT; styleLiveFilterChips(); renderLiveStudents(); });

        etSearchStudent.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                searchQuery = s.toString().trim().toLowerCase(Locale.ROOT);
                renderLiveStudents();
            }
        });

        chipStatsBySession.setOnClickListener(v -> {
            statsSubTab = STATS_SESSION;
            styleStatsSubTabs();
            renderStats();
        });
        chipStatsByMonth.setOnClickListener(v -> {
            statsSubTab = STATS_MONTH;
            styleStatsSubTabs();
            renderStats();
        });
        root.findViewById(R.id.btnPrevMonth).setOnClickListener(v -> {
            statsMonthCal.add(Calendar.MONTH, -1);
            updateStatsMonthLabel();
            loadMonthlyStats();
        });
        root.findViewById(R.id.btnNextMonth).setOnClickListener(v -> {
            statsMonthCal.add(Calendar.MONTH, 1);
            updateStatsMonthLabel();
            loadMonthlyStats();
        });
    }

    private void loadCourses() {
        showLoading(true);
        if (coursesCall != null) coursesCall.cancel();
        coursesCall = ApiClient.get(requireContext()).getMyCourses();
        coursesCall.enqueue(new Callback<ApiResponse<List<CourseItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<CourseItem>>> call,
                                   @NonNull Response<ApiResponse<List<CourseItem>>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    courses.clear();
                    courses.addAll(res.body().getData());
                    if (courses.isEmpty()) {
                        showLoading(false);
                        tvCourseName.setText("Chưa có lớp phụ trách");
                        return;
                    }
                    CourseItem picked = pickDefaultCourse();
                    selectedCourseId = picked.getId();
                    tvCourseName.setText(picked.getCourseName());
                    loadSelectedCourseData();
                } else {
                    showError(ApiErrors.messageOf(res, "Không tải được danh sách lớp"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<CourseItem>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                showError(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private CourseItem pickDefaultCourse() {
        if (selectedCourseId != null) {
            for (CourseItem c : courses) {
                if (selectedCourseId.equals(c.getId())) return c;
            }
        }
        for (CourseItem c : courses) {
            if (!c.isFinished()) return c;
        }
        return courses.get(0);
    }

    private void showCoursePicker() {
        if (!isAdded() || courses.isEmpty()) return;
        String[] labels = new String[courses.size()];
        int checked = 0;
        for (int i = 0; i < courses.size(); i++) {
            CourseItem c = courses.get(i);
            labels[i] = c.getCourseName() != null ? c.getCourseName() : "Lớp #" + c.getId();
            if (selectedCourseId != null && selectedCourseId.equals(c.getId())) checked = i;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chọn lớp phụ trách")
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    CourseItem c = courses.get(which);
                    selectedCourseId = c.getId();
                    tvCourseName.setText(labels[which]);
                    selectedLessonId = null;
                    activeSession = null;
                    stopLiveTimers();
                    d.dismiss();
                    loadSelectedCourseData();
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void loadSelectedCourseData() {
        if (selectedCourseId == null) return;
        if (currentTab == TAB_ATTENDANCE) {
            fetchSessionsAndAutoSelect();
            fetchLessons();
        } else {
            renderStats();
        }
    }

    private void fetchSessionsAndAutoSelect() {
        if (selectedCourseId == null) return;
        showLoading(true);
        if (sessionsCall != null) sessionsCall.cancel();
        sessionsCall = ApiClient.get(requireContext()).getAttendanceSessions(selectedCourseId);
        sessionsCall.enqueue(new Callback<ApiResponse<List<AttendanceSessionItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<AttendanceSessionItem>>> call,
                                   @NonNull Response<ApiResponse<List<AttendanceSessionItem>>> res) {
                if (!isAdded() || getView() == null) return;
                showLoading(false);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    sessions.clear();
                    sessions.addAll(res.body().getData());
                    activeSession = null;
                    for (AttendanceSessionItem s : sessions) {
                        if (s.isOpen()) {
                            activeSession = s;
                            break;
                        }
                    }
                    if (currentTab == TAB_ATTENDANCE) {
                        if (activeSession != null) {
                            if (boxRecentSessions != null) boxRecentSessions.setVisibility(View.GONE);
                            bindOpenSession(activeSession);
                            fetchLive(activeSession.getId(), true);
                            startLiveTimers();
                        } else {
                            stopLiveTimers();
                            boxLiveSession.setVisibility(View.GONE);
                            boxStartSession.setVisibility(View.VISIBLE);
                            bindRecentSessionsBox();
                        }
                    } else if (statsSubTab == STATS_SESSION) {
                        bindSessionHistoryList();
                    }
                } else {
                    showError(ApiErrors.messageOf(res, "Không tải được phiên điểm danh"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<AttendanceSessionItem>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                showError(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void fetchLessons() {
        if (selectedCourseId == null) return;
        if (lessonsCall != null) lessonsCall.cancel();
        lessonsCall = ApiClient.get(requireContext()).getCourseLessons(selectedCourseId);
        lessonsCall.enqueue(new Callback<ApiResponse<List<LessonItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<LessonItem>>> call,
                                   @NonNull Response<ApiResponse<List<LessonItem>>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    courseLessons.clear();
                    for (LessonItem l : res.body().getData()) {
                        if (!"CANCELED".equals(l.getStatus())) courseLessons.add(l);
                    }
                    autoMatchLesson();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<LessonItem>>> call, @NonNull Throwable t) { }
        });
    }

    private void autoMatchLesson() {
        long now = System.currentTimeMillis();
        LessonItem best = null;
        long bestDiff = Long.MAX_VALUE;
        for (LessonItem l : courseLessons) {
            Date start = HomeFormat.parse(l.getStartTime());
            if (start == null) continue;
            long diff = Math.abs(start.getTime() - now);
            if (diff <= 3L * 60L * 60L * 1000L && diff < bestDiff) {
                bestDiff = diff;
                best = l;
            }
        }
        if (best != null) {
            selectedLessonId = best.getId();
            tvLessonName.setText(formatLessonLabel(best));
        } else {
            selectedLessonId = null;
            tvLessonName.setText("Tự do (không gắn buổi học)");
        }
    }

    private void showLessonPicker() {
        if (!isAdded()) return;
        String[] labels = new String[courseLessons.size() + 1];
        labels[0] = "Tự do (không gắn buổi học)";
        int checked = 0;
        for (int i = 0; i < courseLessons.size(); i++) {
            LessonItem l = courseLessons.get(i);
            labels[i + 1] = formatLessonLabel(l);
            if (selectedLessonId != null && selectedLessonId.equals(l.getId())) checked = i + 1;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chọn buổi học")
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    if (which == 0) {
                        selectedLessonId = null;
                    } else {
                        selectedLessonId = courseLessons.get(which - 1).getId();
                    }
                    tvLessonName.setText(labels[which]);
                    d.dismiss();
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void createSession() {
        if (selectedCourseId == null) return;
        showLoading(true);
        if (sessionActionCall != null) sessionActionCall.cancel();
        sessionActionCall = ApiClient.get(requireContext())
                .createAttendanceSession(new CreateSessionRequest(selectedCourseId, selectedLessonId, durationMinutes));
        sessionActionCall.enqueue(new Callback<ApiResponse<AttendanceSessionItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AttendanceSessionItem>> call,
                                   @NonNull Response<ApiResponse<AttendanceSessionItem>> res) {
                if (!isAdded() || getView() == null) return;
                showLoading(false);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    activeSession = res.body().getData();
                    bindOpenSession(activeSession);
                    fetchLive(activeSession.getId(), true);
                    startLiveTimers();
                } else {
                    toast(ApiErrors.messageOf(res, "Không mở được phiên điểm danh"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AttendanceSessionItem>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                showLoading(false);
                toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void bindOpenSession(AttendanceSessionItem session) {
        boxStartSession.setVisibility(View.GONE);
        boxLiveSession.setVisibility(View.VISIBLE);
        tvPinCode.setText(session.getPinCode() != null ? session.getPinCode() : "------");
        Date exp = HomeFormat.parse(session.getExpiresAt());
        if (exp != null) expiresAtMillis = exp.getTime();
        if (session.getQrExpiresInSeconds() > 0) {
            qrSecondsLeft = session.getQrExpiresInSeconds();
        } else if (qrSecondsLeft <= 0) {
            qrSecondsLeft = 30;
        }
        renderQrBitmap(session.getQrPayload());
        if (dialogQrPin != null) dialogQrPin.setText("Mã PIN: " + tvPinCode.getText());
    }

    private void renderQrBitmap(String payload) {
        if (payload == null || payload.isEmpty()) return;
        if (payload.equals(lastQrPayload) && currentQrBitmap != null) return;
        lastQrPayload = payload;
        try {
            BarcodeEncoder encoder = new BarcodeEncoder();
            currentQrBitmap = encoder.encodeBitmap(payload, BarcodeFormat.QR_CODE, 600, 600);
            if (ivQrCode != null) ivQrCode.setImageBitmap(currentQrBitmap);
            if (dialogQrImage != null) dialogQrImage.setImageBitmap(currentQrBitmap);
        } catch (Exception ignored) {
        }
    }

    private void fetchLive(long sessionId, boolean resetQrCountdownIfPayloadChanged) {
        if (liveCall != null) liveCall.cancel();
        liveCall = ApiClient.get(requireContext()).getAttendanceLive(sessionId);
        liveCall.enqueue(new Callback<ApiResponse<AttendanceLiveResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AttendanceLiveResponse>> call,
                                   @NonNull Response<ApiResponse<AttendanceLiveResponse>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    AttendanceLiveResponse data = res.body().getData();
                    if (data.getSession() != null) {
                        activeSession = data.getSession();
                        bindOpenSession(activeSession);
                        if (!activeSession.isOpen()) {
                            stopLiveTimers();
                            fetchSessionsAndAutoSelect();
                            return;
                        }
                    }
                    liveStudents.clear();
                    if (data.getStudents() != null) liveStudents.addAll(data.getStudents());
                    tvLiveCounter.setText(data.getPresentCount() + "/" + data.getTotal() + " đã vào");
                    renderLiveStudents();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AttendanceLiveResponse>> call, @NonNull Throwable t) { }
        });
    }

    private void renderLiveStudents() {
        List<LiveStudentItem> filtered = new ArrayList<>();
        for (LiveStudentItem s : liveStudents) {
            String name = s.getFullName() != null ? s.getFullName().toLowerCase(Locale.ROOT) : "";
            if (!searchQuery.isEmpty() && !name.contains(searchQuery)) continue;
            String st = s.getStatus();
            boolean checkedIn = "PRESENT".equals(st) || "LATE".equals(st);
            if (liveFilter == LIVE_CHECKED && !checkedIn) continue;
            if (liveFilter == LIVE_ABSENT && checkedIn) continue;
            filtered.add(s);
        }
        if (liveAdapter != null) liveAdapter.setItems(filtered);
    }

    private void showManualStatusDialog(LiveStudentItem student) {
        if (!isAdded() || activeSession == null || student.getStudentId() == null) return;
        final String[] labels = {"Có mặt", "Đi muộn", "Có phép", "Vắng"};
        final String[] codes = {"PRESENT", "LATE", "EXCUSED", "ABSENT"};
        int checked = 3;
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(student.getStatus())) { checked = i; break; }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(student.getFullName())
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    d.dismiss();
                    updateStudentRecord(student.getStudentId(), codes[which]);
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void updateStudentRecord(long studentId, String status) {
        if (activeSession == null) return;
        if (voidCall != null) voidCall.cancel();
        voidCall = ApiClient.get(requireContext())
                .updateAttendanceRecord(new UpdateRecordRequest(activeSession.getId(), studentId, status));
        voidCall.enqueue(new Callback<ApiResponse<Void>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Void>> call, @NonNull Response<ApiResponse<Void>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful()) {
                    toast("Đã cập nhật trạng thái");
                    fetchLive(activeSession.getId(), false);
                } else {
                    toast(ApiErrors.messageOf(res, "Không cập nhật được"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Void>> call, @NonNull Throwable t) {
                if (!call.isCanceled() && isAdded()) toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void extendSession() {
        if (activeSession == null) return;
        if (sessionActionCall != null) sessionActionCall.cancel();
        sessionActionCall = ApiClient.get(requireContext())
                .extendAttendanceSession(activeSession.getId(), new ExtendSessionRequest(5));
        sessionActionCall.enqueue(new Callback<ApiResponse<AttendanceSessionItem>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AttendanceSessionItem>> call,
                                   @NonNull Response<ApiResponse<AttendanceSessionItem>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    activeSession = res.body().getData();
                    bindOpenSession(activeSession);
                    toast("Đã gia hạn thêm 5 phút");
                } else {
                    toast(ApiErrors.messageOf(res, "Không gia hạn được"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AttendanceSessionItem>> call, @NonNull Throwable t) {
                if (!call.isCanceled() && isAdded()) toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void confirmCloseSession() {
        if (!isAdded() || activeSession == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Đóng phiên điểm danh?")
                .setMessage("Học viên chưa quét mã sẽ được ghi nhận Vắng. Bạn vẫn có thể chỉnh tay ở phần Thống kê.")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Đóng phiên", (d, w) -> closeSession())
                .show();
    }

    private void closeSession() {
        if (activeSession == null) return;
        long closedId = activeSession.getId();
        if (voidCall != null) voidCall.cancel();
        voidCall = ApiClient.get(requireContext()).closeAttendanceSession(closedId);
        voidCall.enqueue(new Callback<ApiResponse<Void>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Void>> call, @NonNull Response<ApiResponse<Void>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful()) {
                    toast("Đã đóng phiên điểm danh");
                    activeSession = null;
                    stopLiveTimers();
                    dismissFullscreenQr();
                    fetchSessionsAndAutoSelect();
                } else {
                    toast(ApiErrors.messageOf(res, "Không đóng được phiên"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Void>> call, @NonNull Throwable t) {
                if (!call.isCanceled() && isAdded()) toast(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void copyPin() {
        if (activeSession == null || activeSession.getPinCode() == null) return;
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("PIN", activeSession.getPinCode()));
            toast("Đã sao chép mã PIN: " + activeSession.getPinCode());
        }
    }

    private void showFullscreenQr() {
        if (!isAdded() || currentQrBitmap == null) return;
        dismissFullscreenQr();

        Dialog d = new Dialog(requireContext(), android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        android.widget.LinearLayout box = new android.widget.LinearLayout(requireContext());
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setGravity(android.view.Gravity.CENTER);
        box.setBackgroundColor(Color.WHITE);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(requireContext());
        title.setText(tvCourseName != null ? tvCourseName.getText() : "Mã QR điểm danh");
        title.setTextSize(18f);
        title.setTextColor(Color.parseColor("#18181B"));
        title.setGravity(android.view.Gravity.CENTER);
        box.addView(title);

        ImageView img = new ImageView(requireContext());
        int size = Math.round(300 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout.LayoutParams imgLp = new android.widget.LinearLayout.LayoutParams(size, size);
        imgLp.topMargin = pad;
        img.setLayoutParams(imgLp);
        img.setImageBitmap(currentQrBitmap);
        box.addView(img);

        TextView pin = new TextView(requireContext());
        pin.setText("Mã PIN: " + (activeSession != null ? activeSession.getPinCode() : ""));
        pin.setTextSize(26f);
        pin.setTextColor(Color.parseColor("#3B2A78"));
        pin.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams pinLp = new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pinLp.topMargin = pad;
        pin.setLayoutParams(pinLp);
        box.addView(pin);

        TextView sub = new TextView(requireContext());
        sub.setTextSize(13f);
        sub.setTextColor(Color.parseColor("#6B7280"));
        sub.setGravity(android.view.Gravity.CENTER);
        box.addView(sub);

        TextView closeHint = new TextView(requireContext());
        closeHint.setText("Chạm vào màn hình để đóng");
        closeHint.setTextSize(13f);
        closeHint.setTextColor(Color.parseColor("#7E65DC"));
        android.widget.LinearLayout.LayoutParams closeLp = new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        closeLp.topMargin = pad;
        closeHint.setLayoutParams(closeLp);
        box.addView(closeHint);

        box.setOnClickListener(v -> d.dismiss());
        d.setContentView(box);

        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.WHITE));
            WindowManager.LayoutParams lp = w.getAttributes();
            originalBrightness = lp.screenBrightness;
            lp.screenBrightness = 1.0f;
            w.setAttributes(lp);
        }
        d.setOnDismissListener(dlg -> {
            if (d.getWindow() != null) {
                WindowManager.LayoutParams lp = d.getWindow().getAttributes();
                lp.screenBrightness = originalBrightness;
                d.getWindow().setAttributes(lp);
            }
            dialogQrImage = null;
            dialogQrPin = null;
            dialogQrCountdown = null;
            qrFullscreenDialog = null;
        });

        dialogQrImage = img;
        dialogQrPin = pin;
        dialogQrCountdown = sub;
        qrFullscreenDialog = d;
        d.show();
    }

    private void dismissFullscreenQr() {
        if (qrFullscreenDialog != null && qrFullscreenDialog.isShowing()) {
            qrFullscreenDialog.dismiss();
        }
        dialogQrImage = null;
        dialogQrPin = null;
        dialogQrCountdown = null;
        qrFullscreenDialog = null;
    }

    private void renderStats() {
        if (statsSubTab == STATS_SESSION) {
            boxMonthStepper.setVisibility(View.GONE);
            cardStatsOverview.setVisibility(View.GONE);
            if (sessions.isEmpty()) fetchSessionsAndAutoSelect();
            else bindSessionHistoryList();
        } else {
            boxMonthStepper.setVisibility(View.VISIBLE);
            loadMonthlyStats();
        }
    }

    private void bindSessionHistoryList() {
        showLoading(false);
        tvEmptyStats.setVisibility(sessions.isEmpty() ? View.VISIBLE : View.GONE);
        rvStatsList.setAdapter(new SessionHistoryAdapter(sessions, s -> {
            if (selectedCourseId != null && s.getId() != null) {
                openChild(AttendanceSessionSummaryFragment.newInstance(s.getId(), selectedCourseId));
            }
        }));
    }

    private void loadMonthlyStats() {
        if (selectedCourseId == null) return;
        showLoading(true);
        Calendar fromCal = (Calendar) statsMonthCal.clone();
        fromCal.set(Calendar.DAY_OF_MONTH, 1);
        Calendar toCal = (Calendar) statsMonthCal.clone();
        toCal.set(Calendar.DAY_OF_MONTH, toCal.getActualMaximum(Calendar.DAY_OF_MONTH));

        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        fmt.setTimeZone(VN_TZ);
        String from = fmt.format(fromCal.getTime());
        String to = fmt.format(toCal.getTime());

        if (statsCall != null) statsCall.cancel();
        statsCall = ApiClient.get(requireContext()).getAttendanceStats(selectedCourseId, from, to);
        statsCall.enqueue(new Callback<ApiResponse<AttendanceMatrixResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AttendanceMatrixResponse>> call,
                                   @NonNull Response<ApiResponse<AttendanceMatrixResponse>> res) {
                if (!isAdded() || getView() == null) return;
                showLoading(false);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    AttendanceMatrixResponse data = res.body().getData();
                    List<AttendanceMatrixResponse.MatrixStudent> students =
                            data.getStudents() != null ? data.getStudents() : new ArrayList<>();
                    cardStatsOverview.setVisibility(students.isEmpty() ? View.GONE : View.VISIBLE);
                    tvAvgRate.setText(Math.round(data.getAvgAttendanceRate()) + "%");
                    tvWarningCount.setText(data.getWarningCount() + " học viên");
                    tvEmptyStats.setVisibility(students.isEmpty() ? View.VISIBLE : View.GONE);
                    rvStatsList.setAdapter(new MatrixStudentAdapter(students));
                } else {
                    showError(ApiErrors.messageOf(res, "Không tải được thống kê chuyên cần"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AttendanceMatrixResponse>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                showError(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void updateStatsMonthLabel() {
        if (tvStatsMonth == null) return;
        int m = statsMonthCal.get(Calendar.MONTH) + 1;
        int y = statsMonthCal.get(Calendar.YEAR);
        tvStatsMonth.setText(String.format(Locale.US, "Tháng %02d/%d", m, y));
    }

    private void styleMainTabs() {
        stylePill(tabAttendance, currentTab == TAB_ATTENDANCE);
        stylePill(tabStats, currentTab == TAB_STATS);
        llSessionTab.setVisibility(currentTab == TAB_ATTENDANCE ? View.VISIBLE : View.GONE);
        llStatsTab.setVisibility(currentTab == TAB_STATS ? View.VISIBLE : View.GONE);
    }

    private void styleDurationChips() {
        styleChip(chipDur5, durationMinutes == 5);
        styleChip(chipDur10, durationMinutes == 10);
        styleChip(chipDur15, durationMinutes == 15);
    }

    private void styleLiveFilterChips() {
        styleChip(chipLiveAll, liveFilter == LIVE_ALL);
        styleChip(chipLiveChecked, liveFilter == LIVE_CHECKED);
        styleChip(chipLiveAbsent, liveFilter == LIVE_ABSENT);
    }

    private void styleStatsSubTabs() {
        styleChip(chipStatsBySession, statsSubTab == STATS_SESSION);
        styleChip(chipStatsByMonth, statsSubTab == STATS_MONTH);
    }

    private void stylePill(TextView tab, boolean active) {
        if (active) {
            tab.setBackgroundResource(R.drawable.bg_round_12);
            tab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
            tab.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        } else {
            tab.setBackground(null);
            tab.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
        }
    }

    private void bindRecentSessionsBox() {
        if (boxRecentSessions == null || llRecentSessionsContainer == null || tvRecentSessionsGuide == null) return;
        boxRecentSessions.setVisibility(View.VISIBLE);
        llRecentSessionsContainer.removeAllViews();
        if (sessions.isEmpty()) {
            tvRecentSessionsGuide.setVisibility(View.VISIBLE);
            llRecentSessionsContainer.setVisibility(View.GONE);
            if (btnViewAllSessions != null) btnViewAllSessions.setVisibility(View.GONE);
            return;
        }
        tvRecentSessionsGuide.setVisibility(View.GONE);
        llRecentSessionsContainer.setVisibility(View.VISIBLE);
        if (btnViewAllSessions != null) btnViewAllSessions.setVisibility(View.VISIBLE);
        int limit = Math.min(3, sessions.size());
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < limit; i++) {
            AttendanceSessionItem s = sessions.get(i);
            View item = inflater.inflate(R.layout.item_attendance_session, llRecentSessionsContainer, false);
            TextView tvDate = item.findViewById(R.id.tvSessionDate);
            TextView tvSummary = item.findViewById(R.id.tvSessionSummary);
            TextView tvStatus = item.findViewById(R.id.tvSessionStatus);
            tvDate.setText(HomeFormat.dateTime(s.getStartTime()));
            tvSummary.setText("Sĩ số lớp: " + s.getStudentCount() + " học viên");
            if (s.isOpen()) {
                StatusChip.apply(tvStatus, "Đang mở", StatusChip.Variant.PRIMARY);
            } else {
                StatusChip.apply(tvStatus, "Đã đóng", StatusChip.Variant.NEUTRAL);
            }
            item.setOnClickListener(v -> {
                if (selectedCourseId != null && s.getId() != null) {
                    openChild(AttendanceSessionSummaryFragment.newInstance(s.getId(), selectedCourseId));
                }
            });
            llRecentSessionsContainer.addView(item);
        }
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chip.setTextColor(ContextCompat.getColor(requireContext(),
                active ? R.color.white : R.color.color_text_secondary));
    }

    private void showLoading(boolean loading) {
        if (progressLoading != null) progressLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading && llError != null) llError.setVisibility(View.GONE);
    }

    private void showError(String msg) {
        showLoading(false);
        if (llError != null) llError.setVisibility(View.VISIBLE);
        if (tvError != null) tvError.setText(msg);
    }

    private void startLiveTimers() {
        stopLiveTimers();
        handler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
        handler.post(tickRunnable);
    }

    private void stopLiveTimers() {
        handler.removeCallbacks(pollRunnable);
        handler.removeCallbacks(tickRunnable);
    }

    private void cancelAllCalls() {
        if (coursesCall != null) coursesCall.cancel();
        if (sessionsCall != null) sessionsCall.cancel();
        if (lessonsCall != null) lessonsCall.cancel();
        if (liveCall != null) liveCall.cancel();
        if (sessionActionCall != null) sessionActionCall.cancel();
        if (voidCall != null) voidCall.cancel();
        if (statsCall != null) statsCall.cancel();
    }

    private String formatLessonLabel(LessonItem l) {
        String time = HomeFormat.dateTime(l.getStartTime());
        String topic = l.getTopic() != null && !l.getTopic().isEmpty() ? " · " + l.getTopic() : "";
        return time + topic;
    }

    private void openChild(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }

    private void toast(String msg) {
        if (isAdded()) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
    }

    private static class SessionHistoryAdapter extends RecyclerView.Adapter<SessionHistoryAdapter.VH> {
        interface OnClick { void onClick(AttendanceSessionItem item); }
        private final List<AttendanceSessionItem> items;
        private final OnClick onClick;

        SessionHistoryAdapter(List<AttendanceSessionItem> items, OnClick onClick) {
            this.items = items;
            this.onClick = onClick;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_attendance_session, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            AttendanceSessionItem s = items.get(pos);
            h.tvDate.setText(HomeFormat.dateTime(s.getStartTime()));
            h.tvSummary.setText("Sĩ số lớp: " + s.getStudentCount() + " học viên");
            if (s.isOpen()) {
                StatusChip.apply(h.tvStatus, "Đang mở", StatusChip.Variant.PRIMARY);
            } else {
                StatusChip.apply(h.tvStatus, "Đã đóng", StatusChip.Variant.NEUTRAL);
            }
            h.itemView.setOnClickListener(v -> onClick.onClick(s));
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvDate, tvSummary, tvStatus;
            VH(@NonNull View v) {
                super(v);
                tvDate = v.findViewById(R.id.tvSessionDate);
                tvSummary = v.findViewById(R.id.tvSessionSummary);
                tvStatus = v.findViewById(R.id.tvSessionStatus);
            }
        }
    }

    private static class MatrixStudentAdapter extends RecyclerView.Adapter<MatrixStudentAdapter.VH> {
        private final List<AttendanceMatrixResponse.MatrixStudent> items;
        MatrixStudentAdapter(List<AttendanceMatrixResponse.MatrixStudent> items) { this.items = items; }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_attendance_matrix_student, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            AttendanceMatrixResponse.MatrixStudent s = items.get(pos);
            h.tvName.setText(s.getFullName());
            int absentPct = Math.round((float) s.getAbsentRate());
            if (s.isWarning()) {
                StatusChip.apply(h.tvBadge, "Vắng " + absentPct + "%", StatusChip.Variant.DANGER);
            } else {
                StatusChip.apply(h.tvBadge, "Vắng " + absentPct + "%", StatusChip.Variant.SUCCESS);
            }
            h.tvBreakdown.setText(String.format(Locale.US,
                    "Có mặt: %d  ·  Muộn: %d  ·  Có phép: %d  ·  Vắng: %d",
                    s.getPresent(), s.getLate(), s.getExcused(), s.getAbsent()));
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvName, tvBadge, tvBreakdown;
            VH(@NonNull View v) {
                super(v);
                tvName = v.findViewById(R.id.tvStudentName);
                tvBadge = v.findViewById(R.id.tvWarningBadge);
                tvBreakdown = v.findViewById(R.id.tvBreakdown);
            }
        }
    }
}
