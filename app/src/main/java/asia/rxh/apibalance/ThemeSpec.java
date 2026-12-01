package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 一套主题的完整语义色板。所有界面都只认这里的 token，不再按颜色深浅猜用途。
 *
 * 纯 Java 实现（不依赖 android.graphics），方便单元测试直接算对比度。
 */
public final class ThemeSpec {

    public static final int FONT_SANS = 0;
    public static final int FONT_SERIF = 1;
    public static final int FONT_MONO = 2;

    public final int id;
    public final boolean dark;

    public final int bg;
    public final int surface;
    public final int surfaceVariant;
    public final int card;
    public final int input;
    public final int section;
    public final int sectionText;

    public final int textPrimary;
    public final int textSecondary;
    public final int textDisabled;

    public final int accent;
    public final int onAccent;
    public final int accentContainer;
    public final int onAccentContainer;

    public final int divider;
    public final int outline;
    public final int error;
    public final int onError;
    public final int errorContainer;
    public final int success;
    public final int warning;

    /** 卡片描边宽度（dp），0 表示不描边。 */
    public final int borderWidthDp;
    public final int borderColor;
    /** 卡片圆角（dp）。 */
    public final float cornerDp;
    public final int font;
    /** 复古 2000：主按钮画成 Win98 那种凸起灰按钮。 */
    public final boolean bevelButtons;

    public ThemeSpec(int id, boolean dark, int bg, int surface, int surfaceVariant, int card,
                     int input, int section, int sectionText, int textPrimary, int textSecondary,
                     int textDisabled, int accent, int onAccent, int accentContainer,
                     int onAccentContainer, int divider, int outline, int error, int onError,
                     int errorContainer, int success, int warning, int borderWidthDp,
                     int borderColor, float cornerDp, int font, boolean bevelButtons) {
        this.id = id;
        this.dark = dark;
        this.bg = bg;
        this.surface = surface;
        this.surfaceVariant = surfaceVariant;
        this.card = card;
        this.input = input;
        this.section = section;
        this.sectionText = sectionText;
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.textDisabled = textDisabled;
        this.accent = accent;
        this.onAccent = onAccent;
        this.accentContainer = accentContainer;
        this.onAccentContainer = onAccentContainer;
        this.divider = divider;
        this.outline = outline;
        this.error = error;
        this.onError = onError;
        this.errorContainer = errorContainer;
        this.success = success;
        this.warning = warning;
        this.borderWidthDp = borderWidthDp;
        this.borderColor = borderColor;
        this.cornerDp = cornerDp;
        this.font = font;
        this.bevelButtons = bevelButtons;
    }

    /** 用户手选强调色后的副本。 */
    public ThemeSpec withAccent(int color) {
        int on = bestOn(color);
        int container = blend(color, card, dark ? 0.26f : 0.14f);
        int onContainer = contrast(textPrimary, container) >= 4.5f ? textPrimary : bestOn(container);
        return new ThemeSpec(id, dark, bg, surface, surfaceVariant, card, input, section,
                sectionText, textPrimary, textSecondary, textDisabled, color, on, container,
                onContainer, divider, outline, error, onError, errorContainer, success, warning,
                borderWidthDp, borderColor, cornerDp, font, bevelButtons);
    }

    /** 实验性 MD3：更明显的色调表面 + 32dp 圆角；不改布局结构。 */
    public ThemeSpec withMd3() {
        int tonalCard = blend(surface, accent, dark ? 0.16f : 0.10f);
        int tonalInput = blend(input, accent, dark ? 0.12f : 0.07f);
        return new ThemeSpec(id, dark, bg, surface, surfaceVariant, tonalCard, tonalInput,
                section, sectionText, textPrimary, textSecondary, textDisabled, accent,
                onAccent, accentContainer, onAccentContainer, divider, outline, error, onError,
                errorContainer, success, warning, 0, borderColor, 32f, font, bevelButtons);
    }

    /** 白/黑里选一个和背景对比更高的前景色。 */
    public static int bestOn(int color) {
        return contrast(0xFFFFFFFF, color) >= contrast(0xFF000000, color)
                ? 0xFFFFFFFF : 0xFF000000;
    }

    public static float contrast(int a, int b) {
        float la = luminance(a);
        float lb = luminance(b);
        float hi = Math.max(la, lb);
        float lo = Math.min(la, lb);
        return (hi + 0.05f) / (lo + 0.05f);
    }

    /** WCAG 相对亮度。 */
    public static float luminance(int color) {
        return 0.2126f * channel((color >> 16) & 0xFF)
                + 0.7152f * channel((color >> 8) & 0xFF)
                + 0.0722f * channel(color & 0xFF);
    }

    private static float channel(int v) {
        float s = v / 255f;
        return s <= 0.03928f ? s / 12.92f : (float) Math.pow((s + 0.055f) / 1.055f, 2.4);
    }

    public static boolean isLight(int color) {
        return luminance(color) > 0.45f;
    }

    public static int blend(int base, int tone, float ratio) {
        int br = (base >> 16) & 0xFF, bgc = (base >> 8) & 0xFF, bb = base & 0xFF;
        int tr = (tone >> 16) & 0xFF, tg = (tone >> 8) & 0xFF, tb = tone & 0xFF;
        int r = (int) (br + (tr - br) * ratio);
        int g = (int) (bgc + (tg - bgc) * ratio);
        int b = (int) (bb + (tb - bb) * ratio);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int darker(int color) {
        int r = (int) (((color >> 16) & 0xFF) * 0.78f);
        int g = (int) (((color >> 8) & 0xFF) * 0.78f);
        int b = (int) ((color & 0xFF) * 0.78f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }
}
