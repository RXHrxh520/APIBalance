/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.ThemeUtils;

/**
 * 设置页就地搜索（新旧设置共用）：
 * 只负责把输入转交给 SettingsVisibility，行文本收集、分类筛选、专业模式隐藏都在同一处处理。
 */
public final class SettingsSearchBar {

    private SettingsSearchBar() {
    }

    public static void attach(final SettingsFragment host, final View root,
                              final SettingsVisibility visibility) {
        final Activity act = host == null ? null : host.getActivity();
        if (act == null || root == null || visibility == null) return;
        final EditText input = root.findViewById(R.id.et_settings_search_inline);
        if (input == null) return;
        ThemeUtils.searchField(input);

        final View body = root.findViewById(R.id.settings_body);
        if (body instanceof LinearLayout) {
            final TextView empty = new TextView(act);
            empty.setText(R.string.settings_search_empty);
            empty.setTextSize(13f);
            empty.setGravity(Gravity.CENTER);
            empty.setTextColor(ThemeUtils.textSecondary(act));
            empty.setPadding(0, dp(act, 16), 0, dp(act, 16));
            empty.setVisibility(View.GONE);
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ((LinearLayout) body).addView(empty, Math.min(1, ((LinearLayout) body).getChildCount()), lp);
            visibility.setEmptyView(empty);
        }

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable e) {
                visibility.setQuery(e == null ? "" : e.toString());
            }
        });
    }

    private static int dp(Activity act, int value) {
        return Math.round(value * act.getResources().getDisplayMetrics().density);
    }
}
