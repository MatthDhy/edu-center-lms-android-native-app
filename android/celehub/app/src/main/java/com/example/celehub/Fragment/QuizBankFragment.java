package com.example.celehub.Fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.CloneQuizRequest;
import com.example.celehub.Model.CourseItem;
import com.example.celehub.Model.QuizBankItemDto;
import com.example.celehub.Model.QuizDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Kho Quiz của Giảng viên: Của tôi | Được chia sẻ + Giao (clone) về lớp học. */
public class QuizBankFragment extends Fragment {

    private static final String ARG_COURSE_ID = "course_id";
    private static final String ARG_COURSE_NAME = "course_name";

    private Long defaultCourseId;
    private String defaultCourseName;
    private String scope = "mine";
    private String query = "";

    private final List<QuizBankItemDto> items = new ArrayList<>();
    private final List<CourseItem> courses = new ArrayList<>();
    private final List<Call<?>> activeCalls = new ArrayList<>();
    private QuizFlowViewModel flowVm;

    private TextView tabMine, tabShared, tvEmpty;
    private ProgressBar progressLoading;
    private BankAdapter adapter;

    public static QuizBankFragment newInstance(@Nullable Long defaultCourseId, @Nullable String defaultCourseName) {
        QuizBankFragment f = new QuizBankFragment();
        Bundle args = new Bundle();
        if (defaultCourseId != null) args.putLong(ARG_COURSE_ID, defaultCourseId);
        if (defaultCourseName != null) args.putString(ARG_COURSE_NAME, defaultCourseName);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_quiz_bank, container, false);
        ChildHeader.bind(this, root, "Kho Quiz");
        flowVm = new ViewModelProvider(requireActivity()).get(QuizFlowViewModel.class);

        if (getArguments() != null) {
            if (getArguments().containsKey(ARG_COURSE_ID)) defaultCourseId = getArguments().getLong(ARG_COURSE_ID);
            defaultCourseName = getArguments().getString(ARG_COURSE_NAME);
        }

        tabMine = root.findViewById(R.id.tabMine);
        tabShared = root.findViewById(R.id.tabShared);
        tvEmpty = root.findViewById(R.id.tvEmpty);
        progressLoading = root.findViewById(R.id.progressLoading);
        EditText etSearch = root.findViewById(R.id.etSearch);

        RecyclerView rv = root.findViewById(R.id.rvBank);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new BankAdapter();
        rv.setAdapter(adapter);

        tabMine.setOnClickListener(v -> { scope = "mine"; styleTabs(); loadBank(); });
        tabShared.setOnClickListener(v -> { scope = "shared"; styleTabs(); loadBank(); });
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                applySearch();
            }
        });

        styleTabs();
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadBank();
        loadCourses();
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) c.cancel();
        activeCalls.clear();
        tabMine = null;
        tabShared = null;
        tvEmpty = null;
        progressLoading = null;
        adapter = null;
        super.onDestroyView();
    }

    private void loadBank() {
        progressLoading.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        Call<ApiResponse<List<QuizBankItemDto>>> call = ApiClient.get(requireContext()).getQuizBank(scope, null, null);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<QuizBankItemDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<QuizBankItemDto>>> call,
                                   @NonNull Response<ApiResponse<List<QuizBankItemDto>>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                items.clear();
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    items.addAll(res.body().getData());
                    applySearch();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không tải được Kho Quiz"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<QuizBankItemDto>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (call.isCanceled() || !isAdded() || getView() == null) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadCourses() {
        Call<ApiResponse<List<CourseItem>>> call = ApiClient.get(requireContext()).getMyCourses();
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<List<CourseItem>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<CourseItem>>> call,
                                   @NonNull Response<ApiResponse<List<CourseItem>>> res) {
                activeCalls.remove(call);
                if (!isAdded()) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    courses.clear();
                    courses.addAll(res.body().getData());
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<CourseItem>>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
            }
        });
    }

    private void applySearch() {
        List<QuizBankItemDto> filtered = new ArrayList<>();
        for (QuizBankItemDto b : items) {
            if (!query.isEmpty()) {
                String hay = ((b.getTitle() != null ? b.getTitle() : "") + " "
                        + (b.getGradeLevel() != null ? b.getGradeLevel() : "") + " "
                        + (b.getSubject() != null ? b.getSubject() : "")).toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }
            filtered.add(b);
        }
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        adapter.submit(filtered);
    }

    private void cloneToClass(QuizBankItemDto template) {
        if (!isAdded() || template.getId() == null) return;
        if (courses.isEmpty() && defaultCourseId == null) {
            Toast.makeText(requireContext(), "Bạn chưa có lớp phụ trách nào", Toast.LENGTH_SHORT).show();
            return;
        }
        if (courses.isEmpty() && defaultCourseId != null) {
            performClone(template.getId(), defaultCourseId,
                    defaultCourseName != null ? defaultCourseName : "", template.getTitle());
            return;
        }
        String[] labels = new String[courses.size()];
        for (int i = 0; i < courses.size(); i++) labels[i] = courses.get(i).getCourseName();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Giao đề về lớp nào?")
                .setItems(labels, (d, which) -> {
                    CourseItem c = courses.get(which);
                    if (c.getId() != null) {
                        performClone(template.getId(), c.getId(), c.getCourseName(), template.getTitle());
                    }
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void performClone(long templateId, long courseId, String courseName, String title) {
        Call<ApiResponse<QuizDto>> call = ApiClient.get(requireContext())
                .cloneQuizFromBank(templateId, new CloneQuizRequest(courseId, title));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<QuizDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Response<ApiResponse<QuizDto>> res) {
                activeCalls.remove(call);
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    flowVm.markRefreshQuizList();
                    QuizDto created = res.body().getData();
                    Toast.makeText(requireContext(), "Đã sao chép đề về lớp (Bản nháp)", Toast.LENGTH_SHORT).show();
                    if (created.getId() != null && !getParentFragmentManager().isStateSaved()) {
                        flowVm.setActiveQuizId(null);
                        getParentFragmentManager()
                                .beginTransaction()
                                .replace(R.id.fragmentContainer,
                                        CreateEditQuizFragment.newInstance(courseId, courseName, created.getId()))
                                .addToBackStack(null)
                                .commit();
                    }
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không sao chép được đề"), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDto>> call, @NonNull Throwable t) {
                activeCalls.remove(call);
                if (!call.isCanceled() && isAdded()) {
                    Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void styleTabs() {
        styleTab(tabMine, "mine".equals(scope));
        styleTab(tabShared, "shared".equals(scope));
    }

    private void styleTab(TextView tab, boolean active) {
        if (active) {
            tab.setBackgroundResource(R.drawable.bg_round_12);
            tab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
            tab.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_on_surface));
        } else {
            tab.setBackground(null);
            tab.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_muted));
        }
    }

    private class BankAdapter extends RecyclerView.Adapter<BankAdapter.VH> {
        private final List<QuizBankItemDto> shown = new ArrayList<>();

        void submit(List<QuizBankItemDto> list) {
            shown.clear();
            shown.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_quiz_bank, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            QuizBankItemDto b = shown.get(pos);
            h.tvTitle.setText(b.getTitle());
            String grade = b.getGradeLevel() != null ? b.getGradeLevel() : "";
            String subj = b.getSubject() != null ? b.getSubject() : "";
            String tag = (!grade.isEmpty() || !subj.isEmpty()) ? (" · " + grade + " " + subj).trim() : "";
            String author = "shared".equals(scope) && b.getCreatedByName() != null
                    ? "\nTạo bởi: " + b.getCreatedByName() : "";
            h.tvMeta.setText(b.getQuestionCount() + " câu · "
                    + (b.getDurationMinutes() != null ? b.getDurationMinutes() : 0) + " phút" + tag + author);

            h.btnPreview.setOnClickListener(v -> {
                if (b.getId() != null && isAdded() && !getParentFragmentManager().isStateSaved()) {
                    getParentFragmentManager()
                            .beginTransaction()
                            .replace(R.id.fragmentContainer, QuizPreviewFragment.newInstance(b.getId()))
                            .addToBackStack(null)
                            .commit();
                }
            });
            h.btnClone.setOnClickListener(v -> cloneToClass(b));
        }

        @Override
        public int getItemCount() { return shown.size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView tvTitle, tvMeta;
            final MaterialButton btnPreview, btnClone;
            VH(@NonNull View v) {
                super(v);
                tvTitle = v.findViewById(R.id.tvBankTitle);
                tvMeta = v.findViewById(R.id.tvBankMeta);
                btnPreview = v.findViewById(R.id.btnPreviewBank);
                btnClone = v.findViewById(R.id.btnCloneBank);
            }
        }
    }
}
