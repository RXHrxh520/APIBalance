package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 峰谷卡片只应对 DeepSeek 生效。 */
public class PeakOffpeakTest {

    @Test
    public void applicableOnlyToDeepSeek() {
        assertTrue(PeakOffpeak.isApplicable(ProviderConfig.PROVIDER_DEEPSEEK));
        assertFalse(PeakOffpeak.isApplicable(ProviderConfig.PROVIDER_KIMI));
        assertFalse(PeakOffpeak.isApplicable(ProviderConfig.PROVIDER_VOLCENGINE));
    }
}
