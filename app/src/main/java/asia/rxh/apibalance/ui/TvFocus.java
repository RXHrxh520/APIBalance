package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.os.Build;
import android.content.ContextWrapper;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.ThemeUtils;

/**
 * 电视 / 键盘桌面形态的焦点适配。
 *
 * <p>只在需要按键操作的设备上生效：电视（leanback、电视 UI 模式、无触摸屏但有方向键的盒子）、
 * 外接硬件键盘的平板/手机、Chromebook / 桌面模式等。纯触摸手机和平板直接 return，
 * 不改任何焦点、触摸监听或手势。</p>
 *
 * <p>不改 XML、不删任何 OnClickListener / OnTouchListener / 长按手势，只在运行时给可点控件补上
 * 可聚焦、方向键高亮、Tab 走焦与动态子树监听；触摸模式（手指操作）下这些控件不参与焦点，
 * 原有前景波纹会包一层保留，触摸体验不变。</p>
 */
public final class TvFocus {

    private static final String FEATURE_TELEVISION = "android.hardware.type.television";
    private static final String FEATURE_PC = "android.hardware.type.pc";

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

    /**
     * 硬件键盘 / 桌面形态：外接键盘展开（平板、手机、Chromebook），或系统声明 PC 形态。
     * 有触摸屏的设备仍可正常触摸，只是额外启用键盘焦点。
     */
    public static boolean isKeyboardUi(Context c) {
        if (c == null) return false;
        try {
            Configuration cfg = c.getResources().getConfiguration();
            if (cfg.keyboard != Configuration.KEYBOARD_NOKEYS
                    && cfg.hardKeyboardHidden != Configuration.HARDKEYBOARDHIDDEN_YES) {
                return true;
            }
            PackageManager pm = c.getPackageManager();
            return pm != null && pm.hasSystemFeature(FEATURE_PC);
        } catch (Throwable t) {
            Diag.w("TvFocus.isKeyboardUi", t);
        }
        return false;
    }

    /** 当前设备是否需要按键焦点（电视或键盘桌面）。 */
    public static boolean usesKeyFocus(Context c) {
        return isTv(c) || isKeyboardUi(c);
    }

    private static boolean keyFocusActive(View v) {
        if (v == null) return false;
        if (usesKeyFocus(v.getContext())) return true;
        View root = v.getRootView();
        return root != null && root.getTag(R.id.tag_tv_keyboard_active) != null;
    }

    /** 给整棵树补焦点能力；触摸设备什么都不做。 */
    public static void install(View root) {
        if (root == null) return;
        try {
            if (!keyFocusActive(root)) return;
            installTree(root);
            scheduleEnsureFocus(root);
        } catch (Throwable t) {
            Diag.w("TvFocus.install", t);
        }
    }

    /** Activity 根窗口（含底栏等不在 Fragment 里的控件）。 */
    public static void installActivity(final Activity activity) {
        if (activity == null) return;
        try {
            Window w = activity.getWindow();
            if (w == null) return;
            View decor = w.getDecorView();
            if (usesKeyFocus(activity) || decor.getTag(R.id.tag_tv_keyboard_active) != null) {
                activateActivity(activity, decor);
            }
        } catch (Throwable t) {
            Diag.w("TvFocus.installActivity", t);
        }
    }

    /**
     * 硬件键盘事件已经发生但配置没识别出来时的兜底激活：
     * 只补焦点与按键处理，不改变触摸监听和手势。
     */
    public static void activateForKeyboard(Activity activity) {
        if (activity == null) return;
        try {
            Window w = activity.getWindow();
            if (w == null) return;
            activateActivity(activity, w.getDecorView());
        } catch (Throwable t) {
            Diag.w("TvFocus.activateForKeyboard", t);
        }
    }

    private static void activateActivity(final Activity activity, final View decor) {
        if (decor.getTag(R.id.tag_tv_keyboard_active) == null) {
            decor.setTag(R.id.tag_tv_keyboard_active, Boolean.TRUE);
            decor.setOnKeyListener((v, keyCode, event) -> handleDecorKey(activity, keyCode, event));
        }
        if (decor.getTag(R.id.tag_tv_touch_mode_watch) == null) {
            decor.setTag(R.id.tag_tv_touch_mode_watch, Boolean.TRUE);
            decor.getViewTreeObserver().addOnTouchModeChangeListener(inTouchMode -> {
                try {
                    // 手指触摸回到触摸模式：框架会清掉非 touch-mode 焦点，不显示焦点框。
                    if (inTouchMode) return;
                    if (keyFocusActive(decor)) {
                        installTree(decor);
                        scheduleEnsureFocus(decor);
                    }
                } catch (Throwable t) {
                    Diag.w("TvFocus.touchMode", t);
                }
            });
        }
        installTree(decor);
        scheduleEnsureFocus(decor);
    }

    private static boolean handleDecorKey(Activity activity, int keyCode, KeyEvent event) {
        if (event == null || event.getAction() != KeyEvent.ACTION_DOWN
                || event.getRepeatCount() != 0) {
            return false;
        }
        try {
            if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                // 主界面的 Esc 统一由 MainActivity.dispatchKeyEvent 走现有 handleBack 逻辑（含锁屏/返回栈保护）。
                if (activity instanceof MainActivity) return false;
                if (activity instanceof OnboardingActivity) {
                    ((OnboardingActivity) activity).handleKeyboardBack();
                } else if (!activity.isFinishing()) {
                    activity.finish();
                }
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_TAB) {
                return moveFocusByTab(activity, event.isShiftPressed());
            }
        } catch (Throwable t) {
            Diag.w("TvFocus.handleDecorKey", t);
        }
        return false;
    }

    /** Tab / Shift+Tab 走焦：按界面树顺序循环，到末尾自动回到第一个。 */
    public static boolean moveFocusByTab(Activity activity, boolean backward) {
        if (activity == null) return false;
        try {
            Window w = activity.getWindow();
            View decor = w == null ? null : w.getDecorView();
            if (decor == null) return false;
            java.util.List<View> targets = new java.util.ArrayList<>();
            collectFocusables(decor, targets);
            if (targets.isEmpty()) return false;
            View focused = decor.findFocus();
            int idx = targets.indexOf(focused);
            int next;
            if (idx < 0) {
                next = backward ? targets.size() - 1 : 0;
            } else {
                next = (idx + (backward ? -1 : 1) + targets.size()) % targets.size();
            }
            return targets.get(next).requestFocus();
        } catch (Throwable t) {
            Diag.w("TvFocus.moveFocusByTab", t);
        }
        return false;
    }

    private static void collectFocusables(View v, java.util.List<View> out) {
        if (v == null || v.getVisibility() != View.VISIBLE) return;
        if (v.isFocusable() && v.isEnabled() && v.getWidth() > 0 && v.getHeight() > 0) {
            out.add(v);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collectFocusables(g.getChildAt(i), out);
            }
        }
    }

    /** 弹窗显示后调用：补焦点并把初始焦点放到输入框 / 确认按钮上。 */
    public static void installDialog(final Dialog dialog) {
        if (dialog == null || dialog.getWindow() == null) return;
        try {
            Context dc = dialog.getContext();
            Activity owner = findActivity(dc);
            boolean active = usesKeyFocus(dc) || (owner != null && keyFocusActive(owner.getWindow() == null
                    ? null : owner.getWindow().getDecorView()));
            if (!active) return;
            final View decor = dialog.getWindow().getDecorView();
            if (decor.getTag(R.id.tag_tv_keyboard_active) == null) {
                decor.setTag(R.id.tag_tv_keyboard_active, Boolean.TRUE);
                decor.setOnKeyListener((v, keyCode, event) -> {
                    if (keyCode == KeyEvent.KEYCODE_ESCAPE && event != null
                            && event.getAction() == KeyEvent.ACTION_DOWN
                            && event.getRepeatCount() == 0) {
                        try {
                            dialog.dismiss();
                        } catch (Throwable t) {
                            Diag.w("TvFocus.dialogEsc", t);
                        }
                        return true;
                    }
                    return false;
                });
            }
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
        if (view == null || !keyFocusActive(view)) return;
        view.post(() -> {
            try {
                Dialog active = UiDialog.activeForDebug();
                if (active != null && active.isShowing()) return;
                if (!view.isAttachedToWindow() || !view.isShown() || !view.isFocusable()) return;
                if (view.isInTouchMode() && !isTv(view.getContext())) return;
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
     * 按键模式下会和焦点高亮动画串在一起，不会因为适配把原监听顶掉。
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
            if (keyFocusActive(v)) animateFocus(v, hasFocus);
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
                        if (parent.getContext() == null || !keyFocusActive(parent)) return;
                        installTree(child);
                        // 动态页可能先 addView 再 setOnClickListener，下一帧再补扫一次。
                        child.post(() -> {
                            try {
                                if (child.getContext() != null && keyFocusActive(child)) {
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
                        if (parent.getContext() == null || !keyFocusActive(parent)) return;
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
                if (Build.VERSION.SDK_INT >= 26) v.setDefaultFocusHighlightEnabled(false);
                Drawable current = v.getForeground();
                if (current != null) v.setTag(R.id.tag_tv_orig_fg, current);
                applyFocusListener(v);
            }
            // 强调色描边标焦点；原有前景（波纹等）垫在下面保留，触摸反馈不丢失。
            Drawable border = focusBorder(ctx, accent);
            Object origObj = v.getTag(R.id.tag_tv_orig_fg);
            if (origObj instanceof Drawable) {
                v.setForeground(new LayerDrawable(new Drawable[]{(Drawable) origObj, border}));
            } else {
                v.setForeground(border);
            }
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
                    // 键盘桌面仍处于触摸模式时先不抢焦点，等按键退出触摸模式再落焦点。
                    if (root.isInTouchMode() && !isTv(root.getContext())) return;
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