package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.ThemeUtils;

/** 引导页步骤页的通用骨架：宽屏/手机/电视/手表的边距、限宽、步骤图标与标题排版。 */
final class OnboardingPageScaffold {

    private OnboardingPageScaffold() {
    }

    static LinearLayout create(OnboardingActivity activity, int step, boolean wideLayout,
            boolean tvLayout, boolean watchLayout, boolean hasRailSteps,
            String title, String subtitle) {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 8);
        if (wideLayout) {
            // 宽屏：正文左对齐并限宽。有左轨时算上轨道与分隔占位，避免 640dp 撑出容器。
            root.setGravity(Gravity.START);
            root.setPadding(pad, dp(activity, 4), pad, pad);
            int width;
            if (hasRailSteps) {
                // 左轨 320 + 页面左右内边距 64 + 轨道右内边距 28 + 分隔线 1 + 分隔线右外边距 28
                int avail = activity.getResources().getConfiguration().screenWidthDp - 441;
                // 窄一点的 expanded（840dp）上可用只有 400dp 左右，正文必须跟着收，不能写死 640
                width = Math.max(280, Math.min(avail, 640));
            } else {
                width = 560;
            }
            root.setLayoutParams(new FrameLayout.LayoutParams(dp(activity, width),
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        } else {
            root.setGravity(Gravity.CENTER_HORIZONTAL);
            root.setPadding(pad, dp(activity, 12), pad, pad);
        }
        final int titleSize = tvLayout ? 30 : watchLayout ? 20 : wideLayout ? 24 : 26;
        final int subSize = tvLayout ? 16 : watchLayout ? 12 : 14;
        final int gravity = wideLayout ? Gravity.START : Gravity.CENTER;

        if (step > 0 && !watchLayout) {
            root.addView(iconTile(activity, stepIcon(step)),
                    new LinearLayout.LayoutParams(dp(activity, 54), dp(activity, 54)));
            View spacer = new View(activity);
            root.addView(spacer, new LinearLayout.LayoutParams(1, dp(activity, 12)));
        }

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextColor(ThemeUtils.textPrimary(activity));
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextSize(titleSize);
        tvTitle.setGravity(gravity);
        root.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(activity);
            tvSub.setText(subtitle);
            tvSub.setTextSize(subSize);
            tvSub.setTextColor(ThemeUtils.textSecondary(activity));
            tvSub.setGravity(gravity);
            tvSub.setPadding(0, dp(activity, 10), 0, dp(activity, 18));
            root.addView(tvSub);
        }
        return root;
    }

    static View iconTile(OnboardingActivity activity, int res) {
        FrameLayout tile = new FrameLayout(activity);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ThemeUtils.accentContainer(activity));
        bg.setCornerRadius(dp(activity, 17));
        tile.setBackground(bg);
        ImageView icon = new ImageView(activity);
        icon.setImageResource(res);
        icon.setColorFilter(ThemeUtils.accent(activity));
        tile.addView(icon, new FrameLayout.LayoutParams(dp(activity, 28), dp(activity, 28), Gravity.CENTER));
        return tile;
    }

    private static int stepIcon(int step) {
        switch (step) {
            case 1: return R.drawable.ic_n_globe;
            case 2: return R.drawable.ic_shield;
            case 3: return R.drawable.ic_n_tune;
            case 4: return R.drawable.ic_permission;
            case 5: return R.drawable.ic_n_palette;
            default: return R.drawable.ic_check_circle;
        }
    }

    private static int dp(OnboardingActivity activity, int v) {
        return (int) (v * activity.getResources().getDisplayMetrics().density + 0.5f);
    }
}
