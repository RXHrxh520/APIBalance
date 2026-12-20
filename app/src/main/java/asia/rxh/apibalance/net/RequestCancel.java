package asia.rxh.apibalance.net;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Call;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 一次余额查询的取消信号。
 * 切换服务商、离开页面或启动新请求时调用 {@link #cancel()}，正在进行的 OkHttp Call 会被取消、
 * HttpURLConnection 会断开，后续重试/备用域名/第二段 One-API 请求也会立刻停下。
 */
public final class RequestCancel {

    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final Set<Call> calls = Collections.newSetFromMap(new ConcurrentHashMap<Call, Boolean>());
    private final Set<HttpURLConnection> connections =
            Collections.newSetFromMap(new ConcurrentHashMap<HttpURLConnection, Boolean>());

    public boolean isCancelled() {
        return cancelled.get();
    }

    public void cancel() {
        if (!cancelled.compareAndSet(false, true)) return;
        for (Call c : new ArrayList<>(calls)) {
            try { c.cancel(); } catch (Throwable ignored) { }
        }
        calls.clear();
        for (HttpURLConnection c : new ArrayList<>(connections)) {
            try { c.disconnect(); } catch (Throwable ignored) { }
        }
        connections.clear();
    }

    boolean register(Call call) {
        if (cancelled.get()) {
            try { call.cancel(); } catch (Throwable ignored) { }
            return false;
        }
        calls.add(call);
        if (cancelled.get()) {
            calls.remove(call);
            try { call.cancel(); } catch (Throwable ignored) { }
            return false;
        }
        return true;
    }

    void unregister(Call call) {
        calls.remove(call);
    }

    boolean register(HttpURLConnection conn) {
        if (cancelled.get()) {
            try { conn.disconnect(); } catch (Throwable ignored) { }
            return false;
        }
        connections.add(conn);
        if (cancelled.get()) {
            connections.remove(conn);
            try { conn.disconnect(); } catch (Throwable ignored) { }
            return false;
        }
        return true;
    }

    void unregister(HttpURLConnection conn) {
        connections.remove(conn);
    }

    void throwIfCancelled() throws CanceledException {
        if (cancelled.get()) throw new CanceledException();
    }

    static void throwIfCancelled(RequestCancel signal) throws CanceledException {
        if (signal != null) signal.throwIfCancelled();
    }

    static boolean isCancelled(RequestCancel signal) {
        return signal != null && signal.isCancelled();
    }

    /** 统一识别主动取消与线程中断，调用方据此丢弃结果，不能当成普通网络错误提示。 */
    public static boolean isCanceled(Throwable error) {
        if (error instanceof CanceledException) return true;
        if (!(error instanceof IOException)) return false;
        String message = error.getMessage();
        if (message == null) return false;
        String trimmed = message.trim();
        return "Canceled".equalsIgnoreCase(trimmed)
                || "Interrupted".equalsIgnoreCase(trimmed);
    }

    public static final class CanceledException extends IOException {
        public CanceledException() {
            super("Canceled");
        }

        public CanceledException(String message) {
            super(message);
        }
    }
}
