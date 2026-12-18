package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import asia.rxh.apibalance.model.ThemeCatalog;
import asia.rxh.apibalance.model.ThemeColorMap;
import asia.rxh.apibalance.model.ThemeSpec;

/** 主题刷色的纯计算回归：颜色判断、透明度、变暗、混色与动态主题角色识别。 */
public class ThemeUtilsMathTest {

    @Test
    public void lightColorDetectionFollowsLuminance() {
        assertTrue(ThemeUtils.isLightColor(0xFFFFFFFF));
        assertTrue(ThemeUtils.isLightColor(0xFFF6F3FA));
        assertFalse(ThemeUtils.isLightColor(0xFF000000));
        assertFalse(ThemeUtils.isLightColor(0xFF121212));
    }

    @Test
    public void alphaAndDarkerHelpersPreserveExpectedChannels() {
        int alpha = ThemeSpec.withAlpha(0xFF123456, 0x80);
        assertEquals(0x80123456, alpha);
        int darker = ThemeSpec.darker(0xFF808080);
        assertEquals(0xFF, (darker >>> 24) & 0xFF);
        assertTrue((darker & 0xFF) < 0x80);
    }

    @Test
    public void blendEndpointsReturnInputs() {
        assertEquals(0xFF112233, ThemeSpec.blend(0xFF112233, 0xFFAABBCC, 0f));
        assertEquals(0xFFAABBCC, ThemeSpec.blend(0xFF112233, 0xFFAABBCC, 1f));
    }

    @Test
    public void everyThemePaletteMapsBackToSemanticRoles() {
        for (int id = 0; id < ThemeCatalog.COUNT; id++) {
            for (boolean night : new boolean[]{false, true}) {
                if (id != ThemeCatalog.T_MATERIAL_YOU && night) continue;
                ThemeSpec s = ThemeCatalog.spec(id, night);
                assertEquals("theme " + id + " bg",
                        ThemeColorMap.BG, ThemeColorMap.backgroundRole(s.bg, s));
                // 个别主题的卡片色与输入框色相同，按当前映射优先级命中 INPUT 也算合法。
                int cardRole = ThemeColorMap.backgroundRole(s.card, s);
                assertTrue("theme " + id + " card",
                        cardRole == ThemeColorMap.CARD || cardRole == ThemeColorMap.INPUT);
                assertEquals("theme " + id + " accent",
                        ThemeColorMap.PRIMARY, ThemeColorMap.backgroundRole(s.accent, s));
            }
        }
    }
}
