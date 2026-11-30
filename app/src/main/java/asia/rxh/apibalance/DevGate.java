package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.Intent;

/**
 * Dev 模式开关：默认关闭，只有启动时带 dev_key 参数才打开。
 *
 * adb shell am start -n asia.rxh.apibalance/.MainActivity --es dev_key rxh-dev-2026
 *
 * 只在当前进程内有效，不写 SharedPreferences，普通用户永远看不到入口。
 */
public final class DevGate {

    public static final String EXTRA_KEY = "dev_key";
    private static final String SECRET = "rxh-dev-2026";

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
        return enabled;
    }

    public static void disable(Context c) {
        enabled = false;
    }
}
