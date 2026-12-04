package com.example.celehub.Data;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import com.example.celehub.Model.AuthResponse;
import com.example.celehub.Model.UserDto;

/**
 * Lưu token và thông tin người dùng sau khi đăng nhập, để lần sau mở app khỏi đăng nhập lại.
 * Dữ liệu được mã hóa bằng EncryptedSharedPreferences (AES256-GCM).
 */
public class SessionManager {

    private static final String TAG = "SessionManager";
    private static final String PREFS_NAME = "celehub_session_enc";
    private static final String LEGACY_PREFS_NAME = "celehub_session";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_ROLE = "role";
    private static final String KEY_MUST_CHANGE = "must_change_password";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_PHONE = "phone";
    private static final String KEY_AVATAR_URL = "avatar_url";

    private static SessionManager instance;
    private final SharedPreferences prefs;

    private SessionManager(Context context) {
        Context appContext = context.getApplicationContext();
        SharedPreferences resolved;
        try {
            MasterKey masterKey = new MasterKey.Builder(appContext)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            resolved = EncryptedSharedPreferences.create(
                    appContext,
                    PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
            appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply();
        } catch (Exception e) {
            Log.w(TAG, "Không khởi tạo được EncryptedSharedPreferences, dùng fallback", e);
            resolved = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE);
        }
        prefs = resolved;
    }

    public static synchronized SessionManager get(Context context) {
        if (instance == null) {
            instance = new SessionManager(context);
        }
        return instance;
    }

    /** Gọi ngay sau khi đăng nhập thành công. */
    public void saveLogin(AuthResponse auth) {
        prefs.edit()
                .putString(KEY_TOKEN, auth.getToken())
                .putString(KEY_ROLE, auth.getRole())
                .putBoolean(KEY_MUST_CHANGE, auth.isMustChangePassword())
                .apply();
        if (auth.getUser() != null) {
            saveUser(auth.getUser());
        }
    }

    /** Cập nhật thông tin người dùng (sau khi đăng nhập, hoặc sau khi gọi GET /api/users/me). */
    public void saveUser(UserDto user) {
        prefs.edit()
                .putLong(KEY_USER_ID, user.getId() != null ? user.getId() : -1L)
                .putString(KEY_FULL_NAME, user.getFullName())
                .putString(KEY_EMAIL, user.getEmail())
                .putString(KEY_PHONE, user.getPhone())
                .putString(KEY_AVATAR_URL, user.getAvatarUrl())
                .apply();
    }

    /** Đăng xuất hoặc phiên hết hạn: xóa sạch. */
    public void clear() {
        prefs.edit().clear().apply();
    }

    public String getToken() {
        return prefs.getString(KEY_TOKEN, null);
    }

    public boolean isLoggedIn() {
        return getToken() != null;
    }

    public boolean isMustChangePassword() {
        return prefs.getBoolean(KEY_MUST_CHANGE, false);
    }

    public void setMustChangePassword(boolean value) {
        prefs.edit().putBoolean(KEY_MUST_CHANGE, value).apply();
    }

    public String getRole() {
        return prefs.getString(KEY_ROLE, null);
    }

    public long getUserId() {
        return prefs.getLong(KEY_USER_ID, -1L);
    }

    public String getFullName() {
        String value = prefs.getString(KEY_FULL_NAME, "");
        return value == null ? "" : value;
    }

    public String getEmail() {
        String value = prefs.getString(KEY_EMAIL, "");
        return value == null ? "" : value;
    }

    public String getPhone() {
        String value = prefs.getString(KEY_PHONE, "");
        return value == null ? "" : value;
    }

    public String getAvatarUrl() {
        return prefs.getString(KEY_AVATAR_URL, null);
    }

    /** "Gia Huy" -> "GH", "Nguyễn Minh Nhật" -> "MN" (chữ cái đầu của từ tên đệm và tên chính). */
    public String getInitials() {
        String name = getFullName().trim();
        if (name.isEmpty()) return "?";
        String[] parts = name.split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase();
        }
        String middle = parts[parts.length - 2].substring(0, 1);
        String last = parts[parts.length - 1].substring(0, 1);
        return (middle + last).toUpperCase();
    }

    public boolean isTeacher() {
        return "TEACHER".equals(getRole());
    }

    public String getRoleLabel() {
        return isTeacher() ? "Giảng viên" : "Học viên";
    }

    public String getCodeLabel() {
        return isTeacher() ? "Mã giảng viên (không thể thay đổi)" : "Mã học viên (không thể thay đổi)";
    }

    public String getDisplayCode() {
        long id = getUserId();
        if (id < 0) return "";
        return String.format(isTeacher() ? "GV%04d" : "HV%04d", id);
    }
}
