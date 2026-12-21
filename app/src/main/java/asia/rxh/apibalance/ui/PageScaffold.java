package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import asia.rxh.apibalance.util.PressFeedback;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/**
 * 统一页面骨架（v1.6）：所有二级页/独立页都用同一个顶部栏、同样的限宽、同样的底色与返回反馈。
 * 页面 XML 只需要写内容区，代码里调用 {@link #install} 即可，不再各写一套 56dp 标题栏。
 */
public final class PageScaffold {

    public static final int HEADER_HEIGHT_DP = 56;
    public static final int TITLE_SP = 20;

    private PageScaffold() {
    }

    public static LinearLayout install(Activity activity, View root, CharSequence title,
                                       View.OnClickListener back) {
        return install(activity, root, title, back, null, 0, null);
    }

    /**
     * 把标准顶栏插到纵向根布局顶部，并给页面套统一限宽。
     *
     * @param actionText 右侧文字操作（可空）
     * @param actionId   操作控件 ID（0 表示不指定）
     * @param action     操作点击回调（可空）
     */
    public static LinearLayout install(Activity activity, View root, CharSequence title,
                                       View.OnClickListener back, CharSequence actionText,
                                       int actionId, View.OnClickListener action) {
        if (activity == null || root == null) return null;
        // 独立 Activity 的根布局直接挂在 android.R.id.content 下，需要顶栏自己补状态栏安全区；
        // 主界面里的 Fragment 由 MainActivity 的 container 统一补过 top padding，再补一次会多出一条空白。
        boolean standalone = root.getParent() == activity.findViewById(android.R.id.content);
        LinearLayout header = buildHeader(activity, title, back, actionText, actionId, action,
                standalone);
        if (root instanceof LinearLayout) {
            LinearLayout box = (LinearLayout) root;
            box.addView(header, 0, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    UiKit.dp(activity, HEADER_HEIGHT_DP)));
        }
        Adaptive.applyPageWidth(activity, root);
        return header;
    }

    private static LinearLayout buildHeader(Activity activity, CharSequence title,
                                            View.OnClickListener back, CharSequence actionText,
                                            int actionId, View.OnClickListener action,
                                            boolean applyTopInset) {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(UiKit.dp(activity, 8), 0, UiKit.dp(activity, 16), 0);
        header.setTag(R.id.tag_page_header, Boolean.TRUE);

        if (back != null) {
            FrameLayout backBtn = new FrameLayout(activity);
            backBtn.setClickable(true);
            backBtn.setFocusable(false);
            backBtn.setContentDescription(activity.getString(R.string.back_desc));
            ImageView arrow = new ImageView(activity);
            arrow.setImageResource(R.drawable.ic_arrow_back);
            arrow.setColorFilter(ThemeUtils.textPrimary(activity));
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            int icon = UiKit.dp(activity, 24);
            backBtn.addView(arrow, new FrameLayout.LayoutParams(icon, icon, Gravity.CENTER));
            backBtn.setOnClickListener(back);
            PressFeedback.attach(backBtn);
            header.addView(backBtn, new LinearLayout.LayoutParams(
                    UiKit.dp(activity, 48), UiKit.dp(activity, 48)));
        }

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title == null ? "" : title);
        tvTitle.setTextColor(ThemeUtils.textPrimary(activity));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, TITLE_SP);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (back != null) tlp.leftMargin = UiKit.dp(activity, 4);
        else tlp.leftMargin = UiKit.dp(activity, 8);
        header.addView(tvTitle, tlp);

        if (actionText != null && action != null) {
            TextView actionView = new TextView(activity);
            if (actionId != 0) actionView.setId(actionId);
            actionView.setText(actionText);
            actionView.setTextColor(ThemeUtils.accent(activity));
            actionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            actionView.setTypeface(null, Typeface.BOLD);
            actionView.setGravity(Gravity.CENTER);
            actionView.setSingleLine(true);
            actionView.setMinHeight(UiKit.dp(activity, 40));
            actionView.setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 8),
                    UiKit.dp(activity, 12), UiKit.dp(activity, 8));
            actionView.setClickable(true);
            actionView.setFocusable(true);
            actionView.setOnClickListener(action);
            PressFeedback.attach(actionView);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.leftMargin = UiKit.dp(activity, 8);
            header.addView(actionView, alp);
        }

        if (applyTopInset) WindowInsetsUtil.applyTopInset(header);
        return header;
    }
}