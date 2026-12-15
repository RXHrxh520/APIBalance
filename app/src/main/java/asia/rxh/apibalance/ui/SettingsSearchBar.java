/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.SettingsCatalog;
import asia.rxh.apibalance.util.ThemeUtils;

/**
 * 老版设置页的搜索：一整页几十行，滚着找太费劲。
 * 这里不新建页面，只在列表顶部插一个输入框，输入时就地隐藏不匹配的行。
 * 行原本因为专业模式/分类过滤而隐藏的，搜索也不会把它翻出来。
 */
public final class SettingsSearchBar {

    private SettingsSearchBar() {
    }

    public static void attach(final Activity act, final View root, final View body) {
        if (act == null || root == null || !(body instanceof LinearLayout)) return;
        final LinearLayout list = (LinearLayout) body;

        // 每行的可搜索文本 = 行内所有文字（标题 + 副标题），一次性收集，输入时只做包含判断
        final Map<View, String> corpus = new LinkedHashMap<View, String>();
        final Map<View, Integer> baseVisible = new LinkedHashMap<View, Integer>();
        String pkg = act.getPackageName();
        for (String name : SettingsCatalog.ALL_ROWS) {
            int rid = act.getResources().getIdentifier(name, "id", pkg);
            if (rid == 0) continue;
            View row = root.findViewById(rid);
            if (row == null) continue;
            corpus.put(row, collect(row));
            baseVisible.put(row, row.getVisibility());
        }
        if (corpus.isEmpty()) return;

        // 搜索时分类标题会悬在空行上面，先收起来
        final List<View> headers = new ArrayList<View>();
        for (int i = 1; i <= 7; i++) {
            int sid = act.getResources().getIdentifier("sec_hdr_" + i, "id", pkg);
            if (sid == 0) continue;
            View h = root.findViewById(sid);
            if (h != null) {
                headers.add(h);
                baseVisible.put(h, h.getVisibility());
            }
        }

        // 和设置首页的搜索框同一套长相：描边容器 + 左侧放大镜 + 无底色的输入区。
        // 直接把描边画在 EditText 上时，系统会拿主题的 editTextBackground 再叠一层深色描边，
        // 所以这里把描边放在外层容器上，EditText 只保留纯文字。
        LinearLayout searchBox = new LinearLayout(act);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackgroundResource(R.drawable.bg_input_field);
        int pad = dp(act, 16);
        searchBox.setPadding(pad, 0, pad, 0);

        android.widget.ImageView mag = new android.widget.ImageView(act);
        mag.setImageResource(R.drawable.ic_search);
        mag.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        searchBox.addView(mag, new LinearLayout.LayoutParams(dp(act, 20), dp(act, 20)));

        final EditText input = new EditText(act);
        input.setHint(R.string.settings_search_hint);
        input.setTextSize(14);
        input.setSingleLine(true);
        input.setBackground(null);
        input.setTextColor(ThemeUtils.textPrimary(act));
        input.setHintTextColor(act.getResources().getColor(R.color.text_hint, act.getTheme()));
        input.setPadding(dp(act, 10), 0, 0, 0);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        searchBox.addView(input, inputLp);

        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48));
        boxLp.topMargin = dp(act, 12);
        boxLp.bottomMargin = dp(act, 12);
        list.addView(searchBox, 0, boxLp);

        final TextView empty = new TextView(act);
        empty.setText(R.string.settings_search_empty);
        empty.setTextSize(13);
        empty.setGravity(Gravity.CENTER);
        empty.setTextColor(ThemeUtils.textSecondary(act));
        empty.setPadding(0, dp(act, 16), 0, dp(act, 16));
        empty.setVisibility(View.GONE);
        LinearLayout.LayoutParams emptyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        list.addView(empty, 1, emptyLp);

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                filter(e == null ? "" : e.toString());
            }

            private void filter(String raw) {
                String q = raw.trim().toLowerCase(Locale.ROOT);
                boolean searching = !q.isEmpty();
                int shown = 0;
                for (Map.Entry<View, String> entry : corpus.entrySet()) {
                    View row = entry.getKey();
                    Integer base = baseVisible.get(row);
                    boolean baseOn = base == null || base == View.VISIBLE;
                    if (!searching) {
                        row.setVisibility(baseOn ? View.VISIBLE : View.GONE);
                        shown = -1; // 不在搜索状态，不用算空态
                        continue;
                    }
                    boolean hit = baseOn && entry.getValue().contains(q);
                    row.setVisibility(hit ? View.VISIBLE : View.GONE);
                    if (hit) shown++;
                }
                for (View h : headers) {
                    if (searching) {
                        h.setVisibility(View.GONE);
                    } else {
                        Integer base = baseVisible.get(h);
                        h.setVisibility(base == null ? View.VISIBLE : base);
                    }
                }
                empty.setVisibility(searching && shown == 0 ? View.VISIBLE : View.GONE);
            }
        });
    }

    /** 收集一行里的全部文字，用于匹配。 */
    private static String collect(View v) {
        StringBuilder sb = new StringBuilder();
        appendText(v, sb);
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private static void appendText(View v, StringBuilder sb) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.length() > 0) sb.append(t).append(' ');
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) appendText(g.getChildAt(i), sb);
        }
    }

    private static int dp(Activity act, int value) {
        return Math.round(value * act.getResources().getDisplayMetrics().density);
    }
}