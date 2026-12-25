/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import android.app.Activity;

import asia.rxh.apibalance.R;
import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;

/**
 * 屏幕形态判断与内容限宽。
 * 只按「可用窗口」和系统特性判断，不猜品牌、不写机型名单：
 * 手表和电视走同一套代码，靠压缩留白与字号适配，不为它们单独开模块。
 */
public final class Adaptive {

    private Adaptive() {
    }

    /** 手表：系统声明了 watch 特性，或当前处于手表 UI 模式。 */
    public static boolean isWatch(Context c) {
        if (c == null) return false;
        if (c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_WATCH)) return true;
        UiModeManager um = (UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
        return um != null && um.getCurrentModeType() == Configuration.UI_MODE_TYPE_WATCH;
    }

    /** 电视：leanback 特性或电视 UI 模式。 */
    public static boolean isTv(Context c) {
        if (c == null) return false;
        if (c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK)) return true;
        UiModeManager um = (UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
        return um != null && um.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
    }

    /** 页面内容最大宽度：旧版固定 840dp 在 1920 宽平板上两侧留白过大，按窗口大小分档放宽。 */
    public static final int PAGE_MAX_DP = 1120;

    /**
     * 按当前窗口宽度（dp）算页面最大宽度。
     * 手机（&lt;600dp）不加限制；平板/横屏给 600–1120dp，并至少留 16dp 侧边距。
     */
    public static int pageMaxWidthDp(Context c) {
        if (c == null) return PAGE_MAX_DP;
        int screen = c.getResources().getConfiguration().screenWidthDp;
        if (screen < 600) return 0; // 0 = 手机布局本来就有 16dp 边距，不再额外收窄
        return Math.min(PAGE_MAX_DP, Math.max(320, screen - 32));
    }

    /**
     * 大屏上把内容收进中间：窗口比 maxDp 宽时补左右内边距。
     * 只动容器，不动各页布局，避免每个界面各写一套限宽。
     */
    public static void applyContentWidth(Activity activity, final View container, final int maxDp) {
        if (activity == null || container == null) return;
        final float density = activity.getResources().getDisplayMetrics().density;
        // 移除旧监听（同一容器再次应用时不会叠加）
        Object old = container.getTag(R.id.tag_page_width_listener);
        if (old instanceof View.OnLayoutChangeListener) {
            container.removeOnLayoutChangeListener((View.OnLayoutChangeListener) old);
        }
        final int[] pendingSide = {Integer.MIN_VALUE};
        View.OnLayoutChangeListener listener = (v, left, top, right, bottom,
                                                 oldLeft, oldTop, oldRight, oldBottom) -> {
            int width = right - left;
            if (width <= 0) return;
            int maxPx = maxDp <= 0 ? 0 : Math.round(maxDp * density);
            int side = maxPx > 0 && width > maxPx ? (width - maxPx) / 2 : 0;
            Object saved = v.getTag(R.id.tag_page_width_side);
            int oldSide = saved instanceof Integer ? (Integer) saved : 0;
            int currentL = v.getPaddingLeft();
            int currentR = v.getPaddingRight();
            // 只调整我们额外加出来的侧边距，保留状态栏/刘海/键盘等系统内边距
            int wantLeft = Math.max(0, currentL - oldSide) + side;
            int wantRight = Math.max(0, currentR - oldSide) + side;
            if (oldSide == side && currentL == wantLeft && currentR == wantRight) return;
            if (pendingSide[0] == side) return;
            pendingSide[0] = side;
            // 不能在 onLayoutChange 里直接 setPadding：首帧子 View 已按旧宽度排好，
            // 大屏上会出现标题被左侧 padding 裁掉、内容只露右边一截；post 到下一帧再改，
            // 让 Android 有机会带着新 padding 重新测量和布局所有子 View。
            v.post(() -> {
                pendingSide[0] = Integer.MIN_VALUE;
                int widthNow = v.getWidth();
                if (widthNow <= 0) return;
                int capPx = maxDp <= 0 ? 0 : Math.round(maxDp * density);
                int sideNow = capPx > 0 && widthNow > capPx ? (widthNow - capPx) / 2 : 0;
                Object applied = v.getTag(R.id.tag_page_width_side);
                int appliedSide = applied instanceof Integer ? (Integer) applied : 0;
                int curL = v.getPaddingLeft();
                int curR = v.getPaddingRight();
                int newL = Math.max(0, curL - appliedSide) + sideNow;
                int newR = Math.max(0, curR - appliedSide) + sideNow;
                if (appliedSide == sideNow && curL == newL && curR == newR) return;
                v.setTag(R.id.tag_page_width_side, sideNow);
                v.setPadding(newL, v.getPaddingTop(), newR, v.getPaddingBottom());
            });
        };
        container.setTag(R.id.tag_page_width_listener, listener);
        container.addOnLayoutChangeListener(listener);
    }

    /** 统一页面限宽入口：所有二级页、独立 Activity、新页面都走这一个策略。 */
    public static void applyPageWidth(Activity activity, View container) {
        if (activity == null || container == null) return;
        applyContentWidth(activity, container, pageMaxWidthDp(activity));
    }

    /** 给独立 Activity 的根布局套统一的居中限宽，避免只在主界面生效。 */
    public static void applyRootPageWidth(Activity activity) {
        if (activity == null) return;
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;
        applyPageWidth(activity, content.getChildAt(0));
    }

    /** 旧入口保留，内部仍走新的自适应策略（传入上限不超过新策略）。 */
    public static void applyRootContentWidth(Activity activity, int maxDp) {
        if (activity == null) return;
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;
        int adaptive = pageMaxWidthDp(activity);
        int cap = adaptive <= 0 ? maxDp : Math.min(maxDp, adaptive);
        applyContentWidth(activity, content.getChildAt(0), cap);
    }
}