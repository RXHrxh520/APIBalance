package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.view.View;
import android.widget.ScrollView;

import asia.rxh.apibalance.R;

/**
 * 小屏/矮屏余额页：让总额卡片在首次布局完成后完整露出来。
 *
 * <p>真实余额页和 debug 截图夹具共用同一套 layout，滚动逻辑也放在这里，
 * 避免两处各写一份在屏幕尺寸变化后漏修。只在卡片底边超出滚动视口时向下滚，
 * 用户已经往下看过其他内容时不会被拉回去。</p>
 */
public final class BalanceCardReveal {

    private BalanceCardReveal() {
    }

    public static void ensureVisible(ScrollView scroll, View card) {
        if (scroll == null || card == null) return;
        if (scroll.getHeight() > 0 && card.getHeight() > 0) {
            scroll.post(() -> scrollToCard(scroll, card));
            return;
        }
        // 首次 inflate 时还没 layout，高度都是 0；等 ScrollView 真正拿到高度后再算。
        Object old = scroll.getTag(R.id.tag_balance_reveal);
        if (old instanceof View.OnLayoutChangeListener) return;
        View.OnLayoutChangeListener listener = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (scroll.getHeight() <= 0) return;
                scroll.removeOnLayoutChangeListener(this);
                scroll.setTag(R.id.tag_balance_reveal, null);
                scroll.post(() -> scrollToCard(scroll, card));
            }
        };
        scroll.setTag(R.id.tag_balance_reveal, listener);
        scroll.addOnLayoutChangeListener(listener);
    }

    private static void scrollToCard(ScrollView scroll, View card) {
        if (scroll.getHeight() <= 0 || card.getVisibility() != View.VISIBLE) return;
        View child = scroll.getChildAt(0);
        if (child == null) return;
        int viewport = scroll.getHeight();
        int margin = Math.round(12 * scroll.getResources().getDisplayMetrics().density);
        int target = card.getBottom() + margin - viewport;
        int max = Math.max(0, child.getHeight() - viewport);
        target = Math.max(0, Math.min(target, max));
        if (target > scroll.getScrollY()) {
            scroll.smoothScrollTo(0, target);
        }
    }
}
