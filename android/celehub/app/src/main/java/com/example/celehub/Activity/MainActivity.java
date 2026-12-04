package com.example.celehub.Activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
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

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        // Ẩn thanh điều hướng khi bàn phím mở
        final View mainRoot = findViewById(R.id.mainRoot);
        mainRoot.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            Rect visible = new Rect();
            mainRoot.getWindowVisibleDisplayFrame(visible);

            // 1) Bàn phím đang mở? (chiếm hơn 15% chiều cao màn hình)
            int screenHeight = getResources().getDisplayMetrics().heightPixels;
            boolean keyboardOpen = (screenHeight - visible.bottom) > screenHeight * 0.15;

            int navTarget = keyboardOpen ? View.GONE : View.VISIBLE;
            if (bottomNav.getVisibility() != navTarget) {
                bottomNav.setVisibility(navTarget);
            }

            // 2) Phần đáy của vùng nội dung đang bị bàn phím che bao nhiêu thì chừa bấy nhiêu
            int[] location = new int[2];
            mainRoot.getLocationOnScreen(location);
            int rootBottom = location[1] + mainRoot.getHeight();
            int padding = keyboardOpen ? Math.max(0, rootBottom - visible.bottom) : 0;

            if (mainRoot.getPaddingBottom() != padding) {
                mainRoot.setPadding(mainRoot.getPaddingLeft(), mainRoot.getPaddingTop(),
                        mainRoot.getPaddingRight(), padding);
            }
        });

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
            bottomNav.setSelectedItemId(R.id.nav_home);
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
        intent.removeExtra(CeLeHubMessagingService.EXTRA_FROM_PUSH);
        intent.removeExtra("google.message_id");
        intent.removeExtra("refType");
        intent.removeExtra("refId");
        intent.removeExtra("notificationId");

        NotificationRouter.route(this, SessionManager.get(this), refType, refId, null);
    }

    /** Mỗi tab tương ứng một Fragment. */
    private Fragment fragmentFor(int menuId) {
        if (menuId == R.id.nav_home) {
            return new HomeFragment();
        } else if (menuId == R.id.nav_courses) {
            return new CoursesFragment();
        } else if (menuId == R.id.nav_assignments) {
            boolean teacher = SessionManager.get(this).isTeacher();
            return teacher ? new TeacherAssignmentsFragment() : new AssignmentsFragment();
        } else if (menuId == R.id.nav_profile) {
            return new ProfileFragment();
        }
        return null;
    }
}
