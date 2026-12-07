package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.PayrollMonthSummary;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Lịch sử bảng lương theo từng tháng của Giảng viên. */
public class PayrollHistoryFragment extends Fragment {

    private int year;
    private TextView tvYearLabel, tvEmpty;
    private ProgressBar progressLoading;
    private RecyclerView rvHistory;
    private Call<ApiResponse<List<PayrollMonthSummary>>> historyCall;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_payroll_history, container, false);
        ChildHeader.bind(this, root, "Lịch sử lương");

        year = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).get(Calendar.YEAR);
        tvYearLabel = root.findViewById(R.id.tvYearLabel);
        tvEmpty = root.findViewById(R.id.tvEmpty);
        progressLoading = root.findViewById(R.id.progressLoading);
        rvHistory = root.findViewById(R.id.rvHistory);
        rvHistory.setLayoutManager(new LinearLayoutManager(requireContext()));

        tvYearLabel.setText("Năm " + year);
        root.findViewById(R.id.btnPrevYear).setOnClickListener(v -> {
            year--;
            tvYearLabel.setText("Năm " + year);
            load();
        });
        root.findViewById(R.id.btnNextYear).setOnClickListener(v -> {
            year++;
            tvYearLabel.setText("Năm " + year);
            load();
        });

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onDestroyView() {
        if (historyCall != null) historyCall.cancel();
        historyCall = null;
        tvYearLabel = null;
        tvEmpty = null;
        progressLoading = null;
        rvHistory = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        if (historyCall != null) historyCall.cancel();
        historyCall = ApiClient.get(requireContext()).getPayrollHistory(year);
        historyCall.enqueue(new Callback<ApiResponse<List<PayrollMonthSummary>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<PayrollMonthSummary>>> call,
                                   @NonNull Response<ApiResponse<List<PayrollMonthSummary>>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    List<PayrollMonthSummary> list = res.body().getData();
                    tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    rvHistory.setAdapter(new HistoryAdapter(list, s ->
                            openChild(PayrollFragment.newInstance(s.getMonth()))));
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được lịch sử lương"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<PayrollMonthSummary>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openChild(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }

    private static class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.VH> {
        interface OnClick { void onClick(PayrollMonthSummary s); }
        private final List<PayrollMonthSummary> items;
        private final OnClick onClick;

        HistoryAdapter(List<PayrollMonthSummary> items, OnClick onClick) {
            this.items = items;
            this.onClick = onClick;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_payroll_history, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            PayrollMonthSummary s = items.get(pos);
            String m = s.getMonth() != null ? s.getMonth() : "";
            String[] parts = m.split("-");
            h.tvMonth.setText(parts.length == 2 ? "Tháng " + parts[1] + "/" + parts[0] : m);
            h.tvHours.setText(String.format(Locale.US, "%.1f giờ dạy", s.getHours()));
            h.tvAmount.setText(HomeFormat.money(s.getTotal()));
            if ("APPROVED".equals(s.getStatus())) {
                StatusChip.apply(h.tvStatus, "Đã duyệt", StatusChip.Variant.SUCCESS);
            } else {
                StatusChip.apply(h.tvStatus, "Chờ duyệt", StatusChip.Variant.WARNING);
            }
            h.itemView.setOnClickListener(v -> onClick.onClick(s));
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvMonth, tvHours, tvAmount, tvStatus;
            VH(@NonNull View v) {
                super(v);
                tvMonth = v.findViewById(R.id.tvMonth);
                tvHours = v.findViewById(R.id.tvHours);
                tvAmount = v.findViewById(R.id.tvAmount);
                tvStatus = v.findViewById(R.id.tvStatus);
            }
        }
    }
}
