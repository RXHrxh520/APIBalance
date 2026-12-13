package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/** 主题目录：所有内置主题都只在这里定义一次，主题中心、运行时换肤、截图测试共用。 */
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
        return ThemeSpec.builder(T_MATERIAL_YOU)
                .dark(false)
                .bg(0xFFF7F8FA).surface(0xFFFFFFFF).surfaceVariant(0xFFEEF0F3)
                .card(0xFFFFFFFF).input(0xFFF1F3F6).section(0xFFF7F8FA)
                .sectionText(0xFF1C1B1F).textPrimary(0xFF1C1B1F).textSecondary(0xFF49454F)
                .textDisabled(0xFF73777F).accent(0xFF6750A4).onAccent(0xFFFFFFFF)
                .accentContainer(0xFFEADDFF).onAccentContainer(0xFF21005D)
                .divider(0xFFDDE1E6).outline(0xFF74777D)
                .error(0xFFB3261E).onError(0xFFFFFFFF).errorContainer(0xFFF9DEDC)
                .success(0xFF2E7D32).warning(0xFFE65100)
                .border(1, 0xFFDDE1E6).corner(28f)
                .font(ThemeSpec.FONT_SANS).bevelButtons(false)
                .build();
    }

    private static ThemeSpec materialYouDark() {
        return ThemeSpec.builder(T_MATERIAL_YOU)
                .dark(true)
                .bg(0xFF141218).surface(0xFF1C1B1F).surfaceVariant(0xFF2B2930)
                .card(0xFF211F26).input(0xFF2B2930).section(0xFF141218)
                .sectionText(0xFFE6E1E5).textPrimary(0xFFE6E1E5).textSecondary(0xFFCAC4D0)
                .textDisabled(0xFF938F99).accent(0xFFD0BCFF).onAccent(0xFF381E72)
                .accentContainer(0xFF4F378B).onAccentContainer(0xFFEADDFF)
                .divider(0xFF49454F).outline(0xFF938F99)
                .error(0xFFF2B8B5).onError(0xFF601410).errorContainer(0xFF8C1D18)
                .success(0xFF81C784).warning(0xFFFFB74D)
                .border(1, 0xFF49454F).corner(28f)
                .font(ThemeSpec.FONT_SANS).bevelButtons(false)
                .build();
    }

    /** Holo：纯黑、全息蓝、直角、无描边。 */
    private static ThemeSpec kitkat() {
        return ThemeSpec.builder(T_KITKAT)
                .dark(true)
                .bg(0xFF000000).surface(0xFF111111).surfaceVariant(0xFF262626)
                .card(0xFF1C1C1C).input(0xFF262626).section(0xFF1A1A1A)
                .sectionText(0xFFFFFFFF).textPrimary(0xFFFFFFFF).textSecondary(0xFFB3B3B3)
                .textDisabled(0xFF808080).accent(0xFF33B5E5).onAccent(0xFF000000)
                .accentContainer(0xFF123A47).onAccentContainer(0xFF9BE7FF)
                .divider(0xFF333333).outline(0xFF5A5A5A)
                .error(0xFFFF6E6E).onError(0xFF2A0000).errorContainer(0xFF4A1010)
                .success(0xFF7CD47C).warning(0xFFFFB74D)
                .border(0, 0x00000000).corner(0f)
                .font(ThemeSpec.FONT_SANS).bevelButtons(false)
                .build();
    }

    /** Material 深色：深灰层次 + teal，2dp 小圆角。 */
    private static ThemeSpec lollipop() {
        return ThemeSpec.builder(T_LOLLIPOP)
                .dark(true)
                .bg(0xFF21272B).surface(0xFF2B3238).surfaceVariant(0xFF37474F)
                .card(0xFF303A40).input(0xFF37474F).section(0xFF263238)
                .sectionText(0xFFFFFFFF).textPrimary(0xFFFFFFFF).textSecondary(0xFFB3B3B3)
                .textDisabled(0xFF808080).accent(0xFF26A69A).onAccent(0xFF00251F)
                .accentContainer(0xFF12443E).onAccentContainer(0xFFB2DFDB)
                .divider(0xFF3E4A52).outline(0xFF5F6F78)
                .error(0xFFFF8A80).onError(0xFF3A0000).errorContainer(0xFF5A1515)
                .success(0xFF81C784).warning(0xFFFFB74D)
                .border(0, 0x00000000).corner(2f)
                .font(ThemeSpec.FONT_SANS).bevelButtons(false)
                .build();
    }

    /** Material 浅色：灰白 + Blue Grey 标题 + teal，4dp 圆角。 */
    private static ThemeSpec oreo() {
        return ThemeSpec.builder(T_OREO)
                .dark(false)
                .bg(0xFFF7F8F9).surface(0xFFFFFFFF).surfaceVariant(0xFFF1F3F4)
                .card(0xFFFFFFFF).input(0xFFF1F3F4).section(0xFF263238)
                .sectionText(0xFFFFFFFF).textPrimary(0xFF212121).textSecondary(0xFF5F6368)
                .textDisabled(0xFF9AA0A6).accent(0xFF008577).onAccent(0xFFFFFFFF)
                .accentContainer(0xFFB2DFDB).onAccentContainer(0xFF00332E)
                .divider(0xFFE0E0E0).outline(0xFF9E9E9E)
                .error(0xFFC62828).onError(0xFFFFFFFF).errorContainer(0xFFFFCDD2)
                .success(0xFF2E7D32).warning(0xFFE65100)
                .border(1, 0xFFE4E6E8).corner(4f)
                .font(ThemeSpec.FONT_SANS).bevelButtons(false)
                .build();
    }

    /** 复古 2000：千禧年前后的个人主页 / 门户网站。 */
    private static ThemeSpec y2k() {
        return ThemeSpec.builder(T_Y2K)
                .dark(false)
                .bg(0xFFC0C0C0).surface(0xFFFFFFFF).surfaceVariant(0xFFE8E8E8)
                .card(0xFFFFFFFF).input(0xFFFFFFFF).section(0xFF000080)
                .sectionText(0xFFFFFFFF).textPrimary(0xFF000000).textSecondary(0xFF333333)
                .textDisabled(0xFF666666).accent(0xFF0000EE).onAccent(0xFFFFFFFF)
                .accentContainer(0xFFFFFFCC).onAccentContainer(0xFF000066)
                .divider(0xFF808080).outline(0xFF000080)
                .error(0xFFCC0000).onError(0xFFFFFFFF).errorContainer(0xFFFFCCCC)
                .success(0xFF006600).warning(0xFFCC6600)
                .border(1, 0xFF808080).corner(0f)
                .font(ThemeSpec.FONT_SERIF).bevelButtons(true)
                .build();
    }

    /** Code CLI：终端深色 + 荧光绿 + 等宽字体。 */
    private static ThemeSpec code() {
        return ThemeSpec.builder(T_CODE)
                .dark(true)
                .bg(0xFF0D1117).surface(0xFF11161D).surfaceVariant(0xFF1B242E)
                .card(0xFF161B22).input(0xFF0F1720).section(0xFF10151C)
                .sectionText(0xFF00E676).textPrimary(0xFFC9FFE0).textSecondary(0xFF66D9A0)
                .textDisabled(0xFF4E7A63).accent(0xFF00E676).onAccent(0xFF001B0A)
                .accentContainer(0xFF0B3A24).onAccentContainer(0xFFB9FFD9)
                .divider(0xFF2A3A34).outline(0xFF3E5A4C)
                .error(0xFFFF6E6E).onError(0xFF2A0000).errorContainer(0xFF4A1010)
                .success(0xFF00E676).warning(0xFFFFD54F)
                .border(1, 0xFF24322C).corner(2f)
                .font(ThemeSpec.FONT_MONO).bevelButtons(false)
                .build();
    }

    /** 隐藏粉色：白卡片 + 粉页面，避免以前卡片和页面同色看不见。 */
    private static ThemeSpec pink() {
        return ThemeSpec.builder(T_PINK)
                .dark(false)
                .bg(0xFFFFF0F6).surface(0xFFFFFFFF).surfaceVariant(0xFFFFE3EF)
                .card(0xFFFFFFFF).input(0xFFFFE9F2).section(0xFFFFE3EF)
                .sectionText(0xFF4A1F33).textPrimary(0xFF4A1F33).textSecondary(0xFF8A4B68)
                .textDisabled(0xFFB08A9C).accent(0xFFC2185B).onAccent(0xFFFFFFFF)
                .accentContainer(0xFFFFD6E7).onAccentContainer(0xFF5A0F2E)
                .divider(0xFFF3C6D8).outline(0xFFD48AA6)
                .error(0xFFB00020).onError(0xFFFFFFFF).errorContainer(0xFFFFCDD2)
                .success(0xFF2E7D32).warning(0xFFE65100)
                .border(1, 0xFFF3C6D8).corner(18f)
                .font(ThemeSpec.FONT_SANS).bevelButtons(false)
                .build();
    }

    private static ThemeSpec horror() {
        return ThemeSpec.builder(T_HORROR)
                .dark(true)
                .bg(0xFF0A0203).surface(0xFF13070A).surfaceVariant(0xFF2A0E12)
                .card(0xFF1A0A0E).input(0xFF2A0E12).section(0xFF1A0809)
                .sectionText(0xFFEF5350).textPrimary(0xFFE6D2D4).textSecondary(0xFFB08A90)
                .textDisabled(0xFF7A5A60).accent(0xFFEF5350).onAccent(0xFF1A0000)
                .accentContainer(0xFF4A1518).onAccentContainer(0xFFFFD9D9)
                .divider(0xFF4A1A1A).outline(0xFF6A2A2A)
                .error(0xFFFF5252).onError(0xFF2A0000).errorContainer(0xFF5A1010)
                .success(0xFF81C784).warning(0xFFFFB74D)
                .border(1, 0xFF4A1A1A).corner(2f)
                .font(ThemeSpec.FONT_SANS).bevelButtons(false)
                .build();
    }
}
