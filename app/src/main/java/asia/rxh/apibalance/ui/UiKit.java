package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.util.PressFeedback;
import asia.rxh.apibalance.util.ThemeUtils;

/**
 * 统一界面组件库（v1.6）：卡片、列表行、图标底座、分组标题、加载骨架和空态都从这里取。
 * 新页面只写业务内容，不再各自手搓 padding / 字号 / 图标底色，避免越堆越乱。
 */
public final class UiKit {

    /** 分类/状态图标的多色色板：和设置首页一致，不随主题强调色变。 */
    public static final int[] PALETTE = {
            0xFF6750A4, 0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B,
            0xFFEF4444, 0xFF8B5CF6, 0xFFEC4899, 0xFF14B8A6};

    private UiKit() {
    }

    public static int dp(Context c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    /** 标准卡片容器：内容纵向排列，圆角/描边走主题画笔。 */
    public static LinearLayout card(Context c) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_balance);
        return card;
    }

    /** 36dp 彩色圆角图标底座，替代直接光秃秃摆一个 24dp 单色图标。 */
    public static FrameLayout iconBadge(Context c, int iconRes, int color) {
        FrameLayout badge = new FrameLayout(c);
        int size = dp(c, 36);
        GradientDrawable bg = new GradientDrawable();
        int card = cardColor(c, color);
        bg.setColor(ThemeSpec.blend(card, color, ThemeUtils.isDark(c) ? 0.28f : 0.14f));
        bg.setCornerRadius(dp(c, 11));
        badge.setBackground(bg);
        ImageView icon = new ImageView(c);
        icon.setImageResource(iconRes);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ThemeUtils.tintIconFixed(icon, color);
        int iconSize = dp(c, 20);
        badge.addView(icon, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        badge.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        return badge;
    }

    private static int cardColor(Context c, int fallback) {
        try {
            return ThemeUtils.cardBg(c);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    /** 列表行构建结果：标题/副标题可继续绑定 ID 或更新文本。 */
    public static final class Row {
        public final LinearLayout view;
        public final TextView title;
        public final TextView desc;
        public final View trailing;

        Row(LinearLayout view, TextView title, TextView desc, View trailing) {
            this.view = view;
            this.title = title;
            this.desc = desc;
            this.trailing = trailing;
        }
    }

    public static Row row(Context c, int iconRes, int color, CharSequence title,
                          CharSequence desc, View trailing, boolean chevron) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setMinimumHeight(dp(c, 64));
        int ph = dp(c, 14);
        int pv = dp(c, 12);
        card.setPadding(ph, pv, ph, pv);
        card.setBackgroundResource(R.drawable.bg_card_balance);
        card.setClickable(false);
        card.setFocusable(false);

        if (iconRes != 0) {
            FrameLayout badge = iconBadge(c, iconRes, color);
            card.addView(badge, new LinearLayout.LayoutParams(dp(c, 36), dp(c, 36)));
        }

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView tvTitle = new TextView(c);
        tvTitle.setText(title == null ? "" : title);
        tvTitle.setTextColor(ThemeUtils.textPrimary(c));
        tvTitle.setTextSize(15f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setLineSpacing(dp(c, 1), 1.05f);
        tvTitle.setIncludeFontPadding(true);
        texts.addView(tvTitle);

        TextView tvDesc = null;
        if (desc != null && desc.length() > 0) {
            tvDesc = new TextView(c);
            tvDesc.setText(desc);
            tvDesc.setTextColor(ThemeUtils.textSecondary(c));
            tvDesc.setTextSize(12f);
            tvDesc.setLineSpacing(dp(c, 2), 1.16f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = dp(c, 2);
            texts.addView(tvDesc, dlp);
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (iconRes != 0) tlp.leftMargin = dp(c, 14);
        card.addView(texts, tlp);

        View tail = trailing;
        if (tail == null && chevron) {
            ImageView arrow = new ImageView(c);
            arrow.setImageResource(R.drawable.ic_chevron_right);
            arrow.setColorFilter(ThemeUtils.textDisabled(c));
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(c, 20), dp(c, 20));
            alp.leftMargin = dp(c, 8);
            card.addView(arrow, alp);
            tail = arrow;
        } else if (tail != null) {
            if (tail.getLayoutParams() == null) {
                LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                vlp.leftMargin = dp(c, 10);
                card.addView(tail, vlp);
            } else {
                card.addView(tail);
            }
        }
        return new Row(card, tvTitle, tvDesc, tail);
    }

    /** 卡片底部间距（10dp），统一列表节奏。 */
    public static LinearLayout.LayoutParams cardLp(Context c, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, bottomDp);
        return lp;
    }

    /** 分组小标题：12sp 强调色大写感，放在卡片上方。 */
    public static TextView sectionTitle(Context c, CharSequence text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(ThemeUtils.accent(c));
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setLetterSpacing(0.08f);
        return tv;
    }

    /** 可点击的卡片行统一挂按压反馈（不依赖系统 Ripple，动态创建的卡片也有动画）。 */
    public static void clickable(View view, View.OnClickListener listener) {
        view.setClickable(true);
        view.setFocusable(true);
        view.setOnClickListener(listener);
        PressFeedback.attach(view);
    }

    /** 普通主操作按钮（无圆角依赖 XML 背景渐变，会跟随主题强调色）。 */
    public static TextView primaryButton(Context c, CharSequence text) {
        TextView btn = new TextView(c);
        btn.setText(text);
        btn.setTextSize(15f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setMinHeight(dp(c, 48));
        btn.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        btn.setBackgroundResource(R.drawable.bg_gradient_button);
        btn.setTextColor(c.getColor(R.color.text_on_primary));
        btn.setClickable(true);
        btn.setFocusable(true);
        return btn;
    }

    /** 次要操作按钮：卡片色底 + 正文色。 */
    public static TextView secondaryButton(Context c, CharSequence text) {
        TextView btn = new TextView(c);
        btn.setText(text);
        btn.setTextSize(15f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setMinHeight(dp(c, 48));
        btn.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        btn.setBackgroundResource(R.drawable.bg_card_balance);
        btn.setTextColor(ThemeUtils.textPrimary(c));
        btn.setClickable(true);
        btn.setFocusable(true);
        return btn;
    }

    /** 贡献者/列表加载骨架：先占位，网络再慢也不会白屏空荡荡。 */
    public static LinearLayout skeletonRow(Context c) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
        card.setBackgroundResource(R.drawable.bg_card_balance);

        View avatar = new View(c);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(skeletonColor(c));
        avatar.setBackground(circle);
        card.addView(avatar, new LinearLayout.LayoutParams(dp(c, 54), dp(c, 54)));

        LinearLayout lines = new LinearLayout(c);
        lines.setOrientation(LinearLayout.VERTICAL);
        lines.setPadding(dp(c, 14), 0, 0, 0);
        int[] widths = {0, 0, 0};
        for (int i = 0; i < 3; i++) {
            View line = new View(c);
            GradientDrawable bar = new GradientDrawable();
            bar.setColor(skeletonColor(c));
            bar.setCornerRadius(dp(c, 5));
            line.setBackground(bar);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    i == 2 ? 0 : (i == 0 ? dp(c, 120) : dp(c, 84)),
                    dp(c, i == 0 ? 14 : 10));
            lp.topMargin = i == 0 ? 0 : dp(c, 9);
            if (i == 2) lp.weight = 1;
            lines.addView(line, lp);
        }
        card.addView(lines, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return card;
    }

    private static int skeletonColor(Context c) {
        return ThemeSpec.blend(ThemeUtils.cardBg(c),
                c.getColor(R.color.text_hint), ThemeUtils.isDark(c) ? 0.22f : 0.12f);
    }

    /** 空态/错误态：图标、主文案、副文案、可选重试按钮。 */
    public static LinearLayout stateCard(Context c, int iconRes, int color,
                                         CharSequence title, CharSequence desc,
                                         CharSequence actionText,
                                         View.OnClickListener action) {
        LinearLayout box = card(c);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(c, 20), dp(c, 28), dp(c, 20), dp(c, 28));
        if (iconRes != 0) {
            FrameLayout badge = iconBadge(c, iconRes, color);
            box.addView(badge, new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));
        }
        TextView tvTitle = new TextView(c);
        tvTitle.setText(title);
        tvTitle.setGravity(Gravity.CENTER);
        tvTitle.setTextSize(15f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(ThemeUtils.textPrimary(c));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(c, 14);
        box.addView(tvTitle, tlp);

        if (desc != null && desc.length() > 0) {
            TextView tvDesc = new TextView(c);
            tvDesc.setText(desc);
            tvDesc.setGravity(Gravity.CENTER);
            tvDesc.setTextSize(12.5f);
            tvDesc.setLineSpacing(dp(c, 2), 1.18f);
            tvDesc.setTextColor(ThemeUtils.textSecondary(c));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = dp(c, 6);
            box.addView(tvDesc, dlp);
        }
        if (actionText != null && action != null) {
            TextView btn = secondaryButton(c, actionText);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = dp(c, 16);
            box.addView(btn, blp);
            clickable(btn, action);
        }
        return box;
    }
}