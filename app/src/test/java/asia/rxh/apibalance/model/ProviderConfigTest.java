package asia.rxh.apibalance.model;

import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.OneApiBilling;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 服务商表与 Key 校验的回归测试。
 * 覆盖 ProviderConfig 注释里提到的“ID 与数组下标错位”问题；Key 只拦空值，火山方舟保留 AK|SK 结构校验。
 */
public class ProviderConfigTest {

    @Test
    public void blankKeyIsRejected() {
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, null));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, ""));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, "   "));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_STEPFUN, ""));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_STEPFUN, "   "));
    }

    @Test
    public void nonEmptyKeysAreAcceptedWithoutPrefixChecks() {
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, "sk-123456"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, "123456"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_MODELSCOPE, "sk-abc"));
    }

    @Test
    public void volcengineRequiresAkAndSkPair() {
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_VOLCENGINE, "AK|SK"));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_VOLCENGINE, "AK"));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_VOLCENGINE, "AK|"));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_VOLCENGINE, "|SK"));
    }

    @Test
    public void quotaProviderAcceptsAnyNonEmptyKey() {
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_KIMI_CODE, "anything"));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_KIMI_CODE, " "));
    }

    @Test
    public void modelscopeAcceptsAnyNonEmptyKey() {
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_MODELSCOPE, "ms-abc"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_MODELSCOPE, "sk-abc"));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_MODELSCOPE, " "));
    }

    @Test
    public void stepFunAcceptsKeyWithoutSkPrefix() {
        // 回归 #24：阶跃星辰按量 Key 可能没有 sk- 前缀，不能本地误杀。
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_STEPFUN, "0123456789abcdef"));
    }

    @Test
    public void newProviderKeysAreAccepted() {
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_SILICONFLOW, "sk-sf"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_OPENROUTER, "sk-or-v1-test"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_STEPFUN, "sk-step"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_PPIO, "ppio-key"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_NOVITA, "sk_novita"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_MIMO, "sk-mimo"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_ZHIYUN, "sk-zhiyun"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_WULIANG, "any-key"));
    }

    @Test
    public void oneApiUsageUrlIsDerivedFromSubscription() {
        assertTrue(OneApiBilling.usageUrl("https://api.example.com/v1/dashboard/billing/subscription")
                .startsWith("https://api.example.com/v1/dashboard/billing/usage?start_date="));
    }

    @Test
    public void providerIdsAreAlignedWithList() {
        // 回归：PROVIDER_CUSTOM 不在数组里，直接拿 ID 当下标会让火山方舟取到 Kimi Code 的配置。
        assertEquals(32, ProviderConfig.list().length);
        assertEquals("Codex", ProviderConfig.get(ProviderConfig.PROVIDER_CODEX).name);
        assertEquals("火山方舟", ProviderConfig.get(ProviderConfig.PROVIDER_VOLCENGINE).name);
        assertEquals("魔搭 ModelScope", ProviderConfig.get(ProviderConfig.PROVIDER_MODELSCOPE).name);
        assertEquals("硅基流动", ProviderConfig.get(ProviderConfig.PROVIDER_SILICONFLOW).name);
        assertEquals("OpenRouter", ProviderConfig.get(ProviderConfig.PROVIDER_OPENROUTER).name);
        assertEquals("阶跃星辰", ProviderConfig.get(ProviderConfig.PROVIDER_STEPFUN).name);
        assertEquals("PPIO 派欧云", ProviderConfig.get(ProviderConfig.PROVIDER_PPIO).name);
        assertEquals("Novita AI", ProviderConfig.get(ProviderConfig.PROVIDER_NOVITA).name);
        assertEquals("小米 MiMo", ProviderConfig.get(ProviderConfig.PROVIDER_MIMO).name);
        assertEquals("https://api.xiaomimimo.com/v1/platform/balance",
                ProviderConfig.get(ProviderConfig.PROVIDER_MIMO).balanceUrl);
        assertEquals("智云河南", ProviderConfig.get(ProviderConfig.PROVIDER_ZHIYUN).name);
        assertEquals("https://ai.ha.189.cn/api/v1/account/balance",
                ProviderConfig.get(ProviderConfig.PROVIDER_ZHIYUN).balanceUrl);
        assertEquals("无量AI", ProviderConfig.get(ProviderConfig.PROVIDER_WULIANG).name);
        assertEquals("https://open.dieyuyun.com/v1/balance",
                ProviderConfig.get(ProviderConfig.PROVIDER_WULIANG).balanceUrl);
        assertEquals("Z.ai", ProviderConfig.get(ProviderConfig.PROVIDER_ZAI).name);
        assertEquals("https://api.z.ai/api/biz/account/query-customer-account-report",
                ProviderConfig.get(ProviderConfig.PROVIDER_ZAI).balanceUrl);
        assertEquals("USD", ProviderConfig.get(ProviderConfig.PROVIDER_ZAI).defaultCurrency);
        assertEquals("AiHubMix", ProviderConfig.get(ProviderConfig.PROVIDER_AIHUBMIX).name);
        assertEquals("https://aihubmix.com/api/user/self",
                ProviderConfig.get(ProviderConfig.PROVIDER_AIHUBMIX).balanceUrl);
        assertEquals(ProviderConfig.AUTH_RAW,
                ProviderConfig.get(ProviderConfig.PROVIDER_AIHUBMIX).authType);
        assertEquals("Vercel AI Gateway", ProviderConfig.get(ProviderConfig.PROVIDER_VERCEL).name);
        assertEquals("https://ai-gateway.vercel.sh/v1/credits",
                ProviderConfig.get(ProviderConfig.PROVIDER_VERCEL).balanceUrl);
        assertEquals("Ollama Cloud", ProviderConfig.get(ProviderConfig.PROVIDER_OLLAMA).name);
        assertEquals("https://ollama.com/api/balance",
                ProviderConfig.get(ProviderConfig.PROVIDER_OLLAMA).balanceUrl);
        // 新增服务商都必须是余额型，不能落到成本或配额通道上。
        assertEquals(ProviderConfig.TYPE_BALANCE,
                ProviderConfig.get(ProviderConfig.PROVIDER_OLLAMA).type);
        assertEquals(ProviderConfig.TYPE_BALANCE,
                ProviderConfig.get(ProviderConfig.PROVIDER_AIHUBMIX).type);
        assertEquals("可当AI", ProviderConfig.get(ProviderConfig.PROVIDER_KEDANG).name);
        assertEquals("https://ai.kedang.net/dashboard/billing/coin_balance",
                ProviderConfig.get(ProviderConfig.PROVIDER_KEDANG).balanceUrl);
        assertEquals(ProviderConfig.TYPE_CREDIT,
                ProviderConfig.get(ProviderConfig.PROVIDER_KEDANG).type);
        assertEquals("模力方舟", ProviderConfig.get(ProviderConfig.PROVIDER_GITEE_AI).name);
        assertEquals("https://ai.gitee.com/v1/tokens/packages/balance",
                ProviderConfig.get(ProviderConfig.PROVIDER_GITEE_AI).balanceUrl);
        assertEquals(ProviderConfig.TYPE_BALANCE,
                ProviderConfig.get(ProviderConfig.PROVIDER_GITEE_AI).type);
        assertEquals("302.AI", ProviderConfig.get(ProviderConfig.PROVIDER_302AI).name);
        assertEquals("https://api.302.ai/dashboard/balance",
                ProviderConfig.get(ProviderConfig.PROVIDER_302AI).balanceUrl);
        assertEquals(ProviderConfig.TYPE_BALANCE,
                ProviderConfig.get(ProviderConfig.PROVIDER_302AI).type);
        assertEquals("Kie.ai", ProviderConfig.get(ProviderConfig.PROVIDER_KIE).name);
        assertEquals("https://api.kie.ai/api/v1/chat/credit",
                ProviderConfig.get(ProviderConfig.PROVIDER_KIE).balanceUrl);
        assertEquals(ProviderConfig.TYPE_CREDIT,
                ProviderConfig.get(ProviderConfig.PROVIDER_KIE).type);
        assertEquals("Segmind", ProviderConfig.get(ProviderConfig.PROVIDER_SEGMIND).name);
        assertEquals("https://api.segmind.com/v1/get-user-credits",
                ProviderConfig.get(ProviderConfig.PROVIDER_SEGMIND).balanceUrl);
        assertEquals(ProviderConfig.AUTH_X_API_KEY,
                ProviderConfig.get(ProviderConfig.PROVIDER_SEGMIND).authType);
        assertEquals("优云智算", ProviderConfig.get(ProviderConfig.PROVIDER_COMPSHARE).name);
        assertEquals("https://cp.compshare.cn/minimax/v2/query/point_usage_summary",
                ProviderConfig.get(ProviderConfig.PROVIDER_COMPSHARE).balanceUrl);
        assertEquals("Recraft", ProviderConfig.get(ProviderConfig.PROVIDER_RECRAFT).name);
        assertEquals("https://external.api.recraft.ai/v1/users/me",
                ProviderConfig.get(ProviderConfig.PROVIDER_RECRAFT).balanceUrl);
        assertEquals("Stability AI", ProviderConfig.get(ProviderConfig.PROVIDER_STABILITY).name);
        assertEquals("https://api.stability.ai/v1/user/balance",
                ProviderConfig.get(ProviderConfig.PROVIDER_STABILITY).balanceUrl);
        assertEquals("AI/ML API", ProviderConfig.get(ProviderConfig.PROVIDER_AIMLAPI).name);
        assertEquals("https://api.aimlapi.com/v2/billing",
                ProviderConfig.get(ProviderConfig.PROVIDER_AIMLAPI).balanceUrl);
        assertEquals("WaveSpeedAI", ProviderConfig.get(ProviderConfig.PROVIDER_WAVESPEED).name);
        assertEquals("https://api.wavespeed.ai/api/v3/balance",
                ProviderConfig.get(ProviderConfig.PROVIDER_WAVESPEED).balanceUrl);
        assertEquals(ProviderConfig.TYPE_BALANCE,
                ProviderConfig.get(ProviderConfig.PROVIDER_WAVESPEED).type);
        assertEquals(ProviderConfig.PROVIDER_WAVESPEED, ProviderConfig.PROVIDER_MAX);
    }
}
