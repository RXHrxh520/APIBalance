package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ScrollView;

/**
 * 设置页入场动画。
 *
 * 从 SettingsFragment 抽出来，避免每个按钮各自 setAlpha/translationY 造成
 * 「有的已经显示、有的过一会儿才弹出来」的错位。所有行共用一条时间线。
 */
final class SettingsMotion {

    private SettingsMotion() {
    }

    static void enter(View root, String group) {
        if (root == null) return;
        boolean stagger = group != null && root.getContext() != null
                && AppPrefs.isSettingsStagger(root.getContext());
        if (!stagger) {
            root.setAlpha(0f);
            root.setTranslationY(dp(root, 10));
            root.animate().alpha(1f).translationY(0f).setDuration(260)
                    .setInterpolator(new DecelerateInterpolator()).start();
            return;
        }

        ViewGroup content = findScrollContent(root);
        if (content == null) return;
        int visibleIndex = 0;
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            child.setAlpha(0f);
            child.setTranslationY(dp(root, 14));
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(Math.min(visibleIndex * 26L, 260L))
                    .setDuration(220)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
            visibleIndex++;
        }
    }

    private static ViewGroup findScrollContent(View root) {
        if (root instanceof ScrollView) {
            View child = ((ScrollView) root).getChildAt(0);
            return child instanceof ViewGroup ? (ViewGroup) child : null;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                ViewGroup found = findScrollContent(vg.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static float dp(View v, float value) {
        return value * v.getResources().getDisplayMetrics().density;
    }
}
