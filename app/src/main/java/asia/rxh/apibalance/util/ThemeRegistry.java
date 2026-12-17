package asia.rxh.apibalance.util;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.model.ThemeCatalog;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 主题注册表：名称、样式资源、解锁条件、以及写回时该动哪个 key，全都收在这一张表里。
 * 以前这四件事分散在 ThemeManager 的五个 switch 和 ThemeCenterActivity 的硬编码数组里，
 * 加一个主题要改五处，漏一处就是「主题中心能看到但点了没反应」。
 */
public final class ThemeRegistry {

    /** 无需解锁。 */
    public static final int UNLOCK_NONE = 0;
    /** 崩一次才解锁。 */
    public static final int UNLOCK_HORROR = 1;
    /** 隐藏主题解锁。 */
    public static final int UNLOCK_PINK = 2;

    /** themeRes 取该值表示「跟随明暗动态决定」，不写死具体样式。 */
    public static final int NO_THEME_RES = 0;
    /** androidConst 取该值表示「不写安卓主题 key」，靠界面风格本身生效。 */
    public static final int NO_ANDROID_KEY = -1;

    public static final class Entry {
        public final int id;
        public final int nameRes;
        public final int themeRes;
        public final int unlock;
        public final int styleConst;
        public final int androidConst;
        /** 用自己的圆角半径，不做统一压平（年代感主题需要）。 */
        public final boolean ownCorner;

        Entry(int id, int nameRes, int themeRes, int unlock, int styleConst,
              int androidConst, boolean ownCorner) {
            this.id = id;
            this.nameRes = nameRes;
            this.themeRes = themeRes;
            this.unlock = unlock;
            this.styleConst = styleConst;
            this.androidConst = androidConst;
            this.ownCorner = ownCorner;
        }
    }

    /**
     * 表顺序即主题中心从上到下的展示顺序。
     * 新增主题：在这里加一行，再在 ThemeCatalog 补一个色板函数即可。
     */
    private static final Entry[] TABLE = {
            new Entry(ThemeCatalog.T_MATERIAL_YOU, R.string.theme_name_md,
                    NO_THEME_RES, UNLOCK_NONE,
                    ThemePrefs.STYLE_DEFAULT, AndroidThemeManager.THEME_MATERIAL_YOU, false),
            new Entry(ThemeCatalog.T_KITKAT, R.string.theme_name_kitkat,
                    R.style.RxHTheme_KitKat, UNLOCK_NONE,
                    ThemePrefs.STYLE_DEFAULT, AndroidThemeManager.THEME_KITKAT, true),
            new Entry(ThemeCatalog.T_LOLLIPOP, R.string.theme_name_lollipop,
                    R.style.RxHTheme_Lollipop, UNLOCK_NONE,
                    ThemePrefs.STYLE_DEFAULT, AndroidThemeManager.THEME_LOLLIPOP, false),
            new Entry(ThemeCatalog.T_OREO, R.string.theme_name_oreo,
                    R.style.RxHTheme_Oreo, UNLOCK_NONE,
                    ThemePrefs.STYLE_DEFAULT, AndroidThemeManager.THEME_OREO, false),
            new Entry(ThemeCatalog.T_Y2K, R.string.theme_name_y2k,
                    R.style.RxHTheme_Y2K, UNLOCK_NONE,
                    ThemePrefs.STYLE_Y2K, NO_ANDROID_KEY, true),
            new Entry(ThemeCatalog.T_CODE, R.string.theme_name_code,
                    R.style.RxHTheme_Code, UNLOCK_NONE,
                    ThemePrefs.STYLE_CODE, NO_ANDROID_KEY, false),
            new Entry(ThemeCatalog.T_PINK, R.string.theme_name_pink,
                    R.style.RxHTheme_Pink, UNLOCK_PINK,
                    ThemePrefs.STYLE_PINK, NO_ANDROID_KEY, false),
            new Entry(ThemeCatalog.T_HORROR, R.string.theme_name_horror,
                    R.style.RxHTheme_Horror, UNLOCK_HORROR,
                    ThemePrefs.STYLE_DEFAULT, AndroidThemeManager.THEME_HORROR, false),
    };

    private ThemeRegistry() {
    }

    public static Entry[] all() {
        return TABLE.clone();
    }

    public static Entry byId(int id) {
        for (Entry e : TABLE) {
            if (e.id == id) return e;
        }
        return null;
    }

    /**
     * 按界面风格找主题。默认风格不在此列，它由安卓主题层再决定。
     * 同时绑定了安卓主题 key 的条目不参与，避免和安卓层抢优先级。
     */
    public static Entry byStyle(int style) {
        if (style == ThemePrefs.STYLE_DEFAULT) return null;
        for (Entry e : TABLE) {
            if (e.androidConst != NO_ANDROID_KEY) continue;
            if (e.styleConst == style) return e;
        }
        return null;
    }

    public static Entry byAndroid(int androidTheme) {
        for (Entry e : TABLE) {
            if (e.androidConst == androidTheme) return e;
        }
        return null;
    }

    public static boolean unlocked(android.content.Context c, Entry e) {
        if (e == null) return false;
        switch (e.unlock) {
            case UNLOCK_HORROR:
                return AppPrefs.isHorror(c);
            case UNLOCK_PINK:
                return AppPrefs.isPink(c);
            default:
                return true;
        }
    }

    /** 主题中心要显示的 id，顺序与表一致。 */
    public static int[] visibleIds(android.content.Context c) {
        int n = 0;
        for (Entry e : TABLE) {
            if (unlocked(c, e)) n++;
        }
        int[] out = new int[n];
        int p = 0;
        for (Entry e : TABLE) {
            if (unlocked(c, e)) out[p++] = e.id;
        }
        return out;
    }
}
