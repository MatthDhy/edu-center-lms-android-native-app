package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.example.celehub.Adapter.LeaveAdapter;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.LeaveRequestItem;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn Duyệt đơn xin nghỉ dành cho Giảng viên (3 tab: Chờ duyệt | Đã duyệt | Không duyệt). */
public class TeacherLeaveFragment extends Fragment {

    private static final String ST_PENDING = "PENDING";
    private static final String ST_APPROVED = "APPROVED";
    private static final String ST_REJECTED = "REJECTED";

    private final List<LeaveRequestItem> all = new ArrayList<>();
    private String currentTab = ST_PENDING;
    private LeaveAdapter adapter;

    private TextView tvPendingBanner, tabPending, tabApproved, tabRejected, tvEmpty;
    private ProgressBar progressLoading;
    private Call<ApiResponse<List<LeaveRequestItem>>> call;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_teacher_leave, container, false);
        ChildHeader.bind(this, root, "Duyệt đơn xin nghỉ");

        tvPendingBanner = root.findViewById(R.id.tvPendingBanner);
        tabPending = root.findViewById(R.id.tabPending);
        tabApproved = root.findViewById(R.id.tabApproved);
        tabRejected = root.findViewById(R.id.tabRejected);
        tvEmpty = root.findViewById(R.id.tvEmpty);
        progressLoading = root.findViewById(R.id.progressLoading);

        RecyclerView rv = root.findViewById(R.id.rvLeaves);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new LeaveAdapter(true, item -> openChild(LeaveDetailFragment.newInstance(item)));
        rv.setAdapter(adapter);

        tabPending.setOnClickListener(v -> { currentTab = ST_PENDING; styleTabs(); render(); });
        tabApproved.setOnClickListener(v -> { currentTab = ST_APPROVED; styleTabs(); render(); });
        tabRejected.setOnClickListener(v -> { currentTab = ST_REJECTED; styleTabs(); render(); });
        styleTabs();

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isAdded() && getView() != null) load();
    }

    @Override
    public void onDestroyView() {
        if (call != null) call.cancel();
        call = null;
        tvPendingBanner = null;
        tabPending = null;
        tabApproved = null;
        tabRejected = null;
        tvEmpty = null;
        progressLoading = null;
        adapter = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        if (call != null) call.cancel();
        call = ApiClient.get(requireContext()).getTeacherLeaveRequests(null);
        call.enqueue(new Callback<ApiResponse<List<LeaveRequestItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<LeaveRequestItem>>> call,
                                   @NonNull Response<ApiResponse<List<LeaveRequestItem>>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    all.clear();
                    all.addAll(res.body().getData());
                    render();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được danh sách đơn"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<LeaveRequestItem>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void render() {
        int pendingCount = 0;
        List<LeaveRequestItem> filtered = new ArrayList<>();
        for (LeaveRequestItem r : all) {
            if (ST_PENDING.equals(r.getStatus())) pendingCount++;
            if (currentTab.equals(r.getStatus())) filtered.add(r);
        }
        tvPendingBanner.setText(pendingCount + " đơn đang chờ duyệt");
        if (adapter != null) adapter.setItems(filtered);
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void styleTabs() {
        styleTab(tabPending, ST_PENDING.equals(currentTab));
        styleTab(tabApproved, ST_APPROVED.equals(currentTab));
        styleTab(tabRejected, ST_REJECTED.equals(currentTab));
    }

    private void styleTab(TextView tab, boolean active) {
        tab.setBackgroundResource(active ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        tab.setTextColor(active ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
    }

    private void openChild(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }
}
