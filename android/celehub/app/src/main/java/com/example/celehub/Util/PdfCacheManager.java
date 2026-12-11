package com.example.celehub.Util;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.celehub.API.ApiClient;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;

import okhttp3.Call;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Tải và quản lý bộ nhớ đệm PDF tạm thời trong {@code context.getCacheDir()/pdf_cache}.
 * Không ghi ra Downloads; tự dọn file cũ > 24h và giữ tổng dung lượng <= 15 MB (tối đa 5 file).
 */
public final class PdfCacheManager {

    public static final long MAX_DOWNLOAD_BYTES = 20L * 1024 * 1024;
    private static final long MAX_CACHE_BYTES = 15L * 1024 * 1024;
    private static final int MAX_CACHE_FILES = 5;
    private static final long MAX_AGE_MS = 24L * 60 * 60 * 1000;

    public static class TooLargeException extends IOException {
        public TooLargeException() { super("PDF exceeds 20MB limit"); }
    }

    private PdfCacheManager() { }

    @NonNull
    public static Call enqueueOrGet(@NonNull Context context, @NonNull String rawUrl,
                                    @NonNull Callback callback) {
        Context app = context.getApplicationContext();
        String url = FileUtils.resolveUrl(rawUrl);
        File cacheDir = new File(app.getCacheDir(), "pdf_cache");
        if (!cacheDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            cacheDir.mkdirs();
        }
        String key = sha256(url);
        File target = new File(cacheDir, key + ".pdf");
        pruneOld(cacheDir, target.getName());

        if (target.exists() && target.length() > 0 && target.length() <= MAX_DOWNLOAD_BYTES) {
            // Touch lastModified cho LRU
            //noinspection ResultOfMethodCallIgnored
            target.setLastModified(System.currentTimeMillis());
            Request dummy = new Request.Builder().url(url).build();
            Call noOpCall = ApiClient.getHttpClient(app).newCall(dummy);
            callback.onSuccess(target);
            return noOpCall;
        }

        Request req = new Request.Builder().url(url).get().build();
        Call call = ApiClient.getHttpClient(app).newCall(req);
        call.enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(@NonNull Call c, @NonNull IOException e) {
                if (!c.isCanceled()) callback.onError(e);
            }

            @Override
            public void onResponse(@NonNull Call c, @NonNull Response res) {
                if (c.isCanceled()) {
                    res.close();
                    return;
                }
                if (!res.isSuccessful()) {
                    res.close();
                    callback.onError(new IOException("HTTP " + res.code()));
                    return;
                }
                ResponseBody body = res.body();
                if (body == null) {
                    res.close();
                    callback.onError(new IOException("Empty response body"));
                    return;
                }
                long contentLen = body.contentLength();
                if (contentLen > MAX_DOWNLOAD_BYTES) {
                    res.close();
                    callback.onError(new TooLargeException());
                    return;
                }

                File tmp = new File(cacheDir, key + ".tmp");
                try (InputStream in = body.byteStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[8192];
                    long total = 0;
                    int read;
                    while ((read = in.read(buf)) != -1) {
                        if (c.isCanceled()) {
                            //noinspection ResultOfMethodCallIgnored
                            tmp.delete();
                            return;
                        }
                        total += read;
                        if (total > MAX_DOWNLOAD_BYTES) {
                            //noinspection ResultOfMethodCallIgnored
                            tmp.delete();
                            callback.onError(new TooLargeException());
                            return;
                        }
                        out.write(buf, 0, read);
                    }
                    out.flush();
                } catch (IOException ex) {
                    //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                    if (!c.isCanceled()) callback.onError(ex);
                    return;
                } finally {
                    res.close();
                }

                if (target.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    target.delete();
                }
                if (!tmp.renameTo(target)) {
                    //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                    callback.onError(new IOException("Cannot finalize cached PDF"));
                    return;
                }
                pruneOld(cacheDir, target.getName());
                callback.onSuccess(target);
            }
        });
        return call;
    }

    private static void pruneOld(File dir, String keepName) {
        File[] files = dir.listFiles((d, name) -> name.endsWith(".pdf"));
        if (files == null || files.length == 0) return;

        long now = System.currentTimeMillis();
        long totalBytes = 0;
        for (File f : files) {
            if (!f.getName().equals(keepName) && now - f.lastModified() > MAX_AGE_MS) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            } else {
                totalBytes += f.length();
            }
        }

        File[] remaining = dir.listFiles((d, name) -> name.endsWith(".pdf"));
        if (remaining == null) return;
        Arrays.sort(remaining, Comparator.comparingLong(File::lastModified)); // cũ nhất trước
        int count = remaining.length;
        for (File f : remaining) {
            if (count <= MAX_CACHE_FILES && totalBytes <= MAX_CACHE_BYTES) break;
            if (f.getName().equals(keepName)) continue;
            long len = f.length();
            if (f.delete()) {
                totalBytes -= len;
                count--;
            }
        }
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(input.hashCode());
        }
    }

    public interface Callback {
        void onSuccess(@NonNull File file);
        void onError(@NonNull Throwable error);
    }
}
