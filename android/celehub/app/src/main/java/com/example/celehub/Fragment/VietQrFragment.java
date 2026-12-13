package com.example.celehub.Fragment;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.TuitionBillItem;
import com.example.celehub.Model.VietQrResponse;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.InfoRows;
import com.example.celehub.Util.MediaSaver;

/**
 * Màn VietQR của một khoản học phí. Tự kiểm tra mỗi 5 giây;
 * khi khoản chuyển sang đã đóng thì sang màn "Thanh toán thành công".
 */
public class VietQrFragment extends Fragment {

    private static final String ARG_BILL_ID = "bill_id";
    private static final long POLL_MS = 5000;
    /** {packageName, displayName, vietQrAppId} — appId dùng cho deeplink https://dl.vietqr.io/pay. */
    private static final String[][] BANK_APPS = {
            {"com.mbmobile", "MB Bank", "mb"},
            {"com.VCB", "Vietcombank", "vcb"},
            {"vn.com.techcombank.bb.app", "Techcombank", "tcb"},
            {"com.vnpay.bidv", "BIDV SmartBanking", "bidv"},
            {"com.vietinbank.ipay", "VietinBank iPay", "icb"},
            {"mobile.acb.com.vn", "ACB ONE", "acb"},
            {"com.tpb.mb.gprsandroid", "TPBank", "tpb"},
            {"com.vnpay.vpbankonline", "VPBank NEO", "vpb"},
            {"com.vnpay.Agribank3g", "Agribank Plus", "vba"},
            {"com.sacombank.ewallet", "Sacombank Pay", "sacombank"},
            {"vn.com.ocb.omni", "OCB OMNI", "ocb"},
            {"com.mservice.momotransfer", "MoMo", "momo"},
            {"vn.com.vng.zalopay", "ZaloPay", "zalopay"}
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Call<ApiResponse<VietQrResponse>> qrCall;
    private Call<ApiResponse<List<TuitionBillItem>>> pollCall;
    private long billId;
    private VietQrResponse qr;
    private boolean paidDetected;
    private Long paidPaymentId;
    private boolean navigated;

    private final ActivityResultLauncher<String> storagePermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) saveQr();
                else toast("Cần cấp quyền lưu ảnh để tải mã QR");
            });

    public static VietQrFragment newInstance(long billId) {
        VietQrFragment f = new VietQrFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_BILL_ID, billId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_vietqr, container, false);
        ChildHeader.bind(this, view, "VietQR");
        billId = requireArguments().getLong(ARG_BILL_ID);

        view.findViewById(R.id.btnSaveQr).setOnClickListener(v -> onSaveQrClick());
        view.findViewById(R.id.btnOpenBank).setOnClickListener(v -> onOpenBankClick());
        loadQr();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (paidDetected) navigateSuccess();   // đã đóng xong lúc app ở nền (đang ở app ngân hàng)
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacksAndMessages(null);
        if (qrCall != null) {
            qrCall.cancel();
            qrCall = null;
        }
        if (pollCall != null) {
            pollCall.cancel();
            pollCall = null;
        }
        super.onDestroyView();
    }

    // ===================== Tải mã QR =====================

    private void loadQr() {
        if (qrCall != null) qrCall.cancel();
        qrCall = ApiClient.get(requireContext()).getVietQr(billId);
        qrCall.enqueue(new Callback<ApiResponse<VietQrResponse>>() {
            @Override
            public void onResponse(Call<ApiResponse<VietQrResponse>> c,
                                   Response<ApiResponse<VietQrResponse>> res) {
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    bind(res.body().getData());
                    schedulePoll();
                } else if (res.code() == 409) {
                    finishPaid(null);   // khoản này vừa được đóng xong
                } else {
                    showError(ApiErrors.messageOf(res, "Không tạo được mã VietQR"));
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<VietQrResponse>> c, Throwable t) {
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                showError(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void bind(VietQrResponse q) {
        qr = q;
        View v = requireView();
        v.findViewById(R.id.progressQr).setVisibility(View.GONE);
        v.findViewById(R.id.cardQrHead).setVisibility(View.VISIBLE);
        v.findViewById(R.id.llQrContent).setVisibility(View.VISIBLE);

        SessionManager s = SessionManager.get(requireContext());
        text(v, R.id.tvQrCourse).setText(q.getCourseName());
        text(v, R.id.tvQrAmount).setText(HomeFormat.money(q.getAmount()));
        text(v, R.id.tvQrStudent).setText(s.getFullName() + " • " + s.getDisplayCode() + " • " + q.getTitle());

        LinearLayout info = v.findViewById(R.id.llQrInfo);
        info.removeAllViews();
        InfoRows.add(info, "Ngân hàng", q.getBankName(), q.getBankName());
        InfoRows.add(info, "Số tài khoản", q.getAccountNumber(), q.getAccountNumber());
        InfoRows.add(info, "Chủ tài khoản", q.getAccountName(), q.getAccountName());
        InfoRows.add(info, "Số tiền", HomeFormat.money(q.getAmount()), String.valueOf(q.getAmount()));
        InfoRows.add(info, "Nội dung chuyển khoản", q.getTransferContent(), q.getTransferContent());

        ImageView img = v.findViewById(R.id.imgQr);
        Glide.with(this)
                .load(q.getQrImageUrl())
                .placeholder(R.drawable.bg_image_placeholder)
                .error(R.drawable.bg_image_error)
                .into(img);
        img.setOnClickListener(x -> {
            if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
            ImageViewerDialogFragment.newInstance(q.getQrImageUrl())
                    .show(getParentFragmentManager(), "image_viewer");
        });
    }

    private void showError(String message) {
        View v = getView();
        if (v == null) return;
        v.findViewById(R.id.progressQr).setVisibility(View.GONE);
        TextView error = text(v, R.id.tvQrError);
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    // ===================== Tải QR, mở app ngân hàng =====================

    private void onSaveQrClick() {
        if (qr == null) return;
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }
        saveQr();
    }

    private void saveQr() {
        if (qr == null) return;
        Glide.with(this).asBitmap().load(qr.getQrImageUrl()).into(new CustomTarget<Bitmap>() {
            @Override
            public void onResourceReady(@NonNull Bitmap bmp, @Nullable Transition<? super Bitmap> t) {
                if (!isAdded()) return;
                final android.content.Context appCtx = requireContext().getApplicationContext();
                final String fileName = "CeLeHub_QR_" + billId;
                new Thread(() -> {
                    boolean saved = MediaSaver.saveImage(appCtx, bmp, fileName);
                    handler.post(() -> {
                        if (!isAdded()) return;
                        toast(saved ? "Đã lưu mã QR vào Thư viện" : "Không lưu được ảnh QR");
                    });
                }).start();
            }

            @Override
            public void onLoadCleared(@Nullable Drawable placeholder) { }

            @Override
            public void onLoadFailed(@Nullable Drawable errorDrawable) {
                if (isAdded()) toast("Không tải được ảnh QR");
            }
        });
    }

    private void onOpenBankClick() {
        View v = getView();
        if (v == null) return;

        TextView waiting = text(v, R.id.tvQrWaiting);
        SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.US);
        hm.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        waiting.setText("Đang chờ xác nhận • Đã mở app ngân hàng lúc "
                + hm.format(new Date())
                + ". Màn hình sẽ tự cập nhật khi nhận được tiền.");
        waiting.setVisibility(View.VISIBLE);
        ((TextView) v.findViewById(R.id.btnOpenBank)).setText("Đang xác nhận");

        PackageManager pm = requireContext().getPackageManager();
        List<String> labels = new ArrayList<>();
        List<String[]> installed = new ArrayList<>();
        for (String[] app : BANK_APPS) {
            if (pm.getLaunchIntentForPackage(app[0]) != null) {
                labels.add(app[1]);
                installed.add(app);
            }
        }
        if (installed.isEmpty()) {
            toast("Hãy mở app ngân hàng và quét mã QR đã tải");
        } else if (installed.size() == 1) {
            openBankApp(installed.get(0)[0], installed.get(0)[2]);
        } else {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Chọn app ngân hàng")
                    .setItems(labels.toArray(new String[0]), (d, which) ->
                            openBankApp(installed.get(which)[0], installed.get(which)[2]))
                    .show();
        }
    }

    /** Mở app ngân hàng bằng VietQR Deeplink (tự điền STK, số tiền, nội dung); fallback mở app thường nếu máy/app từ chối. */
    private void openBankApp(String packageName, String vietQrAppId) {
        if (!isAdded()) return;
        PackageManager pm = requireContext().getPackageManager();
        String bankId = qr != null ? qr.getBankId() : null;
        String acc = qr != null ? qr.getAccountNumber() : null;
        if (qr != null && vietQrAppId != null && !vietQrAppId.isEmpty()
                && bankId != null && !bankId.isEmpty()
                && acc != null && !acc.isEmpty()) {
            Uri uri = Uri.parse("https://dl.vietqr.io/pay")
                    .buildUpon()
                    .appendQueryParameter("app", vietQrAppId)
                    .appendQueryParameter("ba", acc + "@" + bankId)
                    .appendQueryParameter("am", String.valueOf(qr.getAmount()))
                    .appendQueryParameter("tn", qr.getTransferContent() != null ? qr.getTransferContent() : "")
                    .build();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
                return;
            } catch (Exception ignored) {
                // Fallback mở app trực tiếp bên dưới
            }
        }
        Intent launch = pm.getLaunchIntentForPackage(packageName);
        if (launch != null) {
            startActivity(launch);
        } else {
            toast("Không mở được app ngân hàng, vui lòng mở thủ công và quét mã QR");
        }
    }

    // ===================== Polling 5 giây =====================

    private void schedulePoll() {
        if (paidDetected) return;
        handler.postDelayed(this::pollOnce, POLL_MS);
    }

    private void pollOnce() {
        if (paidDetected || !isAdded()) return;
        if (pollCall != null) pollCall.cancel();
        pollCall = ApiClient.get(requireContext()).getTuitionBills();
        pollCall.enqueue(new Callback<ApiResponse<List<TuitionBillItem>>>() {
            @Override
            public void onResponse(Call<ApiResponse<List<TuitionBillItem>>> c,
                                   Response<ApiResponse<List<TuitionBillItem>>> res) {
                if (c.isCanceled() || !isAdded()) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    for (TuitionBillItem b : res.body().getData()) {
                        if (b.getId() != null && b.getId() == billId && b.isPaid()) {
                            finishPaid(b.getPaymentId());
                            return;
                        }
                    }
                }
                schedulePoll();
            }

            @Override
            public void onFailure(Call<ApiResponse<List<TuitionBillItem>>> c, Throwable t) {
                if (c.isCanceled() || !isAdded()) return;
                schedulePoll();   // mất mạng thoáng qua, thử lại lần sau
            }
        });
    }

    private void finishPaid(@Nullable Long paymentId) {
        paidDetected = true;
        paidPaymentId = paymentId;
        if (isResumed()) navigateSuccess();   // đang ở nền thì onResume sẽ gọi
    }

    /** Bỏ màn VietQR rồi sang màn thành công; bấm Back ở đó sẽ về danh sách học phí (tự tải lại). */
    private void navigateSuccess() {
        if (navigated || !isAdded()) return;
        FragmentManager fm = getParentFragmentManager();
        if (fm.isStateSaved()) return;
        navigated = true;
        fm.popBackStack();
        fm.beginTransaction()
                .replace(R.id.fragmentContainer,
                        TuitionSuccessFragment.newInstance(paidPaymentId == null ? -1 : paidPaymentId))
                .addToBackStack(null)
                .commit();
    }

    private void toast(String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    private TextView text(View root, int id) {
        return root.findViewById(id);
    }
}