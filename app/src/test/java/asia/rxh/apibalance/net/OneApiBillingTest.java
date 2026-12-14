package asia.rxh.apibalance.net;

import asia.rxh.apibalance.model.ProviderConfig;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * One-API / New-API 两段式的路径与币种回归。
 * 字段名带 USD，但数值跟着站点「显示类型」走，所以币种必须由自定义服务商设置决定。
 */
public class OneApiBillingTest {

    @Test
    public void usageUrlRewritesSubscription() {
        assertEquals("https://relay.example.com/v1/dashboard/billing/usage?start_date=2020-01-01",
                OneApiBilling.usageUrl("https://relay.example.com/v1/dashboard/billing/subscription")
                        .replaceAll("&end_date=\\d{4}-\\d{2}-\\d{2}", ""));
    }

    @Test
    public void usageUrlAppendsToPlainHost() {
        String url = OneApiBilling.usageUrl("https://relay.example.com/api");
        assertTrue(url.startsWith("https://relay.example.com/api/usage?start_date="));
    }

    @Test
    public void balanceKeepsSiteCurrency() {
        // 站点按人民币显示时，不能把数值标成美元，否则会被再折算一次。
        ProviderConfig.BalanceResult r = OneApiBilling.fromJson("CNY", 100, 2000);
        assertEquals("CNY", r.currency);
        assertEquals(80, r.totalBalance, 0.001);
    }

    @Test
    public void balanceDefaultsToYuanWhenCurrencyMissing() {
        ProviderConfig.BalanceResult r = OneApiBilling.fromJson("", 50, 0);
        assertEquals("CNY", r.currency);
        assertEquals(50, r.totalBalance, 0.001);
    }
}
