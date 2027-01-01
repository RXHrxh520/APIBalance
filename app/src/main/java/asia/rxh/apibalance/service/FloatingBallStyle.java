package asia.rxh.apibalance.service;

import asia.rxh.apibalance.model.ThemeSpec;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/** 悬浮球样式的纯计算：形状尺寸、配色、圆角、字号和内边距，不持有视图引用。 */
final class FloatingBallStyle {

    /** 可选悬浮球配色（顺序与设置页色板一致）。 */
    private static final int[] PALETTE = {
            0xFF6750A4, 0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B,
            0xFFEF4444, 0xFFEC4899, 0xFF14B8A6, 0xFF475569};

    private FloatingBallStyle() {
    }

    static int baseSizeDp(int sizeIdx) {
        return sizeIdx <= 0 ? 44 : (sizeIdx >= 2 ? 66 : 54);
    }

    static int widthDp(int style, int base) {
        if (style == 1 || style == 2) return base;
        if (style == 3) return base + 24;
        return base + 30;
    }

    static int heightDp(int style, int base) {
        if (style == 1 || style == 2) return base;
        if (style == 3) return Math.max(34, base - 14);
        return Math.max(36, base - 8);
    }

    static int accentColor(int colorPref, int themeAccent) {
        return colorPref <= 0
                ? themeAccent
                : PALETTE[Math.min(PALETTE.length - 1, colorPref - 1)];
    }

    static int cornerRadiusDp(int style, int base, int heightDp) {
        return style == 2 ? base / 4 : heightDp / 2;
    }

    static int textColor(int style, int colorPref, int accent, int themeAccent) {
        if (style == 3) return colorPref <= 0 ? themeAccent : accent;
        // 渐变球以前固定白字，在黄/橙/浅色强调色上几乎看不见；按实际球色取黑/白。
        return ThemeSpec.bestOn(accent);
    }

    static float textSizeSp(int style, int sizeIdx) {
        boolean narrow = style == 1 || style == 2;
        if (narrow) return sizeIdx <= 0 ? 9.5f : (sizeIdx >= 2 ? 12.5f : 11f);
        return sizeIdx <= 0 ? 12 : (sizeIdx >= 2 ? 16 : 14);
    }

    static int horizontalPaddingDp(int style) {
        return (style == 1 || style == 2) ? 2 : 6;
    }
}
