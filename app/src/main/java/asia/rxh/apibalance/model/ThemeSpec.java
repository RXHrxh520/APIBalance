package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 一套主题的完整语义色板。
 *
 * <p>只能通过 {@link #builder(int)} 构造：每个颜色都带名字，避免位置参数错位。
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
    public final float cornerDp;
    public final int font;
    /** 复古 2000：主按钮画成 Win98 那种凸起灰按钮。 */
    public final boolean bevelButtons;

    private ThemeSpec(int id, boolean dark, int bg, int surface, int surfaceVariant, int card,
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

    public static Builder builder(int id) {
        return new Builder(id);
    }

    public Builder toBuilder() {
        return new Builder(id)
                .dark(dark).bg(bg).surface(surface).surfaceVariant(surfaceVariant)
                .card(card).input(input).section(section).sectionText(sectionText)
                .textPrimary(textPrimary).textSecondary(textSecondary).textDisabled(textDisabled)
                .accent(accent).onAccent(onAccent)
                .accentContainer(accentContainer).onAccentContainer(onAccentContainer)
                .divider(divider).outline(outline)
                .error(error).onError(onError).errorContainer(errorContainer)
                .success(success).warning(warning)
                .border(borderWidthDp, borderColor).corner(cornerDp)
                .font(font).bevelButtons(bevelButtons);
    }

    public ThemeSpec withAccent(int color) {
        int on = bestOn(color);
        int container = blend(card, color, dark ? 0.26f : 0.14f);
        int onContainer = contrast(textPrimary, container) >= 4.5f ? textPrimary : bestOn(container);
        return toBuilder().accent(color).onAccent(on)
                .accentContainer(container).onAccentContainer(onContainer).build();
    }

    /** 实验性 MD3：更明显的色调表面 + 32dp 圆角；不改布局结构。 */
    public ThemeSpec withMd3() {
        int tonalCard = blend(surface, accent, dark ? 0.16f : 0.10f);
        int tonalInput = blend(input, accent, dark ? 0.12f : 0.07f);
        ThemeSpec m3 = toBuilder().card(tonalCard).input(tonalInput)
                .border(0, borderColor).corner(32f).build();
        // 卡片变成带强调色的色调表面后，accentContainer 也要基于新卡片重算，
        // 否则旧卡片上的浅色容器会和新的深/浅卡片脱节。
        int container = blend(m3.card, m3.accent, dark ? 0.26f : 0.14f);
        int onContainer = contrast(m3.textPrimary, container) >= 4.5f
                ? m3.textPrimary : bestOn(container);
        return m3.toBuilder().accentContainer(container).onAccentContainer(onContainer).build();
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

    /**
     * 悬浮球/渐变按钮的收尾色：默认比主色暗 22%，但必须保证 onAccent 在收尾色上仍然可读。
     * 浅色主色（黑字）如果继续压暗会掉到 4.5 以下，此时改为轻微提亮；极端情况退回纯主色。
     */
    public static int gradientEnd(int accent) {
        int on = bestOn(accent);
        int end = darker(accent);
        if (contrast(end, on) >= 4.5f) return end;
        int lighter = blend(accent, 0xFFFFFFFF, 0.14f);
        if (contrast(lighter, on) >= 4.5f) return lighter;
        return accent;
    }

    private static float worstContrast(int color, int bg, int surface, int card) {
        return Math.min(contrast(color, bg),
                Math.min(contrast(color, surface), contrast(color, card)));
    }

    /**
     * 把强调色沿黑/白方向混合到对 bg/surface/card 至少 4.5:1。
     * 强调色在这些页面上大量作为链接/标题/图标前景使用，不能只看按钮上的 onAccent。
     */
    static int ensureReadableAccent(int color, int bg, int surface, int card) {
        if (worstContrast(color, bg, surface, card) >= 4.5f) return color;
        int black = 0xFF000000;
        int white = 0xFFFFFFFF;
        float blackWorst = worstContrast(black, bg, surface, card);
        float whiteWorst = worstContrast(white, bg, surface, card);
        int target = blackWorst >= whiteWorst ? black : white;
        for (int i = 1; i <= 40; i++) {
            int candidate = blend(color, target, i / 40f);
            if (worstContrast(candidate, bg, surface, card) >= 4.5f) return candidate;
        }
        return target;
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    /** 具名构造器：所有颜色都必须显式指定，杜绝位置错位。 */
    public static final class Builder {

        private final int id;
        private boolean dark;
        private int bg;
        private int surface;
        private int surfaceVariant;
        private int card;
        private int input;
        private int section;
        private int sectionText;
        private int textPrimary;
        private int textSecondary;
        private int textDisabled;
        private int accent;
        private int onAccent;
        private int accentContainer;
        private int onAccentContainer;
        private int divider;
        private int outline;
        private int error;
        private int onError;
        private int errorContainer;
        private int success;
        private int warning;
        private int borderWidthDp;
        private int borderColor;
        private float cornerDp;
        private int font;
        private boolean bevelButtons;

        private Builder(int id) {
            this.id = id;
        }

        public Builder dark(boolean v) {
            this.dark = v;
            return this;
        }

        public Builder bg(int v) {
            this.bg = v;
            return this;
        }

        public Builder surface(int v) {
            this.surface = v;
            return this;
        }

        public Builder surfaceVariant(int v) {
            this.surfaceVariant = v;
            return this;
        }

        public Builder card(int v) {
            this.card = v;
            return this;
        }

        public Builder input(int v) {
            this.input = v;
            return this;
        }

        public Builder section(int v) {
            this.section = v;
            return this;
        }

        public Builder sectionText(int v) {
            this.sectionText = v;
            return this;
        }

        public Builder textPrimary(int v) {
            this.textPrimary = v;
            return this;
        }

        public Builder textSecondary(int v) {
            this.textSecondary = v;
            return this;
        }

        public Builder textDisabled(int v) {
            this.textDisabled = v;
            return this;
        }

        public Builder accent(int v) {
            this.accent = v;
            return this;
        }

        public Builder onAccent(int v) {
            this.onAccent = v;
            return this;
        }

        public Builder accentContainer(int v) {
            this.accentContainer = v;
            return this;
        }

        public Builder onAccentContainer(int v) {
            this.onAccentContainer = v;
            return this;
        }

        public Builder divider(int v) {
            this.divider = v;
            return this;
        }

        public Builder outline(int v) {
            this.outline = v;
            return this;
        }

        public Builder error(int v) {
            this.error = v;
            return this;
        }

        public Builder onError(int v) {
            this.onError = v;
            return this;
        }

        public Builder errorContainer(int v) {
            this.errorContainer = v;
            return this;
        }

        public Builder success(int v) {
            this.success = v;
            return this;
        }

        public Builder warning(int v) {
            this.warning = v;
            return this;
        }

        public Builder border(int widthDp, int color) {
            this.borderWidthDp = widthDp;
            this.borderColor = color;
            return this;
        }

        public Builder corner(float v) {
            this.cornerDp = v;
            return this;
        }

        public Builder font(int v) {
            this.font = v;
            return this;
        }

        public Builder bevelButtons(boolean v) {
            this.bevelButtons = v;
            return this;
        }

        public ThemeSpec build() {
            int a = accent;
            int oa = onAccent;
            int ac = accentContainer;
            int oac = onAccentContainer;
            int readable = ensureReadableAccent(a, bg, surface, card);
            if (readable != a) {
                a = readable;
                oa = bestOn(a);
                ac = blend(card, a, dark ? 0.26f : 0.14f);
                oac = contrast(textPrimary, ac) >= 4.5f ? textPrimary : bestOn(ac);
            }
            if (contrast(oa, a) < 4.5f) oa = bestOn(a);
            if (contrast(oac, ac) < 4.5f) {
                oac = contrast(textPrimary, ac) >= 4.5f ? textPrimary : bestOn(ac);
            }
            return new ThemeSpec(id, dark, bg, surface, surfaceVariant, card, input, section,
                    sectionText, textPrimary, textSecondary, textDisabled, a, oa,
                    ac, oac, divider, outline, error, onError,
                    errorContainer, success, warning, borderWidthDp, borderColor, cornerDp,
                    font, bevelButtons);
        }
    }
}
