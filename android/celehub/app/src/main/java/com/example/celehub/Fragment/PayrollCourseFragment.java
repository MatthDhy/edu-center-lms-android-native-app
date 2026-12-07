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
import com.example.celehub.Model.MyPayrollResponse;
import com.example.celehub.Model.PayrollItem;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Lương theo từng lớp trong tháng hoặc chi tiết buổi dạy của một lớp. */
public class PayrollCourseFragment extends Fragment {

    private static final String ARG_MONTH = "month";
    private static final String ARG_COURSE_ID = "course_id";
    private static final String ARG_COURSE_NAME = "course_name";
    private static final long EXTRA_COURSE_ID = -1L;

    private String month;
    private Long filterCourseId;
    private String filterCourseName;

    private TextView tvSubtitle, tvSummaryLine, tvEmpty;
    private ProgressBar progressLoading;
    private RecyclerView rvList;
    private Call<ApiResponse<MyPayrollResponse>> payrollCall;

    public static PayrollCourseFragment newInstance(@NonNull String month,
                                                    @Nullable Long courseId,
                                                    @Nullable String courseName) {
        PayrollCourseFragment f = new PayrollCourseFragment();
        Bundle args = new Bundle();
        args.putString(ARG_MONTH, month);
        if (courseId != null) args.putLong(ARG_COURSE_ID, courseId);
        if (courseName != null) args.putString(ARG_COURSE_NAME, courseName);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_payroll_course, container, false);
        if (getArguments() != null) {
            month = getArguments().getString(ARG_MONTH);
            if (getArguments().containsKey(ARG_COURSE_ID)) {
                filterCourseId = getArguments().getLong(ARG_COURSE_ID);
            }
            filterCourseName = getArguments().getString(ARG_COURSE_NAME);
        }

        ChildHeader.bind(this, root, filterCourseId != null ? "Chi tiết buổi dạy" : "Lương theo lớp");
        tvSubtitle = root.findViewById(R.id.tvSubtitle);
        tvSummaryLine = root.findViewById(R.id.tvSummaryLine);
        tvEmpty = root.findViewById(R.id.tvEmpty);
        progressLoading = root.findViewById(R.id.progressLoading);
        rvList = root.findViewById(R.id.rvList);
        rvList.setLayoutManager(new LinearLayoutManager(requireContext()));

        tvSubtitle.setText(filterCourseName != null ? filterCourseName : "Tháng " + formatMonthDisplay(month));
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onDestroyView() {
        if (payrollCall != null) payrollCall.cancel();
        payrollCall = null;
        tvSubtitle = null;
        tvSummaryLine = null;
        tvEmpty = null;
        progressLoading = null;
        rvList = null;
        super.onDestroyView();
    }

    private void load() {
        progressLoading.setVisibility(View.VISIBLE);
        if (payrollCall != null) payrollCall.cancel();
        payrollCall = ApiClient.get(requireContext()).getMyPayroll(month);
        payrollCall.enqueue(new Callback<ApiResponse<MyPayrollResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<MyPayrollResponse>> call,
                                   @NonNull Response<ApiResponse<MyPayrollResponse>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    bindData(res.body().getData());
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được chi tiết lương"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<MyPayrollResponse>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindData(MyPayrollResponse data) {
        List<PayrollItem> items = data.getItems() != null ? data.getItems() : new ArrayList<>();
        if (filterCourseId == null) {
            Map<Long, CourseBucket> grouped = new LinkedHashMap<>();
            for (PayrollItem item : items) {
                long key = item.getCourseId() != null ? item.getCourseId() : EXTRA_COURSE_ID;
                String name = item.getCourseName() != null ? item.getCourseName() : "Khoản ngoài lớp";
                CourseBucket b = grouped.get(key);
                if (b == null) {
                    b = new CourseBucket(key, name);
                    grouped.put(key, b);
                }
                b.count++;
                b.hours += item.getHours();
                b.amount += item.getAmount();
            }
            List<CourseBucket> buckets = new ArrayList<>(grouped.values());
            tvSummaryLine.setText(String.format(Locale.US, "%d lớp/nhóm · %.1f giờ · %s",
                    buckets.size(), data.getHours(), HomeFormat.money(data.getTotal())));
            tvEmpty.setVisibility(buckets.isEmpty() ? View.VISIBLE : View.GONE);
            rvList.setAdapter(new CourseBucketAdapter(buckets, b ->
                    openChild(PayrollCourseFragment.newInstance(month, b.courseId, b.courseName))));
        } else {
            List<PayrollItem> filtered = new ArrayList<>();
            long totalAmount = 0;
            double totalHours = 0;
            for (PayrollItem item : items) {
                long key = item.getCourseId() != null ? item.getCourseId() : EXTRA_COURSE_ID;
                if (key == filterCourseId) {
                    filtered.add(item);
                    totalAmount += item.getAmount();
                    totalHours += item.getHours();
                }
            }
            tvSummaryLine.setText(String.format(Locale.US, "Tháng %s · %d buổi · %.1f giờ · %s",
                    formatMonthDisplay(month), filtered.size(), totalHours, HomeFormat.money(totalAmount)));
            tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
            rvList.setAdapter(new PayrollItemAdapter(filtered));
        }
    }

    private void openChild(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }

    private static String formatMonthDisplay(String m) {
        if (m == null) return "";
        String[] parts = m.split("-");
        return parts.length == 2 ? parts[1] + "/" + parts[0] : m;
    }

    private static class CourseBucket {
        final long courseId;
        final String courseName;
        int count;
        double hours;
        long amount;

        CourseBucket(long courseId, String courseName) {
            this.courseId = courseId;
            this.courseName = courseName;
        }
    }

    private static class CourseBucketAdapter extends RecyclerView.Adapter<CourseBucketAdapter.VH> {
        interface OnClick { void onClick(CourseBucket bucket); }
        private final List<CourseBucket> list;
        private final OnClick listener;
        CourseBucketAdapter(List<CourseBucket> list, OnClick listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_payroll_course, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            CourseBucket b = list.get(pos);
            h.tvCourseName.setText(b.courseName);
            h.tvCourseMeta.setText(String.format(Locale.US, "%d buổi · %.1f giờ", b.count, b.hours));
            h.tvCourseAmount.setText(HomeFormat.money(b.amount));
            h.itemView.setOnClickListener(v -> listener.onClick(b));
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvCourseName, tvCourseMeta, tvCourseAmount;
            VH(@NonNull View v) {
                super(v);
                tvCourseName = v.findViewById(R.id.tvCourseName);
                tvCourseMeta = v.findViewById(R.id.tvCourseMeta);
                tvCourseAmount = v.findViewById(R.id.tvCourseAmount);
            }
        }
    }

    private static class PayrollItemAdapter extends RecyclerView.Adapter<PayrollItemAdapter.VH> {
        private final List<PayrollItem> list;
        PayrollItemAdapter(List<PayrollItem> list) { this.list = list; }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_payroll_item, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            PayrollItem item = list.get(pos);
            String d = HomeFormat.dateOnly(item.getWorkDate());
            h.tvWorkDate.setText(d.isEmpty() ? item.getWorkDate() : d);
            h.tvDesc.setText(item.getDescription() != null ? item.getDescription() : "Buổi giảng dạy");
            h.tvHoursRate.setText(String.format(Locale.US, "%.1f giờ × %s",
                    item.getHours(), HomeFormat.money(item.getRate())));
            h.tvAmount.setText(HomeFormat.money(item.getAmount()));
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvWorkDate, tvDesc, tvHoursRate, tvAmount;
            VH(@NonNull View v) {
                super(v);
                tvWorkDate = v.findViewById(R.id.tvWorkDate);
                tvDesc = v.findViewById(R.id.tvDesc);
                tvHoursRate = v.findViewById(R.id.tvHoursRate);
                tvAmount = v.findViewById(R.id.tvAmount);
            }
        }
    }
}
