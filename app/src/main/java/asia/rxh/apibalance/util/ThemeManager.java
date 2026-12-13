package asia.rxh.apibalance.util;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.model.ThemeCatalog;
import asia.rxh.apibalance.model.ThemeSpec;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/** 唯一主题入口：把「界面风格 + 安卓主题 + 强调色 + 明暗模式」收成一条解析链。 */
public final class ThemeManager {

    private static final String BALANCE_PREFS = "balance_prefs";
    private static final String KEY_NIGHT_MODE = "theme_mode"; // 0=跟随系统 1=浅色 2=深色

    private ThemeManager() {
    }

    public static int themeId(Context c) {
        int style = ThemePrefs.getStyle(c);
        if (style == ThemePrefs.STYLE_Y2K) return ThemeCatalog.T_Y2K;
        if (style == ThemePrefs.STYLE_CODE) return ThemeCatalog.T_CODE;
        if (style == ThemePrefs.STYLE_PINK) {
            return AppPrefs.isPink(c) ? ThemeCatalog.T_PINK : ThemeCatalog.T_MATERIAL_YOU;
        }
        switch (AndroidThemeManager.get(c)) {
            case AndroidThemeManager.THEME_KITKAT: return ThemeCatalog.T_KITKAT;
            case AndroidThemeManager.THEME_LOLLIPOP: return ThemeCatalog.T_LOLLIPOP;
            case AndroidThemeManager.THEME_OREO: return ThemeCatalog.T_OREO;
            case AndroidThemeManager.THEME_HORROR:
                return AppPrefs.isHorror(c) ? ThemeCatalog.T_HORROR : ThemeCatalog.T_MATERIAL_YOU;
            default: return ThemeCatalog.T_MATERIAL_YOU;
        }
    }

    /** 切换主题：同时写回旧的两套 key，保证引导页/设置的旧入口也能用。 */
    public static void setTheme(Context c, int id) {
        switch (id) {
            case ThemeCatalog.T_KITKAT:
                ThemePrefs.setStyle(c, ThemePrefs.STYLE_DEFAULT);
                AndroidThemeManager.set(c, AndroidThemeManager.THEME_KITKAT);
                break;
            case ThemeCatalog.T_LOLLIPOP:
                ThemePrefs.setStyle(c, ThemePrefs.STYLE_DEFAULT);
                AndroidThemeManager.set(c, AndroidThemeManager.THEME_LOLLIPOP);
                break;
            case ThemeCatalog.T_OREO:
                ThemePrefs.setStyle(c, ThemePrefs.STYLE_DEFAULT);
                AndroidThemeManager.set(c, AndroidThemeManager.THEME_OREO);
                break;
            case ThemeCatalog.T_Y2K:
                ThemePrefs.setStyle(c, ThemePrefs.STYLE_Y2K);
                break;
            case ThemeCatalog.T_CODE:
                ThemePrefs.setStyle(c, ThemePrefs.STYLE_CODE);
                break;
            case ThemeCatalog.T_PINK:
                ThemePrefs.setStyle(c, ThemePrefs.STYLE_PINK);
                break;
            case ThemeCatalog.T_HORROR:
                ThemePrefs.setStyle(c, ThemePrefs.STYLE_DEFAULT);
                AndroidThemeManager.set(c, AndroidThemeManager.THEME_HORROR);
                break;
            default:
                ThemePrefs.setStyle(c, ThemePrefs.STYLE_DEFAULT);
                AndroidThemeManager.set(c, AndroidThemeManager.THEME_MATERIAL_YOU);
                break;
        }
    }

    /** 当前完整色板（强调色已按用户手选覆盖）。 */
    public static ThemeSpec spec(Context c) {
        int id = themeId(c);
        ThemeSpec base = ThemeCatalog.spec(id, isNight(c));
        int ci = ThemePrefs.getColorIndex(c);
        if (ci >= 0) {
            int[] colors = ThemeCatalog.accents();
            if (ci < colors.length) base = base.withAccent(colors[ci]);
        }
        if (AppPrefs.isExperimentalMd3(c) && !base.bevelButtons) {
            base = base.withMd3();
        }
        return base;
    }

    /** 只按 id 取色板（主题中心预览用，不受当前强调色影响）。 */
    public static ThemeSpec previewSpec(Context c, int id) {
        return ThemeCatalog.spec(id, ThemeCatalog.isDark(id, isNight(c)));
    }

    /** 主题是否已解锁（粉色/崩坏是隐藏主题）。 */
    public static boolean isUnlocked(Context c, int id) {
        if (id == ThemeCatalog.T_PINK) return AppPrefs.isPink(c);
        if (id == ThemeCatalog.T_HORROR) return AppPrefs.isHorror(c);
        return true;
    }

    /** 主题显示名（沿用现有资源，避免再维护一套翻译）。 */
    public static String name(Context c, int id) {
        switch (id) {
            case ThemeCatalog.T_KITKAT: return c.getString(R.string.theme_name_kitkat);
            case ThemeCatalog.T_LOLLIPOP: return c.getString(R.string.theme_name_lollipop);
            case ThemeCatalog.T_OREO: return c.getString(R.string.theme_name_oreo);
            case ThemeCatalog.T_Y2K: return c.getString(R.string.theme_name_y2k);
            case ThemeCatalog.T_CODE: return c.getString(R.string.theme_name_code);
            case ThemeCatalog.T_PINK: return c.getString(R.string.theme_name_pink);
            case ThemeCatalog.T_HORROR: return c.getString(R.string.theme_name_horror);
            default: return c.getString(R.string.theme_name_md);
        }
    }

    /** 当前 App 是否处于夜间。经典主题各自固定明暗，只有 Material You 跟随。 */
    public static boolean isNight(Context c) {
        SharedPreferences p = c.getSharedPreferences(BALANCE_PREFS, Context.MODE_PRIVATE);
        int mode = p.getInt(KEY_NIGHT_MODE, 0);
        if (mode == 2) return true;
        if (mode == 1) return false;
        if (AppPrefs.inAutoDarkHours(c)) return true;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int getNightMode(Context c) {
        return c.getSharedPreferences(BALANCE_PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_NIGHT_MODE, 0);
    }

    public static void setNightMode(Context c, int mode) {
        c.getSharedPreferences(BALANCE_PREFS, Context.MODE_PRIVATE)
                .edit().putInt(KEY_NIGHT_MODE, mode).apply();
    }

    /** 当前主题对应的平台 style：让 Holo / Material 的控件形态也尽量跟上。 */
    public static int themeRes(Context c) {
        switch (themeId(c)) {
            case ThemeCatalog.T_KITKAT: return R.style.RxHTheme_KitKat;
            case ThemeCatalog.T_LOLLIPOP: return R.style.RxHTheme_Lollipop;
            case ThemeCatalog.T_OREO: return R.style.RxHTheme_Oreo;
            case ThemeCatalog.T_Y2K: return R.style.RxHTheme_Y2K;
            case ThemeCatalog.T_CODE: return R.style.RxHTheme_Code;
            case ThemeCatalog.T_PINK: return R.style.RxHTheme_Pink;
            case ThemeCatalog.T_HORROR: return R.style.RxHTheme_Horror;
            default:
                return isNight(c) ? R.style.RxHTheme_Dark : R.style.RxHTheme_FollowSystem;
        }
    }
}
