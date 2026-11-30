package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * One-API / 常见中转的两段式余额查询。
 *
 * 第一段 /v1/dashboard/billing/subscription 取 hard_limit_usd；
 * 第二段 /v1/dashboard/billing/usage 取 total_usage（美分）。
 * 余额 = hard_limit_usd - total_usage / 100。
 *
 * 这里复用 NetworkClient 的超时、代理、重试和认证，不另起一套请求栈。
 */
final class OneApiBilling {

    private OneApiBilling() {
    }

    static ProviderConfig.BalanceResult fetch(Context ctx, ProviderConfig.Provider custom,
                                              String apiKey) throws Exception {
        String subscriptionUrl = custom.balanceUrl;
        if (subscriptionUrl == null || subscriptionUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("CUSTOM_URL_EMPTY");
        }

        ProviderConfig.Provider sub = new ProviderConfig.Provider(
                1001, custom.name, new String[]{}, subscriptionUrl.trim(),
                custom.authType, custom.defaultCurrency, ProviderConfig.TYPE_BALANCE,
                "hard_limit_usd", "@oneapi");
        ProviderConfig.BalanceResult limit = NetworkClient.fetchProvider(ctx, sub, apiKey);

        ProviderConfig.Provider usage = new ProviderConfig.Provider(
                1002, custom.name, new String[]{}, usageUrl(subscriptionUrl),
                custom.authType, custom.defaultCurrency, ProviderConfig.TYPE_BALANCE,
                "total_usage", "@oneapi");
        ProviderConfig.BalanceResult used = NetworkClient.fetchProvider(ctx, usage, apiKey);

        double hard = limit.totalBalance;
        double usedUsd = used.totalBalance / 100.0;
        // One-API 的 hard_limit_usd / total_usage 固定按美元计，不跟随自定义币种。
        return ProviderConfig.BalanceResult.balance("USD", hard - usedUsd, hard, usedUsd);
    }

    /** 兼容 one-api / new-api / 多数 OpenAI 兼容中转的旧 billing 路径。 */
    static String usageUrl(String subscriptionUrl) {
        String u = subscriptionUrl.trim();
        int q = u.indexOf('?');
        String base = q >= 0 ? u.substring(0, q) : u;
        if (base.contains("/subscription")) {
            base = base.replace("/subscription", "/usage");
        } else if (base.endsWith("/v1")) {
            base = base + "/dashboard/billing/usage";
        } else {
            base = base.replaceAll("/+$", "") + "/usage";
        }
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        String end = fmt.format(new Date(cal.getTimeInMillis() + 24L * 60 * 60 * 1000));
        String start = "2020-01-01";
        return base + "?start_date=" + start + "&end_date=" + end;
    }
}
