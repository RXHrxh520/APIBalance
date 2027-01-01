package asia.rxh.apibalance.util;

import asia.rxh.apibalance.model.ThemeCatalog;
import asia.rxh.apibalance.model.ThemeColorMap;
import asia.rxh.apibalance.model.ThemeSpec;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 主题色板可读性：每套主题、每个手选强调色都要算一遍 WCAG 对比度。 */
public class ThemeContrastTest {

    private static final float BODY = 4.5f;
    private static final float LARGE = 3.0f;

    @Test
    public void everyThemeHasReadableBodyText() {
        for (int id = 0; id < ThemeCatalog.COUNT; id++) {
            for (boolean night : new boolean[]{false, true}) {
                if (id != ThemeCatalog.T_MATERIAL_YOU && night) continue;
                ThemeSpec s = ThemeCatalog.spec(id, night);
                String name = "theme " + id + (night ? " dark" : "");
                assertTrue(name + " textPrimary/bg",
                        ThemeSpec.contrast(s.textPrimary, s.bg) >= BODY);
                assertTrue(name + " textSecondary/bg",
                        ThemeSpec.contrast(s.textSecondary, s.bg) >= LARGE);
                assertTrue(name + " accent/bg",
                        ThemeSpec.contrast(s.accent, s.bg) >= LARGE);
                assertTrue(name + " onAccent/accent",
                        ThemeSpec.contrast(s.onAccent, s.accent) >= BODY);
                assertTrue(name + " sectionText/section",
                        ThemeSpec.contrast(s.sectionText, s.section) >= BODY);
            }
        }
    }

    @Test
    public void everyAccentOverrideKeepsButtonTextReadable() {
        for (int id = 0; id < ThemeCatalog.COUNT; id++) {
            ThemeSpec base = ThemeCatalog.spec(id, ThemeCatalog.isDark(id, false));
            for (int accent : ThemeCatalog.accents()) {
                ThemeSpec s = base.withAccent(accent);
                assertTrue("theme " + id + " accent " + Integer.toHexString(accent),
                        ThemeSpec.contrast(s.onAccent, s.accent) >= BODY);
            }
        }
    }

    @Test
    public void accentAndContainersStayReadableAcrossEveryThemeAndAccent() {
        for (int id = 0; id < ThemeCatalog.COUNT; id++) {
            for (boolean night : new boolean[]{false, true}) {
                if (id != ThemeCatalog.T_MATERIAL_YOU && night) continue;
                ThemeSpec base = ThemeCatalog.spec(id, night);
                ThemeSpec md3 = base.withMd3();
                for (int accent : ThemeCatalog.accents()) {
                    String name = "theme " + id + (night ? " dark" : "") + " accent "
                            + Integer.toHexString(accent);
                    for (ThemeSpec s : new ThemeSpec[]{base.withAccent(accent),
                            md3.withAccent(accent)}) {
                        assertTrue(name + " accent/bg",
                                ThemeSpec.contrast(s.accent, s.bg) >= BODY);
                        assertTrue(name + " accent/surface",
                                ThemeSpec.contrast(s.accent, s.surface) >= BODY);
                        assertTrue(name + " accent/card",
                                ThemeSpec.contrast(s.accent, s.card) >= BODY);
                        assertTrue(name + " textPrimary/card",
                                ThemeSpec.contrast(s.textPrimary, s.card) >= BODY);
                        assertTrue(name + " onAccent/accent",
                                ThemeSpec.contrast(s.onAccent, s.accent) >= BODY);
                        assertTrue(name + " onAccentContainer/accentContainer",
                                ThemeSpec.contrast(s.onAccentContainer, s.accentContainer) >= BODY);
                        int end = ThemeSpec.gradientEnd(s.accent);
                        assertTrue(name + " gradient/onAccent",
                                ThemeSpec.contrast(end, s.onAccent) >= BODY);
                    }
                }
            }
        }
    }

    @Test
    public void floatingBallPaletteKeepsGradientTextReadable() {
        for (int accent : ThemeCatalog.accents()) {
            int end = ThemeSpec.gradientEnd(accent);
            int on = ThemeSpec.bestOn(accent);
            String name = "palette " + Integer.toHexString(accent);
            assertTrue(name + " gradient/on",
                    ThemeSpec.contrast(end, on) >= BODY);
        }
    }

    @Test
    public void semanticColorsAreRecognised() {
        assertEquals(ThemeColorMap.PRIMARY,
                ThemeColorMap.backgroundRole(0xFF6750A4));
        assertEquals(ThemeColorMap.CARD,
                ThemeColorMap.backgroundRole(0xFFFFFFFF));
        assertEquals(ThemeColorMap.BG,
                ThemeColorMap.backgroundRole(0xFFF6F3FA));
        assertEquals(ThemeColorMap.NONE,
                ThemeColorMap.backgroundRole(0xFF123456));
        assertEquals(ThemeColorMap.ON_PRIMARY,
                ThemeColorMap.textRole(0xFFFFFFFF, ThemeColorMap.ACCENT));
        assertEquals(ThemeColorMap.ERROR,
                ThemeColorMap.textRole(0xFFB3261E, ThemeColorMap.CARD));
        // 粉色主题的 token 也必须被认出来，否则切到其他主题后它们会被原样保留。
        assertEquals(ThemeColorMap.BG,
                ThemeColorMap.backgroundRole(0xFFFFF0F6));
        assertEquals(ThemeColorMap.SECTION,
                ThemeColorMap.backgroundRole(0xFFFFE3EF));
        assertEquals(ThemeColorMap.PRIMARY,
                ThemeColorMap.backgroundRole(0xFFC2185B));
        assertEquals(ThemeColorMap.ACCENT,
                ThemeColorMap.textRole(0xFFC2185B, ThemeColorMap.CARD));
        assertEquals(ThemeColorMap.TEXT_PRIMARY,
                ThemeColorMap.textRole(0xFF4A1F33, ThemeColorMap.CARD));
    }
}
