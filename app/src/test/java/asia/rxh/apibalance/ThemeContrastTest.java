package asia.rxh.apibalance;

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
    }
}
