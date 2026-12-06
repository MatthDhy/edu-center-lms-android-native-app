package com.example.celehub.API;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

import com.example.celehub.Activity.LoginActivity;
import com.example.celehub.Activity.ResetPasswordActivity;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Service.CeLeHubMessagingService;

/**
 * Chạy trên MỌI lệnh gọi API:
 *  1) Tự gắn "Authorization: Bearer <token>" nếu đã đăng nhập.
 *  2) Nếu server trả 401 (token hết hạn / tài khoản bị khóa) thì xóa phiên và đưa về màn Login (chống gọi lặp).
 *  3) Nếu server trả 403 với thông báo bắt buộc đổi mật khẩu thì đưa sang ResetPasswordActivity.
 */
public class AuthInterceptor implements Interceptor {

    private static final AtomicBoolean REDIRECTING_401 = new AtomicBoolean(false);
    private static final AtomicBoolean REDIRECTING_403 = new AtomicBoolean(false);

    private final Context appContext;
    private final SessionManager session;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public AuthInterceptor(Context appContext, SessionManager session) {
        this.appContext = appContext;
        this.session = session;
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Request original = chain.request();
        String path = original.url().encodedPath();

        // Chính API đăng nhập thì không cần token, và 401 ở đây chỉ là "sai mật khẩu"
        if (path.endsWith("/api/auth/login")) {
            return chain.proceed(original);
        }

        String token = session.getToken();
        Request.Builder builder = original.newBuilder();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }

        Response response = chain.proceed(builder.build());

        if (response.code() == 401 && token != null) {
            session.clear();
            CeLeHubMessagingService.deleteLocalToken();
            if (REDIRECTING_401.compareAndSet(false, true)) {
                mainHandler.post(() -> {
                    Intent intent = new Intent(appContext, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    intent.putExtra(LoginActivity.EXTRA_SESSION_EXPIRED, true);
                    appContext.startActivity(intent);
                });
                mainHandler.postDelayed(() -> REDIRECTING_401.set(false), 2000L);
            }
        } else if (response.code() == 403 && token != null && !path.startsWith("/api/auth/")) {
            try {
                String body = response.peekBody(4096).string();
                if (body.contains("đổi mật khẩu") && REDIRECTING_403.compareAndSet(false, true)) {
                    session.setMustChangePassword(true);
                    mainHandler.post(() -> {
                        Intent intent = new Intent(appContext, ResetPasswordActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        intent.putExtra(ResetPasswordActivity.EXTRA_MODE, ResetPasswordActivity.MODE_FIRST_LOGIN);
                        appContext.startActivity(intent);
                    });
                    mainHandler.postDelayed(() -> REDIRECTING_403.set(false), 2000L);
                }
            } catch (IOException ignored) {
                // Không đọc được body thì bỏ qua
            }
        }
        return response;
    }
}
