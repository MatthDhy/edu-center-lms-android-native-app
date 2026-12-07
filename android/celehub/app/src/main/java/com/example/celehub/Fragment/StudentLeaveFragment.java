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

/** Danh sách đơn xin nghỉ của Học viên. */
public class StudentLeaveFragment extends Fragment {

    private static final String FILTER_ALL = "ALL";
    private static final String FILTER_PENDING = "PENDING";
    private static final String FILTER_APPROVED = "APPROVED";
    private static final String FILTER_REJECTED = "REJECTED";

    private final List<LeaveRequestItem> all = new ArrayList<>();
    private String filter = FILTER_ALL;
    private LeaveAdapter adapter;

    private TextView chipAll, chipPending, chipApproved, chipRejected, tvEmpty;
    private ProgressBar progressLoading;
    private Call<ApiResponse<List<LeaveRequestItem>>> call;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_student_leave, container, false);
        ChildHeader.bind(this, root, "Đơn xin nghỉ");

        chipAll = root.findViewById(R.id.chipAll);
        chipPending = root.findViewById(R.id.chipPending);
        chipApproved = root.findViewById(R.id.chipApproved);
        chipRejected = root.findViewById(R.id.chipRejected);
        tvEmpty = root.findViewById(R.id.tvEmpty);
        progressLoading = root.findViewById(R.id.progressLoading);

        RecyclerView rv = root.findViewById(R.id.rvLeaves);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new LeaveAdapter(false, item -> openChild(LeaveDetailFragment.newInstance(item)));
        rv.setAdapter(adapter);

        root.findViewById(R.id.btnCreateLeave).setOnClickListener(v -> openChild(new CreateLeaveFragment()));
        chipAll.setOnClickListener(v -> { filter = FILTER_ALL; styleChips(); applyFilter(); });
        chipPending.setOnClickListener(v -> { filter = FILTER_PENDING; styleChips(); applyFilter(); });
        chipApproved.setOnClickListener(v -> { filter = FILTER_APPROVED; styleChips(); applyFilter(); });
        chipRejected.setOnClickListener(v -> { filter = FILTER_REJECTED; styleChips(); applyFilter(); });
        styleChips();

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
        chipAll = null;
        chipPending = null;
        chipApproved = null;
        chipRejected = null;
        tvEmpty = null;
        progressLoading = null;
        adapter = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        if (call != null) call.cancel();
        call = ApiClient.get(requireContext()).getMyLeaveRequests();
        call.enqueue(new Callback<ApiResponse<List<LeaveRequestItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<LeaveRequestItem>>> call,
                                   @NonNull Response<ApiResponse<List<LeaveRequestItem>>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    all.clear();
                    all.addAll(res.body().getData());
                    applyFilter();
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

    private void applyFilter() {
        List<LeaveRequestItem> filtered = new ArrayList<>();
        for (LeaveRequestItem r : all) {
            if (FILTER_ALL.equals(filter) || filter.equals(r.getStatus())) {
                filtered.add(r);
            }
        }
        if (adapter != null) adapter.setItems(filtered);
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void styleChips() {
        styleChip(chipAll, FILTER_ALL.equals(filter));
        styleChip(chipPending, FILTER_PENDING.equals(filter));
        styleChip(chipApproved, FILTER_APPROVED.equals(filter));
        styleChip(chipRejected, FILTER_REJECTED.equals(filter));
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chip.setTextColor(active ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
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
