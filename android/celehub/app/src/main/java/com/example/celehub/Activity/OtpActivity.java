package com.example.celehub.Activity;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.ForgotPasswordRequest;
import com.example.celehub.Model.VerifyOtpRequest;
import com.example.celehub.Model.VerifyOtpResponse;

import com.example.celehub.R;
import com.google.android.material.button.MaterialButton;

public class OtpActivity extends AppCompatActivity {
    private String email;
    private static final int OTP_LENGTH = 6;
    private static final long RESEND_COOLDOWN_MS = 60_000L;
    private final EditText[] boxes = new EditText[OTP_LENGTH];
    private final List<Call<?>> activeCalls = new ArrayList<>();
    private TextView tvResendOtp;
    private CountDownTimer resendTimer;
    private boolean canResend = false;
    private boolean applyingPaste = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_otp);
        email = getIntent().getStringExtra("email");

        int[] ids = {R.id.otp1, R.id.otp2, R.id.otp3, R.id.otp4, R.id.otp5, R.id.otp6};
        for (int i = 0; i < OTP_LENGTH; i++) {
            boxes[i] = findViewById(ids[i]);
            setupBox(i);
        }
        boxes[0].requestFocus();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        MaterialButton btnContinue = findViewById(R.id.btnContinue);
        btnContinue.setOnClickListener(v -> verifyOtp());

        tvResendOtp = findViewById(R.id.tvResendOtp);
        tvResendOtp.setOnClickListener(v -> resendOtp());
        startResendCountdown();
    }

    @Override
    protected void onDestroy() {
        if (resendTimer != null) {
            resendTimer.cancel();
            resendTimer = null;
        }
        for (Call<?> c : activeCalls) {
            c.cancel();
        }
        activeCalls.clear();
        super.onDestroy();
    }

    /** Gõ xong 1 số thì tự nhảy sang ô kế tiếp; dán chuỗi số thì điền đủ các ô; bấm xóa ở ô trống thì lùi. */
    private void setupBox(final int index) {
        boxes[index].setFilters(new InputFilter[]{(source, start, end, dest, dstart, dend) -> {
            if (applyingPaste) return null;
            int len = end - start;
            if (len > 1) {
                String digits = source.subSequence(start, end).toString().replaceAll("\\D", "");
                if (!digits.isEmpty()) {
                    boxes[index].post(() -> fillFromPaste(index, digits));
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
                if (s.length() == 1 && index < OTP_LENGTH - 1) {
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

    private void fillFromPaste(int startIndex, String digits) {
        if (isFinishing() || isDestroyed()) return;
        applyingPaste = true;
        try {
            int pos = digits.length() >= OTP_LENGTH ? 0 : startIndex;
            int count = 0;
            int lastFilled = pos;
            while (pos < OTP_LENGTH && count < digits.length()) {
                boxes[pos].setText(String.valueOf(digits.charAt(count)));
                lastFilled = pos;
                pos++;
                count++;
            }
            int nextFocus = Math.min(OTP_LENGTH - 1, lastFilled + (pos < OTP_LENGTH ? 1 : 0));
            boxes[nextFocus].requestFocus();
            boxes[nextFocus].setSelection(boxes[nextFocus].getText().length());
        } finally {
            applyingPaste = false;
        }
    }

    private void startResendCountdown() {
        if (resendTimer != null) resendTimer.cancel();
        canResend = false;
        tvResendOtp.setEnabled(false);
        tvResendOtp.setTextColor(0xFF6B7280);
        resendTimer = new CountDownTimer(RESEND_COOLDOWN_MS, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (isFinishing() || isDestroyed() || tvResendOtp == null) return;
                long sec = Math.max(1, (millisUntilFinished + 999L) / 1000L);
                tvResendOtp.setText("Gửi lại mã sau " + sec + "s");
            }

            @Override
            public void onFinish() {
                if (isFinishing() || isDestroyed() || tvResendOtp == null) return;
                canResend = true;
                tvResendOtp.setEnabled(true);
                tvResendOtp.setText("Gửi lại mã OTP");
                tvResendOtp.setTextColor(0xFF6C4CDC);
            }
        }.start();
    }

    private void resendOtp() {
        if (!canResend || email == null || email.trim().isEmpty()) return;
        canResend = false;
        tvResendOtp.setEnabled(false);
        tvResendOtp.setText("Đang gửi lại mã...");

        Call<ApiResponse<Void>> call = ApiClient.get(this).forgotRequest(new ForgotPasswordRequest(email));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<Void>>() {
            @Override
            public void onResponse(Call<ApiResponse<Void>> c, Response<ApiResponse<Void>> res) {
                activeCalls.remove(c);
                if (c.isCanceled() || isFinishing() || isDestroyed()) return;
                if (res.isSuccessful()) {
                    Toast.makeText(OtpActivity.this, "Đã gửi lại mã OTP", Toast.LENGTH_SHORT).show();
                    startResendCountdown();
                } else {
                    canResend = true;
                    tvResendOtp.setEnabled(true);
                    tvResendOtp.setText("Gửi lại mã OTP");
                    tvResendOtp.setTextColor(0xFF6C4CDC);
                    Toast.makeText(OtpActivity.this,
                            ApiErrors.messageOf(res, "Không gửi lại được mã OTP"),
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Void>> c, Throwable t) {
                activeCalls.remove(c);
                if (c.isCanceled() || isFinishing() || isDestroyed()) return;
                canResend = true;
                tvResendOtp.setEnabled(true);
                tvResendOtp.setText("Gửi lại mã OTP");
                tvResendOtp.setTextColor(0xFF6C4CDC);
                Toast.makeText(OtpActivity.this, ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void verifyOtp() {
        StringBuilder code = new StringBuilder();
        for (EditText box : boxes) {
            code.append(box.getText().toString());
        }
        if (code.length() < OTP_LENGTH) {
            Toast.makeText(this, "Vui lòng nhập đủ 6 số", Toast.LENGTH_SHORT).show();
            return;
        }

        MaterialButton btnContinue = findViewById(R.id.btnContinue);
        btnContinue.setEnabled(false);

        Call<ApiResponse<VerifyOtpResponse>> call = ApiClient.get(this).forgotVerify(new VerifyOtpRequest(email, code.toString()));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<VerifyOtpResponse>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<VerifyOtpResponse>> call,
                                           Response<ApiResponse<VerifyOtpResponse>> res) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                        btnContinue.setEnabled(true);
                        if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                            Intent intent = new Intent(OtpActivity.this, ResetPasswordActivity.class);
                            intent.putExtra(ResetPasswordActivity.EXTRA_MODE, ResetPasswordActivity.MODE_FORGOT);
                            intent.putExtra(ResetPasswordActivity.EXTRA_RESET_TOKEN,
                                    res.body().getData().getResetToken());
                            startActivity(intent);
                            finish();
                        } else {
                            Toast.makeText(OtpActivity.this,
                                    ApiErrors.messageOf(res, "Mã OTP không đúng hoặc đã hết hạn"),
                                    Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<VerifyOtpResponse>> call, Throwable t) {
                        activeCalls.remove(call);
                        if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                        btnContinue.setEnabled(true);
                        Toast.makeText(OtpActivity.this, ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
                    }
                });

    }
}