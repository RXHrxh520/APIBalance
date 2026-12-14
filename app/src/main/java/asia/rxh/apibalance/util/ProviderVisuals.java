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
        switch (id) {
            case ProviderConfig.PROVIDER_DEEPSEEK: return R.drawable.ic_provider_deepseek;
            case ProviderConfig.PROVIDER_KIMI: return R.drawable.ic_provider_kimi;
            case ProviderConfig.PROVIDER_GLM: return R.drawable.ic_provider_glm;
            case ProviderConfig.PROVIDER_OPENAI: return R.drawable.ic_provider_openai;
            case ProviderConfig.PROVIDER_ANTHROPIC: return R.drawable.ic_provider_anthropic;
            case ProviderConfig.PROVIDER_VOLCENGINE: return R.drawable.ic_provider_volcengine;
            case ProviderConfig.PROVIDER_KIMI_CODE: return R.drawable.ic_provider_kimicode;
            case ProviderConfig.PROVIDER_GLM_CODE: return R.drawable.ic_provider_glmcode;
            case ProviderConfig.PROVIDER_CODEX: return R.drawable.ic_provider_codex;
            case ProviderConfig.PROVIDER_MODELSCOPE: return R.drawable.ic_provider_modelscope;
            case ProviderConfig.PROVIDER_SILICONFLOW: return R.drawable.ic_provider_siliconflow;
            case ProviderConfig.PROVIDER_OPENROUTER: return R.drawable.ic_provider_openrouter;
            case ProviderConfig.PROVIDER_STEPFUN: return R.drawable.ic_provider_stepfun;
            case ProviderConfig.PROVIDER_PPIO: return R.drawable.ic_provider_ppio;
            case ProviderConfig.PROVIDER_NOVITA: return R.drawable.ic_provider_novita;
            case ProviderConfig.PROVIDER_MIMO: return R.drawable.ic_provider_mimo;
            case ProviderConfig.PROVIDER_ZHIYUN: return R.drawable.ic_provider_zhiyun;
            case ProviderConfig.PROVIDER_WULIANG: return R.drawable.ic_provider_wuliang;
            case ProviderConfig.PROVIDER_ZAI: return R.drawable.ic_provider_zai;
            case ProviderConfig.PROVIDER_AIHUBMIX: return R.drawable.ic_provider_aihubmix;
            case ProviderConfig.PROVIDER_VERCEL: return R.drawable.ic_provider_vercel;
            case ProviderConfig.PROVIDER_OLLAMA: return R.drawable.ic_provider_ollama;
            default: return 0;
        }
    }

    static int color(int id) {
        switch (id) {
            case ProviderConfig.PROVIDER_DEEPSEEK: return 0xFF4D6BFE;
            case ProviderConfig.PROVIDER_KIMI: return 0xFF7C5CFF;
            case ProviderConfig.PROVIDER_GLM: return 0xFF3B82F6;
            case ProviderConfig.PROVIDER_OPENAI: return 0xFF10A37F;
            case ProviderConfig.PROVIDER_ANTHROPIC: return 0xFFD97757;
            case ProviderConfig.PROVIDER_VOLCENGINE: return 0xFF1664FF;
            case ProviderConfig.PROVIDER_KIMI_CODE: return 0xFF7C5CFF;
            case ProviderConfig.PROVIDER_GLM_CODE: return 0xFF3B82F6;
            case ProviderConfig.PROVIDER_CODEX: return 0xFF10A37F;
            case ProviderConfig.PROVIDER_MODELSCOPE: return 0xFF7B61FF;
            case ProviderConfig.PROVIDER_SILICONFLOW: return 0xFF6E29F6;
            case ProviderConfig.PROVIDER_OPENROUTER: return 0xFF6D4AFF;
            case ProviderConfig.PROVIDER_STEPFUN: return 0xFF1466FF;
            case ProviderConfig.PROVIDER_PPIO: return 0xFF1769FF;
            case ProviderConfig.PROVIDER_NOVITA: return 0xFF7C3AED;
            case ProviderConfig.PROVIDER_MIMO: return 0xFFFF6900;
            case ProviderConfig.PROVIDER_ZHIYUN: return 0xFF0066B3;
            case ProviderConfig.PROVIDER_WULIANG: return 0xFF7C3AED;
            case ProviderConfig.PROVIDER_ZAI: return 0xFF2B5CFF;
            case ProviderConfig.PROVIDER_AIHUBMIX: return 0xFF006FFB;
            case ProviderConfig.PROVIDER_VERCEL: return 0xFF111111;
            case ProviderConfig.PROVIDER_OLLAMA: return 0xFF111111;
            default: return 0xFF6B7280;
        }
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
                ProviderConfig.Provider p = ProviderConfig.get(id);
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
