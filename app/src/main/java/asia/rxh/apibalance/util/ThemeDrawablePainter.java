package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewParent;
import android.widget.EditText;
import android.widget.TextView;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.ThemeCatalog;
import asia.rxh.apibalance.model.ThemeColorMap;
import asia.rxh.apibalance.model.ThemeSpec;

/** 把原始 Drawable 拷贝并按主题语义角色重绘；从 ThemeUtils 拆出，便于单独回归主题视觉。 */
final class ThemeDrawablePainter {

    private ThemeDrawablePainter() {
    }

    static Drawable originalBackground(View v) {
        Drawable stored = (Drawable) v.getTag(R.id.tag_theme_orig_bg);
        if (stored != null) return stored;
        Drawable bg = v.getBackground();
        if (bg == null) return null;
        Drawable copy = copy(bg, v);
        if (copy != null) v.setTag(R.id.tag_theme_orig_bg, copy);
        return copy;
    }

    static Drawable copy(Drawable d, View host) {
        if (d == null) return null;
        try {
            if (d instanceof RippleDrawable) {
                RippleDrawable rd = (RippleDrawable) d;
                if (rd.getNumberOfLayers() == 1) {
                    // 只有 mask 的 ripple（项目里的 bg_ripple_* 都是这种）不能把 mask 当内容，
                    // 否则每一行都会被画成一块不透明的白色圆角卡片。
                    Drawable mask = copy(rd.getDrawable(0), host);
                    return new RippleDrawable(ColorStateList.valueOf(0x00000000),
                            new ColorDrawable(0x00000000), mask).mutate();
                }
                Drawable content = rd.getNumberOfLayers() > 0
                        ? copy(rd.getDrawable(0), host) : null;
                Drawable mask = rd.getNumberOfLayers() > 1
                        ? copy(rd.getDrawable(1), host) : null;
                // 框架没有公开 getColor()，拷贝时先置透明，刷主题时再统一成当前强调色。
                return new RippleDrawable(ColorStateList.valueOf(0x00000000),
                        content, mask).mutate();
            }
            if (d instanceof LayerDrawable) {
                LayerDrawable ld = (LayerDrawable) d;
                int n = ld.getNumberOfLayers();
                Drawable[] layers = new Drawable[n];
                for (int i = 0; i < n; i++) layers[i] = copy(ld.getDrawable(i), host);
                return new LayerDrawable(layers).mutate();
            }
            if (d instanceof StateListDrawable) {
                if (Build.VERSION.SDK_INT < 29) {
                    Drawable.ConstantState cs = d.getConstantState();
                    return cs == null ? d : cs.newDrawable(host.getResources(),
                            host.getContext().getTheme()).mutate();
                }
                StateListDrawable sd = (StateListDrawable) d;
                StateListDrawable out = new StateListDrawable();
                int n = sd.getStateCount();
                for (int i = 0; i < n; i++) {
                    Drawable child = copy(sd.getStateDrawable(i), host);
                    if (child != null) {
                        int[] states = sd.getStateSet(i);
                        out.addState(states == null ? new int[0] : states, child);
                    }
                }
                return out;
            }
            Drawable.ConstantState cs = d.getConstantState();
            if (cs != null) {
                Drawable out = cs.newDrawable(host.getResources(), host.getContext().getTheme());
                return out.mutate();
            }
            return d.getConstantState() == null ? d : d.mutate();
        } catch (Throwable t) {
            return null;
        }
    }

    /** 一个背景刷完的结果：drawable + 它代表的语义角色。 */
    static final class Painted {
        final Drawable drawable;
        final int role;

        Painted(Drawable drawable, int role) {
            this.drawable = drawable;
            this.role = role;
        }
    }

    static Painted paintDrawable(Drawable d, ThemeSpec s, View host) {
        if (d == null) return null;
        if (d instanceof StateListDrawable) return paintStateList((StateListDrawable) d, s, host);
        if (d instanceof RippleDrawable) return paintRipple((RippleDrawable) d, s, host);
        if (d instanceof LayerDrawable) return paintLayer((LayerDrawable) d, s, host);
        if (d instanceof ColorDrawable) return paintColor((ColorDrawable) d, s, host);
        if (d instanceof GradientDrawable) return paintGradient((GradientDrawable) d, s, host);
        // Bitmap / NinePatch / StateList / Inset 等：不动，避免把插画和选择器刷坏
        return new Painted(d, ThemeColorMap.NONE);
    }

    private static Painted paintStateList(StateListDrawable sd, ThemeSpec s, View host) {
        if (Build.VERSION.SDK_INT < 29) return new Painted(sd, ThemeColorMap.NONE);
        StateListDrawable out = new StateListDrawable();
        int role = ThemeColorMap.NONE;
        int count = sd.getStateCount();
        for (int i = 0; i < count; i++) {
            int[] states = sd.getStateSet(i);
            Drawable child = sd.getStateDrawable(i);
            Drawable copy = copy(child, host);
            Painted p = copy == null ? null : paintDrawable(copy, s, host);
            if (p != null) {
                out.addState(states == null ? new int[0] : states, p.drawable);
                if (role == ThemeColorMap.NONE) role = p.role;
            }
        }
        if (count == 0) return new Painted(sd, ThemeColorMap.NONE);
        return new Painted(out, role);
    }

    private static Painted paintRipple(RippleDrawable rd, ThemeSpec s, View host) {
        if (rd.getNumberOfLayers() == 1) {
            // mask-only：保留透明内容，只换成当前主题的 ripple 颜色。
            Drawable mask = copy(rd.getDrawable(0), host);
            return new Painted(new RippleDrawable(
                    ColorStateList.valueOf(ThemeSpec.withAlpha(s.accent, 0x33)),
                    new ColorDrawable(0x00000000), mask), ThemeColorMap.NONE);
        }
        // 递归拷贝一遍，避免 mutate 之后还把「原始背景」里的层一起改掉。
        Drawable content = rd.getNumberOfLayers() > 0 ? copy(rd.getDrawable(0), host) : null;
        Drawable mask = rd.getNumberOfLayers() > 1 ? copy(rd.getDrawable(1), host) : null;
        Painted pc = content == null ? null : paintDrawable(content, s, host);
        if (pc == null) return new Painted(rd, ThemeColorMap.NONE);
        if (mask != null) paintDrawable(mask, s, host);
        RippleDrawable out = new RippleDrawable(
                ColorStateList.valueOf(ThemeSpec.withAlpha(s.accent, 0x40)),
                pc.drawable, mask);
        return new Painted(out, pc.role);
    }

    private static Painted paintLayer(LayerDrawable ld, ThemeSpec s, View host) {
        int role = ThemeColorMap.NONE;
        for (int i = 0; i < ld.getNumberOfLayers(); i++) {
            Drawable layer = ld.getDrawable(i);
            if (layer == null) continue;
            Painted p = paintDrawable(layer, s, host);
            if (p != null) {
                try {
                    ld.setDrawable(i, p.drawable);
                } catch (Throwable diagErr) {
                    Diag.w("ThemeUtils", diagErr);
                }
                if (role == ThemeColorMap.NONE && p.role != ThemeColorMap.NONE) {
                    role = p.role;
                }
            }
        }
        return new Painted(ld, role);
    }

    private static Painted paintColor(ColorDrawable d, ThemeSpec s, View host) {
        int color = d.getColor();
        if ((color >>> 24) == 0) return new Painted(d, ThemeColorMap.NONE);
        int role = ThemeColorMap.backgroundRole(color, s);
        if (role == ThemeColorMap.NONE) return new Painted(d, ThemeColorMap.NONE);
        if (color == 0xFFFFFFFF && isPageLike(host)) role = ThemeColorMap.BG;
        if (color == 0xFF000000 || color == 0xFF121212) {
            role = isPageLike(host) ? ThemeColorMap.BG : ThemeColorMap.CARD;
        }
        return new Painted(new ColorDrawable(ThemeColorMap.colorFor(s, role)), role);
    }

    private static Painted paintGradient(GradientDrawable gd, ThemeSpec s, View host) {
        Context c = host.getContext();
        float density = c.getResources().getDisplayMetrics().density;
        int[] grad = null;
        try {
            grad = gd.getColors();
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils", diagErr);
        }
        ColorStateList csl = null;
        try {
            csl = gd.getColor();
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils", diagErr);
        }
        int color = csl == null ? 0 : csl.getDefaultColor();

        if (grad != null && grad.length >= 2) {
            int r0 = ThemeColorMap.backgroundRole(grad[0], s);
            if (r0 == ThemeColorMap.NONE) return new Painted(gd, ThemeColorMap.NONE);
            if (s.bevelButtons && isTextButton(host)) {
                return bevel(s, host, density, r0);
            }
            int a = ThemeColorMap.colorFor(s, r0);
            int r1 = ThemeColorMap.backgroundRole(grad[grad.length - 1], s);
            int b = r1 == ThemeColorMap.NONE ? ThemeSpec.darker(a) : ThemeColorMap.colorFor(s, r1);
            try {
                gd.setColors(new int[]{a, b});
            } catch (Throwable diagErr) {
                Diag.w("ThemeUtils", diagErr);
            }
            return new Painted(gd, r0);
        }

        if ((color >>> 24) != 0xff) {
            // 半透明蒙层（如键盘按键 #14000000）：按当前主题前景色调一层，避免深色下整块消失
            if (color != 0 && ((color >> 16) & 0xFF) == 0 && ((color >> 8) & 0xFF) == 0
                    && (color & 0xFF) == 0) {
                int overlay = ThemeSpec.withAlpha(s.textPrimary, color >>> 24);
                try {
                    gd.setColor(overlay);
                } catch (Throwable diagErr) {
                    Diag.w("ThemeUtils", diagErr);
                }
                return new Painted(gd, ThemeColorMap.NONE);
            }
            return new Painted(gd, ThemeColorMap.NONE);
        }
        if (color == 0) return new Painted(gd, ThemeColorMap.NONE);

        int role = ThemeColorMap.backgroundRole(color, s);
        if (role == ThemeColorMap.NONE && host instanceof EditText) role = ThemeColorMap.INPUT;
        if (role == ThemeColorMap.NONE) return new Painted(gd, ThemeColorMap.NONE);

        if (s.bevelButtons && isTextButton(host)
                && (role == ThemeColorMap.PRIMARY || role == ThemeColorMap.ACCENT)) {
            return bevel(s, host, density, role);
        }

        try {
            gd.setColor(ThemeColorMap.colorFor(s, role));
            if (role == ThemeColorMap.CARD || role == ThemeColorMap.SURFACE
                    || role == ThemeColorMap.SECTION) {
                if (specCorner(s) >= 0 && gd.getShape() == GradientDrawable.RECTANGLE) {
                    gd.setCornerRadius(specCorner(s) * density);
                }
                if (s.borderWidthDp > 0) {
                    gd.setStroke(Math.max(1, (int) (s.borderWidthDp * density)), s.borderColor);
                }
            }
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils", diagErr);
        }
        return new Painted(gd, role);
    }

    private static float specCorner(ThemeSpec s) {
        // 年代感主题保留自己的圆角，由注册表声明；Material You 只有实验性 MD3 打开时才用 32dp。
        ThemeRegistry.Entry e = ThemeRegistry.byId(s.id);
        if (e != null && e.ownCorner) return s.cornerDp;
        if (s.id == ThemeCatalog.T_MATERIAL_YOU && s.cornerDp >= 32f) return s.cornerDp;
        return -1f;
    }

    /** 复古 2000 的主按钮：Win98 那种上浅下深的凸起灰块。 */
    private static Painted bevel(ThemeSpec s, View host, float density, int role) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFFDFDFD, 0xFFB8B8B8});
        gd.setStroke(Math.max(1, (int) density), 0xFF404040);
        gd.setCornerRadius(0);
        host.setTag(R.id.tag_theme_force_text, 0xFF000000);
        return new Painted(gd, role);
    }

    private static boolean isTextButton(View v) {
        return v instanceof TextView && v.isClickable() && v.getBackground() != null;
    }

    private static boolean isPageLike(View v) {
        if (v == null) return false;
        if (v.getId() == android.R.id.content) return true;
        ViewParent p = v.getParent();
        return p == null || (p instanceof View && ((View) p).getId() == android.R.id.content);
    }

}
