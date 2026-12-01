package asia.rxh.apibalance;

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
 * 覆盖 ProviderConfig 注释里提到的“ID 与数组下标错位”问题，以及各家 Key 前缀规则。
 */
public class ProviderConfigTest {

    @Test
    public void blankKeyIsRejected() {
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, null));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, ""));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, "   "));
    }

    @Test
    public void deepSeekRequiresSkPrefix() {
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, "sk-123456"));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_DEEPSEEK, "123456"));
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
    public void modelscopeAcceptsMsToken() {
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_MODELSCOPE, "ms-abc"));
        assertFalse(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_MODELSCOPE, "sk-abc"));
    }

    @Test
    public void newProviderKeysAreAccepted() {
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_SILICONFLOW, "sk-sf"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_OPENROUTER, "sk-or-v1-test"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_STEPFUN, "sk-step"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_PPIO, "ppio-key"));
        assertTrue(ProviderConfig.isValidKey(ProviderConfig.PROVIDER_NOVITA, "sk_novita"));
    }

    @Test
    public void oneApiUsageUrlIsDerivedFromSubscription() {
        assertTrue(OneApiBilling.usageUrl("https://api.example.com/v1/dashboard/billing/subscription")
                .startsWith("https://api.example.com/v1/dashboard/billing/usage?start_date="));
    }

    @Test
    public void providerIdsAreAlignedWithList() {
        // 回归：PROVIDER_CUSTOM 不在数组里，直接拿 ID 当下标会让火山方舟取到 Kimi Code 的配置。
        assertEquals(15, ProviderConfig.list().length);
        assertEquals("Codex", ProviderConfig.get(ProviderConfig.PROVIDER_CODEX).name);
        assertEquals("火山方舟", ProviderConfig.get(ProviderConfig.PROVIDER_VOLCENGINE).name);
        assertEquals("魔搭 ModelScope", ProviderConfig.get(ProviderConfig.PROVIDER_MODELSCOPE).name);
        assertEquals("硅基流动", ProviderConfig.get(ProviderConfig.PROVIDER_SILICONFLOW).name);
        assertEquals("OpenRouter", ProviderConfig.get(ProviderConfig.PROVIDER_OPENROUTER).name);
        assertEquals("阶跃星辰", ProviderConfig.get(ProviderConfig.PROVIDER_STEPFUN).name);
        assertEquals("PPIO 派欧云", ProviderConfig.get(ProviderConfig.PROVIDER_PPIO).name);
        assertEquals("Novita AI", ProviderConfig.get(ProviderConfig.PROVIDER_NOVITA).name);
    }
}
