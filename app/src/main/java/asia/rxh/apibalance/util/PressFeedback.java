package asia.rxh.apibalance.util;

import asia.rxh.apibalance.R;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * 卡片/按钮的轻量按压反馈：按下微缩、松手带回弹。
 *
 * <p>大屏设备上反复狂点卡片时，系统 RippleDrawable 会叠加多层半透明波纹，
 * 在高分辨率大控件上出现明显噪点/发糊；这里统一把可点击控件的纯波纹前景（及纯波纹背景）
 * 换成属性动画的缩放反馈，不产生额外图层，也不会随点击次数累积。</p>
 */
public final class PressFeedback {

    private static final float PRESSED_SCALE = 0.98f;
    private static final float PRESSED_ALPHA = 0.94f;

    private PressFeedback() {
    }

    /**
     * 遍历视图树，把所有可点击控件统一挂上按压缩放反馈；可重复调用。
     * 以前只有「带 RippleDrawable 且被替换掉」的控件才有动画，导致有的地方点下去会动、有的地方完全没反应；
     * 现在无论控件来自 XML 还是代码动态创建，只要可点击就统一挂上。
     */
    public static void install(View root) {
        if (root == null) return;
        if (root.getTag(R.id.tag_press_feedback) == null && root.isClickable()
                && isEligible(root)) {
            try {
                if (root.getForeground() instanceof RippleDrawable) {
                    root.setForeground(null);
                }
                Drawable bg = root.getBackground();
                if (bg instanceof RippleDrawable && ((RippleDrawable) bg).getNumberOfLayers() <= 1) {
                    // bg_ripple_* 只有一层 mask，本身不画任何内容，删掉不会丢背景。
                    root.setBackground(null);
                }
            } catch (Throwable diagErr) {
                Diag.w("PressFeedback", diagErr);
            }
            attach(root);
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) install(vg.getChildAt(i));
        }
    }

    /** 开关、输入框、进度条有系统自己的交互手势，不能抢触摸事件；其余可点击控件统一处理。 */
    private static boolean isEligible(View v) {
        return !(v instanceof android.widget.CompoundButton)
                && !(v instanceof android.widget.EditText)
                && !(v instanceof android.widget.AbsSeekBar)
                && !(v instanceof android.widget.AbsListView);
    }

    /** 给单个控件挂上按压反馈（幂等）。 */
    public static void attach(View v) {
        if (v == null || v.getTag(R.id.tag_press_feedback) != null) return;
        v.setTag(R.id.tag_press_feedback, Boolean.TRUE);
        final int slop = ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
        v.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private boolean pressed;
            private boolean moved;

            @Override
            public boolean onTouch(View view, MotionEvent e) {
                if (!view.isEnabled()) return false;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        pressed = true;
                        moved = false;
                        downX = e.getX();
                        downY = e.getY();
                        animate(view, PRESSED_SCALE, PRESSED_ALPHA, 90L,
                                new DecelerateInterpolator());
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (pressed && !moved) {
                            float dx = e.getX() - downX;
                            float dy = e.getY() - downY;
                            if (dx * dx + dy * dy > slop * slop) {
                                moved = true;
                                springBack(view);
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        boolean click = pressed && !moved;
                        pressed = false;
                        springBack(view);
                        if (click) view.performClick();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        pressed = false;
                        springBack(view);
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private static void animate(View view, float scale, float alpha, long duration,
                                android.animation.TimeInterpolator interpolator) {
        view.animate().cancel();
        view.animate()
                .scaleX(scale).scaleY(scale).alpha(alpha)
                .setDuration(duration)
                .setInterpolator(interpolator)
                .start();
    }

    private static void springBack(View view) {
        view.animate().cancel();
        view.animate()
                .scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(220L)
                .setInterpolator(new OvershootInterpolator(1.15f))
                .start();
    }
}
