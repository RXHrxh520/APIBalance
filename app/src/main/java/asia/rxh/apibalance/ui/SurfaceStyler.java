package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.view.View;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.service.FloatingWindowService;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 把主题、夜间模式、字号、自定义背景刷到主界面的可见部分。
 *
 * <p>这些活儿原来散在 MainActivity：开屏要调一次、切主题要调一次、从设置页回来还要调一次，
 * 每次都得翻 Activity 才能确认顺序。顺序是这里唯一的规则，所以集中在一个类里说明白。</p>
 */
public final class SurfaceStyler {

    private final Activity host;
    private final BgSurface bg;

    public SurfaceStyler(Activity host, BgSurface bg) {
        this.host = host;
        this.bg = bg;
    }

    /** 夜间模式：跟随系统、强制亮/暗、按时间段自动，三种来源都在这里落地。 */
    public void nightMode(int themeMode) {
        int nightFlag;
        if (themeMode == 2) {
            nightFlag = Configuration.UI_MODE_NIGHT_YES;
        } else if (themeMode == 1) {
            nightFlag = Configuration.UI_MODE_NIGHT_NO;
        } else if (AppPrefs.inAutoDarkHours(host)) {
            nightFlag = Configuration.UI_MODE_NIGHT_YES;
        } else {
            nightFlag = host.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK;
        }
        Configuration cfg = new Configuration(host.getResources().getConfiguration());
        cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | nightFlag;
        host.getResources().updateConfiguration(cfg, host.getResources().getDisplayMetrics());
    }

    /** 字号缩放：与 attachBaseContext 使用同一套“应用字号 × 系统字号”算法，避免双重覆盖。 */
    public void fontScale() {
        float scale = AppPrefs.getEffectiveFontScale(host);
        float current = host.getResources().getConfiguration().fontScale;
        if (Math.abs(current - scale) > 0.01f) {
            Configuration cfg = new Configuration(host.getResources().getConfiguration());
            cfg.fontScale = scale;
            host.getResources().updateConfiguration(cfg, host.getResources().getDisplayMetrics());
        }
    }

    /** 页面底色、状态栏内边距、自定义背景与底栏刷色。 */
    public void rootSurface() {
        // 页面底色统一由当前 ThemeSpec 给，自定义背景图会盖在上面
        View rootView = host.findViewById(R.id.container);
        if (rootView != null) rootView.setBackgroundColor(ThemeManager.spec(host).bg);
        // edge-to-edge 下给内容区补状态栏高度：所有 Fragment 的返回栏不再压到状态栏里
        WindowInsetsUtil.applyTopPadding(rootView);
        bg.apply();
        // 底栏对比度由 highlightTab 按前景/分节色单独算，不让通用刷色器再覆盖。
        View bottomNav = host.findViewById(R.id.bottom_nav);
        if (bottomNav != null) bottomNav.setTag(R.id.tag_theme_skip, Boolean.TRUE);
        bottomNav();
    }

    public void bottomNav() {
        View nav = host.findViewById(R.id.bottom_nav);
        if (nav != null) nav.setBackgroundColor(ThemeUtils.sectionBg(host));
    }

    /** 状态栏/导航栏跟着当前主题走。 */
    public void themeBars() {
        ThemeUtils.applySystemBars(host);
    }

    /** 主题变化但没有重建 Activity 时，就地刷新可见界面。 */
    public void refreshVisible() {
        View container = host.findViewById(R.id.container);
        if (container == null) return;
        ThemeUtils.apply(container);
        // 背景图最后应用，并清掉 ThemeUtils 缓存的旧背景。
        bg.apply();
        bottomNav();
        themeBars();
        // 悬浮球是常驻服务，切主题时也要跟着换色，不能等下次重启。
        if (AppPrefs.isFloatWin(host)) {
            try {
                host.startService(new Intent(host, FloatingWindowService.class)
                        .setAction("theme"));
            } catch (Throwable t) {
                Diag.w("SurfaceStyler.floatWindow", t);
            }
        }
    }
}