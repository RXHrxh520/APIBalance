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
        // 界面风格优先：Y2K / Code / 粉色会盖住安卓主题层的选择
        ThemeRegistry.Entry byStyle = ThemeRegistry.byStyle(ThemePrefs.getStyle(c));
        if (byStyle != null) return byStyle.id;
        ThemeRegistry.Entry byAndroid = ThemeRegistry.byAndroid(AndroidThemeManager.get(c));
        return byAndroid == null ? ThemeCatalog.T_MATERIAL_YOU : byAndroid.id;
    }

    /** 切换主题：同时写回旧的两套 key，保证引导页/设置的旧入口也能用。 */
    public static void setTheme(Context c, int id) {
        ThemeRegistry.Entry e = ThemeRegistry.byId(id);
        if (e == null) {
            ThemePrefs.setStyle(c, ThemePrefs.STYLE_DEFAULT);
            AndroidThemeManager.set(c, AndroidThemeManager.THEME_MATERIAL_YOU);
            return;
        }
        ThemePrefs.setStyle(c, e.styleConst);
        if (e.androidConst != ThemeRegistry.NO_ANDROID_KEY) {
            AndroidThemeManager.set(c, e.androidConst);
        }
    }

    /** 主题组合缓存：id × 明暗 × 强调色索引(-1..7) × MD3；色板对象不可变，可安全复用。 */
    private static final ThemeSpec[] SPEC_CACHE =
            new ThemeSpec[ThemeCatalog.COUNT * 2 * 9 * 2];

    /** 当前完整色板（强调色已按用户手选覆盖）。 */
    public static ThemeSpec spec(Context c) {
        int id = themeId(c);
        boolean night = isNight(c);
        int ci = ThemePrefs.getColorIndex(c);
        int[] colors = ThemeCatalog.accents();
        if (ci < 0 || ci >= colors.length) ci = -1;
        boolean md3 = AppPrefs.isExperimentalMd3(c);
        int idx = -1;
        if (id >= 0 && id < ThemeCatalog.COUNT) {
            idx = (((id * 2 + (night ? 1 : 0)) * 9 + (ci + 1)) * 2 + (md3 ? 1 : 0));
            ThemeSpec cached = SPEC_CACHE[idx];
            if (cached != null) return cached;
        }
        ThemeSpec base = ThemeCatalog.spec(id, night);
        if (ci >= 0) base = base.withAccent(colors[ci]);
        if (md3 && !base.bevelButtons) {
            base = base.withMd3();
        }
        if (idx >= 0) SPEC_CACHE[idx] = base;
        return base;
    }

    /** 只按 id 取色板（主题中心预览用，不受当前强调色影响）。 */
    public static ThemeSpec previewSpec(Context c, int id) {
        return ThemeCatalog.spec(id, ThemeCatalog.isDark(id, isNight(c)));
    }


    /** 主题中心要显示的 id 列表，顺序与注册表一致。 */
    public static int[] visibleThemes() {
        return ThemeRegistry.visibleIds();
    }

    /** 主题显示名（沿用现有资源，避免再维护一套翻译）。 */
    public static String name(Context c, int id) {
        ThemeRegistry.Entry e = ThemeRegistry.byId(id);
        return c.getString(e == null ? R.string.theme_name_md : e.nameRes);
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
        ThemeRegistry.Entry e = ThemeRegistry.byId(themeId(c));
        if (e == null || e.themeRes == ThemeRegistry.NO_THEME_RES) {
            return isNight(c) ? R.style.RxHTheme_Dark : R.style.RxHTheme_FollowSystem;
        }
        return e.themeRes;
    }
}
