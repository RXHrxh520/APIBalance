package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

/** 服务商响应解析边界：只覆盖不依赖 Android 资源的解析路径，锁住金额换算与历史日桶。 */
public class ProviderParsersTest {

    @Test
    public void openRouterCreditsSubtractUsage() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_OPENROUTER);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"data\":{\"total_credits\":20,\"total_usage\":3.5}}");
        assertEquals("USD", r.currency);
        assertEquals(16.5, r.totalBalance, 0.0001);
        assertEquals(20, r.toppedUpBalance, 0.0001);
    }

    @Test
    public void openRouterKeyWithNullLimitStillComputesRemaining() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_OPENROUTER);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"data\":{\"limit\":null,\"limit_remaining\":8.25,\"usage\":1.75}}");
        assertEquals(8.25, r.totalBalance, 0.0001);
        assertEquals(10.0, r.toppedUpBalance, 0.0001);
    }

    @Test
    public void anthropicCostSplitsDailyBucketsInCents() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_ANTHROPIC);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"data\":[{\"results\":[{\"amount\":100},{\"amount\":50}]},{\"results\":[{\"amount\":25}]}]}");
        assertEquals(1.75, r.totalBalance, 0.0001);
        assertNotNull(r.dailyCosts);
        assertArrayEquals(new double[]{1.5, 0.25}, r.dailyCosts, 0.0001);
    }

    @Test
    public void openAiCostReadsAmountValue() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_OPENAI);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"data\":[{\"results\":[{\"amount\":{\"value\":2.4}}]},"
                        + "{\"results\":[{\"amount\":{\"value\":0.6}}]}]}");
        assertEquals(3.0, r.totalBalance, 0.0001);
        assertArrayEquals(new double[]{2.4, 0.6}, r.dailyCosts, 0.0001);
    }

    @Test
    public void customBalancePathParsesNestedNumber() throws Exception {
        ProviderConfig.Provider custom = new ProviderConfig.Provider(
                99, "Custom", new String[0], "https://example.test", 0, "CNY",
                ProviderConfig.TYPE_BALANCE, "data.wallet.balance", "@balance");
        ProviderConfig.BalanceResult r = ProviderParsers.parse(custom, null,
                "{\"data\":{\"wallet\":{\"balance\":12.34}}}");
        assertEquals("CNY", r.currency);
        assertEquals(12.34, r.totalBalance, 0.0001);
        assertNull(r.dailyCosts);
    }

    @Test
    public void malformedJsonThrowsForCallerToMapError() {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_OPENROUTER);
        assertThrows(Exception.class, () -> ProviderParsers.parse(p, null, "not-json"));
    }
}
