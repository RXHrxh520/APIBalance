package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import java.util.List;

/**
 * 月度余额柱状图（Canvas 自绘，零依赖）。
 * 传入月度总额序列，绘制柱状 + 数值标签。
 */
public class TrendBarChartView extends View {

    private List<Double> values;
    private List<String> labels;
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TrendBarChartView(Context context) {
        this(context, null);
    }

    public TrendBarChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        textPaint.setTextSize(dp(10f));
        gridPaint.setStrokeWidth(1);
        applyTheme();
    }

    public void applyTheme() {
        if (getContext() == null) return;
        int accent = ThemeUtils.accent(getContext());
        barPaint.setColor(accent);
        textPaint.setColor(ThemeUtils.textSecondary(getContext()));
        gridPaint.setColor(ThemeSpec.withAlpha(ThemeUtils.textSecondary(getContext()), 0x22));
        setBackgroundColor(ThemeUtils.cardBg(getContext()));
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        applyTheme();
    }

    public void setData(List<Double> vals, List<String> lbls) {
        this.values = vals;
        this.labels = lbls;
        applyTheme();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (values == null || values.isEmpty()) return;
        int w = getWidth();
        int h = getHeight();
        float padB = dp(18), padT = dp(14);
        float chartH = h - padB - padT;

        // 余额可能为负（欠费/超额），柱状图要保留零线，不能把负值画到画布外面。
        double max = 0;
        double min = 0;
        for (double v : values) {
            if (v > max) max = v;
            if (v < min) min = v;
        }
        if (max - min < 1e-9) max = min + 1;
        double range = max - min;
        float zeroY = padT + chartH * (float) (max / range);

        int n = values.size();
        float slot = w / (float) n;
        float barW = Math.min(slot * 0.6f, dp(40));

        for (int i = 0; i < n; i++) {
            float cx = slot * i + slot / 2f;
            float y = padT + chartH * (float) ((max - values.get(i)) / range);
            float top = Math.min(y, zeroY);
            float bottom = Math.max(y, zeroY);
            if (bottom - top < dp(2)) {
                // 0 或极小值也画一条短柱，避免看起来像“缺数据”。
                float mid = (top + bottom) / 2f;
                top = mid - dp(1);
                bottom = mid + dp(1);
            }
            canvas.drawRoundRect(cx - barW / 2, top, cx + barW / 2, bottom, dp(4), dp(4), barPaint);
            if (labels != null && i < labels.size()) {
                canvas.drawText(labels.get(i), cx - textPaint.measureText(labels.get(i)) / 2, h - dp(4), textPaint);
            }
            String val = String.format("%.1f", values.get(i));
            float valY = values.get(i) >= 0 ? top - dp(4) : bottom + dp(10);
            canvas.drawText(val, cx - textPaint.measureText(val) / 2, valY, textPaint);
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
