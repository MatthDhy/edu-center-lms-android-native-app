package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.BankAccountDto;
import com.example.celehub.Model.MyPayrollResponse;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn hình Lương của tôi dành cho Giảng viên. */
public class PayrollFragment extends Fragment {

    private static final String ARG_MONTH = "month";
    private static final TimeZone VN_TZ = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private Calendar monthCal;
    private boolean showFullAccountNumber;
    private BankAccountDto bankAccount;

    private TextView tvMonthLabel, tvStatusBadge, tvTotalAmount, tvHoursSummary, tvByCourseSub;
    private TextView tvBankStatusChip, tvBankName, tvAccountHolder, tvAccountNumber, btnToggleMask, tvBankEmptyHint;
    private MaterialButton btnEditBank;
    private View cardSummary, cardByCourse, llBankDetails, llError;
    private TextView tvError;
    private ProgressBar progressLoading;

    private Call<ApiResponse<MyPayrollResponse>> payrollCall;
    private Call<ApiResponse<BankAccountDto>> bankCall;

    public static PayrollFragment newInstance(@Nullable String month) {
        PayrollFragment f = new PayrollFragment();
        if (month != null) {
            Bundle args = new Bundle();
            args.putString(ARG_MONTH, month);
            f.setArguments(args);
        }
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_payroll, container, false);
        ChildHeader.bind(this, root, "Lương của tôi");

        monthCal = Calendar.getInstance(VN_TZ);
        if (getArguments() != null && getArguments().getString(ARG_MONTH) != null) {
            parseMonthArg(getArguments().getString(ARG_MONTH));
        }

        tvMonthLabel = root.findViewById(R.id.tvMonthLabel);
        tvStatusBadge = root.findViewById(R.id.tvStatusBadge);
        tvTotalAmount = root.findViewById(R.id.tvTotalAmount);
        tvHoursSummary = root.findViewById(R.id.tvHoursSummary);
        tvByCourseSub = root.findViewById(R.id.tvByCourseSub);
        tvBankStatusChip = root.findViewById(R.id.tvBankStatusChip);
        tvBankName = root.findViewById(R.id.tvBankName);
        tvAccountHolder = root.findViewById(R.id.tvAccountHolder);
        tvAccountNumber = root.findViewById(R.id.tvAccountNumber);
        btnToggleMask = root.findViewById(R.id.btnToggleMask);
        tvBankEmptyHint = root.findViewById(R.id.tvBankEmptyHint);
        btnEditBank = root.findViewById(R.id.btnEditBank);
        cardSummary = root.findViewById(R.id.cardSummary);
        cardByCourse = root.findViewById(R.id.cardByCourse);
        llBankDetails = root.findViewById(R.id.llBankDetails);
        llError = root.findViewById(R.id.llError);
        tvError = root.findViewById(R.id.tvError);
        progressLoading = root.findViewById(R.id.progressLoading);

        updateMonthLabel();

        root.findViewById(R.id.btnPrevMonth).setOnClickListener(v -> {
            monthCal.add(Calendar.MONTH, -1);
            updateMonthLabel();
            loadPayroll();
        });
        root.findViewById(R.id.btnNextMonth).setOnClickListener(v -> {
            monthCal.add(Calendar.MONTH, 1);
            updateMonthLabel();
            loadPayroll();
        });
        root.findViewById(R.id.tvStatusInfoLink).setOnClickListener(v -> showStatusExplainDialog());
        cardByCourse.setOnClickListener(v ->
                openChild(PayrollCourseFragment.newInstance(currentMonthParam(), null, null)));
        root.findViewById(R.id.btnHistory).setOnClickListener(v ->
                openChild(new PayrollHistoryFragment()));
        btnToggleMask.setOnClickListener(v -> {
            showFullAccountNumber = !showFullAccountNumber;
            renderBankAccount();
        });
        btnEditBank.setOnClickListener(v -> openChild(new BankAccountFragment()));
        root.findViewById(R.id.btnRetry).setOnClickListener(v -> loadAll());

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadAll();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isAdded() && getView() != null) {
            loadBankAccount();
        }
    }

    @Override
    public void onDestroyView() {
        if (payrollCall != null) payrollCall.cancel();
        payrollCall = null;
        if (bankCall != null) bankCall.cancel();
        bankCall = null;
        tvMonthLabel = null;
        tvStatusBadge = null;
        tvTotalAmount = null;
        tvHoursSummary = null;
        tvByCourseSub = null;
        tvBankStatusChip = null;
        tvBankName = null;
        tvAccountHolder = null;
        tvAccountNumber = null;
        btnToggleMask = null;
        tvBankEmptyHint = null;
        btnEditBank = null;
        cardSummary = null;
        cardByCourse = null;
        llBankDetails = null;
        llError = null;
        tvError = null;
        progressLoading = null;
        super.onDestroyView();
    }

    private void loadAll() {
        loadPayroll();
        loadBankAccount();
    }

    private void loadPayroll() {
        progressLoading.setVisibility(View.VISIBLE);
        llError.setVisibility(View.GONE);
        if (payrollCall != null) payrollCall.cancel();
        payrollCall = ApiClient.get(requireContext()).getMyPayroll(currentMonthParam());
        payrollCall.enqueue(new Callback<ApiResponse<MyPayrollResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<MyPayrollResponse>> call,
                                   @NonNull Response<ApiResponse<MyPayrollResponse>> res) {
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    bindPayroll(res.body().getData());
                } else {
                    cardSummary.setVisibility(View.GONE);
                    llError.setVisibility(View.VISIBLE);
                    tvError.setText(ApiErrors.messageOf(res, "Không tải được bảng lương"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<MyPayrollResponse>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                cardSummary.setVisibility(View.GONE);
                llError.setVisibility(View.VISIBLE);
                tvError.setText(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void bindPayroll(MyPayrollResponse p) {
        cardSummary.setVisibility(View.VISIBLE);
        tvTotalAmount.setText(HomeFormat.money(p.getTotal()));
        int itemCount = p.getItems() != null ? p.getItems().size() : 0;
        tvHoursSummary.setText(String.format(Locale.US, "%.1f giờ dạy · %d khoản tính lương",
                p.getHours(), itemCount));
        if (p.isApproved()) {
            StatusChip.apply(tvStatusBadge, "Đã duyệt", StatusChip.Variant.SUCCESS);
        } else {
            StatusChip.apply(tvStatusBadge, "Đang chờ duyệt", StatusChip.Variant.WARNING);
        }
        tvByCourseSub.setText(itemCount > 0
                ? "Xem chi tiết " + itemCount + " buổi/khoản trong tháng"
                : "Chưa có buổi dạy nào trong tháng này");
    }

    private void loadBankAccount() {
        if (bankCall != null) bankCall.cancel();
        bankCall = ApiClient.get(requireContext()).getBankAccount();
        bankCall.enqueue(new Callback<ApiResponse<BankAccountDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<BankAccountDto>> call,
                                   @NonNull Response<ApiResponse<BankAccountDto>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null) {
                    bankAccount = res.body().getData();
                    renderBankAccount();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<BankAccountDto>> call, @NonNull Throwable t) { }
        });
    }

    private void renderBankAccount() {
        if (bankAccount != null && bankAccount.hasAccount()) {
            StatusChip.apply(tvBankStatusChip, "Đã liên kết", StatusChip.Variant.SUCCESS);
            llBankDetails.setVisibility(View.VISIBLE);
            tvBankEmptyHint.setVisibility(View.GONE);
            tvBankName.setText(bankAccount.getBankName());
            tvAccountHolder.setText("Chủ TK: " + (bankAccount.getAccountHolder() != null
                    ? bankAccount.getAccountHolder() : ""));
            String num = bankAccount.getAccountNumber();
            tvAccountNumber.setText(showFullAccountNumber ? num : maskAccountNumber(num));
            btnToggleMask.setText(showFullAccountNumber ? "Ẩn STK" : "Hiện STK");
            btnEditBank.setText("Cập nhật thông tin");
        } else {
            StatusChip.apply(tvBankStatusChip, "Chưa liên kết", StatusChip.Variant.WARNING);
            llBankDetails.setVisibility(View.GONE);
            tvBankEmptyHint.setVisibility(View.VISIBLE);
            btnEditBank.setText("Thiết lập tài khoản");
        }
    }

    private void showStatusExplainDialog() {
        if (!isAdded()) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Ý nghĩa trạng thái bảng lương")
                .setMessage("• Đang chờ duyệt: Trung tâm đang tổng hợp và đối chiếu số buổi dạy trong tháng.\n\n"
                        + "• Đã duyệt: Bảng lương đã được Quản trị viên phê duyệt và sẵn sàng chuyển khoản vào tài khoản ngân hàng của bạn.")
                .setPositiveButton("Đã hiểu", null)
                .show();
    }

    private String currentMonthParam() {
        return String.format(Locale.US, "%04d-%02d",
                monthCal.get(Calendar.YEAR), monthCal.get(Calendar.MONTH) + 1);
    }

    private void updateMonthLabel() {
        tvMonthLabel.setText(String.format(Locale.US, "Tháng %02d/%04d",
                monthCal.get(Calendar.MONTH) + 1, monthCal.get(Calendar.YEAR)));
    }

    private void parseMonthArg(String monthStr) {
        try {
            String[] parts = monthStr.split("-");
            if (parts.length == 2) {
                monthCal.set(Calendar.YEAR, Integer.parseInt(parts[0]));
                monthCal.set(Calendar.MONTH, Integer.parseInt(parts[1]) - 1);
            }
        } catch (Exception ignored) { }
    }

    private static String maskAccountNumber(String num) {
        if (num == null || num.length() <= 4) return num == null ? "" : num;
        return "•••• " + num.substring(num.length() - 4);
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
