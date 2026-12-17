package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.ThemeUtils;

/**
 * 电视 / 遥控器焦点适配。
 *
 * <p>只在电视形态下生效（leanback、电视 UI 模式、或没有触摸屏但有方向键的设备）。
 * 手机和平板直接 return，不改任何焦点、触摸监听或手势：触摸用户看到的行为和原来完全一致。</p>
 *
 * <p>电视上没有触摸，原来 {@code focusable="false"} 的可点控件全部摸不到。
 * 这里不改 XML、不删任何 OnClickListener / OnTouchListener / 长按手势，只在运行时给可点控件补上
 * 可聚焦、方向键高亮和焦点记忆，并监听动态添加的子树（列表刷新、弹窗选项、筛选网格）。</p>
 */
public final class TvFocus {

    private static final String FEATURE_TELEVISION = "android.hardware.type.television";

    private TvFocus() {
    }

    /** 是否走遥控器/方向键交互。电视之外，无触摸屏但有方向键的盒子也一并覆盖。 */
    public static boolean isTv(Context c) {
        if (c == null) return false;
        if (Adaptive.isTv(c)) return true;
        try {
            PackageManager pm = c.getPackageManager();
            if (pm == null) return false;
            if (pm.hasSystemFeature(FEATURE_TELEVISION)) return true;
            if (!pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)) {
                Configuration cfg = c.getResources().getConfiguration();
                return cfg.navigation == Configuration.NAVIGATION_DPAD
                        || cfg.navigation == Configuration.NAVIGATION_TRACKBALL;
            }
        } catch (Throwable t) {
            Diag.w("TvFocus.isTv", t);
        }
        return false;
    }

    /** 给整棵树补焦点能力；非电视环境什么都不做。 */
    public static void install(View root) {
        if (root == null) return;
        try {
            if (!isTv(root.getContext())) return;
            installTree(root);
            scheduleEnsureFocus(root);
        } catch (Throwable t) {
            Diag.w("TvFocus.install", t);
        }
    }

    /** Activity 根窗口（含底栏等不在 Fragment 里的控件）。 */
    public static void installActivity(Activity activity) {
        if (activity == null || !isTv(activity)) return;
        try {
            android.view.Window w = activity.getWindow();
            if (w == null) return;
            install(w.getDecorView());
        } catch (Throwable t) {
            Diag.w("TvFocus.installActivity", t);
        }
    }

    /** 弹窗显示后调用：补焦点并把初始焦点放到输入框 / 确认按钮上。 */
    public static void installDialog(final Dialog dialog) {
        if (dialog == null || dialog.getWindow() == null) return;
        try {
            if (!isTv(dialog.getContext())) return;
            final View decor = dialog.getWindow().getDecorView();
            installTree(decor);
            decor.post(() -> {
                try {
                    if (!dialog.isShowing()) return;
                    View target = findDialogTarget(decor);
                    if (target != null && target.requestFocus()) return;
                    if (decor.findFocus() == null) {
                        View first = findFirstFocusable(decor, false);
                        if (first != null) first.requestFocus();
                    }
                } catch (Throwable t) {
                    Diag.w("TvFocus.installDialog", t);
                }
            });
        } catch (Throwable t) {
            Diag.w("TvFocus.installDialog", t);
        }
    }

    /** 弹窗关闭后把焦点还给打开前的控件；如果马上又弹了新弹窗则不抢。 */
    public static void restoreFocus(final View view) {
        if (view == null || !isTv(view.getContext())) return;
        view.post(() -> {
            try {
                Dialog active = UiDialog.activeForDebug();
                if (active != null && active.isShowing()) return;
                if (!view.isAttachedToWindow() || !view.isShown() || !view.isFocusable()) return;
                view.requestFocus();
            } catch (Throwable t) {
                Diag.w("TvFocus.restoreFocus", t);
            }
        });
    }

    /** 从 ContextThemeWrapper 里取 Activity。 */
    public static Activity findActivity(Context c) {
        Context cur = c;
        while (cur instanceof ContextWrapper) {
            if (cur instanceof Activity) return (Activity) cur;
            Context next = ((ContextWrapper) cur).getBaseContext();
            if (next == null || next == cur) break;
            cur = next;
        }
        return null;
    }

    /**
     * 绑定业务自己的焦点监听（例如昵称失焦保存）。
     * 电视模式下会和焦点高亮动画串在一起，不会因为适配把原监听顶掉。
     */
    public static void bindFocusChangeListener(View view, View.OnFocusChangeListener business) {
        if (view == null) return;
        view.setTag(R.id.tag_tv_business_focus, business);
        applyFocusListener(view);
    }

    private static void applyFocusListener(final View view) {
        final Object business = view.getTag(R.id.tag_tv_business_focus);
        view.setOnFocusChangeListener((v, hasFocus) -> {
            if (business instanceof View.OnFocusChangeListener) {
                ((View.OnFocusChangeListener) business).onFocusChange(v, hasFocus);
            }
            if (isTv(v.getContext())) animateFocus(v, hasFocus);
        });
    }

    private static void installTree(final View view) {
        if (view == null) return;
        if (view.isClickable() || view.isLongClickable()) decorate(view);
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        if (group.getTag(R.id.tag_tv_hierarchy) == null) {
            group.setTag(R.id.tag_tv_hierarchy, Boolean.TRUE);
            group.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                @Override
                public void onChildViewAdded(final View parent, final View child) {
                    try {
                        if (parent.getContext() == null || !isTv(parent.getContext())) return;
                        installTree(child);
                        // 动态页可能先 addView 再 setOnClickListener，下一帧再补扫一次。
                        child.post(() -> {
                            try {
                                if (child.getContext() != null && isTv(child.getContext())) {
                                    installTree(child);
                                }
                                scheduleEnsureFocus(parent.getRootView());
                            } catch (Throwable t) {
                                Diag.w("TvFocus.childPost", t);
                            }
                        });
                        scheduleEnsureFocus(parent.getRootView());
                    } catch (Throwable t) {
                        Diag.w("TvFocus.onChildAdded", t);
                    }
                }

                @Override
                public void onChildViewRemoved(final View parent, View child) {
                    try {
                        if (parent.getContext() == null || !isTv(parent.getContext())) return;
                        // 筛选/刷新会整块重建子项：原焦点被移走后优先落回同一容器的新控件，
                        // 而不是跳回页面顶部的返回键。
                        parent.post(() -> {
                            try {
                                View decor = parent.getRootView();
                                View focused = decor == null ? null : decor.findFocus();
                                if (focused != null && focused.isShown()) return;
                                View target = findFirstFocusable(parent, true);
                                if (target == null && decor != null) {
                                    target = findFirstFocusable(decor, true);
                                }
                                if (target != null) target.requestFocus();
                            } catch (Throwable t) {
                                Diag.w("TvFocus.refocus", t);
                            }
                        });
                    } catch (Throwable t) {
                        Diag.w("TvFocus.onChildRemoved", t);
                    }
                }
            });
        }
        for (int i = 0; i < group.getChildCount(); i++) installTree(group.getChildAt(i));
    }

    private static void decorate(final View v) {
        try {
            Context ctx = v.getContext();
            int accent = ThemeUtils.accent(ctx);
            Object prev = v.getTag(R.id.tag_tv_focus);
            if (prev instanceof Integer && ((Integer) prev) == accent) return;
            boolean first = !(prev instanceof Integer);
            if (first) {
                if (v instanceof EditText) {
                    v.setFocusable(true);
                } else {
                    v.setFocusable(true);
                    v.setFocusableInTouchMode(false);
                }
                v.setDefaultFocusHighlightEnabled(false);
                applyFocusListener(v);
            }
            // 电视模式下统一用强调色描边标焦点（原波纹只对触摸有意义，这里只动电视分支）。
            v.setForeground(focusBorder(ctx, accent));
            v.setTag(R.id.tag_tv_focus, accent);
        } catch (Throwable t) {
            Diag.w("TvFocus.decorate", t);
        }
    }

    private static Drawable focusBorder(Context c, int accent) {
        float d = c.getResources().getDisplayMetrics().density;
        GradientDrawable on = new GradientDrawable();
        on.setShape(GradientDrawable.RECTANGLE);
        on.setColor((accent & 0x00FFFFFF) | 0x26000000);
        on.setCornerRadius(14f * d);
        on.setStroke(Math.max(2, Math.round(3f * d)), accent);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, on);
        sl.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
        return sl;
    }

    private static void animateFocus(View view, boolean focused) {
        if (view instanceof EditText) return;
        int screenW = view.getResources().getDisplayMetrics().widthPixels;
        boolean wide = screenW > 0 && view.getWidth() > screenW * 0.65f;
        float target = focused ? (wide ? 1.02f : 1.05f) : 1f;
        view.animate().cancel();
        view.animate().scaleX(target).scaleY(target)
                .setDuration(focused ? 110L : 180L).start();
    }

    private static void scheduleEnsureFocus(final View root) {
        if (root == null) return;
        try {
            if (root.getTag(R.id.tag_tv_focus_pending) != null) return;
            root.setTag(R.id.tag_tv_focus_pending, Boolean.TRUE);
            root.post(() -> {
                try {
                    root.setTag(R.id.tag_tv_focus_pending, null);
                    if (root.getWindowToken() == null) return;
                    View focused = root.findFocus();
                    if (focused != null && focused.isShown()) return;
                    View target = findFirstFocusable(root, true);
                    if (target != null) target.requestFocus();
                } catch (Throwable t) {
                    Diag.w("TvFocus.ensureFocus", t);
                }
            });
        } catch (Throwable t) {
            Diag.w("TvFocus.scheduleEnsureFocus", t);
        }
    }

    private static View findDialogTarget(View decor) {
        View edit = findFirstEditText(decor);
        if (edit != null) return edit;
        View pos = decor.findViewById(R.id.dialog_positive);
        if (pos != null && pos.getVisibility() == View.VISIBLE
                && pos.isFocusable() && pos.isEnabled()) {
            return pos;
        }
        return findFirstFocusable(decor, false);
    }

    private static View findFirstEditText(View v) {
        if (v == null || v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof EditText && v.isFocusable() && v.isEnabled()) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View hit = findFirstEditText(g.getChildAt(i));
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static View findFirstFocusable(View v, boolean requireSize) {
        if (v == null || v.getVisibility() != View.VISIBLE) return null;
        if (v.isFocusable() && v.isEnabled()
                && (!requireSize || (v.getWidth() > 0 && v.getHeight() > 0))) {
            return v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View hit = findFirstFocusable(g.getChildAt(i), requireSize);
                if (hit != null) return hit;
            }
        }
        return null;
    }
}