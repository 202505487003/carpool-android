package com.xtu.carpool.net;

import java.util.concurrent.TimeUnit;

import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;

/**
 * 网络请求工具（OkHttp）。
 *
 * 后端地址说明（重要）：
 *  - Android 模拟器访问本机后端：用 10.0.2.2，不要用 127.0.0.1；
 *  - 真机联调：改成电脑的局域网 IP，例如 http://192.168.1.100:8080。
 */
public class HttpUtil {

    public static final String BASE_URL = "http://172.17.193.242:8080";

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build();

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    /** GET 请求 */
    public static void get(String url, Callback callback) {
        Request request = new Request.Builder()
                .url(BASE_URL + url)
                .get()
                .build();
        CLIENT.newCall(request).enqueue(callback);
    }

    /** POST JSON 请求 */
    public static void postJson(String url, String json, Callback callback) {
        RequestBody body = RequestBody.create(json, JSON);
        Request request = new Request.Builder()
                .url(BASE_URL + url)
                .post(body)
                .build();
        CLIENT.newCall(request).enqueue(callback);
    }
}
