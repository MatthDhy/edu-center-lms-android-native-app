package com.example.celehub.Activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.celehub.Data.SessionManager;
import com.example.celehub.Fragment.AssignmentsFragment;
import com.example.celehub.Fragment.CoursesFragment;
import com.example.celehub.Fragment.HomeFragment;
import com.example.celehub.Fragment.ProfileFragment;
import com.example.celehub.Fragment.TeacherAssignmentsFragment;
import com.example.celehub.R;
import com.example.celehub.Service.CeLeHubMessagingService;
import com.example.celehub.Util.NotificationRouter;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private Intent pendingPushIntent;
    private boolean pendingOpenQuiz = false;
    private boolean forceHideBottomNav = false;
    private boolean lastKeyboardOpen = false;
    private BottomNavigationView bottomNav;

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

         bottomNav = findViewById(R.id.bottomNav);
        // Ẩn thanh điều hướng khi bàn phím mở bằng WindowInsetsCompat (không đè lên adjustResize)
        final View mainRoot = findViewById(R.id.mainRoot);
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot, (v, insets) -> {
            lastKeyboardOpen = insets.isVisible(WindowInsetsCompat.Type.ime());
            int navTarget = (forceHideBottomNav || lastKeyboardOpen) ? View.GONE : View.VISIBLE;
            if (bottomNav.getVisibility() != navTarget) {
                bottomNav.setVisibility(navTarget);
            }
            return insets;
        });
        ViewCompat.requestApplyInsets(mainRoot);

        bottomNav.setOnItemSelectedListener(item -> {
            Fragment fragment = fragmentFor(item.getItemId());
            if (fragment == null) return false;
            FragmentManager fm = getSupportFragmentManager();
            if (fm.isStateSaved()) return false;

            fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            fm.beginTransaction()
                    .replace(R.id.fragmentContainer, fragment)
                    .commit();
            return true;
        });

        bottomNav.setOnItemReselectedListener(item -> {
            FragmentManager fm = getSupportFragmentManager();
            if (!fm.isStateSaved() && fm.getBackStackEntryCount() > 0) {
                fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            }
        });

        // Mở app lần đầu thì chọn sẵn tab Trang chủ
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragmentContainer, new HomeFragment())
                    .commit();
            bottomNav.getMenu().findItem(R.id.nav_home).setChecked(true);
            queuePushIntent(getIntent());   // app mở từ việc bấm thông báo
            askNotificationPermission();
        }

        // Thông báo đẩy: tạo kênh và gửi token máy lên server
        CeLeHubMessagingService.ensureChannel(this);
        CeLeHubMessagingService.registerCurrentToken(this);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        queuePushIntent(intent);   // đang mở sẵn mà bấm thông báo
    }

    @Override
    protected void onResumeFragments() {
        super.onResumeFragments();
        if (pendingPushIntent != null) {
            Intent intent = pendingPushIntent;
            pendingPushIntent = null;
            handlePushIntent(intent);
        }
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void queuePushIntent(Intent intent) {
        if (isPushIntent(intent)) {
            pendingPushIntent = intent;
        }
    }

    public static boolean isPushIntent(Intent intent) {
        if (intent == null) return false;
        return intent.getBooleanExtra(CeLeHubMessagingService.EXTRA_FROM_PUSH, false)
                || intent.hasExtra("google.message_id")
                || intent.hasExtra("refType");
    }

    /** Điều hướng khi mở từ thông báo đẩy; an toàn với lifecycle nhờ gọi trong onResumeFragments. */
    private void handlePushIntent(Intent intent) {
        if (!isPushIntent(intent)) return;

        String refType = intent.getStringExtra("refType");
        Long refId = NotificationRouter.parseRefId(intent.getStringExtra("refId"));
        Long courseId = NotificationRouter.parseRefId(intent.getStringExtra("courseId"));
        intent.removeExtra(CeLeHubMessagingService.EXTRA_FROM_PUSH);
        intent.removeExtra("google.message_id");
        intent.removeExtra("refType");
        intent.removeExtra("refId");
        intent.removeExtra("courseId");
        intent.removeExtra("notificationId");

        NotificationRouter.route(this, SessionManager.get(this), refType, refId, courseId, null);
    }
    public void setBottomNavHidden(boolean hidden) {
        this.forceHideBottomNav = hidden;
        if (bottomNav != null) {
            int target = (forceHideBottomNav || lastKeyboardOpen) ? View.GONE : View.VISIBLE;
            if (bottomNav.getVisibility() != target) {
                bottomNav.setVisibility(target);
            }
        }
    }

    public void navigateToAssignments(boolean openQuiz) {
        this.pendingOpenQuiz = openQuiz;
        bottomNav.setSelectedItemId(R.id.nav_assignments);
    }

    /** Mỗi tab tương ứng một Fragment. */
    private Fragment fragmentFor(int menuId) {
        if (menuId == R.id.nav_home) {
            return new HomeFragment();
        } else if (menuId == R.id.nav_courses) {
            return new CoursesFragment();
        } else if (menuId == R.id.nav_assignments) {
            boolean openQuiz = pendingOpenQuiz;
            pendingOpenQuiz = false;
            boolean teacher = SessionManager.get(this).isTeacher();
            return teacher
                    ? TeacherAssignmentsFragment.newInstance(openQuiz)
                    : AssignmentsFragment.newInstance(openQuiz);
        } else if (menuId == R.id.nav_profile) {
            return new ProfileFragment();
        }
        return null;
    }
}
