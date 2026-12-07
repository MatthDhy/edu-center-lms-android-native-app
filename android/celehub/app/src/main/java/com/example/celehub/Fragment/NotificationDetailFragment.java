package com.example.celehub.Fragment;

import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.NotificationItem;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.HomeFormat;
import com.example.celehub.Util.ImageDisplay;
import com.example.celehub.Util.NotificationRouter;
import com.google.android.material.button.MaterialButton;

/**
 * Chi tiết một thông báo: tiêu đề, thời gian, loại, ảnh (nếu có), nội dung đầy đủ.
 * Nút mở đối tượng liên quan ủy quyền cho {@link NotificationRouter}.
 */
public class NotificationDetailFragment extends Fragment {

    private static final String ARG_TITLE = "title";
    private static final String ARG_CONTENT = "content";
    private static final String ARG_TIME = "time";
    private static final String ARG_TYPE = "type";
    private static final String ARG_IMAGE = "image";
    private static final String ARG_IMAGE_W = "image_w";
    private static final String ARG_IMAGE_H = "image_h";
    private static final String ARG_REF_TYPE = "ref_type";
    private static final String ARG_REF_ID = "ref_id";
    private static final String ARG_COURSE_ID = "course_id";

    public static NotificationDetailFragment newInstance(NotificationItem n) {
        NotificationDetailFragment f = new NotificationDetailFragment();
        Bundle args = new Bundle();
        args.putString(ARG_TITLE, n.getTitle());
        args.putString(ARG_CONTENT, n.getContent());
        args.putString(ARG_TIME, n.getCreatedAt());
        args.putString(ARG_TYPE, n.getType());
        args.putString(ARG_IMAGE, n.getImageUrl());
        args.putInt(ARG_IMAGE_W, n.getImageWidth() == null ? -1 : n.getImageWidth());
        args.putInt(ARG_IMAGE_H, n.getImageHeight() == null ? -1 : n.getImageHeight());
        args.putString(ARG_REF_TYPE, n.getRefType());
        args.putLong(ARG_REF_ID, n.getRefId() == null ? -1 : n.getRefId());
        args.putLong(ARG_COURSE_ID, n.getCourseId() == null ? -1 : n.getCourseId());
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_notification_detail, container, false);
        ChildHeader.bind(this, view, "Chi tiết thông báo");

        Bundle a = requireArguments();

        ((TextView) view.findViewById(R.id.tvTitle)).setText(a.getString(ARG_TITLE));
        ((TextView) view.findViewById(R.id.tvTime)).setText(HomeFormat.dateTime(a.getString(ARG_TIME)));
        ((TextView) view.findViewById(R.id.tvType)).setText(
                "CLASS".equals(a.getString(ARG_TYPE)) ? "Thông báo lớp học" : "Thông báo chung");

        String content = a.getString(ARG_CONTENT);
        TextView tvContent = view.findViewById(R.id.tvContent);
        tvContent.setVisibility(content == null || content.trim().isEmpty() ? View.GONE : View.VISIBLE);
        tvContent.setText(content);

        String imageUrl = a.getString(ARG_IMAGE);
        if (imageUrl != null && !imageUrl.isEmpty()) {
            ImageView img = view.findViewById(R.id.imgNotice);
            View zoomHint = view.findViewById(R.id.tvZoomHint);
            img.setVisibility(View.VISIBLE);
            zoomHint.setVisibility(View.VISIBLE);

            int rawW = a.getInt(ARG_IMAGE_W, -1);
            int rawH = a.getInt(ARG_IMAGE_H, -1);
            Integer naturalW = rawW > 0 ? rawW : null;
            Integer naturalH = rawH > 0 ? rawH : null;

            DisplayMetrics dm = getResources().getDisplayMetrics();
            int horizontalPaddingPx = Math.round(40f * dm.density); // padding 20dp hai bên
            int containerWidthPx = Math.max(1, dm.widthPixels - horizontalPaddingPx);
            int maxH = Math.round(dm.heightPixels * 0.70f);

            img.setMaxHeight(maxH);
            ImageDisplay.bindFit(img, imageUrl, naturalW, naturalH, containerWidthPx, maxH);

            View.OnClickListener openViewer = v -> {
                FragmentManager fm = getParentFragmentManager();
                if (!fm.isStateSaved()) {
                    ImageViewerDialogFragment.newInstance(imageUrl).show(fm, "image_viewer");
                }
            };
            img.setOnClickListener(openViewer);
            zoomHint.setOnClickListener(openViewer);
        }

        bindRelatedButton(view, a.getString(ARG_REF_TYPE), a.getLong(ARG_REF_ID, -1), a.getLong(ARG_COURSE_ID, -1));
        return view;
    }

    private void bindRelatedButton(View view, @Nullable String refType, long refId, long rawCourseId) {
        SessionManager session = SessionManager.get(requireContext());
        Long courseId = rawCourseId > 0 ? rawCourseId : null;
        if (!NotificationRouter.canOpenRelated(refType, refId, courseId, session.isTeacher())) return;

        view.findViewById(R.id.bottomBar).setVisibility(View.VISIBLE);
        MaterialButton btnOpenRelated = view.findViewById(R.id.btnOpenRelated);
        btnOpenRelated.setText(NotificationRouter.relatedActionLabelRes(refType, session.isTeacher()));
        btnOpenRelated.setOnClickListener(v ->
                NotificationRouter.route(requireActivity(), session, refType, refId, courseId, null));
    }
}
