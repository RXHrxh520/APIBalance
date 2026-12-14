package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import asia.rxh.apibalance.data.AppPrefs;

/**
 * 桌面包图标切换。
 *
 * <p>Android 的桌面图标是安装时由清单定死的静态资源，运行时没有改图标的接口。
 * 常见做法（QQ、网易云等）是在清单里预先声明多个 {@code activity-alias}，
 * 每个别名各带一张图并都挂 LAUNCHER 入口，运行时只启用其中一个、其余关掉。</p>
 *
 * <p>四个别名见 AndroidManifest：LauncherDefault / LauncherV1 / LauncherV2 / LauncherV3。</p>
 */
public final class LauncherIconSwitcher {

    public static final int V_DEFAULT = 0;
    public static final int V_PURPLE = 1;
    public static final int V_DARK = 2;
    public static final int V_GREEN = 3;
    public static final int COUNT = 4;

    private static final String[] COMPONENTS = {
            "asia.rxh.apibalance.LauncherDefault",
            "asia.rxh.apibalance.LauncherV1",
            "asia.rxh.apibalance.LauncherV2",
            "asia.rxh.apibalance.LauncherV3",
    };

    private LauncherIconSwitcher() {
    }

    /** 切换桌面图标；variant 越界时回落到默认，避免一次误调用让桌面没有入口。 */
    public static void apply(Context c, int variant) {
        if (c == null) return;
        Context app = c.getApplicationContext();
        if (variant < 0 || variant >= COUNT) variant = V_DEFAULT;
        PackageManager pm = app.getPackageManager();
        // 先开目标再关其余：顺序反过来会有一瞬间四个全关，桌面图标会消失
        enable(pm, app, variant, PackageManager.COMPONENT_ENABLED_STATE_ENABLED);
        for (int i = 0; i < COUNT; i++) {
            if (i == variant) continue;
            enable(pm, app, i, PackageManager.COMPONENT_ENABLED_STATE_DISABLED);
        }
        AppPrefs.setLauncherIcon(app, variant);
    }

    /** 当前选中的样式；以偏好为准，读不到再退回默认。 */
    public static int current(Context c) {
        if (c == null) return V_DEFAULT;
        int v = AppPrefs.getLauncherIcon(c);
        return (v < 0 || v >= COUNT) ? V_DEFAULT : v;
    }

    private static void enable(PackageManager pm, Context c, int index, int state) {
        try {
            pm.setComponentEnabledSetting(new ComponentName(c, COMPONENTS[index]), state,
                    PackageManager.DONT_KILL_APP);
        } catch (Exception ignored) {
            // 部分定制系统会拒绝改组件状态，此时保持原状，不影响应用运行
        }
    }
}
