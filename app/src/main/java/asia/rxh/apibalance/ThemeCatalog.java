package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 主题目录：所有内置主题都只在这里定义一次，主题中心、运行时换肤、截图测试共用。
 */
public final class ThemeCatalog {

    public static final int T_MATERIAL_YOU = 0;
    public static final int T_KITKAT = 1;
    public static final int T_LOLLIPOP = 2;
    public static final int T_OREO = 3;
    public static final int T_Y2K = 4;
    public static final int T_CODE = 5;
    public static final int T_PINK = 6;
    public static final int T_HORROR = 7;

    public static final int COUNT = 8;

    private static final int[] ACCENTS = {
            0xFF6750A4, // 紫
            0xFF2E7D32, // 绿
            0xFF1565C0, // 蓝
            0xFFE65100, // 橙
            0xFFD81B60, // 粉
            0xFF00838F, // 青
            0xFFF9A825, // 黄
            0xFFC62828  // 红
    };

    private ThemeCatalog() {
    }

    public static int[] accents() {
        return ACCENTS.clone();
    }

    public static int defaultAccent(int id) {
        switch (id) {
            case T_KITKAT: return 0xFF33B5E5;
            case T_LOLLIPOP: return 0xFF26A69A;
            case T_OREO: return 0xFF008577;
            case T_Y2K: return 0xFF0000EE;
            case T_CODE: return 0xFF00E676;
            case T_PINK: return 0xFFC2185B;
            case T_HORROR: return 0xFFEF5350;
            default: return 0xFF6750A4;
        }
    }

    public static ThemeSpec spec(int id, boolean night) {
        switch (id) {
            case T_KITKAT: return kitkat();
            case T_LOLLIPOP: return lollipop();
            case T_OREO: return oreo();
            case T_Y2K: return y2k();
            case T_CODE: return code();
            case T_PINK: return pink();
            case T_HORROR: return horror();
            default: return night ? materialYouDark() : materialYouLight();
        }
    }

    public static boolean isDark(int id, boolean night) {
        if (id == T_MATERIAL_YOU) return night;
        if (id == T_KITKAT || id == T_LOLLIPOP || id == T_CODE || id == T_HORROR) return true;
        return false;
    }

    /** Material You 亮色：近白底 + 紫强调，卡片用 1dp 描边代替阴影。 */
    private static ThemeSpec materialYouLight() {
        return new ThemeSpec(T_MATERIAL_YOU, false,
                0xFFF7F8FA, 0xFFFFFFFF, 0xFFEEF0F3, 0xFFFFFFFF, 0xFFF1F3F6,
                0xFFF7F8FA, 0xFF1C1B1F, 0xFF1C1B1F, 0xFF49454F, 0xFF73777F,
                0xFF6750A4, 0xFFFFFFFF, 0xFFEADDFF, 0xFF21005D,
                0xFFDDE1E6, 0xFF74777D, 0xFFB3261E, 0xFFFFFFFF, 0xFFF9DEDC,
                0xFF2E7D32, 0xFFE65100,
                1, 0xFFDDE1E6, 28f, ThemeSpec.FONT_SANS, false);
    }

    private static ThemeSpec materialYouDark() {
        return new ThemeSpec(T_MATERIAL_YOU, true,
                0xFF141218, 0xFF1C1B1F, 0xFF2B2930, 0xFF211F26, 0xFF2B2930,
                0xFF141218, 0xFFE6E1E5, 0xFFE6E1E5, 0xFFCAC4D0, 0xFF938F99,
                0xFFD0BCFF, 0xFF381E72, 0xFF4F378B, 0xFFEADDFF,
                0xFF49454F, 0xFF938F99, 0xFFF2B8B5, 0xFF601410, 0xFF8C1D18,
                0xFF81C784, 0xFFFFB74D,
                1, 0xFF49454F, 28f, ThemeSpec.FONT_SANS, false);
    }

    /** Holo：纯黑、全息蓝、直角、无描边。 */
    private static ThemeSpec kitkat() {
        return new ThemeSpec(T_KITKAT, true,
                0xFF000000, 0xFF111111, 0xFF262626, 0xFF1C1C1C, 0xFF262626,
                0xFF1A1A1A, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFB3B3B3, 0xFF808080,
                0xFF33B5E5, 0xFF000000, 0xFF123A47, 0xFF9BE7FF,
                0xFF333333, 0xFF5A5A5A, 0xFFFF6E6E, 0xFF2A0000, 0xFF4A1010,
                0xFF7CD47C, 0xFFFFB74D,
                0, 0x00000000, 0f, ThemeSpec.FONT_SANS, false);
    }

    /** Material 深色：深灰层次 + teal，2dp 小圆角。 */
    private static ThemeSpec lollipop() {
        return new ThemeSpec(T_LOLLIPOP, true,
                0xFF21272B, 0xFF2B3238, 0xFF37474F, 0xFF303A40, 0xFF37474F,
                0xFF263238, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFB3B3B3, 0xFF808080,
                0xFF26A69A, 0xFF00251F, 0xFF12443E, 0xFFB2DFDB,
                0xFF3E4A52, 0xFF5F6F78, 0xFFFF8A80, 0xFF3A0000, 0xFF5A1515,
                0xFF81C784, 0xFFFFB74D,
                0, 0x00000000, 2f, ThemeSpec.FONT_SANS, false);
    }

    /** Material 浅色：灰白 + Blue Grey 标题 + teal，4dp 圆角。 */
    private static ThemeSpec oreo() {
        return new ThemeSpec(T_OREO, false,
                0xFFF7F8F9, 0xFFFFFFFF, 0xFFF1F3F4, 0xFFFFFFFF, 0xFFF1F3F4,
                0xFF263238, 0xFFFFFFFF, 0xFF212121, 0xFF5F6368, 0xFF9AA0A6,
                0xFF008577, 0xFFFFFFFF, 0xFFB2DFDB, 0xFF00332E,
                0xFFE0E0E0, 0xFF9E9E9E, 0xFFC62828, 0xFFFFFFFF, 0xFFFFCDD2,
                0xFF2E7D32, 0xFFE65100,
                1, 0xFFE4E6E8, 4f, ThemeSpec.FONT_SANS, false);
    }

    /**
     * 复古 2000：千禧年前后的个人主页 / 门户网站。
     * 银灰桌面、白底表格、深蓝标题栏、宝蓝超链接、直角、1px 描边、宋体标题。
     */
    private static ThemeSpec y2k() {
        return new ThemeSpec(T_Y2K, false,
                0xFFC0C0C0, 0xFFFFFFFF, 0xFFE8E8E8, 0xFFFFFFFF, 0xFFFFFFFF,
                0xFF000080, 0xFFFFFFFF, 0xFF000000, 0xFF333333, 0xFF666666,
                0xFF0000EE, 0xFFFFFFFF, 0xFFFFFFCC, 0xFF000066,
                0xFF808080, 0xFF000080, 0xFFCC0000, 0xFFFFFFFF, 0xFFFFCCCC,
                0xFF006600, 0xFFCC6600,
                1, 0xFF808080, 0f, ThemeSpec.FONT_SERIF, true);
    }

    /** Code CLI：终端深色 + 荧光绿 + 等宽字体。 */
    private static ThemeSpec code() {
        return new ThemeSpec(T_CODE, true,
                0xFF0D1117, 0xFF11161D, 0xFF1B242E, 0xFF161B22, 0xFF0F1720,
                0xFF10151C, 0xFF00E676, 0xFFC9FFE0, 0xFF66D9A0, 0xFF4E7A63,
                0xFF00E676, 0xFF001B0A, 0xFF0B3A24, 0xFFB9FFD9,
                0xFF2A3A34, 0xFF3E5A4C, 0xFFFF6E6E, 0xFF2A0000, 0xFF4A1010,
                0xFF00E676, 0xFFFFD54F,
                1, 0xFF24322C, 2f, ThemeSpec.FONT_MONO, false);
    }

    /** 隐藏粉色：白卡片 + 粉页面，避免以前卡片和页面同色看不见。 */
    private static ThemeSpec pink() {
        return new ThemeSpec(T_PINK, false,
                0xFFFFF0F6, 0xFFFFFFFF, 0xFFFFE3EF, 0xFFFFFFFF, 0xFFFFE9F2,
                0xFFFFE3EF, 0xFF4A1F33, 0xFF4A1F33, 0xFF8A4B68, 0xFFB08A9C,
                0xFFC2185B, 0xFFFFFFFF, 0xFFFFD6E7, 0xFF5A0F2E,
                0xFFF3C6D8, 0xFFD48AA6, 0xFFB00020, 0xFFFFFFFF, 0xFFFFCDD2,
                0xFF2E7D32, 0xFFE65100,
                1, 0xFFF3C6D8, 18f, ThemeSpec.FONT_SANS, false);
    }

    private static ThemeSpec horror() {
        return new ThemeSpec(T_HORROR, true,
                0xFF0A0203, 0xFF13070A, 0xFF2A0E12, 0xFF1A0A0E, 0xFF2A0E12,
                0xFF1A0809, 0xFFEF5350, 0xFFE6D2D4, 0xFFB08A90, 0xFF7A5A60,
                0xFFEF5350, 0xFF1A0000, 0xFF4A1518, 0xFFFFD9D9,
                0xFF4A1A1A, 0xFF6A2A2A, 0xFFFF5252, 0xFF2A0000, 0xFF5A1010,
                0xFF81C784, 0xFFFFB74D,
                1, 0xFF4A1A1A, 2f, ThemeSpec.FONT_SANS, false);
    }
}
