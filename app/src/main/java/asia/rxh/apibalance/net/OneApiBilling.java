package asia.rxh.apibalance.net;

import asia.rxh.apibalance.model.ProviderConfig;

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

/** One-API / 常见中转的两段式余额查询。 */
public final class OneApiBilling {

    private OneApiBilling() {
    }

    static ProviderConfig.BalanceResult fetch(Context ctx, ProviderConfig.Provider custom,
                                              String apiKey) throws Exception {
        return fetch(ctx, custom, apiKey, null);
    }

    static ProviderConfig.BalanceResult fetch(Context ctx, ProviderConfig.Provider custom,
                                              String apiKey, RequestCancel cancel) throws Exception {
        RequestCancel.throwIfCancelled(cancel);
        String subscriptionUrl = custom.balanceUrl;
        if (subscriptionUrl == null || subscriptionUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("CUSTOM_URL_EMPTY");
        }

        ProviderConfig.Provider sub = new ProviderConfig.Provider(
                1001, custom.name, new String[]{}, subscriptionUrl.trim(),
                custom.authType, custom.defaultCurrency, ProviderConfig.TYPE_BALANCE,
                "hard_limit_usd", "@oneapi");
        ProviderConfig.BalanceResult limit = NetworkClient.fetchProvider(ctx, sub, apiKey, cancel);
        RequestCancel.throwIfCancelled(cancel);

        ProviderConfig.Provider usage = new ProviderConfig.Provider(
                1002, custom.name, new String[]{}, usageUrl(subscriptionUrl),
                custom.authType, custom.defaultCurrency, ProviderConfig.TYPE_BALANCE,
                "total_usage", "@oneapi");
        ProviderConfig.BalanceResult used = NetworkClient.fetchProvider(ctx, usage, apiKey, cancel);

        double hard = limit.totalBalance;
        // 字段名带 USD，但数值跟着站点「显示类型」走：美元站是刀，人民币站是元，
        // 按 Token 显示的站点给的是 token 数（这种站解析不出钱，交给用户选币种时自行判断）。
        // 所以币种必须跟随自定义服务商设置，不能硬写 USD。
        return fromJson(custom.defaultCurrency, hard, used.totalBalance);
    }

    /** 兼容 one-api / new-api / 多数 OpenAI 兼容中转的旧 billing 路径。 */
    public static String usageUrl(String subscriptionUrl) {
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

    /**
     * 把两段式结果合成余额。usedCents 是 /usage 返回的 total_usage（单位美分），
     * 币种由站点设置决定：美元站传 USD，人民币站传 CNY。
     */
    static ProviderConfig.BalanceResult fromJson(String currency, double hard, double usedCents) {
        String cur = currency == null || currency.trim().isEmpty()
                ? "CNY" : currency.trim().toUpperCase(Locale.US);
        double used = usedCents / 100.0;
        return ProviderConfig.BalanceResult.balance(cur, hard - used, hard, used);
    }
}
