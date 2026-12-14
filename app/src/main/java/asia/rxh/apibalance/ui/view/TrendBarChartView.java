package asia.rxh.apibalance.ui.view;

import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.util.ThemeUtils;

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

/** 月度余额柱状图（Canvas 自绘，零依赖）。 */
public class TrendBarChartView extends View {

    private List<Double> values;
    private List<String> labels;
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint zeroPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TrendBarChartView(Context context) {
        this(context, null);
    }

    public TrendBarChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        textPaint.setTextSize(dp(10f));
        gridPaint.setStrokeWidth(1);
        zeroPaint.setStrokeWidth(dp(1));
        applyTheme();
    }

    public void applyTheme() {
        if (getContext() == null) return;
        int accent = ThemeUtils.accent(getContext());
        barPaint.setColor(accent);
        textPaint.setColor(ThemeUtils.textSecondary(getContext()));
        gridPaint.setColor(ThemeSpec.withAlpha(ThemeUtils.textSecondary(getContext()), 0x22));
        zeroPaint.setColor(ThemeSpec.withAlpha(ThemeUtils.textSecondary(getContext()), 0x66));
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
        float padB = dp(26), padT = dp(10);
        float padL = dp(8), padR = dp(8);
        // 柱顶还要写数值，图表区顶部先给文字让出一行高度，
        // 否则最高那根柱子的数值会被画布边缘裁掉半截。
        float labelRoom = textPaint.getTextSize() + dp(4);
        float topLimit = padT + labelRoom;
        // 最高的那根柱子顶上也压着一行数值，所以柱区还要再让一行，
        // 让标签落在柱子外面，而不是压在浅色的柱身上看不清。
        float barTop = topLimit + labelRoom;
        float chartH = h - padB - barTop;
        float chartW = w - padL - padR;

        // 余额可能为负（欠费/超额），柱状图要保留零线，不能把负值画到画布外面。
        double max = 0;
        double min = 0;
        for (double v : values) {
            if (v > max) max = v;
            if (v < min) min = v;
        }
        double span = max - min;
        if (span < 1e-9) {
            max = 1;
            min = 0;
        } else {
            // 数据恰好贴着零时，过窄的区间会让一根细小的负值柱子撑满整张图；
            // 给零附近的区间留出最小跨度，同时上下各留一点余量。
            double absMax = Math.max(Math.abs(max), Math.abs(min));
            double minSpan = Math.max(0.05, absMax * 0.25);
            if (span < minSpan) {
                double center = (max + min) / 2;
                max = center + minSpan / 2;
                min = center - minSpan / 2;
            }
            double pad = (max - min) * 0.08;
            max += pad;
            min -= pad;
        }
        double range = max - min;
        float zeroY = barTop + chartH * (float) (max / range);
        canvas.drawLine(padL, zeroY, padL + chartW, zeroY, zeroPaint);

        int n = values.size();
        float slot = chartW / (float) n;
        float barW = Math.min(slot * 0.6f, dp(40));

        float chartBottom = barTop + chartH;
        for (int i = 0; i < n; i++) {
            float cx = padL + slot * i + slot / 2f;
            float y = barTop + chartH * (float) ((max - values.get(i)) / range);
            float top = Math.max(barTop, Math.min(y, zeroY));
            float bottom = Math.min(chartBottom, Math.max(y, zeroY));
            if (bottom - top < dp(2)) {
                // 0 或极小值也画一条短柱，避免看起来像“缺数据”。
                float mid = (top + bottom) / 2f;
                top = Math.max(barTop, mid - dp(1));
                bottom = Math.min(chartBottom, mid + dp(1));
            }
            canvas.drawRoundRect(cx - barW / 2, top, cx + barW / 2, bottom, dp(4), dp(4), barPaint);
            if (labels != null && i < labels.size()) {
                canvas.drawText(labels.get(i), cx - textPaint.measureText(labels.get(i)) / 2,
                        h - dp(7), textPaint);
            }
            String val = oneDecimal(values.get(i));
            // 标签比一格还宽时直接不画，挤在一起谁都看不清
            if (textPaint.measureText(val) > slot - dp(2)) continue;
            float valY;
            if (values.get(i) >= 0) {
                // 正值写在柱顶上方：顶部已预留文字高度，不会出界
                valY = Math.max(topLimit, top - dp(3));
            } else {
                // 负值写在零线上方：柱子向下长，这块空间是空的，
                // 以前写在柱底会压在日期上，负号直接被日期盖掉。
                valY = Math.max(topLimit, zeroY - dp(4));
            }
            canvas.drawText(val, cx - textPaint.measureText(val) / 2, valY, textPaint);
        }
    }

    /** 四舍五入到位后是 0 就按 0 显示：-0.01 直接格式化会得到 "-0.0"，像是算错了。 */
    private static String oneDecimal(double v) {
        double r = Math.round(v * 10d) / 10d;
        if (r == 0d) r = 0d;
        return String.format(java.util.Locale.US, "%.1f", r);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
