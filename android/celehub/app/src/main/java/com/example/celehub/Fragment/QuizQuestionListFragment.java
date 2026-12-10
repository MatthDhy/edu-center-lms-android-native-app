package com.example.celehub.Fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.QuizFlowViewModel;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.QuizBlueprintDto;
import com.example.celehub.Model.QuizDetailDto;
import com.example.celehub.Model.QuizQuestionInput;
import com.example.celehub.Model.ReplaceQuestionsRequest;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Danh sách câu hỏi đang soạn của đề Quiz (thêm 3 dạng THPT, sắp xếp thứ tự, xóa, lưu). */
public class QuizQuestionListFragment extends Fragment {

    private static final String ARG_QUIZ_ID = "quiz_id";

    private long quizId;
    private QuizFlowViewModel flowVm;
    private TextView tvSummary, tvEmpty, tvBlueprintSummary;
    private QuestionAdapter adapter;
    private Call<ApiResponse<QuizDetailDto>> saveCall;

    public static QuizQuestionListFragment newInstance(long quizId) {
        QuizQuestionListFragment f = new QuizQuestionListFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_QUIZ_ID, quizId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_quiz_question_list, container, false);
        ChildHeader.bind(this, root, "Soạn câu hỏi");
        flowVm = new ViewModelProvider(requireActivity()).get(QuizFlowViewModel.class);
        quizId = getArguments() != null ? getArguments().getLong(ARG_QUIZ_ID, 0L) : 0L;

        tvSummary = root.findViewById(R.id.tvSummary);
        tvBlueprintSummary = root.findViewById(R.id.tvBlueprintSummary);
        tvEmpty = root.findViewById(R.id.tvEmpty);

        RecyclerView rv = root.findViewById(R.id.rvQuestions);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new QuestionAdapter();
        rv.setAdapter(adapter);

        root.findViewById(R.id.btnAddQuestion).setOnClickListener(v -> showTypePicker());
        root.findViewById(R.id.btnPreview).setOnClickListener(v -> {
            if (quizId <= 0) {
                Toast.makeText(requireContext(), "Hãy lưu bản nháp đề trước khi xem trước", Toast.LENGTH_SHORT).show();
                return;
            }
            openChild(QuizPreviewFragment.newInstance(quizId));
        });
        root.findViewById(R.id.btnSaveQuestions).setOnClickListener(v -> saveToServerOrBack());

        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshList();
    }

    @Override
    public void onDestroyView() {
        if (saveCall != null) saveCall.cancel();
        saveCall = null;
        tvSummary = null;
        tvBlueprintSummary = null;
        tvEmpty = null;
        adapter = null;
        super.onDestroyView();
    }

    private void refreshList() {
        List<QuizQuestionInput> list = flowVm.getQuestions();
        double totalPts = 0;
        for (QuizQuestionInput q : list) {
            if (q.getPoints() != null) totalPts += q.getPoints();
        }
        tvSummary.setText(list.size() + " câu hỏi · Tổng " + HomeFormat.score(totalPts) + "đ");
        if (tvBlueprintSummary != null) {
            int nb = 0, th = 0, vd = 0, vdc = 0;
            for (QuizQuestionInput q : list) {
                String d = q.getDifficulty();
                if ("NB".equals(d)) nb++;
                else if ("TH".equals(d)) th++;
                else if ("VD".equals(d)) vd++;
                else if ("VDC".equals(d)) vdc++;
            }
            QuizBlueprintDto bp = flowVm.getActiveQuiz() != null ? flowVm.getActiveQuiz().getBlueprint() : null;
            if (bp != null && bp.getTotalTarget() > 0) {
                tvBlueprintSummary.setVisibility(View.VISIBLE);
                tvBlueprintSummary.setText(getString(R.string.quiz_blueprint_summary,
                        nb, bp.getCount("NB"), th, bp.getCount("TH"),
                        vd, bp.getCount("VD"), vdc, bp.getCount("VDC")));
            } else if (nb + th + vd + vdc > 0) {
                tvBlueprintSummary.setVisibility(View.VISIBLE);
                tvBlueprintSummary.setText("Phân bổ mức độ: NB " + nb + " · TH " + th + " · VD " + vd + " · VDC " + vdc);
            } else {
                tvBlueprintSummary.setVisibility(View.GONE);
            }
        }
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void showTypePicker() {
        if (!isAdded()) return;
        String[] labels = {
                "Trắc nghiệm (1 đáp án đúng)",
                "Đúng / Sai (4 ý a, b, c, d)",
                "Trả lời ngắn (đáp án số ≤ 4 ký tự)"
        };
        String[] types = {"MCQ", "TRUE_FALSE", "SHORT_ANSWER"};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Chọn dạng câu hỏi")
                .setItems(labels, (d, which) ->
                        openChild(QuizQuestionEditorFragment.newInstance(quizId, -1, types[which])))
                .show();
    }

    private void saveToServerOrBack() {
        if (quizId <= 0) {
            Toast.makeText(requireContext(), "Đã cập nhật danh sách câu hỏi nháp", Toast.LENGTH_SHORT).show();
            if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
            return;
        }
        if (saveCall != null) saveCall.cancel();
        saveCall = ApiClient.get(requireContext())
                .replaceQuizQuestions(quizId, new ReplaceQuestionsRequest(flowVm.getQuestions()));
        saveCall.enqueue(new Callback<ApiResponse<QuizDetailDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<QuizDetailDto>> call,
                                   @NonNull Response<ApiResponse<QuizDetailDto>> res) {
                if (!isAdded() || getView() == null) return;
                if (res.isSuccessful()) {
                    flowVm.markRefreshQuizList();
                    Toast.makeText(requireContext(), "Đã lưu danh sách câu hỏi", Toast.LENGTH_SHORT).show();
                    if (!getParentFragmentManager().isStateSaved()) getParentFragmentManager().popBackStack();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Không lưu được danh sách câu hỏi"), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<QuizDetailDto>> call, @NonNull Throwable t) {
                if (!call.isCanceled() && isAdded()) {
                    Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void openChild(Fragment f) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, f)
                .addToBackStack(null)
                .commit();
    }

    private class QuestionAdapter extends RecyclerView.Adapter<QuestionAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_quiz_question_row, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            List<QuizQuestionInput> list = flowVm.getQuestions();
            QuizQuestionInput q = list.get(position);
            String typeLabel = "TRUE_FALSE".equals(q.getType()) ? "Đúng/Sai"
                    : ("SHORT_ANSWER".equals(q.getType()) ? "Trả lời ngắn" : "Trắc nghiệm");
            String pts = q.getPoints() != null ? " · " + HomeFormat.score(q.getPoints()) + "đ" : "";
            String diff = q.getDifficulty() != null ? " · [" + q.getDifficulty() + "]" : "";
            String topic = (q.getTopicName() != null && !q.getTopicName().trim().isEmpty())
                    ? " · " + q.getTopicName().trim() : "";
            h.tvIndexType.setText(String.format("Câu %02d · %s%s%s%s", position + 1, typeLabel, pts, diff, topic));
            h.tvSnippet.setText(q.getContent() != null ? q.getContent() : "");

            h.itemView.setOnClickListener(v -> {
                int idx = h.getBindingAdapterPosition();
                if (idx >= 0) {
                    openChild(QuizQuestionEditorFragment.newInstance(quizId, idx,
                            list.get(idx).getType() != null ? list.get(idx).getType() : "MCQ"));
                }
            });
            h.btnMoveUp.setOnClickListener(v -> {
                int idx = h.getBindingAdapterPosition();
                if (idx > 0) {
                    Collections.swap(list, idx, idx - 1);
                    refreshList();
                }
            });
            h.btnMoveDown.setOnClickListener(v -> {
                int idx = h.getBindingAdapterPosition();
                if (idx >= 0 && idx < list.size() - 1) {
                    Collections.swap(list, idx, idx + 1);
                    refreshList();
                }
            });
            h.btnDelete.setOnClickListener(v -> {
                int idx = h.getBindingAdapterPosition();
                if (idx >= 0) {
                    list.remove(idx);
                    refreshList();
                }
            });
        }

        @Override
        public int getItemCount() { return flowVm.getQuestions().size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView tvIndexType, btnMoveUp, btnMoveDown, btnDelete, tvSnippet;
            VH(@NonNull View v) {
                super(v);
                tvIndexType = v.findViewById(R.id.tvIndexType);
                btnMoveUp = v.findViewById(R.id.btnMoveUp);
                btnMoveDown = v.findViewById(R.id.btnMoveDown);
                btnDelete = v.findViewById(R.id.btnDelete);
                tvSnippet = v.findViewById(R.id.tvSnippet);
            }
        }
    }
}
