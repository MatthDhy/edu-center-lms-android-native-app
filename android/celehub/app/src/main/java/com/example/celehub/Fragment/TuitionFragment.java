package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.TuitionBillItem;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.StatusChip;
import com.google.android.material.card.MaterialCardView;

/** Học phí của học viên: tab "Cần thanh toán" và "Lịch sử". */
public class TuitionFragment extends Fragment {

    private static final int TAB_DUE = 0;
    private static final int TAB_HISTORY = 1;
    private static final int[] HISTORY_TINTS = {0xFFEAF8F0, 0xFFF3EFFE, 0xFFEAF1FD};

    private final List<TuitionBillItem> all = new ArrayList<>();
    private int tab = TAB_DUE;
    private boolean isLoading;
    private TextView[] tabViews;
    private Call<ApiResponse<List<TuitionBillItem>>> loading;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_tuition, container, false);
        ChildHeader.bind(this, view, "Học phí");

        tabViews = new TextView[]{text(view, R.id.tabDue), text(view, R.id.tabHistory)};
        for (int i = 0; i < tabViews.length; i++) {
            final int index = i;
            tabViews[i].setOnClickListener(v -> {
                tab = index;
                styleTabs();
                if (!isLoading) render();
            });
        }
        styleTabs();

        view.findViewById(R.id.btnRetry).setOnClickListener(v -> load());
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        load();
    }

    @Override
    public void onDestroyView() {
        if (loading != null) loading.cancel();
        loading = null;
        isLoading = false;
        tabViews = null;
        super.onDestroyView();
    }

    // ===================== Gọi API =====================

    private void load() {
        View v = getView();
        if (v == null) return;
        if (loading != null) loading.cancel();
        isLoading = true;
        v.findViewById(R.id.progressLoading).setVisibility(View.VISIBLE);
        v.findViewById(R.id.cardSummary).setVisibility(View.GONE);
        v.findViewById(R.id.tvSectionTitle).setVisibility(View.GONE);
        v.findViewById(R.id.tvHistoryHint).setVisibility(View.GONE);
        ((LinearLayout) v.findViewById(R.id.llList)).removeAllViews();
        v.findViewById(R.id.btnRetry).setVisibility(View.GONE);
        v.findViewById(R.id.tvEmpty).setVisibility(View.GONE);

        loading = ApiClient.get(requireContext()).getTuitionBills();
        loading.enqueue(new Callback<ApiResponse<List<TuitionBillItem>>>() {
            @Override
            public void onResponse(Call<ApiResponse<List<TuitionBillItem>>> call,
                                   Response<ApiResponse<List<TuitionBillItem>>> res) {
                isLoading = false;
                View view = getView();
                if (call.isCanceled() || !isAdded() || view == null) return;
                view.findViewById(R.id.progressLoading).setVisibility(View.GONE);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    all.clear();
                    all.addAll(res.body().getData());
                    render();
                } else {
                    showError(ApiErrors.messageOf(res, "Không tải được học phí"));
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<TuitionBillItem>>> call, Throwable t) {
                isLoading = false;
                View view = getView();
                if (call.isCanceled() || !isAdded() || view == null) return;
                view.findViewById(R.id.progressLoading).setVisibility(View.GONE);
                showError(ApiErrors.NETWORK_ERROR);
            }
        });
    }

    // ===================== Hiển thị =====================

    private void styleTabs() {
        for (int i = 0; i < tabViews.length; i++) {
            boolean on = i == tab;
            if (on) {
                tabViews[i].setBackgroundResource(R.drawable.bg_round_12);
                tabViews[i].setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF3B2A78));
                tabViews[i].setTextColor(0xFFFFFFFF);
            } else {
                tabViews[i].setBackground(null);
                tabViews[i].setTextColor(requireContext().getColor(R.color.color_text_muted));
            }
        }
    }

    private void render() {
        View v = getView();
        if (v == null) return;

        List<TuitionBillItem> unpaid = new ArrayList<>();
        List<TuitionBillItem> paid = new ArrayList<>();
        for (TuitionBillItem b : all) (b.isPaid() ? paid : unpaid).add(b);

        // Quá hạn lên đầu, rồi theo hạn đóng gần nhất
        Collections.sort(unpaid, (x, y) -> {
            if (x.isOverdue() != y.isOverdue()) return x.isOverdue() ? -1 : 1;
            return nz(x.getDueDate()).compareTo(nz(y.getDueDate()));
        });
        // Đóng gần nhất lên đầu
        Collections.sort(paid, (x, y) -> nz(y.getPaidAt()).compareTo(nz(x.getPaidAt())));

        boolean due = tab == TAB_DUE;
        v.findViewById(R.id.cardSummary).setVisibility(due ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.tvSectionTitle).setVisibility(due && !unpaid.isEmpty() ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.tvHistoryHint).setVisibility(!due && !paid.isEmpty() ? View.VISIBLE : View.GONE);

        LinearLayout list = v.findViewById(R.id.llList);
        list.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        if (due) {
            bindSummary(v, unpaid);
            for (TuitionBillItem b : unpaid) list.addView(dueRow(inflater, list, b));
        } else {
            String lastMonth = "";
            for (TuitionBillItem b : paid) {
                String month = HomeFormat.monthLabel(b.getPaidAt());
                if (!month.isEmpty() && !month.equals(lastMonth)) {
                    TextView label = (TextView) inflater.inflate(R.layout.item_tuition_month, list, false);
                    label.setText(month);
                    list.addView(label);
                    lastMonth = month;
                }
                list.addView(historyRow(inflater, list, b));
            }
        }

        TextView empty = text(v, R.id.tvEmpty);
        boolean none = due ? unpaid.isEmpty() : paid.isEmpty();
        if (none) {
            empty.setText(due ? "Bạn không có khoản học phí nào cần đóng" : "Chưa có giao dịch nào");
            empty.setVisibility(View.VISIBLE);
        } else {
            empty.setVisibility(View.GONE);
        }
    }

    private void bindSummary(View v, List<TuitionBillItem> unpaid) {
        long total = 0;
        String nearest = null;
        for (TuitionBillItem b : unpaid) {
            total += b.getRemaining();
            String d = b.getDueDate();
            if (d != null && !d.isEmpty() && (nearest == null || d.compareTo(nearest) < 0)) nearest = d;
        }
        text(v, R.id.tvTotalDue).setText(HomeFormat.money(total));

        TextView due = text(v, R.id.tvNearestDue);
        due.setVisibility(nearest == null ? View.GONE : View.VISIBLE);
        if (nearest != null) due.setText("Hạn gần nhất: " + HomeFormat.dateOnly(nearest));

        text(v, R.id.tvUnpaidChip).setText(unpaid.isEmpty()
                ? "Đã đóng đủ" : unpaid.size() + " khoản chưa đóng");
    }

    private View dueRow(LayoutInflater inflater, ViewGroup parent, TuitionBillItem b) {
        View row = inflater.inflate(R.layout.item_tuition_due, parent, false);
        text(row, R.id.tvDueTitle).setText(b.getCourseName());
        String dueDate = HomeFormat.dateOnly(b.getDueDate());
        text(row, R.id.tvDueSub).setText(dueDate.isEmpty() ? b.getTitle() : b.getTitle() + " • Hạn " + dueDate);
        text(row, R.id.tvDueAmount).setText(HomeFormat.money(b.getRemaining()));

        TextView chip = text(row, R.id.tvDueChip);
        if (b.isOverdue()) {
            StatusChip.apply(chip, "Quá hạn", StatusChip.Variant.DANGER);
            ((MaterialCardView) row).setCardBackgroundColor(requireContext().getColor(R.color.color_danger_container));
        } else {
            StatusChip.apply(chip, "Chưa đóng", StatusChip.Variant.WARNING);
        }

        View.OnClickListener pay = x -> {
            if (b.getId() != null) openChild(VietQrFragment.newInstance(b.getId()));
        };
        row.findViewById(R.id.btnPay).setOnClickListener(pay);
        row.setOnClickListener(pay);
        return row;
    }

    private View historyRow(LayoutInflater inflater, ViewGroup parent, TuitionBillItem b) {
        View row = inflater.inflate(R.layout.item_tuition_history, parent, false);
        int idx = b.getCourseId() == null ? 0 : Math.floorMod(b.getCourseId().intValue(), HISTORY_TINTS.length);
        ((MaterialCardView) row).setCardBackgroundColor(HISTORY_TINTS[idx]);

        text(row, R.id.tvHisTitle).setText(b.getCourseName());
        text(row, R.id.tvHisSub).setText(HomeFormat.shortDateTime(b.getPaidAt()) + " • " + b.getTitle());
        text(row, R.id.tvHisAmount).setText(HomeFormat.money(b.getAmount()));
        StatusChip.apply(text(row, R.id.tvHisChip), "Đã đóng", StatusChip.Variant.SUCCESS);

        row.setOnClickListener(x -> {
            if (b.getPaymentId() != null) openChild(ReceiptFragment.newInstance(b.getPaymentId()));
        });
        return row;
    }

    private void showError(String message) {
        View v = getView();
        if (v == null) return;
        if (all.isEmpty()) {
            v.findViewById(R.id.cardSummary).setVisibility(View.GONE);
            v.findViewById(R.id.tvSectionTitle).setVisibility(View.GONE);
            v.findViewById(R.id.tvHistoryHint).setVisibility(View.GONE);
            ((LinearLayout) v.findViewById(R.id.llList)).removeAllViews();
        }
        TextView empty = text(v, R.id.tvEmpty);
        empty.setText(message);
        empty.setVisibility(View.VISIBLE);
        v.findViewById(R.id.btnRetry).setVisibility(View.VISIBLE);
    }

    private void openChild(Fragment fragment) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .addToBackStack(null)
                .commit();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private TextView text(View root, int id) {
        return root.findViewById(id);
    }
}
