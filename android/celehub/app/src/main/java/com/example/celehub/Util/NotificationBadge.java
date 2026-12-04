package com.example.celehub.Util;

import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.celehub.API.ApiClient;
import com.example.celehub.Fragment.NotificationFragment;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.UnreadCountResponse;
import com.example.celehub.R;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Nối nút chuông thông báo và hiển thị badge số chưa đọc dùng chung cho các tab chính. */
public final class NotificationBadge {

    private NotificationBadge() { }

    public static void bindBell(@NonNull Fragment fragment, @NonNull View root) {
        View btn = root.findViewById(R.id.btnNotification);
        if (btn != null) {
            btn.setOnClickListener(v -> {
                if (!fragment.isAdded()) return;
                FragmentManager fm = fragment.getParentFragmentManager();
                if (fm.isStateSaved()) return;
                fm.beginTransaction()
                        .replace(R.id.fragmentContainer, new NotificationFragment())
                        .addToBackStack(null)
                        .commit();
            });
        }
    }

    @Nullable
    public static Call<ApiResponse<UnreadCountResponse>> refreshBadge(
            @NonNull Fragment fragment, @Nullable TextView badgeView) {
        if (badgeView == null || !fragment.isAdded()) return null;
        Call<ApiResponse<UnreadCountResponse>> call =
                ApiClient.get(fragment.requireContext()).getUnreadCount();
        call.enqueue(new Callback<ApiResponse<UnreadCountResponse>>() {
            @Override
            public void onResponse(Call<ApiResponse<UnreadCountResponse>> c,
                                   Response<ApiResponse<UnreadCountResponse>> res) {
                if (c.isCanceled() || !fragment.isAdded() || fragment.getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    applyCount(badgeView, res.body().getData().getTotal());
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UnreadCountResponse>> c, Throwable t) { }
        });
        return call;
    }

    public static void applyCount(@Nullable TextView badgeView, long unread) {
        if (badgeView == null) return;
        badgeView.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        badgeView.setText(unread > 99 ? "99+" : String.valueOf(unread));
    }
}
