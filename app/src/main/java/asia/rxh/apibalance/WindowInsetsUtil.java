package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.os.Build;
import android.view.View;
import android.view.WindowInsets;

/** 给弹窗根视图补系统栏内边距，避免底部内容被导航栏/手势条盖住。 */
public final class WindowInsetsUtil {

    private WindowInsetsUtil() {
    }

    /**
     * 只处理左右与底部，不处理顶部：弹窗通常居中，顶部状态栏不会压住内容。
     * 对已有 padding 的根视图采用“原 padding + 系统栏 inset”的方式，不覆盖主题间距。
     */
    /**
     * 给固定高度的顶部操作栏补状态栏高度。
     *
     * 应用开启了 edge-to-edge（内容绘制到状态栏下面），如果 56dp 的标题栏不补 inset，
     * 返回键会正好落在状态栏图标中间。这里同时把栏高和顶部 padding 加上 inset，
     * 背景仍然铺满状态栏区域，标题和返回键回到安全位置。
     */
    public static void applyTopInset(View topBar) {
        if (topBar == null) return;
        final int basePaddingTop = topBar.getPaddingTop();
        final int baseHeight = topBar.getLayoutParams() == null
                ? 0 : topBar.getLayoutParams().height;
        topBar.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = 0;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                top = insets.getInsets(WindowInsets.Type.statusBars()
                        | WindowInsets.Type.displayCutout()).top;
            } else {
                top = insets.getSystemWindowInsetTop();
            }
            v.setPadding(v.getPaddingLeft(), basePaddingTop + top,
                    v.getPaddingRight(), v.getPaddingBottom());
            if (baseHeight > 0 && v.getLayoutParams() != null) {
                v.getLayoutParams().height = baseHeight + top;
                v.requestLayout();
            }
            return insets;
        });
        topBar.requestApplyInsets();
    }

    /** 给一个可伸缩的内容容器补顶部 padding（不改变容器高度）。 */
    public static void applyTopPadding(View root) {
        if (root == null) return;
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int insetTop = 0;
            int insetLeft = 0;
            int insetRight = 0;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                insetTop = bars.top;
                insetLeft = bars.left;
                insetRight = bars.right;
            } else {
                insetTop = insets.getSystemWindowInsetTop();
                insetLeft = insets.getSystemWindowInsetLeft();
                insetRight = insets.getSystemWindowInsetRight();
            }
            v.setPadding(left + insetLeft, top + insetTop, right + insetRight, bottom);
            return insets;
        });
        root.requestApplyInsets();
    }

    public static void applyBottomInset(View root) {
        if (root == null) return;
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int insetLeft = 0;
            int insetRight = 0;
            int insetBottom = 0;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                insetLeft = bars.left;
                insetRight = bars.right;
                insetBottom = bars.bottom;
            } else {
                insetLeft = insets.getSystemWindowInsetLeft();
                insetRight = insets.getSystemWindowInsetRight();
                insetBottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(left + insetLeft, top, right + insetRight, bottom + insetBottom);
            return insets;
        });
        root.requestApplyInsets();
    }
}
