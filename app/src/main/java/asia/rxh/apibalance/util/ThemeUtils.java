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
                int[] colors = GradientCompat.colors(g);
                if (colors != null && colors.length >= 2) {
                    // 不再只认 #6750A4/#4F378B：粉色、蓝色等主题的默认渐变也要能被替换，
                    // 否则在主题中心选过强调色后，主按钮会停在主题自带的旧颜色上。
                    int r0 = ThemeColorMap.backgroundRole(colors[0], s);
                    int r1 = ThemeColorMap.backgroundRole(colors[colors.length - 1], s);
                    if ((r0 == ThemeColorMap.PRIMARY || r0 == ThemeColorMap.ACCENT)
                            && (r1 == ThemeColorMap.PRIMARY || r1 == ThemeColorMap.ACCENT)) {
                        GradientDrawable ng = new GradientDrawable(
                                GradientDrawable.Orientation.TL_BR, new int[]{accent, accentEnd});
                        ng.setCornerRadius(GradientCompat.cornerRadius(g));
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
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (ThemeSpec.isLight(s.section)) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            // LIGHT_NAVIGATION_BAR 是 Android 8（API 26）才有的标志位，低版本不要碰
            if (Build.VERSION.SDK_INT >= 26) {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                if (ThemeSpec.isLight(s.bg)) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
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
            // edge-to-edge 下窗口不会被系统自动顶起；把 IME 高度并进底部内边距，
            // 否则输入框 / 底部按钮会被键盘盖住。
            int imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom;
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, imeBottom));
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
        Drawable original = ThemeDrawablePainter.originalBackground(v);
        if (original != null) {
            ThemeDrawablePainter.Painted painted =
                    ThemeDrawablePainter.paintDrawable(ThemeDrawablePainter.copy(original, v), s, v);
            if (painted != null) {
                v.setBackground(painted.drawable);
                bgRole = painted.role;
            } else {
                v.setBackground(ThemeDrawablePainter.copy(original, v));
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
