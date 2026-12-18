package asia.rxh.apibalance.service;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 悬浮球样式纯计算的回归：四种形状尺寸、强调色回退和字号分档。 */
public class FloatingBallStyleTest {

    @Test
    public void sizesFollowShapeAndSizeIndex() {
        assertEquals(44, FloatingBallStyle.baseSizeDp(0));
        assertEquals(54, FloatingBallStyle.baseSizeDp(1));
        assertEquals(66, FloatingBallStyle.baseSizeDp(2));
        assertEquals(44, FloatingBallStyle.widthDp(1, 44));
        assertEquals(66, FloatingBallStyle.heightDp(2, 66));
        assertEquals(68, FloatingBallStyle.widthDp(3, 44));
        assertEquals(34, FloatingBallStyle.heightDp(3, 44));
        assertEquals(74, FloatingBallStyle.widthDp(0, 44));
    }

    @Test
    public void accentFallsBackToThemeAndClampsPaletteIndex() {
        assertEquals(0xFF112233, FloatingBallStyle.accentColor(0, 0xFF112233));
        assertEquals(0xFF6750A4, FloatingBallStyle.accentColor(1, 0xFF112233));
        assertEquals(0xFF475569, FloatingBallStyle.accentColor(99, 0xFF112233));
    }

    @Test
    public void glassKeepsAccentTextAndOtherShapesUseWhite() {
        assertEquals(0xFF112233, FloatingBallStyle.textColor(3, 0, 0xFF445566, 0xFF112233));
        assertEquals(0xFF445566, FloatingBallStyle.textColor(3, 2, 0xFF445566, 0xFF112233));
        assertEquals(0xFFFFFFFF, FloatingBallStyle.textColor(0, 0, 0xFF445566, 0xFF112233));
    }

    @Test
    public void textSizeAndPaddingDifferentiateNarrowShapes() {
        assertTrue(FloatingBallStyle.textSizeSp(1, 0) < FloatingBallStyle.textSizeSp(0, 0));
        assertEquals(2, FloatingBallStyle.horizontalPaddingDp(2));
        assertEquals(6, FloatingBallStyle.horizontalPaddingDp(0));
        assertEquals(22, FloatingBallStyle.cornerRadiusDp(1, 44, 44));
        assertEquals(11, FloatingBallStyle.cornerRadiusDp(2, 44, 44));
    }
}
