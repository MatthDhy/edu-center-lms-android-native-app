package com.example.celehub.Fragment;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.BankAccountDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.google.android.material.button.MaterialButton;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn thiết lập / cập nhật tài khoản nhận lương của Giảng viên (2 bước + chọn ngân hàng tìm kiếm được). */
public class BankAccountFragment extends Fragment {

    private static final List<String> BANKS = Arrays.asList(
            "MB Bank (MB)",
            "Vietcombank (VCB)",
            "Techcombank (TCB)",
            "BIDV",
            "VietinBank",
            "ACB",
            "TPBank",
            "VPBank",
            "Agribank",
            "Sacombank",
            "VIB",
            "HDBank",
            "SHB",
            "MSB",
            "OCB",
            "Eximbank",
            "SeABank",
            "LPBank",
            "Nam A Bank",
            "PVcomBank"
    );

    private String selectedBank = "";
    private View llFormStep, llConfirmStep, llSuccessStep;
    private TextView tvPickedBank, tvFormError, tvConfirmBank, tvConfirmHolder, tvConfirmNumber, tvSuccessSummary;
    private EditText etAccountHolder, etAccountNumber, etConfirmAccountNumber;
    private MaterialButton btnSaveBank;

    private Call<ApiResponse<BankAccountDto>> getCall;
    private Call<ApiResponse<BankAccountDto>> saveCall;
    private AlertDialog bankPickerDialog;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_bank_account, container, false);
        ChildHeader.bind(this, root, "Tài khoản nhận lương");

        llFormStep = root.findViewById(R.id.llFormStep);
        llConfirmStep = root.findViewById(R.id.llConfirmStep);
        llSuccessStep = root.findViewById(R.id.llSuccessStep);
        tvPickedBank = root.findViewById(R.id.tvPickedBank);
        tvFormError = root.findViewById(R.id.tvFormError);
        tvConfirmBank = root.findViewById(R.id.tvConfirmBank);
        tvConfirmHolder = root.findViewById(R.id.tvConfirmHolder);
        tvConfirmNumber = root.findViewById(R.id.tvConfirmNumber);
        tvSuccessSummary = root.findViewById(R.id.tvSuccessSummary);
        etAccountHolder = root.findViewById(R.id.etAccountHolder);
        etAccountNumber = root.findViewById(R.id.etAccountNumber);
        etConfirmAccountNumber = root.findViewById(R.id.etConfirmAccountNumber);
        btnSaveBank = root.findViewById(R.id.btnSaveBank);

        root.findViewById(R.id.boxBankPicker).setOnClickListener(v -> showSearchableBankPicker());
        root.findViewById(R.id.btnNextReview).setOnClickListener(v -> validateAndGoStep2());
        root.findViewById(R.id.btnBackEdit).setOnClickListener(v -> showStep(1));
        btnSaveBank.setOnClickListener(v -> submitBankAccount());
        root.findViewById(R.id.btnDone).setOnClickListener(v -> {
            if (isAdded() && !getParentFragmentManager().isStateSaved()) {
                getParentFragmentManager().popBackStack();
            }
        });

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadExisting();
    }

    @Override
    public void onDestroyView() {
        if (getCall != null) getCall.cancel();
        getCall = null;
        if (saveCall != null) saveCall.cancel();
        saveCall = null;
        if (bankPickerDialog != null && bankPickerDialog.isShowing()) bankPickerDialog.dismiss();
        bankPickerDialog = null;
        llFormStep = null;
        llConfirmStep = null;
        llSuccessStep = null;
        tvPickedBank = null;
        tvFormError = null;
        tvConfirmBank = null;
        tvConfirmHolder = null;
        tvConfirmNumber = null;
        tvSuccessSummary = null;
        etAccountHolder = null;
        etAccountNumber = null;
        etConfirmAccountNumber = null;
        btnSaveBank = null;
        super.onDestroyView();
    }

    private void loadExisting() {
        if (getCall != null) getCall.cancel();
        getCall = ApiClient.get(requireContext()).getBankAccount();
        getCall.enqueue(new Callback<ApiResponse<BankAccountDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<BankAccountDto>> call,
                                   @NonNull Response<ApiResponse<BankAccountDto>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    BankAccountDto b = res.body().getData();
                    if (b.getBankName() != null && !b.getBankName().trim().isEmpty()) {
                        selectedBank = b.getBankName().trim();
                        tvPickedBank.setText(selectedBank);
                        tvPickedBank.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
                    }
                    if (b.getAccountHolder() != null) etAccountHolder.setText(b.getAccountHolder());
                    if (b.getAccountNumber() != null) {
                        etAccountNumber.setText(b.getAccountNumber());
                        etConfirmAccountNumber.setText(b.getAccountNumber());
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<BankAccountDto>> call, @NonNull Throwable t) { }
        });
    }

    private void showSearchableBankPicker() {
        if (!isAdded()) return;
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText search = new EditText(requireContext());
        search.setHint("Tìm tên ngân hàng (VD: MB, Vietcombank)...");
        search.setSingleLine(true);
        container.addView(search);

        List<String> filtered = new ArrayList<>(BANKS);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_list_item_1, filtered);
        ListView listView = new ListView(requireContext());
        listView.setAdapter(adapter);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(320 * getResources().getDisplayMetrics().density));
        container.addView(listView, lp);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Chọn ngân hàng")
                .setView(container)
                .setNegativeButton(R.string.common_cancel, null)
                .create();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                filtered.clear();
                for (String b : BANKS) {
                    if (b.toLowerCase(Locale.ROOT).contains(q)) filtered.add(b);
                }
                adapter.notifyDataSetChanged();
            }
        });

        listView.setOnItemClickListener((parent, view, pos, id) -> {
            if (!isAdded() || tvPickedBank == null) return;
            selectedBank = filtered.get(pos);
            tvPickedBank.setText(selectedBank);
            tvPickedBank.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
            dialog.dismiss();
        });

        dialog.setOnDismissListener(d -> { if (bankPickerDialog == dialog) bankPickerDialog = null; });
        bankPickerDialog = dialog;
        dialog.show();
    }

    private void validateAndGoStep2() {
        tvFormError.setVisibility(View.GONE);
        if (selectedBank.isEmpty()) {
            showFormError("Vui lòng chọn ngân hàng");
            return;
        }
        String rawHolder = etAccountHolder.getText().toString().trim();
        if (rawHolder.isEmpty()) {
            showFormError("Vui lòng nhập tên chủ tài khoản");
            return;
        }
        String normalizedHolder = stripVietnameseAndUppercase(rawHolder);
        etAccountHolder.setText(normalizedHolder);

        String acc = etAccountNumber.getText().toString().trim();
        String confirm = etConfirmAccountNumber.getText().toString().trim();
        if (acc.length() < 6) {
            showFormError("Số tài khoản phải có ít nhất 6 chữ số");
            return;
        }
        if (!acc.equals(confirm)) {
            showFormError("Số tài khoản nhập lại không khớp");
            return;
        }

        tvConfirmBank.setText(selectedBank);
        tvConfirmHolder.setText(normalizedHolder);
        tvConfirmNumber.setText(acc);
        showStep(2);
    }

    private void submitBankAccount() {
        String holder = tvConfirmHolder.getText().toString().trim();
        String acc = tvConfirmNumber.getText().toString().trim();
        btnSaveBank.setEnabled(false);
        btnSaveBank.setText("Đang lưu...");

        if (saveCall != null) saveCall.cancel();
        saveCall = ApiClient.get(requireContext())
                .updateBankAccount(new BankAccountDto(selectedBank, acc, holder));
        saveCall.enqueue(new Callback<ApiResponse<BankAccountDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<BankAccountDto>> call,
                                   @NonNull Response<ApiResponse<BankAccountDto>> res) {
                if (!isAdded() || getView() == null) return;
                btnSaveBank.setEnabled(true);
                btnSaveBank.setText("Xác nhận lưu");
                if (res.isSuccessful()) {
                    tvSuccessSummary.setText(selectedBank + "\n" + holder + " · " + acc);
                    showStep(3);
                } else {
                    showStep(1);
                    showFormError(ApiErrors.messageOf(res, "Không lưu được thông tin ngân hàng"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<BankAccountDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                btnSaveBank.setEnabled(true);
                btnSaveBank.setText("Xác nhận lưu");
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showStep(int step) {
        llFormStep.setVisibility(step == 1 ? View.VISIBLE : View.GONE);
        llConfirmStep.setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        llSuccessStep.setVisibility(step == 3 ? View.VISIBLE : View.GONE);
    }

    private void showFormError(String msg) {
        tvFormError.setText(msg);
        tvFormError.setVisibility(View.VISIBLE);
    }

    private static String stripVietnameseAndUppercase(String input) {
        String replaced = input.replace('đ', 'd').replace('Đ', 'D');
        String nfd = Normalizer.normalize(replaced, Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toUpperCase(Locale.US)
                .replaceAll("\\s+", " ")
                .trim();
    }
}
