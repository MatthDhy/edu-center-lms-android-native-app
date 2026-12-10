package com.example.celehub.Service;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.Activity.SplashActivity;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.RegisterDeviceRequest;
import com.example.celehub.R;

/**
 * Nhận thông báo đẩy từ Firebase.
 *  - App đóng hoặc chạy nền: hệ thống tự hiện thông báo (backend gửi kèm khối "notification").
 *  - App đang mở hoặc payload chỉ có data: onMessageReceived tự dựng thông báo.
 */
public class CeLeHubMessagingService extends FirebaseMessagingService {

    private static final String TAG = "CeLeHubPush";
    /** Trùng với kênh backend gửi (PushService) và meta-data trong manifest. */
    public static final String CHANNEL_ID = "celehub_default";
    public static final String CHANNEL_REMINDERS = "celehub_reminders";
    public static final String EXTRA_FROM_PUSH = "from_push";

    @Override
    public void onNewToken(@NonNull String token) {
        // Token đổi (cài lại app, xóa dữ liệu...) thì gửi lại nếu đang đăng nhập
        if (SessionManager.get(this).isLoggedIn()) registerToken(getApplicationContext(), token);
    }

    @SuppressLint("MissingPermission")
    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        if (!SessionManager.get(this).isLoggedIn()) {
            return;
        }
        RemoteMessage.Notification n = message.getNotification();
        Map<String, String> data = message.getData();

        String title = n != null && n.getTitle() != null ? n.getTitle() : data.get("title");
        String body = n != null && n.getBody() != null ? n.getBody() : data.get("body");
        if ((title == null || title.isEmpty()) && (body == null || body.isEmpty())) {
            return;
        }
        if (title == null || title.isEmpty()) {
            title = getString(R.string.app_name);
        }

        ensureChannel(this);

        Intent open = new Intent(this, SplashActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra(EXTRA_FROM_PUSH, true);
        for (Map.Entry<String, String> e : data.entrySet()) {
            open.putExtra(e.getKey(), e.getValue());   // type, courseId, refType, refId, notificationId
        }
        PendingIntent pending = PendingIntent.getActivity(this,
                (int) (System.currentTimeMillis() & 0x0FFFFFFF), open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String targetChannel = CHANNEL_REMINDERS.equals(data.get("channelId"))
                ? CHANNEL_REMINDERS : CHANNEL_ID;
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, targetChannel)
                .setSmallIcon(R.drawable.ic_nav_notifications)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pending);

        boolean allowed = Build.VERSION.SDK_INT < 33
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        if (allowed) {
            NotificationManagerCompat.from(this)
                    .notify((int) (System.currentTimeMillis() & 0x0FFFFFFF), builder.build());
        }
    }

    // ===================== Tiện ích gọi từ nơi khác =====================

    /** Android 8+ bắt buộc có kênh thông báo. */
    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = context.getSystemService(NotificationManager.class);
            if (nm == null) return;
            NotificationChannel defaultCh = new NotificationChannel(
                    CHANNEL_ID, "Thông báo CeLeHub", NotificationManager.IMPORTANCE_HIGH);
            NotificationChannel remindersCh = new NotificationChannel(
                    CHANNEL_REMINDERS, "Nhắc hạn nộp bài & kiểm tra", NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(defaultCh);
            nm.createNotificationChannel(remindersCh);
        }
    }

    /** Lấy token hiện tại và gửi lên server. Gọi khi vào MainActivity (sau đăng nhập hoặc mở lại app). */
    public static void registerCurrentToken(Context context) {
        Context app = context.getApplicationContext();
        try {
            FirebaseMessaging.getInstance().getToken()
                    .addOnSuccessListener(token -> registerToken(app, token));
        } catch (Exception e) {
            Log.w(TAG, "Firebase chưa được cấu hình, bỏ qua đăng ký thông báo đẩy", e);
        }
    }

    private static void registerToken(Context app, String token) {
        if (token == null || token.isEmpty()) return;
        ApiClient.get(app).registerDevice(new RegisterDeviceRequest(token))
                .enqueue(new Callback<ApiResponse<Void>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Void>> call, Response<ApiResponse<Void>> res) {
                        if (!res.isSuccessful()) {
                            Log.w(TAG, "Đăng ký FCM token thất bại: HTTP " + res.code());
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Void>> call, Throwable t) {
                        Log.w(TAG, "Không gửi được FCM token lên server", t);
                    }
                });
    }

    /**
     * Hủy đăng ký máy này trước khi đăng xuất (cần token còn hiệu lực), xong mới chạy done.
     * Lỗi gì cũng vẫn gọi done để việc đăng xuất không bị chặn.
     */
    public static void unregisterCurrentToken(Context context, Runnable done) {
        Context app = context.getApplicationContext();
        try {
            FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                if (!task.isSuccessful() || task.getResult() == null) {
                    done.run();
                    return;
                }
                ApiClient.get(app).unregisterDevice(task.getResult())
                        .enqueue(new Callback<ApiResponse<Void>>() {
                            @Override
                            public void onResponse(Call<ApiResponse<Void>> call, Response<ApiResponse<Void>> res) {
                                done.run();
                            }

                            @Override
                            public void onFailure(Call<ApiResponse<Void>> call, Throwable t) {
                                done.run();
                            }
                        });
            });
        } catch (Exception e) {
            done.run();
        }
    }

    /** Xóa FCM token cục bộ khi bị đăng xuất cưỡng bức (401) để tránh nhận push tài khoản cũ. */
    public static void deleteLocalToken() {
        try {
            FirebaseMessaging.getInstance().deleteToken();
        } catch (Exception e) {
            Log.w(TAG, "Không thể xóa FCM token cục bộ", e);
        }
    }
}
