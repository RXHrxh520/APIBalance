package asia.rxh.apibalance.data;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.net.NetworkClient;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** GitHub 公开接口的按天缓存。 */
public final class GhCache {

    private static final String PREFS = "gh_api_cache";
    private static final String KEY_BODY = "body_";
    private static final String KEY_DATE = "date_";

    private GhCache() {
    }

    private static String today() {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
    }

    private static String hash(String url) {
        return Integer.toHexString(url.hashCode());
    }

    /** 取任意日期的缓存响应（离线时用来先展示旧内容，不阻塞网络）。没有返回 null。 */
    public static String peek(Context ctx, String url) {
        if (ctx == null || url == null) return null;
        try {
            SharedPreferences sp = ctx.getApplicationContext()
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String body = sp.getString(KEY_BODY + hash(url), null);
            return body != null && body.length() > 1 ? body : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 当天是否已有缓存：有就不必每次进页面都联网。 */
    public static boolean isFresh(Context ctx, String url) {
        if (ctx == null || url == null) return false;
        try {
            SharedPreferences sp = ctx.getApplicationContext()
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String h = hash(url);
            String body = sp.getString(KEY_BODY + h, null);
            String date = sp.getString(KEY_DATE + h, null);
            return body != null && body.length() > 1 && today().equals(date);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 异步请求成功后回写缓存（ContributorsFragment 等改用 OkHttp enqueue 后自己写入）。 */
    public static void put(Context ctx, String url, String body) {
        if (ctx == null || url == null || body == null) return;
        try {
            ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_BODY + hash(url), body)
                    .putString(KEY_DATE + hash(url), today()).apply();
        } catch (Throwable ignored) {
        }
    }

    /** 取响应体：当天有缓存就用缓存，否则联网拉一次并存入。失败时抛出异常，由调用方兜底。 */
    public static String get(Context ctx, String url) throws Exception {
        if (ctx == null) throw new java.io.IOException("no context");
        Context app = ctx.getApplicationContext();
        SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String h = hash(url);
        String body = sp.getString(KEY_BODY + h, null);
        String date = sp.getString(KEY_DATE + h, null);
        if (body != null && body.length() > 1 && today().equals(date)) {
            return body;
        }
        String fresh = fetch(app, url);
        sp.edit().putString(KEY_BODY + h, fresh).putString(KEY_DATE + h, today()).apply();
        return fresh;
    }

    /** 强制联网刷新（下拉重试用），成功后覆盖当天缓存。 */
    public static String refresh(Context ctx, String url) throws Exception {
        if (ctx == null) throw new java.io.IOException("no context");
        Context app = ctx.getApplicationContext();
        String fresh = fetch(app, url);
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_BODY + hash(url), fresh)
                .putString(KEY_DATE + hash(url), today())
                .apply();
        return fresh;
    }

    private static String fetch(Context ctx, String url) throws Exception {
        okhttp3.Request req = new okhttp3.Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "APIBalance/" + BuildConfig.VERSION_NAME)
                .build();
        try (okhttp3.Response resp = NetworkClient.http(ctx).newCall(req).execute()) {
            if (resp.code() != 200 || resp.body() == null) {
                throw new java.io.IOException("HTTP " + resp.code());
            }
            return resp.body().string();
        }
    }

    public static int size(Context ctx) {
        if (ctx == null) return 0;
        SharedPreferences sp = ctx.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int n = 0;
        for (String k : sp.getAll().keySet()) if (k.startsWith(KEY_BODY)) n++;
        return n;
    }

    /** 清空缓存（调用可在设置里「清理缓存」时使用）。 */
    public static void clear(Context ctx) {
        if (ctx == null) return;
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }
}
