package asia.rxh.apibalance.util;

import asia.rxh.apibalance.ui.MainActivity;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.Intent;

/**
 * Dev 模式开关：默认关闭。
 *
 * 三种开启方式，任意一种都算数：
 * 1. 带 {@code dev_key} 启动（CI 与自动化用）；
 * 2. 应用私有外部目录放一个 dev.txt，内容为固定口令（排障用）；
 * 3. 关于页版本号连点 7 次（用户自己能触达的入口）。
 *
 * 开启状态落盘，重启后依然有效，不必每次重来。
 */
public final class DevGate {

    public static final String EXTRA_KEY = "dev_key";
    private static final String SECRET = "rxh-dev-2026";
    private static final String FILE_TOKEN = "DEVRXHAPI";

    /** 连点次数要求：太少容易误触，太多用户点不动。 */
    public static final int TAPS_REQUIRED = 7;

    private static final String PREFS = "dev_gate";
    private static final String KEY_ON = "enabled";
    private static final String KEY_TAPS = "taps";

    private static volatile boolean enabled = false;

    private DevGate() {
    }

    /** MainActivity 启动时调用；参数正确才打开 Dev 模式。 */
    public static boolean tryEnable(Context c, Intent intent) {
        if (intent == null) return false;
        String key = intent.getStringExtra(EXTRA_KEY);
        if (SECRET.equals(key)) {
            enable(c);
            return true;
        }
        return false;
    }

    public static boolean isEnabled(Context c) {
        if (enabled) return true;
        if (c != null) {
            try {
                if (prefs(c).getBoolean(KEY_ON, false)) {
                    enabled = true;
                    return true;
                }
            } catch (Throwable diagErr) {
                Diag.w("DevGate.isEnabled", diagErr);
            }
        }
        return refresh(c);
    }

    /**
     * 版本号被点一下：返回还差几次才开启；返回 0 表示已经开启。
     *
     * 计数落盘，用户点到一半退出，下次还能接着点。
     */
    public static int onClickVersion(Context c) {
        if (c == null) return TAPS_REQUIRED;
        if (isEnabled(c)) return 0;
        try {
            int taps = prefs(c).getInt(KEY_TAPS, 0) + 1;
            if (taps >= TAPS_REQUIRED) {
                enable(c);
                return 0;
            }
            boolean ok = prefs(c).edit().putInt(KEY_TAPS, taps).commit();
            if (!ok) Diag.w("DevGate.onClickVersion", "连点计数写入失败");
            return TAPS_REQUIRED - taps;
        } catch (Throwable diagErr) {
            Diag.w("DevGate.onClickVersion", diagErr);
            return TAPS_REQUIRED;
        }
    }

    /** 读取应用自己的外部私有目录配置；只认固定文件名与固定内容。 */
    public static boolean refresh(Context c) {
        if (enabled || c == null) return enabled;
        try {
            java.io.File external = c.getExternalFilesDir(null);
            if (external == null) return false;
            java.io.File[] candidates = {
                    new java.io.File(external, "dev.txt"),
                    new java.io.File(external.getParentFile(), "file/dev.txt")
            };
            for (java.io.File f : candidates) {
                if (f == null || !f.isFile() || f.length() > 256) continue;
                String text = readSmall(f);
                if (text != null && FILE_TOKEN.equals(text.trim())) {
                    enable(c);
                    return true;
                }
            }
        } catch (Throwable diagErr) { Diag.w("DevGate", diagErr); }
        return false;
    }

    private static android.content.SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static void enable(Context c) {
        enabled = true;
        if (c == null) return;
        try {
            boolean ok = prefs(c).edit().putBoolean(KEY_ON, true).remove(KEY_TAPS).commit();
            if (!ok) Diag.w("DevGate.enable", "开关状态写入失败");
        } catch (Throwable diagErr) {
            Diag.w("DevGate.enable", diagErr);
        }
    }

    private static String readSmall(java.io.File f) {
        java.io.InputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            byte[] buf = new byte[(int) Math.min(256, f.length())];
            int n = in.read(buf);
            return n <= 0 ? null : new String(buf, 0, n, "UTF-8");
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable diagErr) { Diag.w("DevGate", diagErr); }
        }
    }

    /** 关掉调试入口，同时清掉落盘状态，下次要重新连点。 */
    public static void disable(Context c) {
        enabled = false;
        if (c == null) return;
        try {
            boolean ok = prefs(c).edit().remove(KEY_ON).remove(KEY_TAPS).commit();
            if (!ok) Diag.w("DevGate.disable", "开关状态清理失败");
        } catch (Throwable diagErr) {
            Diag.w("DevGate.disable", diagErr);
        }
    }
}