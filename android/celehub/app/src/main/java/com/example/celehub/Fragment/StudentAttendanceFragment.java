package com.example.celehub.Fragment;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.CheckInRequest;
import com.example.celehub.Model.CheckInResult;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Màn điểm danh học viên: quét mã QR, bật đèn Flash, nhập mã PIN 6 số, xem lịch sử. */
public class StudentAttendanceFragment extends Fragment {

    private static final int PIN_LEN = 6;
    private static final int RESULT_SUCCESS = 0;
    private static final int RESULT_EXPIRED = 1;
    private static final int RESULT_INVALID = 2;

    private DecoratedBarcodeView barcodeScanner;
    private View llCameraDenied;
    private ProgressBar progressCheckIn;
    private MaterialButton btnToggleFlash;

    private Call<ApiResponse<CheckInResult>> checkInCall;
    private BottomSheetDialog pinDialog;
    private BottomSheetDialog resultDialog;

    private boolean torchOn;
    private boolean checkingIn;
    private boolean applyingPaste;
    private String lastPayload;
    private long lastScanAt;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!isAdded() || getView() == null) return;
                updateCameraUi(granted);
                if (granted) {
                    resumeScannerSafely();
                }
            });

    private final BarcodeCallback barcodeCallback = new BarcodeCallback() {
        @Override
        public void barcodeResult(BarcodeResult result) {
            if (!isAdded() || getView() == null || checkingIn) return;
            String text = result.getText();
            if (text == null || text.trim().isEmpty()) return;
            long now = System.currentTimeMillis();
            if (text.equals(lastPayload) && now - lastScanAt < 2500L) return;
            lastPayload = text;
            lastScanAt = now;
            submitQr(text.trim());
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_student_attendance, container, false);
        ChildHeader.bind(this, root, "Điểm danh");

        barcodeScanner = root.findViewById(R.id.barcodeScanner);
        llCameraDenied = root.findViewById(R.id.llCameraDenied);
        progressCheckIn = root.findViewById(R.id.progressCheckIn);
        btnToggleFlash = root.findViewById(R.id.btnToggleFlash);

        barcodeScanner.setStatusText("");
        barcodeScanner.decodeContinuous(barcodeCallback);

        btnToggleFlash.setOnClickListener(v -> toggleFlash());
        root.findViewById(R.id.btnGrantCamera).setOnClickListener(v ->
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA));
        root.findViewById(R.id.btnOpenPin).setOnClickListener(v -> showPinSheet());
        root.findViewById(R.id.btnViewHistory).setOnClickListener(v ->
                openChild(new StudentAttendanceHistoryFragment()));

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (hasCameraPermission()) {
            updateCameraUi(true);
        } else {
            updateCameraUi(false);
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (hasCameraPermission()) {
            updateCameraUi(true);
            resumeScannerSafely();
        } else {
            updateCameraUi(false);
        }
    }

    @Override
    public void onPause() {
        if (barcodeScanner != null) {
            if (torchOn) {
                barcodeScanner.setTorchOff();
                torchOn = false;
                if (btnToggleFlash != null) btnToggleFlash.setText("Đèn Flash");
            }
            barcodeScanner.pause();
        }
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (checkInCall != null) checkInCall.cancel();
        checkInCall = null;
        if (pinDialog != null && pinDialog.isShowing()) pinDialog.dismiss();
        pinDialog = null;
        if (resultDialog != null && resultDialog.isShowing()) resultDialog.dismiss();
        resultDialog = null;
        barcodeScanner = null;
        llCameraDenied = null;
        progressCheckIn = null;
        btnToggleFlash = null;
        checkingIn = false;
        super.onDestroyView();
    }

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void updateCameraUi(boolean granted) {
        if (llCameraDenied != null) {
            llCameraDenied.setVisibility(granted ? View.GONE : View.VISIBLE);
        }
        if (barcodeScanner != null) {
            barcodeScanner.setVisibility(granted ? View.VISIBLE : View.INVISIBLE);
        }
        if (btnToggleFlash != null) {
            btnToggleFlash.setVisibility(granted ? View.VISIBLE : View.GONE);
        }
    }

    private void resumeScannerSafely() {
        if (barcodeScanner == null || !hasCameraPermission() || checkingIn) return;
        if ((pinDialog != null && pinDialog.isShowing())
                || (resultDialog != null && resultDialog.isShowing())) {
            return;
        }
        barcodeScanner.resume();
    }

    private void toggleFlash() {
        if (barcodeScanner == null || !hasCameraPermission()) return;
        torchOn = !torchOn;
        if (torchOn) {
            barcodeScanner.setTorchOn();
            btnToggleFlash.setText("Tắt Flash");
        } else {
            barcodeScanner.setTorchOff();
            btnToggleFlash.setText("Đèn Flash");
        }
    }

    private void submitQr(String qrPayload) {
        if (checkingIn) return;
        checkingIn = true;
        if (barcodeScanner != null) barcodeScanner.pause();
        if (progressCheckIn != null) progressCheckIn.setVisibility(View.VISIBLE);

        if (checkInCall != null) checkInCall.cancel();
        checkInCall = ApiClient.get(requireContext())
                .checkInAttendance(new CheckInRequest(qrPayload, null));
        checkInCall.enqueue(new Callback<ApiResponse<CheckInResult>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<CheckInResult>> call,
                                   @NonNull Response<ApiResponse<CheckInResult>> res) {
                if (!isAdded() || getView() == null) return;
                checkingIn = false;
                if (progressCheckIn != null) progressCheckIn.setVisibility(View.GONE);

                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    showResultSheet(RESULT_SUCCESS, res.body().getData(), null);
                    return;
                }
                String msg = ApiErrors.messageOf(res, "Mã QR không hợp lệ hoặc đã hết hạn");
                String lower = msg.toLowerCase();
                int kind = (lower.contains("hết hạn") || lower.contains("đóng") || lower.contains("kết thúc"))
                        ? RESULT_EXPIRED
                        : RESULT_INVALID;
                showResultSheet(kind, null, msg);
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<CheckInResult>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                checkingIn = false;
                if (progressCheckIn != null) progressCheckIn.setVisibility(View.GONE);
                showResultSheet(RESULT_INVALID, null, ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void showPinSheet() {
        if (!isAdded()) return;
        if (barcodeScanner != null) barcodeScanner.pause();
        if (pinDialog != null && pinDialog.isShowing()) pinDialog.dismiss();

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        View sheet = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_pin_checkin, null);
        dialog.setContentView(sheet);

        EditText[] boxes = new EditText[]{
                sheet.findViewById(R.id.pin1),
                sheet.findViewById(R.id.pin2),
                sheet.findViewById(R.id.pin3),
                sheet.findViewById(R.id.pin4),
                sheet.findViewById(R.id.pin5),
                sheet.findViewById(R.id.pin6)
        };
        TextView tvPinError = sheet.findViewById(R.id.tvPinError);
        MaterialButton btnConfirmPin = sheet.findViewById(R.id.btnConfirmPin);

        for (int i = 0; i < PIN_LEN; i++) {
            setupPinBox(boxes, i, tvPinError);
        }

        btnConfirmPin.setOnClickListener(v -> {
            StringBuilder sb = new StringBuilder();
            for (EditText box : boxes) {
                sb.append(box.getText().toString().trim());
            }
            String pin = sb.toString();
            if (pin.length() != PIN_LEN) {
                tvPinError.setText("Vui lòng nhập đủ 6 chữ số mã PIN");
                tvPinError.setVisibility(View.VISIBLE);
                return;
            }
            submitPin(pin, dialog, tvPinError, btnConfirmPin);
        });

        sheet.findViewById(R.id.btnBackToQr).setOnClickListener(v -> dialog.dismiss());
        dialog.setOnDismissListener(d -> {
            if (pinDialog == dialog) pinDialog = null;
            resumeScannerSafely();
        });

        pinDialog = dialog;
        dialog.show();
        boxes[0].requestFocus();
    }

    private void submitPin(String pin,
                           BottomSheetDialog dialog,
                           TextView tvPinError,
                           MaterialButton btnConfirmPin) {
        if (checkingIn) return;
        checkingIn = true;
        tvPinError.setVisibility(View.GONE);
        btnConfirmPin.setEnabled(false);
        btnConfirmPin.setText("Đang xác nhận...");

        if (checkInCall != null) checkInCall.cancel();
        checkInCall = ApiClient.get(requireContext())
                .checkInAttendance(new CheckInRequest(null, pin));
        checkInCall.enqueue(new Callback<ApiResponse<CheckInResult>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<CheckInResult>> call,
                                   @NonNull Response<ApiResponse<CheckInResult>> res) {
                if (!isAdded() || getView() == null) return;
                checkingIn = false;
                btnConfirmPin.setEnabled(true);
                btnConfirmPin.setText("Xác nhận điểm danh");

                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    if (dialog.isShowing()) dialog.dismiss();
                    showResultSheet(RESULT_SUCCESS, res.body().getData(), null);
                    return;
                }
                String msg = ApiErrors.messageOf(res, "Mã PIN không chính xác hoặc đã hết hạn");
                tvPinError.setText(msg);
                tvPinError.setVisibility(View.VISIBLE);
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<CheckInResult>> call, @NonNull Throwable t) {
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                checkingIn = false;
                btnConfirmPin.setEnabled(true);
                btnConfirmPin.setText("Xác nhận điểm danh");
                tvPinError.setText(ApiErrors.NETWORK_ERROR);
                tvPinError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void showResultSheet(int kind, @Nullable CheckInResult result, @Nullable String errorMsg) {
        if (!isAdded()) return;
        if (barcodeScanner != null) barcodeScanner.pause();
        if (resultDialog != null && resultDialog.isShowing()) resultDialog.dismiss();

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        View sheet = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_checkin_result, null);
        dialog.setContentView(sheet);

        LinearLayout boxBanner = sheet.findViewById(R.id.boxBanner);
        ImageView ivIcon = sheet.findViewById(R.id.ivResultIcon);
        TextView tvTitle = sheet.findViewById(R.id.tvResultTitle);
        TextView tvSub = sheet.findViewById(R.id.tvResultSub);
        MaterialButton btnPrimary = sheet.findViewById(R.id.btnPrimaryAction);
        MaterialButton btnClose = sheet.findViewById(R.id.btnCloseSheet);

        if (kind == RESULT_SUCCESS && result != null) {
            boxBanner.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_success_container)));
            ivIcon.setImageResource(R.drawable.ic_check_circle);
            ivIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.color_success));
            boolean isLate = "LATE".equals(result.getStatus());
            tvTitle.setText(isLate ? "Điểm danh thành công (Đi muộn)" : "Điểm danh thành công!");
            tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_success));
            String course = result.getCourseName() != null ? result.getCourseName() : "Lớp học";
            String time = HomeFormat.dateTime(result.getCheckInTime());
            tvSub.setText(time.isEmpty() ? course : course + "\nCheck-in: " + time);
            btnPrimary.setText("Xem lịch sử điểm danh");
            btnPrimary.setOnClickListener(v -> {
                dialog.dismiss();
                openChild(result.getCourseId() != null
                        ? StudentAttendanceHistoryFragment.newInstance(result.getCourseId())
                        : new StudentAttendanceHistoryFragment());
            });
        } else if (kind == RESULT_EXPIRED) {
            boxBanner.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_warning_container)));
            ivIcon.setImageResource(R.drawable.ic_close);
            ivIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.color_warning));
            tvTitle.setText("Mã QR đã hết hạn");
            tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_warning));
            tvSub.setText(errorMsg != null ? errorMsg : "Phiên điểm danh đã kết thúc. Vui lòng nhờ giảng viên tạo mã mới.");
            btnPrimary.setText("Quét lại");
            btnPrimary.setOnClickListener(v -> dialog.dismiss());
        } else {
            boxBanner.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_danger_container)));
            ivIcon.setImageResource(R.drawable.ic_close);
            ivIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.color_danger));
            tvTitle.setText("Mã QR không hợp lệ");
            tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_danger));
            tvSub.setText(errorMsg != null ? errorMsg : "Mã QR bạn vừa quét không hợp lệ. Vui lòng thử lại.");
            btnPrimary.setText("Quét lại");
            btnPrimary.setOnClickListener(v -> dialog.dismiss());
        }

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.setOnDismissListener(d -> {
            if (resultDialog == dialog) resultDialog = null;
            resumeScannerSafely();
        });

        resultDialog = dialog;
        dialog.show();
    }

    private void setupPinBox(EditText[] boxes, int index, TextView tvPinError) {
        boxes[index].setFilters(new InputFilter[]{(source, start, end, dest, dstart, dend) -> {
            if (applyingPaste) return null;
            int len = end - start;
            if (len > 1) {
                String digits = source.subSequence(start, end).toString().replaceAll("\\D", "");
                if (!digits.isEmpty()) {
                    boxes[index].post(() -> fillPinFromPaste(boxes, index, digits));
                }
                return "";
            }
            if (len == 1 && dest.length() >= 1 && dstart == dend) {
                return "";
            }
            return null;
        }});

        boxes[index].addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (applyingPaste) return;
                tvPinError.setVisibility(View.GONE);
                if (s.length() == 1 && index < PIN_LEN - 1) {
                    boxes[index + 1].requestFocus();
                }
            }
        });

        boxes[index].setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_DEL
                    && event.getAction() == KeyEvent.ACTION_DOWN
                    && boxes[index].getText().length() == 0
                    && index > 0) {
                boxes[index - 1].setText("");
                boxes[index - 1].requestFocus();
                return true;
            }
            return false;
        });
    }

    private void fillPinFromPaste(EditText[] boxes, int startIndex, String digits) {
        if (!isAdded() || getView() == null) return;
        applyingPaste = true;
        try {
            int pos = digits.length() >= PIN_LEN ? 0 : startIndex;
            int count = 0;
            int lastFilled = pos;
            while (pos < PIN_LEN && count < digits.length()) {
                boxes[pos].setText(String.valueOf(digits.charAt(count)));
                lastFilled = pos;
                pos++;
                count++;
            }
            int nextFocus = Math.min(PIN_LEN - 1, lastFilled + (pos < PIN_LEN ? 1 : 0));
            boxes[nextFocus].requestFocus();
            boxes[nextFocus].setSelection(boxes[nextFocus].getText().length());
        } finally {
            applyingPaste = false;
        }
    }

    private void openChild(Fragment fragment) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .addToBackStack(null)
                .commit();
    }
}
