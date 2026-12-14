/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import asia.rxh.apibalance.R;


/**
 * 成本型服务商的每日消耗柱状图。
 *
 * <p>成本接口本身按天分桶返回，之前只把每桶金额累加成一个总数，分桶信息全丢，
 * 结果只能把“花掉的钱”塞进余额卡的大数字里。这里把每桶画成一根柱子，
 * 高度按窗口内最大值归一，成本页因此有了自己的形态。</p>
 */
public class CostBarsView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private double[] values = new double[0];
    private double max;
    private float gap;

    public CostBarsView(Context context) {
        this(context, null);
    }

    public CostBarsView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setStyle(Paint.Style.FILL);
        gap = dp(3f);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    /** data 里是每日金额，按时间升序。 */
    public void setData(double[] data) {
        this.values = data == null ? new double[0] : data;
        this.max = 0;
        for (double v : this.values) {
            if (v > max) max = v;
        }
        paint.setColor(getResources().getColor(R.color.primary, getContext().getTheme()));
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredHeight = (int) dp(64);
        setMeasuredDimension(
                resolveSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (values.length == 0 || max <= 0) return;
        float width = getWidth();
        float height = getHeight();
        float slot = width / values.length;
        float barWidth = Math.max(dp(2), slot - gap);
        float radius = Math.min(barWidth / 2f, dp(2));
        for (int i = 0; i < values.length; i++) {
            float barHeight = (float) (height * (values[i] / max));
            if (values[i] > 0 && barHeight < dp(2)) barHeight = dp(2);
            float left = i * slot + (slot - barWidth) / 2f;
            rect.set(left, height - barHeight, left + barWidth, height);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
    }
}
