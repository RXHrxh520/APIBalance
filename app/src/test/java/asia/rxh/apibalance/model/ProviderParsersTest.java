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
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonParser;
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
    public void kieCreditReadsSingleDataNumber() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_KIE);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"code\":200,\"msg\":\"success\",\"data\":100.5}");
        assertTrue(r.isCredit());
        assertEquals(100.5, r.totalBalance, 0.0001);
        assertEquals(100.5, r.grantedBalance, 0.0001);
        assertEquals(0.0, r.toppedUpBalance, 0.0001);
    }

    @Test
    public void kieRejectsErrorCodeReturnedWithHttp200() {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_KIE);
        assertThrows(IllegalStateException.class, () -> ProviderParsers.parse(p, null,
                "{\"code\":401,\"msg\":\"Unauthorized\"}"));
    }

    @Test
    public void segmindUsesSpendableCreditsWithoutAddingFreeCredits() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_SEGMIND);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"credits\":25.0,\"free-credits\":2.0}");
        assertTrue(r.isCredit());
        assertEquals(25.0, r.totalBalance, 0.0001);
        assertEquals(25.0, r.grantedBalance, 0.0001);
        assertEquals(0.0, r.toppedUpBalance, 0.0001);
    }

    @Test
    public void compshareSplitsAvailableTotalAndReservedPoints() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_COMPSHARE);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"total_points\":1000,\"reserved_points\":150,\"available_points\":850}");
        assertTrue(r.isCredit());
        assertEquals(850.0, r.totalBalance, 0.0001);
        assertEquals(1000.0, r.grantedBalance, 0.0001);
        assertEquals(150.0, r.toppedUpBalance, 0.0001);
    }

    @Test
    public void recraftReadsApiUnitsFromUserProfile() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_RECRAFT);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"id\":\"u-1\",\"email\":\"dev@example.com\",\"name\":\"Dev\",\"credits\":1000}");
        assertTrue(r.isCredit());
        assertEquals(1000.0, r.totalBalance, 0.0001);
    }

    @Test
    public void stabilityReadsSingleCreditsNumber() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_STABILITY);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"credits\":0.6336833840314097}");
        assertTrue(r.isCredit());
        assertEquals(0.6336833840314097, r.totalBalance, 0.0000001);
    }

    @Test
    public void aimlApiBudgetReadsUsdBalance() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_AIMLAPI);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"current_balance\":25.5,\"currency\":\"USD\"}");
        assertEquals("USD", r.currency);
        assertEquals(25.5, r.totalBalance, 0.0001);
        assertEquals(0.0, r.grantedBalance, 0.0001);
        assertEquals(0.0, r.toppedUpBalance, 0.0001);
    }

    @Test
    public void waveSpeedReadsNestedUsdBalance() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_WAVESPEED);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"code\":200,\"message\":\"success\",\"data\":{\"balance\":50.25}}");
        assertEquals("USD", r.currency);
        assertEquals(50.25, r.totalBalance, 0.0001);
    }

    @Test
    public void waveSpeedRejectsErrorEnvelope() {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_WAVESPEED);
        assertThrows(IllegalStateException.class, () -> ProviderParsers.parse(p, null,
                "{\"code\":401,\"message\":\"Invalid API key\"}"));
    }

    @Test
    public void aiHubMixManageKeyQuotaConvertsToUsd() throws Exception {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_AIHUBMIX);
        ProviderConfig.BalanceResult r = ProviderParsers.parse(p, null,
                "{\"success\":true,\"data\":{\"quota\":2500000,\"used_quota\":500000}}");
        assertEquals("USD", r.currency);
        assertEquals(5.0, r.totalBalance, 0.0001);
        assertEquals(5.0, r.toppedUpBalance, 0.0001);
    }

    @Test
    public void kimiCodeMonthlyQuotaUsesRemainingRatio() {
        assertEquals("62%", ProviderParsers.monthlyQuotaPercent(
                JsonParser.parseString("{\"usages\":{\"limit_month_total\":{\"used_ratio\":0.38}}}")
                        .getAsJsonObject()));
        assertEquals("", ProviderParsers.monthlyQuotaPercent(
                JsonParser.parseString("{\"usages\":{}}").getAsJsonObject()));
    }

    @Test
    public void malformedJsonThrowsForCallerToMapError() {
        ProviderConfig.Provider p = ProviderConfig.get(ProviderConfig.PROVIDER_OPENROUTER);
        assertThrows(Exception.class, () -> ProviderParsers.parse(p, null, "not-json"));
    }
}
