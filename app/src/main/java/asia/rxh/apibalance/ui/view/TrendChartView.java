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
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import java.util.List;

/** 简易余额趋势折线图（无第三方库，Canvas 自绘）。 */
public class TrendChartView extends View {

    private List<Double> values;
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint zeroPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TrendChartView(Context context) {
        this(context, null);
    }

    public TrendChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(2.5f));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        dotPaint.setStyle(Paint.Style.FILL);
        fillPaint.setStyle(Paint.Style.FILL);
        zeroPaint.setStyle(Paint.Style.STROKE);
        zeroPaint.setStrokeWidth(dp(1f));
        textPaint.setTextSize(dp(11f));
        applyTheme();
    }

    /** 主题切换/清重复后重新取色，避免固定紫色和浅色文字在深色页里“发光”。 */
    public void applyTheme() {
        if (getContext() == null) return;
        int accent = ThemeUtils.accent(getContext());
        linePaint.setColor(accent);
        dotPaint.setColor(accent);
        fillPaint.setColor(ThemeSpec.withAlpha(accent, 0x33));
        zeroPaint.setColor(ThemeSpec.withAlpha(ThemeUtils.textSecondary(getContext()), 0x66));
        textPaint.setColor(ThemeUtils.textSecondary(getContext()));
        if (getParent() instanceof View) {
            setBackgroundColor(ThemeUtils.cardBg(getContext()));
        }
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        applyTheme();
    }

    public void setValues(List<Double> vals) {
        this.values = vals;
        applyTheme();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (values == null || values.size() < 2) {
            // 少于 2 点：画一个点
            if (values != null && values.size() == 1) {
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                canvas.drawCircle(cx, cy, dp(4), dotPaint);
                canvas.drawText(twoDecimals(values.get(0)), cx - dp(20), cy + dp(4), textPaint);
            }
            return;
        }
        int w = getWidth();
        int h = getHeight();
        float padL = dp(8), padR = dp(8), padT = dp(18), padB = dp(22);
        float chartW = w - padL - padR;
        float chartH = h - padT - padB;

        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (double v : values) {
            if (v < min) min = v;
            if (v > max) max = v;
        }
        double rawSpan = max - min;
        if (rawSpan < 1e-9) {
            // 数值长期不变时以该值为中心撑开区间，线落在中间。
            // 以前这里把底边当作基线，整条线贴在最下面，看着像余额掉到 0。
            double pad = Math.max(Math.abs(min) * 0.1, 0.5);
            min -= pad;
            max += pad;
        } else {
            // 上下各留一点余量，避免首尾点贴边被裁
            double pad = rawSpan * 0.12;
            min -= pad;
            max += pad;
        }
        double span = max - min;

        int n = values.size();
        boolean crossing = min < 0 && max > 0;
        float zeroY = padT + chartH * (float) (max / span);
        float baseY = crossing ? zeroY : padT + chartH;

        if (crossing) {
            canvas.drawLine(padL, zeroY, padL + chartW, zeroY, zeroPaint);
        }

        Path line = new Path();
        for (int i = 0; i < n; i++) {
            float x = padL + chartW * i / (n - 1);
            float y = padT + chartH * (1f - (float) ((values.get(i) - min) / span));
            if (i == 0) {
                line.moveTo(x, y);
            } else {
                line.lineTo(x, y);
            }
        }
        // 面积只填到零线为止：跨零时再往下填，会让负值看着像正值
        Path area = new Path(line);
        area.lineTo(padL + chartW, baseY);
        area.lineTo(padL, baseY);
        area.close();
        canvas.drawPath(area, fillPaint);
        canvas.drawPath(line, linePaint);

        // 圆点
        for (int i = 0; i < n; i++) {
            float x = padL + chartW * i / (n - 1);
            float y = padT + chartH * (1f - (float) ((values.get(i) - min) / span));
            canvas.drawCircle(x, y, dp(3.5f), dotPaint);
        }

        // 首尾值
        canvas.drawText(twoDecimals(values.get(0)), padL, h - dp(6), textPaint);
        String last = twoDecimals(values.get(n - 1));
        float lw = textPaint.measureText(last);
        canvas.drawText(last, w - padR - lw, h - dp(6), textPaint);
    }

    /** 负数四舍五入到 0 时不要显示成 "-0.00"。 */
    private static String twoDecimals(double v) {
        double r = Math.round(v * 100d) / 100d;
        if (r == 0d) r = 0d;
        return String.format(java.util.Locale.US, "%.2f", r);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
