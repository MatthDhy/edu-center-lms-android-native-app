package com.example.celehub.API;

import android.content.Context;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import com.example.celehub.BuildConfig;
import com.example.celehub.Data.SessionManager;

/** Tạo Retrofit một lần duy nhất cho cả app. Dùng: ApiClient.get(context).login(...) */
public final class ApiClient {

    /** Đọc từ BuildConfig.API_BASE_URL (cấu hình trong local.properties: api.base.url=...). */
    public static final String BASE_URL = BuildConfig.API_BASE_URL;

    private static ApiService service;
    private static OkHttpClient httpClient;

    private ApiClient() { }

    public static synchronized OkHttpClient getHttpClient(Context context) {
        if (httpClient == null) {
            Context appContext = context.getApplicationContext();

            OkHttpClient.Builder clientBuilder = new OkHttpClient.Builder()
                    .addInterceptor(new AuthInterceptor(appContext, SessionManager.get(appContext)))
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .writeTimeout(60, TimeUnit.SECONDS)
                    .callTimeout(90, TimeUnit.SECONDS);

            if (BuildConfig.DEBUG) {
                // BASIC chỉ ghi dòng "POST /api/auth/login 200", KHÔNG ghi nội dung (tránh lộ mật khẩu vào log)
                HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
                logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
                clientBuilder.addInterceptor(logging);
            }
            httpClient = clientBuilder.build();
        }
        return httpClient;
    }

    public static synchronized ApiService get(Context context) {
        if (service == null) {
            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(getHttpClient(context))
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();

            service = retrofit.create(ApiService.class);
        }
        return service;
    }
}
