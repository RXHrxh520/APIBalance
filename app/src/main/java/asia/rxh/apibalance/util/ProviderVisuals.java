package asia.rxh.apibalance.util;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.ProviderConfig;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 服务商图标与品牌色的唯一映射，登录、引导、服务商中心共用，避免三处各写一份。 */
public final class ProviderVisuals {

    private ProviderVisuals() {
    }

    static int icon(int id) {
        return switch (id) {
            case ProviderConfig.PROVIDER_DEEPSEEK -> R.drawable.ic_provider_deepseek;
            case ProviderConfig.PROVIDER_KIMI -> R.drawable.ic_provider_kimi;
            case ProviderConfig.PROVIDER_GLM -> R.drawable.ic_provider_glm;
            case ProviderConfig.PROVIDER_OPENAI -> R.drawable.ic_provider_openai;
            case ProviderConfig.PROVIDER_ANTHROPIC -> R.drawable.ic_provider_anthropic;
            case ProviderConfig.PROVIDER_VOLCENGINE -> R.drawable.ic_provider_volcengine;
            case ProviderConfig.PROVIDER_KIMI_CODE -> R.drawable.ic_provider_kimicode;
            case ProviderConfig.PROVIDER_GLM_CODE -> R.drawable.ic_provider_glmcode;
            case ProviderConfig.PROVIDER_CODEX -> R.drawable.ic_provider_codex;
            case ProviderConfig.PROVIDER_MODELSCOPE -> R.drawable.ic_provider_modelscope;
            case ProviderConfig.PROVIDER_SILICONFLOW -> R.drawable.ic_provider_siliconflow;
            case ProviderConfig.PROVIDER_OPENROUTER -> R.drawable.ic_provider_openrouter;
            case ProviderConfig.PROVIDER_STEPFUN -> R.drawable.ic_provider_stepfun;
            case ProviderConfig.PROVIDER_PPIO -> R.drawable.ic_provider_ppio;
            case ProviderConfig.PROVIDER_NOVITA -> R.drawable.ic_provider_novita;
            case ProviderConfig.PROVIDER_MIMO -> R.drawable.ic_provider_mimo;
            case ProviderConfig.PROVIDER_ZHIYUN -> R.drawable.ic_provider_zhiyun;
            case ProviderConfig.PROVIDER_WULIANG -> R.drawable.ic_provider_wuliang;
            case ProviderConfig.PROVIDER_ZAI -> R.drawable.ic_provider_zai;
            case ProviderConfig.PROVIDER_AIHUBMIX -> R.drawable.ic_provider_aihubmix;
            case ProviderConfig.PROVIDER_VERCEL -> R.drawable.ic_provider_vercel;
            case ProviderConfig.PROVIDER_OLLAMA -> R.drawable.ic_provider_ollama;
            case ProviderConfig.PROVIDER_KEDANG -> R.drawable.ic_provider_kedang;
            case ProviderConfig.PROVIDER_GITEE_AI -> R.drawable.ic_provider_giteeai;
            case ProviderConfig.PROVIDER_302AI -> R.drawable.ic_provider_302ai;
            case ProviderConfig.PROVIDER_KIE -> R.drawable.ic_provider_kie;
            case ProviderConfig.PROVIDER_SEGMIND -> R.drawable.ic_provider_segmind;
            case ProviderConfig.PROVIDER_COMPSHARE -> R.drawable.ic_provider_compshare;
            case ProviderConfig.PROVIDER_RECRAFT -> R.drawable.ic_provider_recraft;
            case ProviderConfig.PROVIDER_STABILITY -> R.drawable.ic_provider_stability;
            case ProviderConfig.PROVIDER_AIMLAPI -> R.drawable.ic_provider_aimlapi;
            case ProviderConfig.PROVIDER_WAVESPEED -> R.drawable.ic_provider_wavespeed;
            default -> 0;
        };
    }

    static int color(int id) {
        return switch (id) {
            case ProviderConfig.PROVIDER_DEEPSEEK -> 0xFF4D6BFE;
            case ProviderConfig.PROVIDER_KIMI -> 0xFF7C5CFF;
            case ProviderConfig.PROVIDER_GLM -> 0xFF3B82F6;
            case ProviderConfig.PROVIDER_OPENAI -> 0xFF10A37F;
            case ProviderConfig.PROVIDER_ANTHROPIC -> 0xFFD97757;
            case ProviderConfig.PROVIDER_VOLCENGINE -> 0xFF1664FF;
            case ProviderConfig.PROVIDER_KIMI_CODE -> 0xFF7C5CFF;
            case ProviderConfig.PROVIDER_GLM_CODE -> 0xFF3B82F6;
            case ProviderConfig.PROVIDER_CODEX -> 0xFF10A37F;
            case ProviderConfig.PROVIDER_MODELSCOPE -> 0xFF7B61FF;
            case ProviderConfig.PROVIDER_SILICONFLOW -> 0xFF6E29F6;
            case ProviderConfig.PROVIDER_OPENROUTER -> 0xFF6D4AFF;
            case ProviderConfig.PROVIDER_STEPFUN -> 0xFF1466FF;
            case ProviderConfig.PROVIDER_PPIO -> 0xFF1769FF;
            case ProviderConfig.PROVIDER_NOVITA -> 0xFF7C3AED;
            case ProviderConfig.PROVIDER_MIMO -> 0xFFFF6900;
            case ProviderConfig.PROVIDER_ZHIYUN -> 0xFF0066B3;
            case ProviderConfig.PROVIDER_WULIANG -> 0xFF7C3AED;
            case ProviderConfig.PROVIDER_ZAI -> 0xFF2B5CFF;
            case ProviderConfig.PROVIDER_AIHUBMIX -> 0xFF006FFB;
            case ProviderConfig.PROVIDER_VERCEL -> 0xFF111111;
            case ProviderConfig.PROVIDER_OLLAMA -> 0xFF111111;
            case ProviderConfig.PROVIDER_KEDANG -> 0xFF2379FB;
            case ProviderConfig.PROVIDER_GITEE_AI -> 0xFFC71D23;
            case ProviderConfig.PROVIDER_302AI -> 0xFF6D4AFF;
            case ProviderConfig.PROVIDER_KIE -> 0xFF1D8BFF;
            case ProviderConfig.PROVIDER_SEGMIND -> 0xFFC04CFD;
            case ProviderConfig.PROVIDER_COMPSHARE -> 0xFF4F5BFF;
            case ProviderConfig.PROVIDER_RECRAFT -> 0xFF111111;
            case ProviderConfig.PROVIDER_STABILITY -> 0xFF8B5CF6;
            case ProviderConfig.PROVIDER_AIMLAPI -> 0xFF111827;
            case ProviderConfig.PROVIDER_WAVESPEED -> 0xFF2F7DF6;
            default -> 0xFF6B7280;
        };
    }

    public static ViewFactory badge(Context c, int id, int sizeDp) {
        return new ViewFactory(c, id, sizeDp);
    }

    /** 方形品牌徽章：有真实图标就显示图标，没有则退回首字，始终不空白。 */
    static final class ViewFactory extends LinearLayout {
        ViewFactory(Context c, int id, int sizeDp) {
            super(c);
            setGravity(Gravity.CENTER);
            int size = (int) (sizeDp * c.getResources().getDisplayMetrics().density);
            setLayoutParams(new LinearLayout.LayoutParams(size, size));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(color(id));
            bg.setCornerRadius(size * 0.30f);
            setBackground(bg);
            // 品牌徽章是固定品牌色，不能被主题刷色器改成当前强调色。
            setTag(R.id.tag_theme_skip, Boolean.TRUE);
            int res = icon(id);
            if (res != 0) {
                ImageView iv = new ImageView(c);
                iv.setImageResource(res);
                iv.setColorFilter(Color.WHITE);
                iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                iv.setPadding(size / 7, size / 7, size / 7, size / 7);
                addView(iv, new LinearLayout.LayoutParams(
                        LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            } else {
                ProviderConfig.Provider p = ProviderConfig.get(c, id);
                TextView tv = new TextView(c);
                tv.setText(p.name.length() > 0 ? p.name.substring(0, 1) : "?");
                tv.setTextColor(Color.WHITE);
                tv.setTextSize(15);
                tv.setTypeface(null, android.graphics.Typeface.BOLD);
                addView(tv);
            }
        }
    }
}
