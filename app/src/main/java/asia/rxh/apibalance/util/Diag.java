package asia.rxh.apibalance.util;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 本地诊断日志。用于“后台可以失败、但不能无声失败”的场景：
 * 更新检查、汇率、控件刷新、快捷方式注册等失败了不该弹窗打扰，但必须留下痕迹，
 * 否则用户只会看到“没反应”，我们连排查线索都没有。
 *
 * 只写本机：logcat + 应用私有目录下的环形文件，不联网、不上报。文件上限 64 KB，
 * 超出后保留后一半，保证长期运行也不会撑大存储。
 */
public final class Diag {

    private static final String TAG = "APIBalance";
    private static final String FILE_NAME = "diag.log";
    private static final long MAX_BYTES = 64L * 1024L;
    private static final Object LOCK = new Object();

    private static volatile Context appContext;

    private Diag() {
    }

    /** 在 Application.onCreate 调用一次。之后所有写入都落到应用私有目录。 */
    public static void init(Context context) {
        if (context != null && appContext == null) {
            appContext = context.getApplicationContext();
        }
    }

    /** 记录一次失败：logcat 一条 W，同时追加到本地日志。本身绝不抛异常。 */
    public static void w(String where, Throwable t) {
        if (t == null) {
            w(where, "unknown error");
            return;
        }
        Log.w(TAG, where, t);
        String detail = t.getClass().getSimpleName()
                + (t.getMessage() == null ? "" : ": " + t.getMessage());
        append(where + " -> " + detail);
    }

    /** 记录一条失败原因（没有异常对象时用）。 */
    public static void w(String where, String message) {
        Log.w(TAG, where + " -> " + message);
        append(where + " -> " + message);
    }

    /** 读取最近日志，供调试页展示。 */
    public static String tail(int maxChars) {
        Context ctx = appContext;
        if (ctx == null) return "";
        try {
            File f = new File(ctx.getFilesDir(), FILE_NAME);
            if (!f.exists()) return "";
            try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
                long len = raf.length();
                long from = Math.max(0, len - maxChars);
                raf.seek(from);
                byte[] buf = new byte[(int) (len - from)];
                raf.readFully(buf);
                return new String(buf, StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            Log.w(TAG, "read diag failed", t);
            return "";
        }
    }

    /** 清空本地日志（调试页按钮用）。 */
    public static void clear() {
        Context ctx = appContext;
        if (ctx == null) return;
        synchronized (LOCK) {
            try {
                File f = new File(ctx.getFilesDir(), FILE_NAME);
                if (f.exists() && !f.delete()) {
                    Log.w(TAG, "diag file delete refused");
                }
            } catch (Throwable t) {
                Log.w(TAG, "clear diag failed", t);
            }
        }
    }

    private static void append(String line) {
        Context ctx = appContext;
        if (ctx == null) return;
        String stamp = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date());
        byte[] data = (stamp + " " + line + "\n").getBytes(StandardCharsets.UTF_8);
        synchronized (LOCK) {
            try {
                File f = new File(ctx.getFilesDir(), FILE_NAME);
                if (f.length() + data.length > MAX_BYTES) {
                    trim(f);
                }
                try (RandomAccessFile raf = new RandomAccessFile(f, "rw")) {
                    raf.seek(raf.length());
                    raf.write(data);
                }
            } catch (Throwable t) {
                // 连日志都写不进去时只能放弃，退化成 logcat。
                Log.w(TAG, "write diag failed", t);
            }
        }
    }

    /** 超过上限时只保留后一半，避免频繁整文件重写。 */
    private static void trim(File f) {
        try {
            long keepFrom = Math.max(0, f.length() - MAX_BYTES / 2);
            byte[] keep;
            try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
                raf.seek(keepFrom);
                keep = new byte[(int) (raf.length() - keepFrom)];
                raf.readFully(keep);
            }
            try (RandomAccessFile raf = new RandomAccessFile(f, "rw")) {
                raf.setLength(0);
                raf.write(keep);
            }
        } catch (Throwable t) {
            Log.w(TAG, "trim diag failed", t);
        }
    }
}