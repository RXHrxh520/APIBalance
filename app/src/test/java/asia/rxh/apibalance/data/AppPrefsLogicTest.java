package asia.rxh.apibalance.data;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 设置项中不依赖 Android Context 的边界逻辑：汇率 JSON 解析与悬浮球透明度夹取。 */
public class AppPrefsLogicTest {

    @Test
    public void parsesValidUsdCnyRate() {
        assertEquals(7.35, AppPrefs.parseUsdCnyRate("{\"usd_cny\":7.35}"), 0.0001);
        assertEquals(6.9, AppPrefs.parseUsdCnyRate("{\"usd_cny\":\"6.9\"}"), 0.0001);
    }

    @Test
    public void invalidRateFallsBackToDefault() {
        assertEquals(7.2, AppPrefs.parseUsdCnyRate(null), 0.0001);
        assertEquals(7.2, AppPrefs.parseUsdCnyRate("not-json"), 0.0001);
        assertEquals(7.2, AppPrefs.parseUsdCnyRate("{\"usd_cny\":0}"), 0.0001);
        assertEquals(7.2, AppPrefs.parseUsdCnyRate("{\"usd_cny\":120}"), 0.0001);
        assertEquals(7.2, AppPrefs.parseUsdCnyRate("{\"usd_cny\":null}"), 0.0001);
    }

    @Test
    public void floatOpacityIsClampedToConfiguredRange() {
        assertEquals(30, AppPrefs.clampFloatOpacity(-5));
        assertEquals(30, AppPrefs.clampFloatOpacity(10));
        assertEquals(88, AppPrefs.clampFloatOpacity(88));
        assertEquals(100, AppPrefs.clampFloatOpacity(120));
    }
}
