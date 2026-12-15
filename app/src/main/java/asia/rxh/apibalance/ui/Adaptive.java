/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.view.View;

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

    /**
     * 大屏上把内容收进中间：窗口比 maxDp 宽时补左右内边距。
     * 只动容器，不动各页布局，避免每个界面各写一套限宽。
     */
    public static void applyContentWidth(Activity activity, final View container, final int maxDp) {
        if (activity == null || container == null) return;
        final float density = activity.getResources().getDisplayMetrics().density;
        container.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int width = right - left;
            int maxPx = Math.round(maxDp * density);
            int side = width > maxPx ? (width - maxPx) / 2 : 0;
            if (v.getPaddingLeft() == side && v.getPaddingRight() == side) return;
            v.setPadding(side, v.getPaddingTop(), side, v.getPaddingBottom());
        });
    }
}