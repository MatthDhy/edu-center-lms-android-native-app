package com.example.celehub.Util;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Lưu ảnh vào Thư viện và lưu tệp vào Downloads. */
public final class MediaSaver {

    private MediaSaver() { }

    /** API 29+: không cần quyền. API 24-28: cần WRITE_EXTERNAL_STORAGE (đã xin ở màn VietQR). */
    public static boolean saveImage(Context ctx, Bitmap bmp, String name) {
        try {
            ContentResolver cr = ctx.getContentResolver();
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, name + ".png");
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CeLeHub");
                Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (uri == null) return false;
                try (OutputStream out = cr.openOutputStream(uri)) {
                    if (out == null) return false;
                    return bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
            }
            return MediaStore.Images.Media.insertImage(cr, bmp, name, null) != null;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Chép tệp vào thư mục Tải xuống. Trả về nơi đã lưu để báo người dùng, null nếu lỗi.
     * API 24-28 lưu vào thư mục Download riêng của app để khỏi phải xin thêm quyền.
     */
    @Nullable
    public static String saveToDownloads(Context ctx, File file, String mime) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver cr = ctx.getContentResolver();
                ContentValues v = new ContentValues();
                v.put(MediaStore.Downloads.DISPLAY_NAME, file.getName());
                v.put(MediaStore.Downloads.MIME_TYPE, mime);
                v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri == null) return null;
                try (InputStream in = new FileInputStream(file);
                     OutputStream out = cr.openOutputStream(uri)) {
                    if (out == null) return null;
                    copy(in, out);
                }
                return "thư mục Tải xuống";
            }
            File dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) return null;
            dir.mkdirs();
            File dest = new File(dir, file.getName());
            try (InputStream in = new FileInputStream(file); OutputStream out = new FileOutputStream(dest)) {
                copy(in, out);
            }
            return dest.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    private static void copy(InputStream in, OutputStream out) throws Exception {
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    }
}