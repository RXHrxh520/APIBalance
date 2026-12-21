package asia.rxh.apibalance.util;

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

    /** 只处理左右与底部，不处理顶部：弹窗通常居中，顶部状态栏不会压住内容。 */
    /** 给固定高度的顶部操作栏补状态栏高度。 */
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
        // 页面限宽会在左右额外补 side 内边距，这里记录基础值时要先扣掉，
        // 否则系统栏/刘海变化重新 setPadding 时会把限宽 side 挤掉或越叠越多。
        Object sideTag = root.getTag(asia.rxh.apibalance.R.id.tag_page_width_side);
        int side = sideTag instanceof Integer ? (Integer) sideTag : 0;
        final int left = Math.max(0, root.getPaddingLeft() - side);
        final int top = root.getPaddingTop();
        final int right = Math.max(0, root.getPaddingRight() - side);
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
            Object st = v.getTag(asia.rxh.apibalance.R.id.tag_page_width_side);
            int s = st instanceof Integer ? (Integer) st : 0;
            v.setPadding(left + insetLeft + s, top + insetTop, right + insetRight + s, bottom);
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
