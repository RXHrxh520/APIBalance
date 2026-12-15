package asia.rxh.apibalance.ui;

import android.content.Context;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.ProviderConfig;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 每家服务商 Key 输入框的提示语。
 * 引导页、设置页换 Key、账户新增三处都要用，所以单独一份，免得各自漏掉新加的服务商。
 */
public final class KeyHints {

    private KeyHints() {
    }

    public static String forProvider(Context c, int pid) {
        switch (pid) {
            case ProviderConfig.PROVIDER_VOLCENGINE: return c.getString(R.string.key_hint_volc);
            case ProviderConfig.PROVIDER_CODEX: return c.getString(R.string.key_hint_codex);
            case ProviderConfig.PROVIDER_KIMI_CODE: return c.getString(R.string.key_hint_kimi_code);
            case ProviderConfig.PROVIDER_GLM_CODE: return c.getString(R.string.key_hint_glm_code);
            case ProviderConfig.PROVIDER_MODELSCOPE: return c.getString(R.string.key_hint_modelscope);
            case ProviderConfig.PROVIDER_SILICONFLOW: return c.getString(R.string.key_hint_siliconflow);
            case ProviderConfig.PROVIDER_OPENROUTER: return c.getString(R.string.key_hint_openrouter);
            case ProviderConfig.PROVIDER_STEPFUN: return c.getString(R.string.key_hint_stepfun);
            case ProviderConfig.PROVIDER_PPIO: return c.getString(R.string.key_hint_ppio);
            case ProviderConfig.PROVIDER_NOVITA: return c.getString(R.string.key_hint_novita);
            case ProviderConfig.PROVIDER_MIMO: return c.getString(R.string.key_hint_mimo);
            case ProviderConfig.PROVIDER_ZHIYUN: return c.getString(R.string.key_hint_zhiyun);
            case ProviderConfig.PROVIDER_WULIANG: return c.getString(R.string.key_hint_wuliang);
            case ProviderConfig.PROVIDER_ZAI: return c.getString(R.string.key_hint_zai);
            case ProviderConfig.PROVIDER_AIHUBMIX: return c.getString(R.string.key_hint_aihubmix);
            case ProviderConfig.PROVIDER_VERCEL: return c.getString(R.string.key_hint_vercel);
            case ProviderConfig.PROVIDER_OLLAMA: return c.getString(R.string.key_hint_ollama);
            default: return c.getString(R.string.key_hint_default);
        }
    }
}