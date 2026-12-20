package asia.rxh.apibalance.debug;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.ui.MainActivity;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 仅 Debug 构建使用的接口夹具。
 *
 * <p>不是生产数据，也不会在 Release 构建里生效：由 MainActivity 的
 * {@code debug_fixture_provider} 启动参数设置，NetworkClient 在真正发请求前
 * 把预设 JSON 交给对应 Provider 的 parse()，因此仍能覆盖解析、百分比、
 * footer 和卡片布局整条链路。</p>
 */
public final class DebugFixtures {

    public static final String EXTRA_PROVIDER = "debug_fixture_provider";

    private static volatile int previewProvider = -1;

    private DebugFixtures() {
    }

    public static void setPreview(int providerId) {
        previewProvider = providerId;
    }

    public static void clear() {
        previewProvider = -1;
    }

    public static boolean isEnabled(int providerId) {
        return BuildConfig.DEBUG && previewProvider == providerId;
    }

    public static String jsonFor(int providerId) {
        switch (providerId) {
            case ProviderConfig.PROVIDER_KIMI_CODE:
                // 故意把 7 天窗口放在数组第一项，验证解析不是死取 limits[0]。
                return "{"
                        + "\"usage\":{\"limit\":\"100\",\"remaining\":\"38\",\"resetTime\":\"2026-12-12T09:30:00Z\"},"
                        + "\"limits\":["
                        + "{\"window\":{\"duration\":10080,\"timeUnit\":\"TIME_UNIT_MINUTE\"},"
                        + "\"detail\":{\"limit\":\"200\",\"remaining\":\"150\",\"resetTime\":\"2026-12-12T09:30:00Z\"}},"
                        + "{\"window\":{\"duration\":300,\"timeUnit\":\"TIME_UNIT_MINUTE\"},"
                        + "\"detail\":{\"limit\":\"100\",\"remaining\":\"72\",\"resetTime\":\"2026-12-07T12:00:00Z\"}}"
                        + "]}";
            case ProviderConfig.PROVIDER_GLM_CODE:
                return "{"
                        + "\"code\":200,\"msg\":\"ok\","
                        + "\"data\":{\"limits\":["
                        + "{\"type\":\"TOKENS_LIMIT\",\"unit\":3,\"percentage\":45,"
                        + "\"nextResetTime\":1765108800000},"
                        + "{\"type\":\"TOKENS_LIMIT\",\"unit\":6,\"percentage\":20,"
                        + "\"nextResetTime\":1765533600000}"
                        + "]}}";
            case ProviderConfig.PROVIDER_CODEX:
                return "{"
                        + "\"plan_type\":\"Plus\","
                        + "\"rate_limit\":{"
                        + "\"primary_window\":{\"used_percent\":27.5,\"limit_window_seconds\":18000,"
                        + "\"reset_at\":1765101600},"
                        + "\"secondary_window\":{\"used_percent\":61,\"limit_window_seconds\":604800,"
                        + "\"reset_at\":1765533600}"
                        + "}}";
            case ProviderConfig.PROVIDER_MODELSCOPE:
                return "{\"success\":true,\"data\":{"
                        + "\"available_balance\":87.5,\"total_balance\":100.0,"
                        + "\"frozen_amount\":12.5}}";
            case ProviderConfig.PROVIDER_MIMO:
                return "{\"object\":\"balance\",\"is_available\":true,\"balance_infos\":[{"
                        + "\"currency\":\"CNY\",\"cash_balance\":\"100.50\",\"gift_balance\":\"20.00\","
                        + "\"frozen_balance\":\"5.00\",\"credit_limit\":\"500.00\","
                        + "\"credit_available\":\"380.00\",\"total_available\":\"500.50\"}]}";
            case ProviderConfig.PROVIDER_STEPFUN:
                return "{\"balance\":42.75,\"total_cash_balance\":1000.00,"
                        + "\"total_voucher_balance\":50.00}";
            case ProviderConfig.PROVIDER_ZHIYUN:
                return "{\"code\":0,\"data\":{\"balance\":88.80,"
                        + "\"frozenBalance\":8.80,\"currency\":\"CNY\"}}";
            case ProviderConfig.PROVIDER_WULIANG:
                return "{\"currency\":\"CNY\",\"balance\":66.60}";
            case ProviderConfig.PROVIDER_PPIO:
                return "{\"availableBalance\":123456,\"cashBalance\":100000,"
                        + "\"creditLimit\":50000,\"pendingCharges\":2500,"
                        + "\"outstandingInvoices\":3000}";
            case ProviderConfig.PROVIDER_ZAI:
                return "{\"code\":200,\"msg\":\"ok\",\"success\":true,"
                        + "\"data\":{\"balance\":\"120.00\",\"availableBalance\":\"100.00\","
                        + "\"frozenBalance\":\"20.00\",\"giveAmount\":\"20.00\"}}";
            case ProviderConfig.PROVIDER_AIHUBMIX:
                return "{\"object\":\"list\",\"total_usage\":12.5}";
            case ProviderConfig.PROVIDER_VERCEL:
                return "{\"balance\":\"25.00\",\"total_used\":\"12.34\"}";
            case ProviderConfig.PROVIDER_OLLAMA:
                return "{\"included\":{\"balance_usd\":\"72.5\",\"allowance_usd\":\"100\","
                        + "\"period\":{\"from\":\"2026-12-01T00:00:00Z\","
                        + "\"until\":\"2027-01-01T00:00:00Z\"}},"
                        + "\"purchased\":{\"balance_usd\":\"25.0\"}}";
            case ProviderConfig.PROVIDER_KEDANG:
                return "{\"object\":\"coin_balance\",\"balance\":12.3456}";
            case ProviderConfig.PROVIDER_GITEE_AI:
                return "{\"total_amount\":50.0,\"used_amount\":12.5,\"balance\":37.5,"
                        + "\"details\":[{\"ident\":\"all\",\"amount\":50.0,\"balance\":37.5,"
                        + "\"name\":\"All-model pack\"}]}";
            case ProviderConfig.PROVIDER_302AI:
                return "{\"data\":{\"balance\":\"1.01\"}}";
            case ProviderConfig.PROVIDER_KIE:
                return "{\"code\":200,\"msg\":\"success\",\"data\":100.5}";
            case ProviderConfig.PROVIDER_SEGMIND:
                return "{\"credits\":25.0,\"free-credits\":0.0184921035}";
            case ProviderConfig.PROVIDER_COMPSHARE:
                return "{\"total_points\":1000,\"reserved_points\":150,\"available_points\":850}";
            case ProviderConfig.PROVIDER_RECRAFT:
                return "{\"id\":\"u-1\",\"email\":\"dev@example.com\",\"name\":\"Dev\",\"credits\":1000}";
            case ProviderConfig.PROVIDER_STABILITY:
                return "{\"credits\":0.6336833840314097}";
            case ProviderConfig.PROVIDER_AIMLAPI:
                return "{\"current_balance\":25.0,\"currency\":\"USD\"}";
            case ProviderConfig.PROVIDER_WAVESPEED:
                return "{\"code\":200,\"message\":\"success\",\"data\":{\"balance\":50.25}}";
            default:
                return null;
        }
    }
}
