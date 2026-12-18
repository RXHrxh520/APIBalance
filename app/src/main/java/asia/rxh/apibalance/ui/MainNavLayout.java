package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.ThemeUtils;

/**
 * 底部导航的摆放与选中态绘制。
 *
 * <p>从 MainActivity 拆出，保持原有位置枚举（0 底部、1 顶部、2 左侧、3 右侧）
 * 和横竖排布局参数不变，方便独立检查电视/桌面适配时的导航行为。</p>
 */
final class MainNavLayout {

    private MainNavLayout() {
    }

    static void apply(Activity activity) {
        try {
            LinearLayout nav = (LinearLayout) activity.findViewById(R.id.bottom_nav);
            if (nav == null || !(nav.getParent() instanceof LinearLayout)) return;
            LinearLayout root = (LinearLayout) nav.getParent();
            View container = activity.findViewById(R.id.container);
            int pos = AppPrefs.isResponsiveSettings(activity)
                    ? AppPrefs.getSettingsNavPosition(activity) : 0;
            root.removeAllViews();
            boolean horizontalBar = (pos == 0 || pos == 1);
            nav.setOrientation(horizontalBar ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            applyChildLayout(nav, !horizontalBar);
            if (pos == 0) {
                root.setOrientation(LinearLayout.VERTICAL);
                root.addView(container, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
                root.addView(nav, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 56)));
            } else if (pos == 1) {
                root.setOrientation(LinearLayout.VERTICAL);
                root.addView(nav, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 56)));
                root.addView(container, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            } else if (pos == 2) {
                root.setOrientation(LinearLayout.HORIZONTAL);
                root.addView(nav, new LinearLayout.LayoutParams(
                        dp(activity, 72), ViewGroup.LayoutParams.MATCH_PARENT));
                root.addView(container, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            } else {
                root.setOrientation(LinearLayout.HORIZONTAL);
                root.addView(container, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
                root.addView(nav, new LinearLayout.LayoutParams(
                        dp(activity, 72), ViewGroup.LayoutParams.MATCH_PARENT));
            }
        } catch (Throwable diagErr) {
            Diag.w("MainNavLayout", diagErr);
        }
    }

    /** 横排 tab 用 0dp 宽 + weight 平分；竖排必须改成撑满宽 + 0dp 高 + weight，否则宽为 0 不可见也点不到。 */
    private static void applyChildLayout(LinearLayout nav, boolean vertical) {
        for (int i = 0; i < nav.getChildCount(); i++) {
            View child = nav.getChildAt(i);
            LinearLayout.LayoutParams lp;
            if (child.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                lp = (LinearLayout.LayoutParams) child.getLayoutParams();
            } else {
                lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT);
            }
            if (vertical) {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = 0;
            } else {
                lp.width = 0;
                lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            }
            lp.weight = 1f;
            child.setLayoutParams(lp);
        }
    }

    static void highlight(Activity activity, LinearLayout nav, int tab) {
        if (nav == null) return;
        TextView[] texts = new TextView[]{
                (TextView) activity.findViewById(R.id.nav_balance_text),
                (TextView) activity.findViewById(R.id.nav_trend_text),
                (TextView) activity.findViewById(R.id.nav_settings_text)
        };
        ImageView[] icons = new ImageView[]{
                (ImageView) activity.findViewById(R.id.nav_balance_icon),
                (ImageView) activity.findViewById(R.id.nav_trend_icon),
                (ImageView) activity.findViewById(R.id.nav_settings_icon)
        };
        boolean legacy = AppPrefs.isLegacyUi(activity);
        if (texts[2] != null) {
            texts[2].setText(legacy ? activity.getString(R.string.nav_tab_settings)
                    : activity.getString(R.string.mine_title));
        }
        if (icons[2] != null) {
            icons[2].setImageResource(legacy ? R.drawable.ic_settings : R.drawable.ic_person);
        }
        int accent = ThemeUtils.navActive(activity);
        int secondary = ThemeUtils.navInactive(activity);
        for (int i = 0; i < texts.length; i++) {
            boolean active = i == tab;
            if (texts[i] != null) {
                texts[i].setTextColor(active ? accent : secondary);
                texts[i].setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            }
            if (icons[i] != null) {
                icons[i].setColorFilter(active ? accent : secondary);
            }
        }
    }

    private static int dp(Activity activity, int v) {
        return (int) (v * activity.getResources().getDisplayMetrics().density + 0.5f);
    }
}
