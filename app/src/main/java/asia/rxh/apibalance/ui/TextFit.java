package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.graphics.Paint;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

import asia.rxh.apibalance.R;

/**
 * 余额大数字按可用宽度收缩字号。
 * 不依赖 API 26 的 autoSize，因为 minSdk 24；也不改布局结构，只把数字限制在卡片内。
 */
final class TextFit {

    private static final float BALANCE_MAX_SP = 40f;
    private static final float BALANCE_MIN_SP = 16f;

    private TextFit() {
    }

    static void fitBalance(TextView tv) {
        if (tv == null) return;
        final View parent = tv.getParent() instanceof View ? (View) tv.getParent() : null;
        if (parent == null) return;
        if (parent.getWidth() > 0) {
            applyBalanceFit(tv, parent);
        } else {
            tv.post(() -> {
                View p = tv.getParent() instanceof View ? (View) tv.getParent() : null;
                if (p != null && p.getWidth() > 0) applyBalanceFit(tv, p);
            });
        }
    }

    private static void applyBalanceFit(TextView tv, View row) {
        int rowWidth = row.getWidth();
        if (rowWidth <= 0) return;
        CharSequence text = tv.getText();
        if (text == null || text.length() == 0) return;
        int available = rowWidth;
        View symbol = row.findViewById(R.id.tv_currency_symbol);
        if (symbol != null && symbol.getVisibility() == View.VISIBLE) {
            int symbolWidth = symbol.getWidth();
            if (symbolWidth <= 0 && symbol instanceof TextView) {
                TextView st = (TextView) symbol;
                CharSequence stText = st.getText();
                symbolWidth = (int) Math.ceil(st.getPaint().measureText(
                        stText == null ? "" : stText.toString()))
                        + st.getCompoundPaddingLeft() + st.getCompoundPaddingRight();
            }
            available -= symbolWidth + dp(tv, 2);
        }
        available = Math.max(dp(tv, 24), available - dp(tv, 2));
        tv.setMaxWidth(available);
        float scaledDensity = tv.getResources().getDisplayMetrics().scaledDensity;
        Paint paint = new Paint(tv.getPaint());
        float sizeSp = BALANCE_MAX_SP;
        paint.setTextSize(sizeSp * scaledDensity);
        String measure = text.toString();
        while (sizeSp > BALANCE_MIN_SP && paint.measureText(measure) > available) {
            sizeSp -= 1f;
            paint.setTextSize(sizeSp * scaledDensity);
        }
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
    }

    private static int dp(TextView tv, int value) {
        return Math.round(value * tv.getResources().getDisplayMetrics().density);
    }
}
