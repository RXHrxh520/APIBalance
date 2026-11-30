package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 安卓主题设置：四套「当年真实系统」的完整调色板，色值取自 AOSP framework-res
 * （themes_holo.xml / themes_material.xml / colors_holo.xml / colors_material.xml，
 *  Android 12+ 的 Material You 基线色取自 system_background / surface 系列）。
 *
 *  - 0 = Android 4.4 KitKat（Holo 深黑 + 全息蓝）
 *  - 1 = Android 5.1.1 Lollipop（Material 深灰 + Teal）
 *  - 2 = Android 8.0 Oreo（Material 浅灰白 + Blue Grey / Teal）
 *  - 3 = Android 12 Material You（近白 + Material You 紫，默认）
 */
public final class AndroidThemeManager {

    public static final int THEME_KITKAT = 0;
    public static final int THEME_LOLLIPOP = 1;
    public static final int THEME_OREO = 2;
    public static final int THEME_MATERIAL_YOU = 3;
    /** 隐藏主题：崩坏（崩一次才能解锁）。 */
    public static final int THEME_HORROR = 4;

    private static final String PREFS = "android_theme";
    private static final String KEY = "theme";

    private AndroidThemeManager() {
    }

    public static int get(Context c) {
        return clamp(sp(c).getInt(KEY, THEME_MATERIAL_YOU));
    }

    public static void set(Context c, int t) {
        sp(c).edit().putInt(KEY, clamp(t)).apply();
        // 选了经典安卓主题就回到「默认风格」，否则 Y2K / Code / 粉色会继续盖住它。
        ThemePrefs.setStyle(c, ThemePrefs.STYLE_DEFAULT);
    }

    private static int clamp(int t) {
        if (t < THEME_KITKAT) return THEME_KITKAT;
        if (t > THEME_HORROR) return THEME_HORROR;
        return t;
    }

    /** 主题显示名。 */
    public static String[] names(android.content.Context c) {
        return new String[]{
                c.getString(R.string.g_031),
                c.getString(R.string.g_032),
                c.getString(R.string.g_033),
                c.getString(R.string.g_034)
        };
    }

    /** 主题名列表：崩坏主题解锁后才多出第 5 项。 */
    public static String[] namesUnlocked(android.content.Context c) {
        String[] base = names(c);
        if (!AppPrefs.isHorror(c)) return base;
        String[] more = new String[base.length + 1];
        System.arraycopy(base, 0, more, 0, base.length);
        more[base.length] = c.getString(R.string.g_035);
        return more;
    }

    /** 对应系统内建主题资源 id（用于 Activity.setTheme 换内建控件样式）。 */
    public static int themeRes(int t) {
        switch (clamp(t)) {
            case THEME_KITKAT: return R.style.RxHTheme_KitKat;
            case THEME_LOLLIPOP: return R.style.RxHTheme_Lollipop;
            case THEME_OREO: return R.style.RxHTheme_Oreo;
            case THEME_HORROR: return R.style.RxHTheme_Horror;
            default: return R.style.RxHTheme_MaterialYou;
        }
    }

    /** 一套主题的完整颜色定义（均为 AOSP 真实色值）。 */
    public static final class Palette {
        public final int accent;        // 强调色
        public final int statusBar;     // 状态栏
        public final int navBar;        // 导航栏
        public final int windowBg;      // 窗口背景
        public final int cardBg;        // 卡片背景
        public final float cardCorner;  // 卡片圆角(dp)
        public final int textPrimary;   // 主文字
        public final int textSecondary; // 副文字
        public final int inputBg;       // 输入框背景
        public final int divider;       // 分割线
        public final boolean dark;      // 是否深色风格
        public final int sectionBg;     // 顶部标题条背景

        Palette(int a, int s, int n, int w, int c, float cr, int tp, int ts,
                int ib, int dv, boolean dk, int sb) {
            accent = a; statusBar = s; navBar = n; windowBg = w; cardBg = c;
            cardCorner = cr; textPrimary = tp; textSecondary = ts; inputBg = ib;
            divider = dv; dark = dk; sectionBg = sb;
        }
    }

    public static Palette palette(int t) {
        int id;
        switch (clamp(t)) {
            case THEME_KITKAT: id = ThemeCatalog.T_KITKAT; break;
            case THEME_LOLLIPOP: id = ThemeCatalog.T_LOLLIPOP; break;
            case THEME_OREO: id = ThemeCatalog.T_OREO; break;
            case THEME_HORROR: id = ThemeCatalog.T_HORROR; break;
            default: id = ThemeCatalog.T_MATERIAL_YOU; break;
        }
        ThemeSpec s = ThemeCatalog.spec(id, id == ThemeCatalog.T_MATERIAL_YOU);
        return new Palette(s.accent, s.section, s.bg, s.bg, s.card, s.cornerDp,
                s.textPrimary, s.textSecondary, s.input, s.divider, s.dark, s.section);
    }

    public static Palette palette(Context c) {
        ThemeSpec s = ThemeManager.spec(c);
        return new Palette(s.accent, s.section, s.bg, s.bg, s.card, s.cornerDp,
                s.textPrimary, s.textSecondary, s.input, s.divider, s.dark, s.section);
    }

    /** 强调色。 */
    public static int accent(int t) {
        return palette(t).accent;
    }

    public static int accent(Context c) {
        return ThemeManager.spec(c).accent;
    }

    /** 窗口背景色。 */
    public static int windowBg(int t) {
        return palette(t).windowBg;
    }

    public static int windowBg(Context c) {
        return ThemeManager.spec(c).bg;
    }

    /** 是否深色风格。 */
    public static boolean isDark(int t) {
        return palette(t).dark;
    }

    public static boolean isDark(Context c) {
        return ThemeManager.spec(c).dark;
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
