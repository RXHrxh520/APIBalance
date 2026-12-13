package asia.rxh.apibalance.ui/view;

import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** 捐赠页占位二维码上的波光：只画一层扫光，不生成/不加载任何二维码图片。 */
public class QrShimmerView extends View {

    private final Paint sweep = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float offset = -1f;
    private ValueAnimator anim;
    private int accent = 0xFF6750A4;

    public QrShimmerView(Context c) {
        this(c, null);
    }

    public QrShimmerView(Context c, AttributeSet a) {
        super(c, a);
        accent = ThemeUtils.accent(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        accent = ThemeUtils.accent(getContext());
        start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    private void start() {
        if (anim != null) return;
        anim = ValueAnimator.ofFloat(-1f, 2f);
        anim.setDuration(1800);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setRepeatMode(ValueAnimator.RESTART);
        anim.addUpdateListener(a -> {
            offset = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    private void stop() {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        rect.set(0, 0, w, h);
        float band = w * 0.55f;
        float x = offset * (w + band) - band;
        sweep.setShader(new LinearGradient(x, 0, x + band, h,
                new int[]{0x00FFFFFF, ThemeSpec.withAlpha(accent, 0x66), 0x00FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, 18 * getResources().getDisplayMetrics().density,
                18 * getResources().getDisplayMetrics().density, sweep);
    }
}
