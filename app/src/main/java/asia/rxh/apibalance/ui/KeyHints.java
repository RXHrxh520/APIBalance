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
        int res = switch (pid) {
            case ProviderConfig.PROVIDER_VOLCENGINE -> R.string.key_hint_volc;
            case ProviderConfig.PROVIDER_CODEX -> R.string.key_hint_codex;
            case ProviderConfig.PROVIDER_KIMI_CODE -> R.string.key_hint_kimi_code;
            case ProviderConfig.PROVIDER_GLM_CODE -> R.string.key_hint_glm_code;
            case ProviderConfig.PROVIDER_ANTHROPIC -> R.string.key_hint_anthropic;
            case ProviderConfig.PROVIDER_MODELSCOPE -> R.string.key_hint_modelscope;
            case ProviderConfig.PROVIDER_SILICONFLOW -> R.string.key_hint_siliconflow;
            case ProviderConfig.PROVIDER_OPENROUTER -> R.string.key_hint_openrouter;
            case ProviderConfig.PROVIDER_STEPFUN -> R.string.key_hint_stepfun;
            case ProviderConfig.PROVIDER_PPIO -> R.string.key_hint_ppio;
            case ProviderConfig.PROVIDER_NOVITA -> R.string.key_hint_novita;
            case ProviderConfig.PROVIDER_MIMO -> R.string.key_hint_mimo;
            case ProviderConfig.PROVIDER_ZHIYUN -> R.string.key_hint_zhiyun;
            case ProviderConfig.PROVIDER_WULIANG -> R.string.key_hint_wuliang;
            case ProviderConfig.PROVIDER_ZAI -> R.string.key_hint_zai;
            case ProviderConfig.PROVIDER_AIHUBMIX -> R.string.key_hint_aihubmix;
            case ProviderConfig.PROVIDER_VERCEL -> R.string.key_hint_vercel;
            case ProviderConfig.PROVIDER_OLLAMA -> R.string.key_hint_ollama;
            case ProviderConfig.PROVIDER_KEDANG -> R.string.key_hint_kedang;
            case ProviderConfig.PROVIDER_GITEE_AI -> R.string.key_hint_gitee_ai;
            case ProviderConfig.PROVIDER_302AI -> R.string.key_hint_302ai;
            case ProviderConfig.PROVIDER_KIE -> R.string.key_hint_kie;
            case ProviderConfig.PROVIDER_SEGMIND -> R.string.key_hint_segmind;
            case ProviderConfig.PROVIDER_COMPSHARE -> R.string.key_hint_compshare;
            case ProviderConfig.PROVIDER_RECRAFT -> R.string.key_hint_recraft;
            case ProviderConfig.PROVIDER_STABILITY -> R.string.key_hint_stability;
            case ProviderConfig.PROVIDER_AIMLAPI -> R.string.key_hint_aimlapi;
            case ProviderConfig.PROVIDER_WAVESPEED -> R.string.key_hint_wavespeed;
            default -> R.string.key_hint_default;
        };
        return c.getString(res);
    }
}
