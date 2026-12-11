package com.example.celehub.Fragment;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.celehub.API.ApiClient;
import com.example.celehub.Activity.LoginActivity;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.UserDto;
import com.example.celehub.R;
import com.example.celehub.Service.CeLeHubMessagingService;
import com.example.celehub.Util.ImageDisplay;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileFragment extends Fragment {

    private final List<Call<?>> activeCalls = new ArrayList<>();
    private SessionManager session;
    private ImageView ivAvatar;
    private TextView tvInitials, tvName, tvMeta, tvEmail, tvPhone;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);
        session = SessionManager.get(requireContext());

        ivAvatar = view.findViewById(R.id.ivProfileAvatar);
        tvInitials = view.findViewById(R.id.tvProfileInitials);
        tvName = view.findViewById(R.id.tvProfileName);
        tvMeta = view.findViewById(R.id.tvProfileMeta);
        tvEmail = view.findViewById(R.id.tvProfileEmail);
        tvPhone = view.findViewById(R.id.tvProfilePhone);

        applyStatusBarInset(view.findViewById(R.id.headerContainer));
        buildAccountGroup(view.findViewById(R.id.groupAccount));
        buildAppGroup(view.findViewById(R.id.groupApp));
        buildSupportGroup(view.findViewById(R.id.groupSupport));
        view.findViewById(R.id.btnLogout).setOnClickListener(v -> showLogoutDialog());

        // 1) Hiện ngay dữ liệu đã lưu lúc đăng nhập (không phải chờ mạng)
        bindUser();
        // 2) Rồi hỏi server lấy dữ liệu mới nhất (ví dụ admin vừa đổi số điện thoại hoặc avatar)
        refreshFromServer();

        return view;
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) {
            c.cancel();
        }
        activeCalls.clear();
        ivAvatar = null;
        tvInitials = null;
        tvName = null;
        tvMeta = null;
        tvEmail = null;
        tvPhone = null;
        super.onDestroyView();
    }

    // ------------------------------------------------------------------
    // Dữ liệu người dùng thật
    // ------------------------------------------------------------------

    /** Đổ dữ liệu trong SessionManager lên khối tím. */
    private void bindUser() {
        if (tvInitials == null) return;
        tvInitials.setText(session.getInitials());
        ImageDisplay.bindAvatar(ivAvatar, tvInitials, session.getAvatarUrl());
        tvName.setText(session.getFullName());
        tvMeta.setText(session.getDisplayCode() + " • " + session.getRoleLabel());
        tvEmail.setText(session.getEmail());

        String phone = session.getPhone();
        tvPhone.setText(phone.isEmpty() ? "Chưa cập nhật số điện thoại" : formatPhone(phone));
    }

    /** Gọi GET /api/users/me để làm mới thông tin. Lỗi mạng thì giữ nguyên dữ liệu cũ. */
    private void refreshFromServer() {
        Call<ApiResponse<UserDto>> call = ApiClient.get(requireContext()).getMe();
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<UserDto>>() {
            @Override
            public void onResponse(Call<ApiResponse<UserDto>> c,
                                   Response<ApiResponse<UserDto>> response) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (response.isSuccessful() && response.body() != null
                        && response.body().getData() != null) {
                    session.saveUser(response.body().getData());
                    bindUser();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UserDto>> c, Throwable t) {
                activeCalls.remove(c);
            }
        });
    }

    /** "0987654321" -> "0987 654 321". Số khác độ dài thì giữ nguyên. */
    private static String formatPhone(String phone) {
        if (phone.length() == 10) {
            return phone.substring(0, 4) + " " + phone.substring(4, 7) + " " + phone.substring(7);
        }
        return phone;
    }

    // ------------------------------------------------------------------
    // Các nhóm dòng
    // ------------------------------------------------------------------

    private void buildAccountGroup(LinearLayout group) {
        addRow(group, R.drawable.ic_nav_profile, "Thông tin cá nhân", null, true,
                () -> openChild(new EditProfileFragment()));
        addRow(group, R.drawable.ic_lock, "Đổi mật khẩu", null, true,
                () -> openChild(new ChangePasswordFragment()));
        addRow(group, R.drawable.ic_assessment,
                session.isTeacher() ? "Bảng điểm lớp học" : "Kết quả học tập", null, true,
                () -> openChild(session.isTeacher() ? new TeacherClassGradesFragment() : new GradesFragment()));
    }

    private void buildAppGroup(LinearLayout group) {
        addRow(group, R.drawable.ic_language, "Ngôn ngữ", "Tiếng Việt", true,
                () -> showInfoDialog("Ngôn ngữ hiển thị", "Ứng dụng hiện sử dụng hoàn toàn Tiếng Việt chuẩn xác."));
        addRow(group, R.drawable.ic_nav_notifications, "Thông báo", null, true,
                () -> openChild(new NotificationFragment()));
    }

    private void buildSupportGroup(LinearLayout group) {
        addRow(group, R.drawable.ic_call, "Hỗ trợ trung tâm", "Liên hệ văn phòng", true,
                () -> showInfoDialog("Thông tin hỗ trợ", "Vui lòng liên hệ văn phòng trung tâm CeLeHub hoặc giảng viên phụ trách lớp khi cần hỗ trợ học vụ và học phí."));
        addRow(group, R.drawable.ic_home_quiz, "Câu hỏi thường gặp (FAQ)", null, true,
                () -> showInfoDialog("Câu hỏi thường gặp", "• Điểm danh QR: Mở Trang chủ → Điểm danh để quét mã hoặc nhập PIN 6 số.\n• Nộp bài & Quiz: Kiểm tra mục Cần làm gấp trên Trang chủ hoặc tab Bài tập.\n• Học phí: Thanh toán qua VietQR và đối soát tự động sau vài giây."));
        addRow(group, R.drawable.ic_description, "Điều khoản & Quy chế lớp", null, true,
                () -> showInfoDialog("Điều khoản & Quy chế", "Bài kiểm tra (EXAM) giới hạn số lần thoát ứng dụng theo quy định của giảng viên. Đáp án được công bố theo chính sách từng đề."));
    }

    private void showInfoDialog(String title, String message) {
        if (!isAdded()) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Đóng", null)
                .show();
    }

    private void addRow(LinearLayout group, @DrawableRes int icon, String title,
                        @Nullable String value, boolean showChevron, Runnable onClick) {
        View row = inflateRow(group, icon, title);

        if (value != null) {
            TextView tvValue = row.findViewById(R.id.tvValue);
            tvValue.setText(value);
            tvValue.setVisibility(View.VISIBLE);
        }
        row.findViewById(R.id.ivChevron).setVisibility(showChevron ? View.VISIBLE : View.GONE);
        row.setOnClickListener(v -> onClick.run());
    }

    private View inflateRow(LinearLayout group, @DrawableRes int icon, String title) {
        View row = getLayoutInflater().inflate(R.layout.item_setting_row, group, false);
        ((ImageView) row.findViewById(R.id.ivIcon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.tvTitle)).setText(title);
        group.addView(row);
        return row;
    }

    /** Mở màn con trong vùng nội dung của MainActivity (thanh dưới vẫn còn). */
    private void openChild(Fragment fragment) {
        FragmentManager fm = getParentFragmentManager();
        if (fm.isStateSaved()) return;
        fm.beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .addToBackStack(null)
                .commit();
    }

    private void showLogoutDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất không?")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton("Đăng xuất", (dialog, which) -> logout())
                .show();
    }

    private void logout() {
        Context app = requireContext().getApplicationContext();
        CeLeHubMessagingService.unregisterCurrentToken(app, () ->
                ApiClient.get(app).logout().enqueue(new Callback<ApiResponse<Void>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Void>> call, Response<ApiResponse<Void>> res) {
                        finishLogout(app);
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Void>> call, Throwable t) {
                        finishLogout(app);
                    }
                }));
    }

    private static void finishLogout(Context app) {
        SessionManager.get(app).clear();
        Intent intent = new Intent(app, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        app.startActivity(intent);
    }

    private void toast(String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    /** Đẩy khối tím xuống đúng bằng chiều cao thanh trạng thái (đồng hồ, pin...). */
    private void applyStatusBarInset(View header) {
        final int basePaddingTop = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(header, (v, insets) -> {
            int statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            v.setPadding(v.getPaddingLeft(), basePaddingTop + statusBarHeight,
                    v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(header);
    }
}
