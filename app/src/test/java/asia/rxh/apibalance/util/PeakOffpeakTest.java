package asia.rxh.apibalance.util;

import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.util.PeakOffpeak;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

/** 峰谷卡片只应对 DeepSeek 生效。 */
public class PeakOffpeakTest {

    @Test
    public void applicableOnlyToDeepSeek() {
        assertTrue(PeakOffpeak.isApplicable(ProviderConfig.PROVIDER_DEEPSEEK));
        assertFalse(PeakOffpeak.isApplicable(ProviderConfig.PROVIDER_KIMI));
        assertFalse(PeakOffpeak.isApplicable(ProviderConfig.PROVIDER_VOLCENGINE));
    }

    @Test
    public void sevenTwentyEightIsOffPeakOnWeekday() {
        assertFalse(PeakOffpeak.isPeak(at(2026, 12, 14, 7, 28)));
    }

    @Test
    public void sevenTwentyEightIsOffPeakOnWeekend() {
        assertFalse(PeakOffpeak.isPeak(at(2026, 12, 12, 7, 28)));
    }

    @Test
    public void peakBoundariesFollowBeijingTime() {
        assertTrue(PeakOffpeak.isPeak(at(2026, 12, 14, 9, 0)));
        assertFalse(PeakOffpeak.isPeak(at(2026, 12, 14, 12, 0)));
        assertTrue(PeakOffpeak.isPeak(at(2026, 12, 14, 14, 0)));
        assertFalse(PeakOffpeak.isPeak(at(2026, 12, 14, 18, 0)));
    }

    private static Calendar at(int year, int month, int day, int hour, int minute) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
        c.clear();
        c.set(year, month - 1, day, hour, minute, 0);
        return c;
    }
}
