package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;

import java.lang.reflect.Field;

/**
 * GradientDrawable 的只读 getter（getColors/getColor/getShape/getCornerRadius）是 API 24 才公开的。
 * Android 6（API 23）上直接调用会 NoSuchMethodError；这里高版本走公开 API，低版本退回反射读字段。
 */
public final class GradientCompat {

    private GradientCompat() {
    }

    public static int[] colors(GradientDrawable gd) {
        if (gd == null) return null;
        if (Build.VERSION.SDK_INT >= 24) return gd.getColors();
        Object state = state(gd);
        if (state == null) return null;
        Object v = field(state, "mColors");
        return v instanceof int[] ? (int[]) v : null;
    }

    public static ColorStateList color(GradientDrawable gd) {
        if (gd == null) return null;
        if (Build.VERSION.SDK_INT >= 24) return gd.getColor();
        Object state = state(gd);
        if (state == null) return null;
        Object v = field(state, "mColorStateList");
        if (v instanceof ColorStateList) return (ColorStateList) v;
        Object solid = field(state, "mSolidColor");
        return solid instanceof Integer ? ColorStateList.valueOf((Integer) solid) : null;
    }

    public static int shape(GradientDrawable gd) {
        if (gd == null) return GradientDrawable.RECTANGLE;
        if (Build.VERSION.SDK_INT >= 24) return gd.getShape();
        Object state = state(gd);
        Object v = state == null ? null : field(state, "mShape");
        return v instanceof Integer ? (Integer) v : GradientDrawable.RECTANGLE;
    }

    public static float cornerRadius(GradientDrawable gd) {
        if (gd == null) return 0f;
        if (Build.VERSION.SDK_INT >= 24) return gd.getCornerRadius();
        Object state = state(gd);
        Object v = state == null ? null : field(state, "mRadius");
        if (v instanceof Float) return (Float) v;
        if (v instanceof Integer) return ((Integer) v).floatValue();
        return 0f;
    }

    private static Object state(GradientDrawable gd) {
        return field(gd, "mGradientState");
    }

    private static Object field(Object target, String name) {
        try {
            Field f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(target);
        } catch (Throwable ignored) {
            return null;
        }
    }
}