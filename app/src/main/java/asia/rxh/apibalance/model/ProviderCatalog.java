package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 内置服务商的定义表：每家一行，只有地址、鉴权方式、币种和解析模式。
 *
 * <p>这张表原来就在 ProviderConfig 顶上，但 ProviderConfig 里还住着 22 家的解析代码，
 * 想确认「某家到底走哪个地址」要先跳过七八百行。定义归定义，解析归解析。</p>
 */
final class ProviderCatalog {

    private ProviderCatalog() {
    }

    private static final ProviderConfig.Provider[] BUILTIN = {
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_DEEPSEEK, "DeepSeek", new String[]{"sk-"},
                "https://api.deepseek.com/user/balance", ProviderConfig.AUTH_BEARER, "CNY", ProviderConfig.TYPE_BALANCE,
                null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_KIMI, "Kimi", new String[]{"sk-"},
                "https://api.moonshot.cn/v1/users/me/balance", ProviderConfig.AUTH_BEARER, "CNY", ProviderConfig.TYPE_BALANCE,
                null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_GLM, "智谱GLM", new String[]{},
                "https://open.bigmodel.cn/api/biz/account/query-customer-account-report",
                ProviderConfig.AUTH_GLM, "CNY", ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_OPENAI, "OpenAI", new String[]{"sk-"},
                "https://api.openai.com/v1/organization/costs", ProviderConfig.AUTH_BEARER, "USD", ProviderConfig.TYPE_COST,
                null, "@cost30"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_ANTHROPIC, "Anthropic", new String[]{"sk-ant-"},
                "https://api.anthropic.com/v1/organizations/cost_report", ProviderConfig.AUTH_X_API_KEY, "USD",
                ProviderConfig.TYPE_COST, null, "@costmonth"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_VOLCENGINE, "火山方舟", new String[]{},
                ProviderConfig.VOLC_BILLING_URL, ProviderConfig.AUTH_VOLC, "CNY", ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_KIMI_CODE, "Kimi Code", new String[]{},
                "https://api.kimi.com/coding/v1/usages", ProviderConfig.AUTH_BEARER, "QUOTA", ProviderConfig.TYPE_QUOTA,
                null, "@quota"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_GLM_CODE, "GLM Coding", new String[]{},
                "https://open.bigmodel.cn/api/monitor/usage/quota/limit", ProviderConfig.AUTH_GLM, "QUOTA",
                ProviderConfig.TYPE_QUOTA, null, "@quota"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_CODEX, "Codex", new String[]{},
                "https://chatgpt.com/backend-api/wham/usage", ProviderConfig.AUTH_CODEX, "QUOTA", ProviderConfig.TYPE_QUOTA,
                null, "@quota"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_MODELSCOPE, "魔搭 ModelScope", new String[]{"ms-"},
                "https://modelscope.cn/openapi/v1/magicubes/balance", ProviderConfig.AUTH_BEARER, "魔粒",
                ProviderConfig.TYPE_CREDIT, null, "@credit"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_SILICONFLOW, "硅基流动", new String[]{"sk-"},
                "https://api.siliconflow.cn/v1/user/info", ProviderConfig.AUTH_BEARER, "CNY",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_OPENROUTER, "OpenRouter", new String[]{"sk-or-"},
                "https://openrouter.ai/api/v1/credits", ProviderConfig.AUTH_BEARER, "USD",
                ProviderConfig.TYPE_BALANCE, null, "@credits"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_STEPFUN, "阶跃星辰", new String[]{"sk-"},
                "https://api.stepfun.com/v1/accounts", ProviderConfig.AUTH_BEARER, "CNY",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_PPIO, "PPIO 派欧云", new String[]{},
                "https://api.ppio.com/openapi/v1/billing/balance/detail", ProviderConfig.AUTH_BEARER, "CNY",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_NOVITA, "Novita AI", new String[]{},
                "https://api.novita.ai/openapi/v1/billing/balance/detail", ProviderConfig.AUTH_BEARER, "USD",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_MIMO, "小米 MiMo", new String[]{"sk-"},
                "https://api.xiaomimimo.com/v1/platform/balance", ProviderConfig.AUTH_BEARER, "CNY",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_ZHIYUN, "智云河南", new String[]{"sk-"},
                "https://ai.ha.189.cn/api/v1/account/balance", ProviderConfig.AUTH_BEARER, "CNY",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_WULIANG, "无量AI", new String[]{},
                "https://open.dieyuyun.com/v1/balance", ProviderConfig.AUTH_BEARER, "CNY",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_ZAI, "Z.ai", new String[]{},
                "https://api.z.ai/api/biz/account/query-customer-account-report",
                ProviderConfig.AUTH_GLM, "USD", ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_AIHUBMIX, "AiHubMix", new String[]{"sk-"},
                "https://aihubmix.com/dashboard/billing/remain", ProviderConfig.AUTH_BEARER, "USD",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_VERCEL, "Vercel AI Gateway", new String[]{},
                "https://ai-gateway.vercel.sh/v1/credits", ProviderConfig.AUTH_BEARER, "USD",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_OLLAMA, "Ollama Cloud", new String[]{},
                "https://ollama.com/api/balance", ProviderConfig.AUTH_BEARER, "USD",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_KEDANG, "可当AI", new String[]{"sk-"},
                "https://ai.kedang.net/dashboard/billing/coin_balance", ProviderConfig.AUTH_BEARER, "金币",
                ProviderConfig.TYPE_CREDIT, null, "@coin"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_GITEE_AI, "模力方舟", new String[]{},
                "https://ai.gitee.com/v1/tokens/packages/balance", ProviderConfig.AUTH_BEARER, "CNY",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_302AI, "302.AI", new String[]{},
                "https://api.302.ai/dashboard/balance", ProviderConfig.AUTH_BEARER, "USD",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_KIE, "Kie.ai", new String[]{},
                "https://api.kie.ai/api/v1/chat/credit", ProviderConfig.AUTH_BEARER, "积分",
                ProviderConfig.TYPE_CREDIT, null, "@points"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_SEGMIND, "Segmind", new String[]{"SG_"},
                "https://api.segmind.com/v1/get-user-credits", ProviderConfig.AUTH_X_API_KEY, "Credits",
                ProviderConfig.TYPE_CREDIT, null, "@credits"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_COMPSHARE, "优云智算", new String[]{"sk-ml-"},
                "https://cp.compshare.cn/minimax/v2/query/point_usage_summary", ProviderConfig.AUTH_BEARER, "积分",
                ProviderConfig.TYPE_CREDIT, null, "@points"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_RECRAFT, "Recraft", new String[]{},
                "https://external.api.recraft.ai/v1/users/me", ProviderConfig.AUTH_BEARER, "API 额度",
                ProviderConfig.TYPE_CREDIT, null, "@apiunits"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_STABILITY, "Stability AI", new String[]{},
                "https://api.stability.ai/v1/user/balance", ProviderConfig.AUTH_BEARER, "Credits",
                ProviderConfig.TYPE_CREDIT, null, "@credits"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_AIMLAPI, "AI/ML API", new String[]{},
                "https://api.aimlapi.com/v2/billing", ProviderConfig.AUTH_BEARER, "USD",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
        new ProviderConfig.Provider(ProviderConfig.PROVIDER_WAVESPEED, "WaveSpeedAI", new String[]{},
                "https://api.wavespeed.ai/api/v3/balance", ProviderConfig.AUTH_BEARER, "USD",
                ProviderConfig.TYPE_BALANCE, null, "@balance"),
    };

    /** 内置表（不含自定义服务商）。顺序必须按 id 升序，调用方依赖这一点做二分/遍历。 */
    static ProviderConfig.Provider[] builtin() {
        ProviderConfig.Provider[] copy = new ProviderConfig.Provider[BUILTIN.length];
        System.arraycopy(BUILTIN, 0, copy, 0, BUILTIN.length);
        return copy;
    }
}
