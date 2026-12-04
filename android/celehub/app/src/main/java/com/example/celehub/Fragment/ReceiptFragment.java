package com.example.celehub.Fragment;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import java.io.File;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.ReceiptResponse;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.InfoRows;
import com.example.celehub.Util.MediaSaver;
import com.example.celehub.Util.ReceiptPdf;

/** Biên lai học phí: xem, tải PDF, chia sẻ. */
public class ReceiptFragment extends Fragment {

    private static final String ARG_PAYMENT_ID = "payment_id";

    private Call<ApiResponse<ReceiptResponse>> call;
    private ReceiptResponse current;

    public static ReceiptFragment newInstance(long paymentId) {
        ReceiptFragment f = new ReceiptFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_PAYMENT_ID, paymentId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_receipt, container, false);
        ChildHeader.bind(this, view, "Biên lai");

        view.findViewById(R.id.btnPdf).setOnClickListener(v -> download());
        view.findViewById(R.id.btnShare).setOnClickListener(v -> share());
        load(requireArguments().getLong(ARG_PAYMENT_ID));
        return view;
    }

    @Override
    public void onDestroyView() {
        if (call != null) call.cancel();
        call = null;
        super.onDestroyView();
    }

    // ===================== Tải dữ liệu =====================

    private void load(long paymentId) {
        call = ApiClient.get(requireContext()).getReceipt(paymentId);
        call.enqueue(new Callback<ApiResponse<ReceiptResponse>>() {
            @Override
            public void onResponse(Call<ApiResponse<ReceiptResponse>> c,
                                   Response<ApiResponse<ReceiptResponse>> res) {
                View v = getView();
                if (c.isCanceled() || !isAdded() || v == null) return;
                v.findViewById(R.id.progressRc).setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    bind(v, res.body().getData());
                } else {
                    showError(v, ApiErrors.messageOf(res, "Không tải được biên lai"));
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<ReceiptResponse>> c, Throwable t) {
                View v = getView();
                if (c.isCanceled() || !isAdded() || v == null) return;
                v.findViewById(R.id.progressRc).setVisibility(View.GONE);
                showError(v, ApiErrors.NETWORK_ERROR);
            }
        });
    }

    private void bind(View v, ReceiptResponse r) {
        current = r;
        v.findViewById(R.id.llRcContent).setVisibility(View.VISIBLE);
        ((TextView) v.findViewById(R.id.tvRcAmount)).setText(HomeFormat.money(r.getAmount()));

        SessionManager s = SessionManager.get(requireContext());
        LinearLayout rows = v.findViewById(R.id.llRcRows);
        rows.removeAllViews();
        InfoRows.add(rows, "Khóa học", r.getCourseName(), null);
        InfoRows.add(rows, "Khoản phí", r.getTitle(), null);
        InfoRows.add(rows, "Học viên", r.getStudentName() + " • " + s.getDisplayCode(), null);
        InfoRows.add(rows, "Phương thức", ReceiptPdf.methodLabel(r.getMethod()), null);
        InfoRows.add(rows, "Thời gian", HomeFormat.dateTime(r.getPaidAt()), null);
        InfoRows.add(rows, "Số biên lai", r.getReceiptNo(), r.getReceiptNo());
    }

    private void showError(View v, String message) {
        TextView error = v.findViewById(R.id.tvRcError);
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    // ===================== Tải PDF, chia sẻ =====================

    @Nullable
    private File makePdf() {
        if (current == null) return null;
        try {
            return ReceiptPdf.create(requireContext(), current);
        } catch (Exception e) {
            toast("Không tạo được tệp PDF");
            return null;
        }
    }

    private void download() {
        if (!isAdded()) return;
        File pdf = makePdf();
        if (pdf == null) return;
        String where = MediaSaver.saveToDownloads(requireContext(), pdf, "application/pdf");
        toast(where == null ? "Không lưu được biên lai" : "Đã lưu biên lai vào " + where);
    }

    private void share() {
        if (!isAdded()) return;
        File pdf = makePdf();
        if (pdf == null) return;
        Uri uri = FileProvider.getUriForFile(requireContext(),
                requireContext().getPackageName() + ".fileprovider", pdf);
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("application/pdf")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, "Biên lai học phí " + current.getReceiptNo())
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, "Chia sẻ biên lai"));
    }

    private void toast(String message) {
        if (isAdded()) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }
    }
}