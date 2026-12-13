package asia.rxh.apibalance.util;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ScrollView;

public final class SettingsMotion {

    private SettingsMotion() {
    }

    /** 整页入场：淡入 + 上滑。多个页面共用一套参数，避免各写一份。 */
    public static void enterPage(View root) {
        if (root == null || root.getContext() == null) return;
        root.setAlpha(0f);
        root.setTranslationY(dp(root, 24));
        root.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(420)
                .setInterpolator(android.view.animation.AnimationUtils.loadInterpolator(
                        root.getContext(), android.R.interpolator.decelerate_cubic))
                .start();
    }

    public static void enter(View root, String group) {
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
