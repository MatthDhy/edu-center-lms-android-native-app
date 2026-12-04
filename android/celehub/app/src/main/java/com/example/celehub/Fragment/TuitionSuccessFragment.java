package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.ReceiptResponse;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;

/** Màn "Thanh toán thành công". paymentId = -1 nghĩa là chưa biết biên lai (chỉ hiện lời báo chung). */
public class TuitionSuccessFragment extends Fragment {

    private static final String ARG_PAYMENT_ID = "payment_id";

    private Call<ApiResponse<ReceiptResponse>> call;

    public static TuitionSuccessFragment newInstance(long paymentId) {
        TuitionSuccessFragment f = new TuitionSuccessFragment();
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
        View view = inflater.inflate(R.layout.fragment_tuition_success, container, false);
        ChildHeader.bind(this, view, "Thanh toán thành công");

        long paymentId = requireArguments().getLong(ARG_PAYMENT_ID, -1);

        view.findViewById(R.id.btnHome).setOnClickListener(v -> {
            if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
            getParentFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        });

        View btnReceipt = view.findViewById(R.id.btnViewReceipt);
        if (paymentId > 0) {
            btnReceipt.setOnClickListener(v -> {
                if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
                getParentFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragmentContainer, ReceiptFragment.newInstance(paymentId))
                        .addToBackStack(null)
                        .commit();
            });
            loadReceipt(paymentId);
        } else {
            btnReceipt.setVisibility(View.GONE);
        }
        return view;
    }

    @Override
    public void onDestroyView() {
        if (call != null) call.cancel();
        call = null;
        super.onDestroyView();
    }

    private void loadReceipt(long paymentId) {
        call = ApiClient.get(requireContext()).getReceipt(paymentId);
        call.enqueue(new Callback<ApiResponse<ReceiptResponse>>() {
            @Override
            public void onResponse(Call<ApiResponse<ReceiptResponse>> c,
                                   Response<ApiResponse<ReceiptResponse>> res) {
                View v = getView();
                if (c.isCanceled() || !isAdded() || v == null) return;
                if (!res.isSuccessful() || res.body() == null || res.body().getData() == null) return;

                ReceiptResponse r = res.body().getData();
                SessionManager s = SessionManager.get(requireContext());
                ((TextView) v.findViewById(R.id.tvSuccCourse)).setText(r.getCourseName());
                ((TextView) v.findViewById(R.id.tvSuccAmount)).setText(HomeFormat.money(r.getAmount()));
                ((TextView) v.findViewById(R.id.tvSuccSub)).setText(
                        r.getStudentName() + " • " + s.getDisplayCode() + " • " + r.getTitle());
                v.findViewById(R.id.cardSucc).setVisibility(View.VISIBLE);
            }

            @Override
            public void onFailure(Call<ApiResponse<ReceiptResponse>> c, Throwable t) {

            }
        });
    }
}