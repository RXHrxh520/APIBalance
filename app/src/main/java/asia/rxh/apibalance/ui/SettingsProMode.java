/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.view.View;
import android.widget.Switch;


import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.debug.ProQuiz;

/**
 * 专业模式开关（从 SettingsFragment 里拆出来的）。
 * 关闭时把高级项（代理、网络、调试、依赖、Token 估算等）淡出并隐藏，
 * 开启前要先过 5 道 API 安全小测验。
 */
public final class SettingsProMode {

    private SettingsProMode() {
    }

    public static void bind(final SettingsFragment fragment, final View view) {
        if (fragment == null || view == null) return;
        final Activity act = fragment.getActivity();
        if (act == null) return;

        final View rowProMode = view.findViewById(R.id.row_pro_mode);
        final Switch swProMode = view.findViewById(R.id.sw_pro_mode);
        if (rowProMode == null || swProMode == null) return;
        final View btnProHelp = view.findViewById(R.id.btn_pro_help);

        final View[] proViews = {
                view.findViewById(R.id.btn_advanced_net), view.findViewById(R.id.btn_proxy),
                view.findViewById(R.id.btn_network), view.findViewById(R.id.btn_debug),
                view.findViewById(R.id.btn_deps), view.findViewById(R.id.btn_token_est),
                view.findViewById(R.id.row_no_screenshot), view.findViewById(R.id.row_no_notify),
                view.findViewById(R.id.row_auto_dark), view.findViewById(R.id.row_auto_lock)};

        final ProVisibility applyPro = (on, targets) -> applyProVisibility(fragment, view, targets, on);

        boolean proOn = AppPrefs.isProMode(act);
        swProMode.setChecked(proOn);
        applyPro.apply(proOn, proViews);
        rowProMode.setOnClickListener(v -> swProMode.setChecked(!swProMode.isChecked()));
        swProMode.setOnCheckedChangeListener((b, isChecked) -> {
            if (isChecked && !AppPrefs.isProMode(act)) {
                // 开启前先答题，答完才真正写入偏好
                swProMode.setChecked(false);
                ProQuiz.start(act, () -> {
                    AppPrefs.setProMode(act, true);
                    swProMode.setChecked(true);
                    applyPro.apply(true, proViews);
                });
                return;
            }
            AppPrefs.setProMode(act, isChecked);
            applyPro.apply(isChecked, proViews);
        });
        if (btnProHelp != null) {
            btnProHelp.setOnClickListener(v -> UiDialog.showConfirm(act,
                    act.getString(R.string.pro_mode_title), act.getString(R.string.pro_mode_help),
                    act.getString(R.string.j_016), null, null, null));
        }
    }

    private interface ProVisibility {
        void apply(boolean on, View[] targets);
    }

    private static void applyProVisibility(SettingsFragment fragment, View root,
                                           View[] proViews, boolean on) {
        // 显隐控制器还没装好时（首次绑定），直接设初态，避免刚进页面看到一次假动画。
        if (fragment.visibility() == null) {
            for (View pv : proViews) {
                if (pv == null) continue;
                pv.animate().cancel();
                pv.setAlpha(1f);
                pv.setVisibility(on ? View.VISIBLE : View.GONE);
            }
            return;
        }
        if (on) {
            // 先让统一控制器按当前分类/搜索算出哪些行该出现，再只对可见项做淡入。
            fragment.refreshVisibility(root);
            for (int i = 0; i < proViews.length; i++) {
                final View pv = proViews[i];
                if (pv == null || pv.getVisibility() != View.VISIBLE) continue;
                pv.animate().cancel();
                pv.setAlpha(0f);
                pv.animate().alpha(1f).setStartDelay(40L * i).setDuration(240).start();
            }
        } else {
            // 关闭时先淡出，动画结束再让控制器真正隐藏；提前刷新会把动画直接截断。
            for (int i = 0; i < proViews.length; i++) {
                final View pv = proViews[i];
                if (pv == null || pv.getVisibility() != View.VISIBLE) continue;
                pv.animate().cancel();
                pv.animate().alpha(0f).setDuration(150).withEndAction(() -> {
                    pv.setAlpha(1f);
                    fragment.refreshVisibility(root);
                }).start();
            }
        }
    }
}
