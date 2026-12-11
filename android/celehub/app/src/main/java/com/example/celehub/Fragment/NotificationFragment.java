package com.example.celehub.Fragment;

import android.content.res.ColorStateList;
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
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Adapter.ClassNotificationAdapter;
import com.example.celehub.Adapter.GeneralNewsAdapter;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.NotificationItem;
import com.example.celehub.Model.NotificationPage;
import com.example.celehub.Model.UnreadCountResponse;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.UiStateHelper;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Thông báo 2 tab: "Chung" (lưới 2 cột tin tức kèm ảnh thumbnail) và "Lớp học" (danh sách hỗ trợ vuốt xóa).
 */
public class NotificationFragment extends Fragment {

    private static final String TYPE_GENERAL = "GENERAL";
    private static final String TYPE_CLASS = "CLASS";
    private static final int PAGE_SIZE = 20;

    private final List<NotificationItem> generalItems = new ArrayList<>();
    private final List<NotificationItem> classItems = new ArrayList<>();
    private final List<Call<?>> activeCalls = new ArrayList<>();

    private String activeType = TYPE_GENERAL;
    private int generalNextPage = 0, generalTotalPages = 1;
    private int classNextPage = 0, classTotalPages = 1;
    private long generalUnread = 0, classUnread = 0;
    private boolean generalLoadedOnce = false, classLoadedOnce = false;
    private boolean generalLoading = false, classLoading = false;
    private boolean markingAll = false;

    private TextView tabGeneral, tabClass, tvSummary, btnReadAll;
    private View viewEmptyState;
    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar progressLoading;
    private MaterialButton btnLoadMore;
    private RecyclerView rvNotifications;

    private GeneralNewsAdapter generalAdapter;
    private ClassNotificationAdapter classAdapter;
    private ItemTouchHelper swipeHelper;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_notification, container, false);
        ChildHeader.bind(this, view, getString(R.string.notif_title));

        tabGeneral = view.findViewById(R.id.tabGeneral);
        tabClass = view.findViewById(R.id.tabClass);
        tvSummary = view.findViewById(R.id.tvSummary);
        btnReadAll = view.findViewById(R.id.btnReadAll);
        viewEmptyState = view.findViewById(R.id.viewEmptyState);
        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        progressLoading = view.findViewById(R.id.progressLoading);
        btnLoadMore = view.findViewById(R.id.btnLoadMore);
        rvNotifications = view.findViewById(R.id.rvNotifications);

        if (swipeRefresh != null) {
            swipeRefresh.setColorSchemeResources(R.color.color_primary);
            swipeRefresh.setOnRefreshListener(this::refreshActiveTab);
        }

        generalAdapter = new GeneralNewsAdapter(this::onItemClick);
        classAdapter = new ClassNotificationAdapter(this::onItemClick);

        swipeHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public int getSwipeDirs(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                return TYPE_CLASS.equals(activeType) ? super.getSwipeDirs(rv, vh) : 0;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                int pos = vh.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || pos >= classItems.size()) return;
                deleteClassNotification(pos);
            }
        });
        swipeHelper.attachToRecyclerView(rvNotifications);

        tabGeneral.setOnClickListener(v -> switchTab(TYPE_GENERAL));
        tabClass.setOnClickListener(v -> switchTab(TYPE_CLASS));
        btnReadAll.setOnClickListener(v -> readAll());
        btnLoadMore.setOnClickListener(v -> loadPage(activeType));

        applyTabLayoutManager();
        styleTabs();
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadUnreadCount();
        if (isCurrentLoaded()) {
            render();
        } else {
            loadPage(activeType);
        }
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) {
            c.cancel();
        }
        activeCalls.clear();
        generalLoading = false;
        classLoading = false;
        markingAll = false;
        if (swipeHelper != null) {
            swipeHelper.attachToRecyclerView(null);
            swipeHelper = null;
        }
        generalAdapter = null;
        classAdapter = null;
        rvNotifications = null;
        tabGeneral = null;
        tabClass = null;
        tvSummary = null;
        btnReadAll = null;
        viewEmptyState = null;
        swipeRefresh = null;
        progressLoading = null;
        btnLoadMore = null;
        super.onDestroyView();
    }

    private void refreshActiveTab() {
        if (TYPE_GENERAL.equals(activeType)) {
            generalItems.clear();
            generalNextPage = 0;
            generalTotalPages = 1;
            generalLoadedOnce = false;
        } else {
            classItems.clear();
            classNextPage = 0;
            classTotalPages = 1;
            classLoadedOnce = false;
        }
        loadUnreadCount();
        loadPage(activeType);
    }

    private boolean isCurrentLoaded() {
        return TYPE_GENERAL.equals(activeType) ? generalLoadedOnce : classLoadedOnce;
    }

    private boolean isLoading(String type) {
        return TYPE_GENERAL.equals(type) ? generalLoading : classLoading;
    }

    private void setLoading(String type, boolean value) {
        if (TYPE_GENERAL.equals(type)) {
            generalLoading = value;
        } else {
            classLoading = value;
        }
    }

    private void switchTab(String type) {
        if (activeType.equals(type)) return;
        activeType = type;
        applyTabLayoutManager();
        styleTabs();
        render();
        if (!isCurrentLoaded()) {
            loadPage(activeType);
        }
    }

    private void applyTabLayoutManager() {
        if (rvNotifications == null) return;
        if (TYPE_GENERAL.equals(activeType)) {
            rvNotifications.setLayoutManager(new GridLayoutManager(requireContext(), 2));
            rvNotifications.setAdapter(generalAdapter);
        } else {
            rvNotifications.setLayoutManager(new LinearLayoutManager(requireContext()));
            rvNotifications.setAdapter(classAdapter);
        }
    }

    private void styleTabs() {
        if (tabGeneral == null || tabClass == null || !isAdded()) return;
        tabGeneral.setText(generalUnread > 0
                ? getString(R.string.notif_tab_general) + " (" + generalUnread + ")"
                : getString(R.string.notif_tab_general));
        tabClass.setText(classUnread > 0
                ? getString(R.string.notif_tab_class) + " (" + classUnread + ")"
                : getString(R.string.notif_tab_class));

        styleTab(tabGeneral, TYPE_GENERAL.equals(activeType));
        styleTab(tabClass, TYPE_CLASS.equals(activeType));
    }

    private void styleTab(TextView tabView, boolean active) {
        if (active) {
            tabView.setBackgroundResource(R.drawable.bg_round_12);
            tabView.setBackgroundTintList(ColorStateList.valueOf(0xFF3B2A78));
            tabView.setTextColor(0xFFFFFFFF);
        } else {
            tabView.setBackground(null);
            tabView.setTextColor(requireContext().getColor(R.color.color_text_muted));
        }
    }

    // ===================== Tải dữ liệu =====================

    private void loadUnreadCount() {
        Call<ApiResponse<UnreadCountResponse>> call = ApiClient.get(requireContext()).getUnreadCount();
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<UnreadCountResponse>>() {
            @Override
            public void onResponse(Call<ApiResponse<UnreadCountResponse>> c,
                                   Response<ApiResponse<UnreadCountResponse>> res) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    UnreadCountResponse counts = res.body().getData();
                    generalUnread = counts.getGeneral();
                    classUnread = counts.getClassCount();
                    styleTabs();
                    updateHeader();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UnreadCountResponse>> c, Throwable t) {
                activeCalls.remove(c);
            }
        });
    }

    private void loadPage(final String type) {
        if (isLoading(type)) return;
        setLoading(type, true);
        if (type.equals(activeType)) {
            render();
        }

        int page = TYPE_GENERAL.equals(type) ? generalNextPage : classNextPage;
        Call<ApiResponse<NotificationPage>> call =
                ApiClient.get(requireContext()).getNotifications(page, PAGE_SIZE, null, type);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<NotificationPage>>() {
            @Override
            public void onResponse(Call<ApiResponse<NotificationPage>> c,
                                   Response<ApiResponse<NotificationPage>> res) {
                activeCalls.remove(c);
                setLoading(type, false);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);

                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    NotificationPage p = res.body().getData();
                    if (TYPE_GENERAL.equals(type)) {
                        if (p.getContent() != null) generalItems.addAll(p.getContent());
                        generalNextPage = p.getPage() + 1;
                        generalTotalPages = p.getTotalPages();
                        generalLoadedOnce = true;
                    } else {
                        if (p.getContent() != null) classItems.addAll(p.getContent());
                        classNextPage = p.getPage() + 1;
                        classTotalPages = p.getTotalPages();
                        classLoadedOnce = true;
                    }
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, getString(R.string.notif_load_error)),
                            Toast.LENGTH_SHORT).show();
                }
                if (type.equals(activeType)) {
                    render();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<NotificationPage>> c, Throwable t) {
                activeCalls.remove(c);
                setLoading(type, false);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
                if (type.equals(activeType)) {
                    render();
                }
            }
        });
    }

    // ===================== Vẽ giao diện =====================

    private void render() {
        if (!isAdded() || getView() == null) return;
        List<NotificationItem> current = TYPE_GENERAL.equals(activeType) ? generalItems : classItems;
        int nextPage = TYPE_GENERAL.equals(activeType) ? generalNextPage : classNextPage;
        int totalPages = TYPE_GENERAL.equals(activeType) ? generalTotalPages : classTotalPages;

        if (TYPE_GENERAL.equals(activeType)) {
            generalAdapter.submitList(current);
        } else {
            classAdapter.submitList(current);
        }

        boolean activeLoading = isLoading(activeType);
        progressLoading.setVisibility(activeLoading && current.isEmpty() ? View.VISIBLE : View.GONE);
        if (current.isEmpty() && !activeLoading) {
            String emptyMsg = TYPE_GENERAL.equals(activeType)
                    ? getString(R.string.notif_empty_general)
                    : getString(R.string.notif_empty_class);
            UiStateHelper.showEmpty(viewEmptyState, emptyMsg, null,
                    R.drawable.ic_nav_notifications, this::refreshActiveTab);
        } else {
            UiStateHelper.hideEmpty(viewEmptyState);
        }

        btnLoadMore.setVisibility(!activeLoading && nextPage < totalPages ? View.VISIBLE : View.GONE);
        updateHeader();
    }

    private void updateHeader() {
        if (!isAdded() || getView() == null) return;
        List<NotificationItem> current = TYPE_GENERAL.equals(activeType) ? generalItems : classItems;
        int nextPage = TYPE_GENERAL.equals(activeType) ? generalNextPage : classNextPage;
        int totalPages = TYPE_GENERAL.equals(activeType) ? generalTotalPages : classTotalPages;

        long serverUnread = TYPE_GENERAL.equals(activeType) ? generalUnread : classUnread;
        long localUnread = 0;
        for (NotificationItem n : current) {
            if (!n.isRead()) localUnread++;
        }
        long unread = Math.max(serverUnread, localUnread);
        boolean more = nextPage < totalPages;

        if (current.isEmpty() && unread == 0) {
            tvSummary.setText("");
        } else if (unread > 0) {
            tvSummary.setText(unread + " thông báo chưa đọc");
        } else {
            tvSummary.setText(more ? "" : getString(R.string.notif_all_read));
        }
        btnReadAll.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
    }

    // ===================== Tương tác =====================

    private void onItemClick(NotificationItem item) {
        if (!item.isRead()) {
            markRead(item);
        }
        FragmentManager fm = getParentFragmentManager();
        if (fm.isStateSaved()) return;
        fm.beginTransaction()
                .replace(R.id.fragmentContainer, NotificationDetailFragment.newInstance(item))
                .addToBackStack(null)
                .commit();
    }

    private void markRead(NotificationItem n) {
        if (n.getId() == null) return;
        final String itemType = n.getType();
        Call<ApiResponse<Void>> call = ApiClient.get(requireContext()).markNotificationRead(n.getId());
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<Void>>() {
            @Override
            public void onResponse(Call<ApiResponse<Void>> c, Response<ApiResponse<Void>> res) {
                activeCalls.remove(c);
                if (c.isCanceled()) return;
                if (res.isSuccessful()) {
                    if (!n.isRead()) {
                        n.markRead();
                        if (TYPE_GENERAL.equals(itemType) && generalUnread > 0) generalUnread--;
                        if (TYPE_CLASS.equals(itemType) && classUnread > 0) classUnread--;
                    }
                    if (!isAdded() || getView() == null) return;
                    styleTabs();
                    render();
                } else if (isAdded()) {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, getString(R.string.notif_mark_read_error)),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Void>> c, Throwable t) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded()) return;
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void readAll() {
        if (markingAll) return;
        markingAll = true;
        final String targetType = activeType;
        Call<ApiResponse<Map<String, Integer>>> call =
                ApiClient.get(requireContext()).markAllNotificationsRead(targetType);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<Map<String, Integer>>>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Integer>>> c,
                                   Response<ApiResponse<Map<String, Integer>>> res) {
                activeCalls.remove(c);
                markingAll = false;
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (res.isSuccessful()) {
                    List<NotificationItem> list = TYPE_GENERAL.equals(targetType) ? generalItems : classItems;
                    for (NotificationItem n : list) n.markRead();
                    if (TYPE_GENERAL.equals(targetType)) generalUnread = 0;
                    else classUnread = 0;
                    styleTabs();
                    render();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, getString(R.string.notif_mark_read_error)),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Integer>>> c, Throwable t) {
                activeCalls.remove(c);
                markingAll = false;
                if (c.isCanceled() || !isAdded()) return;
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void deleteClassNotification(int position) {
        NotificationItem removed = classItems.remove(position);
        classAdapter.submitList(classItems);
        if (!removed.isRead() && classUnread > 0) {
            classUnread--;
        }
        styleTabs();
        render();

        if (removed.getId() == null) return;
        Call<ApiResponse<Void>> call = ApiClient.get(requireContext()).deleteNotification(removed.getId());
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<Void>>() {
            @Override
            public void onResponse(Call<ApiResponse<Void>> c, Response<ApiResponse<Void>> res) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded()) return;
                if (res.isSuccessful()) {
                    Toast.makeText(requireContext(), R.string.notif_deleted, Toast.LENGTH_SHORT).show();
                } else {
                    restoreDeleted(position, removed);
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, getString(R.string.notif_delete_error)),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Void>> c, Throwable t) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded()) return;
                restoreDeleted(position, removed);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void restoreDeleted(int position, NotificationItem item) {
        int insertAt = Math.min(position, classItems.size());
        classItems.add(insertAt, item);
        if (!item.isRead()) classUnread++;
        if (getView() != null) {
            styleTabs();
            render();
        }
    }
}
