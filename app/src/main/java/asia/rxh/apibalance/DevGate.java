package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.Intent;

/**
 * Dev 模式开关：默认关闭。
 *
 * 开启方式只有两种，均不写 SharedPreferences、不在界面暴露：
 * 1. 启动参数 dev_key；
 * 2. 应用外部私有目录下的配置文件（Android/data/&lt;包名&gt;/file/dev.txt）。
 *
 * 外部配置只读取固定内容，不做目录遍历，也不读取其他应用目录。
 */
public final class DevGate {

    public static final String EXTRA_KEY = "dev_key";
    private static final String SECRET = "rxh-dev-2026";
    private static final String FILE_TOKEN = "DEVRXHAPI";

    private static volatile boolean enabled = false;

    private DevGate() {
    }

    /** MainActivity 启动时调用；参数正确才把本进程的 Dev 模式打开。 */
    public static boolean tryEnable(Context c, Intent intent) {
        if (intent == null) return false;
        String key = intent.getStringExtra(EXTRA_KEY);
        if (SECRET.equals(key)) {
            enabled = true;
            return true;
        }
        return false;
    }

    public static boolean isEnabled(Context c) {
        if (!enabled) refresh(c);
        return enabled;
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
                    enabled = true;
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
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
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
        }
    }

    public static void disable(Context c) {
        enabled = false;
    }
}
