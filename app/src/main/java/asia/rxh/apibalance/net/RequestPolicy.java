package asia.rxh.apibalance.net;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 余额查询统一的超时、重试与退避策略。
 * OkHttp 与 HttpURLConnection 两条实现共用这里，避免两套重试节奏越改越不一致。
 */
public final class RequestPolicy {

    public static final int DEFAULT_TIMEOUT_SEC = 15;
    public static final int MIN_TIMEOUT_SEC = 5;
    public static final int MAX_TIMEOUT_SEC = 60;
    public static final int MAX_RETRIES = 5;

    static final long BASE_BACKOFF_MS = 600L;
    static final long MAX_BACKOFF_MS = 6000L;
    static final long DEFAULT_RETRY_AFTER_MS = 1200L;
    static final long MIN_RETRY_AFTER_MS = 200L;
    static final long MAX_RETRY_AFTER_MS = 8000L;

    private RequestPolicy() {
    }

    /** 设置项异常或缺失时回到 15 秒，并把结果夹在合理区间内。 */
    public static int timeoutSec(int configured) {
        if (configured <= 0) return DEFAULT_TIMEOUT_SEC;
        return Math.max(MIN_TIMEOUT_SEC, Math.min(MAX_TIMEOUT_SEC, configured));
    }

    public static int retryCount(int configured) {
        return Math.max(0, Math.min(MAX_RETRIES, configured));
    }

    /** 只有临时性错误才值得重试；400/403/404 这类重试只会浪费一次超时。 */
    public static boolean retryableStatus(int code) {
        return code == 408 || code == 425 || code == 429 || (code >= 500 && code <= 599);
    }

    /** 指数退避：1.2s → 2.4s → 4.8s → 封顶 6s，避免 429 时固定间隔继续撞限流。 */
    public static long backoffMs(int attempt) {
        int step = Math.max(1, Math.min(attempt, 4));
        return Math.min(MAX_BACKOFF_MS, BASE_BACKOFF_MS << step);
    }

    /** 429 优先听服务端的 Retry-After（秒），夹在 200ms~8s 之间，防止卡死后台刷新。 */
    public static long retryAfterMs(String header) {
        return retryAfterMs(header, DEFAULT_RETRY_AFTER_MS);
    }

    public static long retryAfterMs(String header, long fallback) {
        long safeFallback = Math.max(MIN_RETRY_AFTER_MS,
                Math.min(MAX_RETRY_AFTER_MS, fallback <= 0 ? DEFAULT_RETRY_AFTER_MS : fallback));
        if (header == null || header.trim().isEmpty()) return safeFallback;
        try {
            long sec = Long.parseLong(header.trim());
            return Math.max(MIN_RETRY_AFTER_MS, Math.min(MAX_RETRY_AFTER_MS, sec * 1000L));
        } catch (NumberFormatException ignored) {
            return safeFallback;
        }
    }

    /** 所有 OkHttp 客户端共用同一套连接/读取/写入超时配置。 */
    public static void applyTimeouts(OkHttpClient.Builder builder, int timeoutSec) {
        int sec = timeoutSec(timeoutSec);
        builder.connectTimeout(sec, TimeUnit.SECONDS)
                .readTimeout(sec, TimeUnit.SECONDS)
                .writeTimeout(sec, TimeUnit.SECONDS);
    }

    /** 可取消的后退等待：每 100ms 检查一次取消信号，切换页面时不用干等完整退避时间。 */
    public static void sleep(long ms, RequestCancel signal) throws IOException {
        RequestCancel.throwIfCancelled(signal);
        if (ms <= 0) return;
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(ms);
        while (true) {
            RequestCancel.throwIfCancelled(signal);
            long remainMs = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
            if (remainMs <= 0) break;
            try {
                Thread.sleep(Math.min(remainMs, 100L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RequestCancel.CanceledException("Interrupted");
            }
        }
        RequestCancel.throwIfCancelled(signal);
    }
}
