package asia.rxh.apibalance.util;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.ThemeCatalog;
import asia.rxh.apibalance.model.ThemeColorMap;
import asia.rxh.apibalance.model.ThemeSpec;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

/** 主题应用工具：把 ThemeSpec 的语义 token 刷到整棵视图树。 */
public final class ThemeUtils {

    private ThemeUtils() {
    }

    /**
     * 搜索框的描边底：颜色从主题 token 现取，不用 drawable 里写死的资源色。
     * 运行中切主题时，后创建的视图会按切换前的资源限定符解析颜色，
     * 出现浅色页面套一圈深色描边，这里统一按当前主题重画。
     */
    public static void searchField(android.widget.EditText et) {
        if (et == null) return;
        ThemeSpec s = spec(et.getContext());
        float density = et.getResources().getDisplayMetrics().density;
        android.graphics.drawable.GradientDrawable gd =
                new android.graphics.drawable.GradientDrawable();
        gd.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        gd.setColor(s.input);
        gd.setCornerRadius(18f * density);
        gd.setStroke(Math.max(1, (int) (1.5f * density)), s.divider);
        et.setBackground(gd);
        et.setTextColor(textPrimary(et.getContext()));
    }

    /**
     * 动态创建的输入框/下拉框背景强制走当前主题 token。
     * 不能直接 setBackgroundResource(bg_input_field)：系统深色 + 应用内浅色自定义主题时，
     * 资源限定符仍会解析到 values-night 的深色底，弹窗里就会出现一块突兀的黑底。
     */
    public static void inputField(TextView field) {
        if (field == null) return;
        ThemeSpec s = spec(field.getContext());
        float density = field.getResources().getDisplayMetrics().density;
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(s.input);
        gd.setCornerRadius(18f * density);
        gd.setStroke(Math.max(1, (int) (1.5f * density)), s.divider);
        field.setBackground(gd);
        field.setTextColor(s.textPrimary);
        field.setHintTextColor(s.textSecondary);
        if (field instanceof EditText) tintEditCursor((EditText) field, s.accent);
    }

    public static ThemeSpec spec(Context c) {
        return ThemeManager.spec(c);
    }

    /** 统一开关的 thumb / track 着色，避免默认主题色在蓝色强调色下仍是紫色。 */
    public static void tintSwitches(View root) {
        if (root == null) return;
        ThemeSpec sp = spec(root.getContext());
        ColorStateList thumb = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[0]},
                new int[]{sp.accent, ThemeSpec.blend(sp.card, sp.textSecondary, 0.28f)});
        ColorStateList track = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[0]},
                new int[]{sp.accentContainer, ThemeSpec.blend(sp.card, sp.textSecondary, 0.14f)});
        tintSwitchesInner(root, thumb, track);
    }

    private static void tintSwitchesInner(View v, ColorStateList thumb, ColorStateList track) {
        if (v == null) return;
        if (v instanceof Switch) {
            Switch sw = (Switch) v;
            if (Build.VERSION.SDK_INT >= 23) {
                sw.setThumbTintList(thumb);
                sw.setTrackTintList(track);
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) tintSwitchesInner(g.getChildAt(i), thumb, track);
        }
    }

    public static boolean isDark(Context c) {
        return spec(c).dark;
    }

    public static boolean isDarkTheme(Context c) {
        return isDark(c);
    }

    public static int accentContainer(Context c) {
        return spec(c).accentContainer;
    }

    /** 浅色强调容器上的前景色（选中项文字）。 */
    public static int onAccentContainer(Context c) {
        return spec(c).onAccentContainer;
    }

    public static int textDisabled(Context c) {
        return spec(c).textDisabled;
    }

    public static int accent(Context c) {
        return spec(c).accent;
    }

    public static int cardBg(Context c) {
        return spec(c).card;
    }

    public static int textPrimary(Context c) {
        return spec(c).textPrimary;
    }

    public static int divider(Context c) {
        return spec(c).divider;
    }

    public static int textSecondary(Context c) {
        return spec(c).textSecondary;
    }

    public static int sectionBg(Context c) {
        return spec(c).section;
    }

    public static int inputBg(Context c) {
        return spec(c).input;
    }


    /** 把 XML 里写死的紫色主按钮替换为当前强调色渐变。 */
    public static void tintPrimaryButtons(View root) {
        if (root == null) return;
        int accent = accent(root.getContext());
        int accentEnd = ThemeSpec.blend(accent, 0xFF000000, 0.18f);
        tintPrimaryButtonsInner(root, accent, accentEnd, ThemeManager.spec(root.getContext()));
    }

    private static void tintPrimaryButtonsInner(View v, int accent, int accentEnd, ThemeSpec s) {
        if (v == null || v.getTag(R.id.tag_theme_skip) != null) return;
        if (v instanceof TextView) {
            Drawable bg = v.getBackground();
            if (bg instanceof GradientDrawable) {
                GradientDrawable g = (GradientDrawable) bg;
                int[] colors = g.getColors();
                if (colors != null && colors.length >= 2) {
                    // 不再只认 #6750A4/#4F378B：粉色、蓝色等主题的默认渐变也要能被替换，
                    // 否则在主题中心选过强调色后，主按钮会停在主题自带的旧颜色上。
                    int r0 = ThemeColorMap.backgroundRole(colors[0], s);
                    int r1 = ThemeColorMap.backgroundRole(colors[colors.length - 1], s);
                    if ((r0 == ThemeColorMap.PRIMARY || r0 == ThemeColorMap.ACCENT)
                            && (r1 == ThemeColorMap.PRIMARY || r1 == ThemeColorMap.ACCENT)) {
                        GradientDrawable ng = new GradientDrawable(
                                GradientDrawable.Orientation.TL_BR, new int[]{accent, accentEnd});
                        ng.setCornerRadius(g.getCornerRadius());
                        v.setBackground(ng);
                        ((TextView) v).setTextColor(ThemeSpec.bestOn(accent));
                    }
                }
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                tintPrimaryButtonsInner(g.getChildAt(i), accent, accentEnd, s);
            }
        }
    }

    /**
     * 给单色图标打上「跟随强调色」标记并立即着色。
     * 只 setColorFilter 不够：Activity 不重建时，通用刷色器看不见旧的 ColorFilter，
     * 会把上一套主题的紫色一直留在图标上。
     */
    public static void tintIconAccent(ImageView iv, int accent) {
        if (iv == null) return;
        iv.setTag(R.id.tag_theme_icon, Boolean.TRUE);
        try {
            iv.setColorFilter(accent);
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils", diagErr);
        }
    }

    /**
     * 第三方品牌图标（GitHub 等）：不能被主题染色，也不拉伸出别的颜色。
     * 商标规范只允许在官方黑 / 官方白之间切换，所以这里按背景明暗二选一，
     * 并打上 skip 标记，避免通用刷色器把它刷成强调色。
     */
    public static void applyBrandIcon(ImageView iv, int drawableRes) {
        if (iv == null) return;
        iv.setTag(R.id.tag_theme_skip, Boolean.TRUE);
        try {
            iv.setImageResource(drawableRes);
            ThemeSpec s = spec(iv.getContext());
            boolean darkBackground = !ThemeSpec.isLight(s.card);
            iv.setColorFilter(darkBackground ? 0xFFFFFFFF : 0xFF181717);
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils.applyBrandIcon", diagErr);
        }
    }

    /**
     * 固定色图标：设置页分类图标、分享配色色块等属于内容本身的一部分，
     * 不能跟着主题强调色走；打上 skip 后通用刷色器也不会再覆盖。
     */
    public static void tintIconFixed(ImageView iv, int color) {
        if (iv == null) return;
        iv.setTag(R.id.tag_theme_skip, Boolean.TRUE);
        try {
            iv.setColorFilter(color);
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils", diagErr);
        }
    }

    public static boolean isLightColor(int color) {
        return ThemeSpec.isLight(color);
    }

    /** 底栏选中色：强调色压在分节底色上太糊时，退回分节前景色。 */
    public static int navActive(Context c) {
        ThemeSpec s = spec(c);
        return ThemeSpec.contrast(s.accent, s.section) >= 3.0f ? s.accent : s.sectionText;
    }

    /** 底栏未选中色：用分节前景色降一点透明度，深浅主题都不至于消失。 */
    public static int navInactive(Context c) {
        return ThemeSpec.withAlpha(spec(c).sectionText, 0xCC);
    }

    /** 把当前主题刷到整棵树。 */
    public static void apply(View root) {
        if (root == null) return;
        // 先把可点击控件的系统波纹换成轻量缩放反馈，再做主题着色。
        PressFeedback.install(root);
        paint(root, spec(root.getContext()));
        tintSwitches(root);
        tintPrimaryButtons(root);
        // 只有电视/遥控器环境会生效；触摸设备不改焦点属性。
        asia.rxh.apibalance.ui.TvFocus.install(root);
    }

    /** 状态栏/导航栏跟着主题走。 */
    public static void applySystemBars(Activity activity) {
        if (activity == null) return;
        ThemeSpec s = spec(activity);
        try {
            Window w = activity.getWindow();
            if (w == null) return;
            // Android 15 起，只要 targetSdk ≥ 35，系统就强制边到边：状态栏变透明、
            // setStatusBarColor 直接失效，内容会画到状态栏和导航栏底下。
            // 不自己消费 insets 的话，顶部标题会被时间挡住、底部按钮压在手势条上。
            if (Build.VERSION.SDK_INT >= 35) {
                w.setStatusBarColor(Color.TRANSPARENT);
                w.setNavigationBarColor(Color.TRANSPARENT);
                w.setStatusBarContrastEnforced(false);
                w.setNavigationBarContrastEnforced(false);
                w.setDecorFitsSystemWindows(false);
                applyBarInsets(activity);
            } else {
                w.setStatusBarColor(s.section);
                w.setNavigationBarColor(s.bg);
            }
            int flags = w.getDecorView().getSystemUiVisibility();
            flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            if (ThemeSpec.isLight(s.section)) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (ThemeSpec.isLight(s.bg)) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            w.getDecorView().setSystemUiVisibility(flags);
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils", diagErr);
        }
    }

    /** 把状态栏/导航栏/刘海的高度补到内容区，避免边到边之后被遮挡。 */
    private static void applyBarInsets(final Activity activity) {
        if (Build.VERSION.SDK_INT < 30) return;
        final View content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        content.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsets.CONSUMED;
        });
        content.requestApplyInsets();
    }

    private static void paint(View v, ThemeSpec s) {
        if (v == null) return;
        if (v.getTag(R.id.tag_theme_skip) != null) return;

        // 每次先清掉上一次的强制文字色（复古 2000 的凸起按钮会用到）
        v.setTag(R.id.tag_theme_force_text, null);

        int bgRole = ThemeColorMap.NONE;
        Drawable original = originalBackground(v);
        if (original != null) {
            Painted painted = paintDrawable(copy(original, v), s, v);
            if (painted != null) {
                v.setBackground(painted.drawable);
                bgRole = painted.role;
            } else {
                v.setBackground(copy(original, v));
            }
        }
        v.setTag(R.id.tag_theme_bg_role, bgRole);

        if (v instanceof TextView) paintText((TextView) v, s, bgRole);
        if (v instanceof ImageView) paintIcon((ImageView) v, s);

        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) paint(vg.getChildAt(i), s);
        }
    }

    private static Drawable originalBackground(View v) {
        Drawable stored = (Drawable) v.getTag(R.id.tag_theme_orig_bg);
        if (stored != null) return stored;
        Drawable bg = v.getBackground();
        if (bg == null) return null;
        Drawable copy = copy(bg, v);
        if (copy != null) v.setTag(R.id.tag_theme_orig_bg, copy);
        return copy;
    }

    private static Drawable copy(Drawable d, View host) {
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
    private static final class Painted {
        final Drawable drawable;
        final int role;

        Painted(Drawable drawable, int role) {
            this.drawable = drawable;
            this.role = role;
        }
    }

    private static Painted paintDrawable(Drawable d, ThemeSpec s, View host) {
        if (d == null) return null;
        Context c = host.getContext();
        float density = c.getResources().getDisplayMetrics().density;

        if (d instanceof StateListDrawable) {
            if (Build.VERSION.SDK_INT < 29) return new Painted(d, ThemeColorMap.NONE);
            StateListDrawable sd = (StateListDrawable) d;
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
            if (count == 0) return new Painted(d, ThemeColorMap.NONE);
            return new Painted(out, role);
        }

        if (d instanceof RippleDrawable) {
            RippleDrawable rd = (RippleDrawable) d;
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

        if (d instanceof LayerDrawable) {
            LayerDrawable ld = (LayerDrawable) d;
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

        if (d instanceof ColorDrawable) {
            int color = ((ColorDrawable) d).getColor();
            if ((color >>> 24) == 0) return new Painted(d, ThemeColorMap.NONE);
            int role = ThemeColorMap.backgroundRole(color, s);
            if (role == ThemeColorMap.NONE) return new Painted(d, ThemeColorMap.NONE);
            if (color == 0xFFFFFFFF && isPageLike(host)) role = ThemeColorMap.BG;
            if (color == 0xFF000000 || color == 0xFF121212) {
                role = isPageLike(host) ? ThemeColorMap.BG : ThemeColorMap.CARD;
            }
            return new Painted(new ColorDrawable(ThemeColorMap.colorFor(s, role)), role);
        }

        if (d instanceof GradientDrawable) {
            GradientDrawable gd = (GradientDrawable) d;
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

        // Bitmap / NinePatch / StateList / Inset 等：不动，避免把插画和选择器刷坏
        return new Painted(d, ThemeColorMap.NONE);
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

    /** 光标和选择手柄默认取主题 colorAccent（可能是紫色），这里统一改成当前强调色。 */
    public static void tintEditCursor(EditText et, int accent) {
        if (Build.VERSION.SDK_INT < 29) return;
        try {
            Drawable cursor = et.getTextCursorDrawable();
            if (cursor != null) {
                cursor = cursor.mutate();
                cursor.setTint(accent);
                et.setTextCursorDrawable(cursor);
            }
            Drawable left = et.getTextSelectHandleLeft();
            if (left != null) { left = left.mutate(); left.setTint(accent); et.setTextSelectHandleLeft(left); }
            Drawable right = et.getTextSelectHandleRight();
            if (right != null) { right = right.mutate(); right.setTint(accent); et.setTextSelectHandleRight(right); }
            Drawable center = et.getTextSelectHandle();
            if (center != null) { center = center.mutate(); center.setTint(accent); et.setTextSelectHandle(center); }
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils", diagErr);
        }
    }

    private static void paintText(TextView tv, ThemeSpec s, int ownBgRole) {
        int bgRole = ownBgRole != ThemeColorMap.NONE ? ownBgRole : ancestorRole(tv);
        int original = originalTextColor(tv);

        Integer forced = (Integer) tv.getTag(R.id.tag_theme_force_text);
        int role = ThemeColorMap.NONE;
        int color;
        if (forced != null) {
            color = forced;
        } else {
            role = ThemeColorMap.textRole(original, s, bgRole);
            if (role == ThemeColorMap.NONE
                    && (bgRole == ThemeColorMap.PRIMARY
                    || bgRole == ThemeColorMap.ACCENT
                    || bgRole == ThemeColorMap.ERROR)) {
                // 强调色卡片上的浅色标签（如 #E8DEF8 / #CCC2DC）不一定是纯白，认不出时统一按「强调色上的前景」处理，避免换黄色/绿色后文字糊成一片。
                role = ThemeColorMap.ON_PRIMARY;
            }
            if (role == ThemeColorMap.NONE && bgRole == ThemeColorMap.SECTION) {
                role = ThemeColorMap.ON_SECTION;
            }
            if (role == ThemeColorMap.NONE) {
                // 认不出的文字颜色原样保留，不强行刷成灰色
                applyTypeface(tv, s);
                return;
            }
            color = ThemeColorMap.colorFor(s, role);
        }

        if (bgRole != ThemeColorMap.NONE) {
            int bg = ThemeColorMap.colorFor(s, bgRole);
            if (ThemeSpec.contrast(color, bg) < 2.1f) {
                color = ThemeSpec.bestOn(bg);
            }
        }
        try {
            tv.setTextColor(color);
            if (tv instanceof EditText) {
                ((EditText) tv).setHintTextColor(s.textSecondary);
                tintEditCursor((EditText) tv, s.accent);
            } else {
                ColorStateList hint = (ColorStateList) tv.getTag(R.id.tag_theme_orig_hint);
                if (hint != null) tv.setHintTextColor(hint);
            }
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils", diagErr);
        }
        applyTypeface(tv, s);
    }

    private static int originalTextColor(TextView tv) {
        Integer stored = (Integer) tv.getTag(R.id.tag_theme_orig_text);
        if (stored != null) return stored;
        int color = tv.getCurrentTextColor();
        tv.setTag(R.id.tag_theme_orig_text, color);
        return color;
    }

    private static void applyTypeface(TextView tv, ThemeSpec s) {
        Typeface orig = (Typeface) tv.getTag(R.id.tag_theme_orig_typeface);
        if (orig == null && tv.getTag(R.id.tag_theme_orig_typeface) == null) {
            orig = tv.getTypeface();
            tv.setTag(R.id.tag_theme_orig_typeface, orig == null ? Typeface.DEFAULT : orig);
        }
        boolean bold = tv.getTypeface() != null && tv.getTypeface().isBold();
        try {
            if (s.font == ThemeSpec.FONT_MONO) {
                tv.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
            } else if (s.font == ThemeSpec.FONT_SERIF) {
                tv.setTypeface(Typeface.SERIF, bold ? Typeface.BOLD : Typeface.NORMAL);
            } else {
                tv.setTypeface(orig == null ? Typeface.DEFAULT : orig, bold ? Typeface.BOLD : Typeface.NORMAL);
            }
        } catch (Throwable diagErr) {
            Diag.w("ThemeUtils", diagErr);
        }
    }

    private static void paintIcon(ImageView iv, ThemeSpec s) {
        ColorStateList tint = iv.getImageTintList();
        if (tint != null) {
            Integer stored = (Integer) iv.getTag(R.id.tag_theme_orig_tint);
            int original;
            if (stored != null) {
                original = stored;
            } else {
                original = tint.getDefaultColor();
                iv.setTag(R.id.tag_theme_orig_tint, original);
            }
            int bg = ancestorRole(iv);
            int role = ThemeColorMap.textRole(original, s, bg);
            if (role == ThemeColorMap.NONE
                    && (bg == ThemeColorMap.PRIMARY || bg == ThemeColorMap.ACCENT
                    || bg == ThemeColorMap.ERROR)) {
                role = ThemeColorMap.ON_PRIMARY;
            }
            if (role == ThemeColorMap.NONE && bg == ThemeColorMap.SECTION) {
                role = ThemeColorMap.ON_SECTION;
            }
            if (role != ThemeColorMap.NONE) {
                try {
                    iv.setImageTintList(ColorStateList.valueOf(ThemeColorMap.colorFor(s, role)));
                } catch (Throwable diagErr) {
                    Diag.w("ThemeUtils", diagErr);
                }
            }
            return;
        }
        if (iv.getTag(R.id.tag_theme_icon) != null) {
            try {
                iv.setColorFilter(s.accent);
            } catch (Throwable diagErr) {
                Diag.w("ThemeUtils", diagErr);
            }
        }
    }

    private static int ancestorRole(View v) {
        ViewParent p = v.getParent();
        int depth = 0;
        while (p instanceof View && depth < 6) {
            View pv = (View) p;
            Object tag = pv.getTag(R.id.tag_theme_bg_role);
            if (tag instanceof Integer) {
                int r = (Integer) tag;
                if (r != ThemeColorMap.NONE) return r;
            }
            p = pv.getParent();
            depth++;
        }
        return ThemeColorMap.NONE;
    }
}
