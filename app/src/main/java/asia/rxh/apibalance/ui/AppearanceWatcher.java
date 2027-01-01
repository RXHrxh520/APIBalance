package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.SharedPreferences;

import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.util.ThemeManager;

/**
 * 外观变化监测：语言、主题、字号与自定义图标/背景变化时提示 Activity 重建。
 * 从 MainActivity 抽离，避免主题签名和文件指纹逻辑继续堆在主界面里。
 */
final class AppearanceWatcher {

    private static final String PREFS_NAME = "balance_prefs";
    private static final String KEY_THEME = "theme_mode"; // 0=跟随系统 1=浅色 2=深色

    private int appliedLang = -1;
    private String appliedThemeSig;

    void captureLanguage(Context base) {
        try {
            appliedLang = AppPrefs.getLanguage(base);
        } catch (Throwable diagErr) {
            appliedLang = -1;
        }
    }

    void captureTheme(MainActivity activity) {
        appliedThemeSig = signature(activity);
    }

    /** @return true 表示语言或主题发生变化，调用方应重建 Activity。 */
    boolean consumeRecreateRequest(MainActivity activity) {
        if (appliedLang >= 0 && AppPrefs.getLanguage(activity) != appliedLang) {
            return true;
        }
        String themeSig = signature(activity);
        if (appliedThemeSig != null && !appliedThemeSig.equals(themeSig)) {
            appliedThemeSig = themeSig;
            return true;
        }
        return false;
    }

    /** 主题相关设置签名：任何一项变化都重建，避免“切了主题只有部分页面变色”。 */
    private static String signature(MainActivity activity) {
        return activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_THEME, 0) + "|"
                + ThemeManager.themeId(activity) + "|"
                + ThemePrefs.getColorIndex(activity) + "|"
                + AppPrefs.isExperimentalMd3(activity) + "|"
                + AppPrefs.getFontSize(activity) + "|"
                + AppPrefs.getCustomQuip(activity) + "|"
                + fileStamp(activity, "custom_app_icon.png") + "|"
                + fileStamp(activity, "custom_bg.png") + "|"
                + (activity.getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK);
    }

    /** 自定义图标/背景文件的指纹，换图后能让主界面感知并重建。 */
    private static String fileStamp(MainActivity activity, String name) {
        java.io.File f = new java.io.File(activity.getFilesDir(), name);
        return f.exists() ? f.length() + "-" + f.lastModified() : "0";
    }
}