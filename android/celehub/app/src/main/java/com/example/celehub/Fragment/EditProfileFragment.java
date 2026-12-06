package com.example.celehub.Fragment;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.celehub.API.ApiClient;
import com.example.celehub.API.ApiErrors;
import com.example.celehub.Data.SessionManager;
import com.example.celehub.Model.ApiResponse;
import com.example.celehub.Model.UpdateProfileRequest;
import com.example.celehub.Model.UserDto;
import com.example.celehub.R;
import com.example.celehub.Util.ChildHeader;
import com.example.celehub.Util.FormErrors;
import com.example.celehub.Util.ImageDisplay;
import com.example.celehub.Util.SimpleTextWatcher;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class EditProfileFragment extends Fragment {

    private static final int MAX_AVATAR_BYTES = 5 * 1024 * 1024;
    private static final int MAX_AVATAR_DIM = 1024;

    private final List<Call<?>> activeCalls = new ArrayList<>();
    private SessionManager session;
    private View btnSave, tvChangeAvatar;
    private ImageView ivAvatar;
    private TextView tvInitials;
    private TextInputLayout tilName, tilPhone;
    private TextInputEditText etName, etPhone;

    private final ActivityResultLauncher<String> pickAvatarLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && isAdded()) {
                    uploadAvatar(uri);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_edit_profile, container, false);
        ChildHeader.bind(this, view, "Sửa thông tin");

        session = SessionManager.get(requireContext());

        tilName = view.findViewById(R.id.tilName);
        tilPhone = view.findViewById(R.id.tilPhone);
        etName = view.findViewById(R.id.etName);
        etPhone = view.findViewById(R.id.etPhone);
        btnSave = view.findViewById(R.id.btnSave);
        TextInputEditText etEmail = view.findViewById(R.id.etEmail);
        TextInputEditText etStudentCode = view.findViewById(R.id.etStudentCode);
        ivAvatar = view.findViewById(R.id.ivAvatar);
        tvInitials = view.findViewById(R.id.tvAvatarInitials);
        tvChangeAvatar = view.findViewById(R.id.tvChangeAvatar);

        // Dữ liệu thật của người dùng đang đăng nhập
        bindAvatar();
        etName.setText(session.getFullName());
        etPhone.setText(session.getPhone());
        etEmail.setText(session.getEmail());
        etStudentCode.setText(session.getDisplayCode());
        ((TextView) view.findViewById(R.id.tvCodeLabel)).setText(session.getCodeLabel());

        etName.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void onChanged(String text) {
                FormErrors.clear(tilName);
            }
        });
        etPhone.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void onChanged(String text) {
                FormErrors.clear(tilPhone);
            }
        });
        tvChangeAvatar.setOnClickListener(v -> onChangeAvatarClick());
        btnSave.setOnClickListener(v -> save());

        return view;
    }

    @Override
    public void onDestroyView() {
        for (Call<?> c : activeCalls) {
            c.cancel();
        }
        activeCalls.clear();
        btnSave = null;
        tvChangeAvatar = null;
        ivAvatar = null;
        tvInitials = null;
        tilName = null;
        tilPhone = null;
        etName = null;
        etPhone = null;
        super.onDestroyView();
    }

    private void bindAvatar() {
        if (tvInitials == null || session == null) return;
        tvInitials.setText(session.getInitials());
        ImageDisplay.bindAvatar(ivAvatar, tvInitials, session.getAvatarUrl());
    }

    private void onChangeAvatarClick() {
        String currentUrl = session.getAvatarUrl();
        if (currentUrl == null || currentUrl.trim().isEmpty()) {
            pickAvatarLauncher.launch("image/*");
            return;
        }
        String[] options = {
                getString(R.string.profile_avatar_choose),
                getString(R.string.profile_avatar_delete)
        };
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_avatar_dialog_title)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        pickAvatarLauncher.launch("image/*");
                    } else {
                        deleteAvatar();
                    }
                })
                .show();
    }

    private void uploadAvatar(Uri uri) {
        ContentResolver resolver = requireContext().getContentResolver();
        String mime = resolver.getType(uri);
        if (mime == null || !mime.startsWith("image/")) {
            mime = "image/jpeg";
        }
        byte[] bytes;
        try {
            bytes = decodeAndCompressAvatar(resolver, uri);
            if (bytes != null) {
                mime = "image/jpeg";
            } else {
                bytes = readLimitedBytes(resolver, uri, MAX_AVATAR_BYTES);
            }
        } catch (IllegalArgumentException tooLarge) {
            Toast.makeText(requireContext(), R.string.profile_avatar_too_large, Toast.LENGTH_LONG).show();
            return;
        } catch (IOException e) {
            Toast.makeText(requireContext(), R.string.profile_avatar_read_error, Toast.LENGTH_LONG).show();
            return;
        }
        if (bytes.length == 0) {
            Toast.makeText(requireContext(), R.string.profile_avatar_read_error, Toast.LENGTH_LONG).show();
            return;
        }

        String ext = mime.contains("png") ? "png" : mime.contains("webp") ? "webp" : "jpg";
        RequestBody body = RequestBody.create(bytes, MediaType.parse(mime));
        MultipartBody.Part part = MultipartBody.Part.createFormData("file", "avatar." + ext, body);

        if (tvChangeAvatar != null) tvChangeAvatar.setEnabled(false);
        Call<ApiResponse<UserDto>> call = ApiClient.get(requireContext()).uploadAvatar(part);
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<UserDto>>() {
            @Override
            public void onResponse(Call<ApiResponse<UserDto>> c, Response<ApiResponse<UserDto>> res) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (tvChangeAvatar != null) tvChangeAvatar.setEnabled(true);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    session.saveUser(res.body().getData());
                    bindAvatar();
                    Toast.makeText(requireContext(), R.string.profile_avatar_updated, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, getString(R.string.profile_avatar_upload_error)),
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UserDto>> c, Throwable t) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (tvChangeAvatar != null) tvChangeAvatar.setEnabled(true);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void deleteAvatar() {
        if (tvChangeAvatar != null) tvChangeAvatar.setEnabled(false);
        Call<ApiResponse<UserDto>> call = ApiClient.get(requireContext()).deleteAvatar();
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<UserDto>>() {
            @Override
            public void onResponse(Call<ApiResponse<UserDto>> c, Response<ApiResponse<UserDto>> res) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (tvChangeAvatar != null) tvChangeAvatar.setEnabled(true);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    session.saveUser(res.body().getData());
                    bindAvatar();
                    Toast.makeText(requireContext(), R.string.profile_avatar_deleted, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, getString(R.string.profile_avatar_upload_error)),
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UserDto>> c, Throwable t) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                if (tvChangeAvatar != null) tvChangeAvatar.setEnabled(true);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Nullable
    private static byte[] decodeAndCompressAvatar(ContentResolver resolver, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open input stream");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }
        int sample = 1;
        int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
        while (maxSide / sample > MAX_AVATAR_DIM * 2) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap decoded;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open input stream");
            decoded = BitmapFactory.decodeStream(in, null, opts);
        }
        if (decoded == null) return null;

        Bitmap scaled = decoded;
        int w = decoded.getWidth();
        int h = decoded.getHeight();
        if (Math.max(w, h) > MAX_AVATAR_DIM) {
            float ratio = (float) MAX_AVATAR_DIM / Math.max(w, h);
            scaled = Bitmap.createScaledBitmap(decoded,
                    Math.max(1, Math.round(w * ratio)),
                    Math.max(1, Math.round(h * ratio)), true);
            if (scaled != decoded) decoded.recycle();
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out);
            return out.toByteArray();
        } finally {
            scaled.recycle();
        }
    }

    private static byte[] readLimitedBytes(ContentResolver resolver, Uri uri, int maxBytes) throws IOException {
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open input stream");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > maxBytes) {
                    throw new IllegalArgumentException("File exceeds limit");
                }
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }

    private void save() {
        String name = textOf(etName).trim();
        String phone = textOf(etPhone).replace(" ", "");

        boolean valid = true;
        if (name.length() < 2) {
            tilName.setError("Vui lòng nhập họ và tên");
            valid = false;
        }
        // Số điện thoại không bắt buộc, nhưng nếu nhập thì phải khớp chuẩn backend (0xxxxxxxxx hoặc +84xxxxxxxxx)
        if (!phone.isEmpty() && !phone.matches("^(0|\\+84)[0-9]{9}$")) {
            tilPhone.setError("Số điện thoại không hợp lệ");
            valid = false;
        }
        if (!valid) return;

        btnSave.setEnabled(false);
        Call<ApiResponse<UserDto>> call = ApiClient.get(requireContext())
                .updateProfile(new UpdateProfileRequest(name, phone));
        activeCalls.add(call);
        call.enqueue(new Callback<ApiResponse<UserDto>>() {
            @Override
            public void onResponse(Call<ApiResponse<UserDto>> c, Response<ApiResponse<UserDto>> res) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                btnSave.setEnabled(true);
                if (res.isSuccessful() && res.body() != null && res.body().getData() != null) {
                    session.saveUser(res.body().getData());
                    Toast.makeText(requireContext(), "Đã cập nhật thông tin", Toast.LENGTH_SHORT).show();
                    FragmentManager fm = getParentFragmentManager();
                    if (!fm.isStateSaved()) {
                        fm.popBackStack();
                    }
                } else {
                    Toast.makeText(requireContext(),
                            ApiErrors.messageOf(res, "Cập nhật thất bại"),
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UserDto>> c, Throwable t) {
                activeCalls.remove(c);
                if (c.isCanceled() || !isAdded() || getView() == null) return;
                btnSave.setEnabled(true);
                Toast.makeText(requireContext(), ApiErrors.NETWORK_ERROR, Toast.LENGTH_LONG).show();
            }
        });
    }

    private String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }
}
