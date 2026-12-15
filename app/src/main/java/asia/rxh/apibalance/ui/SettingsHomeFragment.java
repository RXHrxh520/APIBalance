package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.SettingsCatalog;
import asia.rxh.apibalance.util.DevGate;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.EditText;
import android.text.Editable;
import android.text.TextWatcher;

/** 设置首页：单列大分类 + 搜索；导航位置开关只影响主界面底部标签栏。 */
public class SettingsHomeFragment extends Fragment {

    private View content;
    private java.util.List<SearchItem> searchItems;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;

    @Override
    public void onDestroyView() {
        if (pendingSearch != null) searchHandler.removeCallbacks(pendingSearch);
        pendingSearch = null;
        searchItems = null;
        super.onDestroyView();
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // 设置页固定单列：导航位置只作用于主界面底部标签栏。
        View view = inflater.inflate(R.layout.fragment_settings_home, container, false);
        content = view;
        bindContent(view);
        applyTheme(view);
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        // 主题中心返回后 Fragment 不一定重建；分类页会重刷，首页也必须一起刷。
        if (content != null) applyTheme(content);
        // 在关于页连点版本号开启调试后，回到这里要立刻出现入口，不能等重建。
        if (content != null) bindDevEntry(content);
    }

    /** 隐藏的调试入口：只有 Dev 模式开启时才存在，平时是一个 GONE 的占位。 */
    private void bindDevEntry(View view) {
        View dev = view.findViewById(R.id.dev_entry);
        if (dev == null) return;
        if (DevGate.isEnabled(getActivity())) {
            dev.setVisibility(View.VISIBLE);
            dev.setOnClickListener(v -> startActivity(
                    new android.content.Intent(getActivity(), DevPanelActivity.class)));
        } else {
            dev.setVisibility(View.GONE);
        }
    }

    private void applyTheme(View view) {
        ThemeUtils.apply(view);
        // 返回箭头不属于分类图标，单独用正文色。
        View back = view.findViewById(R.id.settings_home_back);
        if (back instanceof android.widget.ImageView) {
            ((android.widget.ImageView) back).setColorFilter(ThemeUtils.textPrimary(getActivity()));
        }
    }

    /** 分类卡片全部按 SettingsCatalog 生成，标题/副标题/图标/顺序只有一处来源。 */
    private void buildGroups(View view) {
        LinearLayout box = view.findViewById(R.id.settings_groups);
        if (box == null || getActivity() == null) return;
        // 分类图标保持原来的多色，不跟随主题变色；点按只走行背景的 ripple。
        final int[] palette = {0xFF6750A4, 0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B,
                0xFFEF4444, 0xFF8B5CF6, 0xFFEC4899, 0xFF14B8A6};
        box.removeAllViews();
        for (int i = 0; i < SettingsCatalog.GROUPS.length; i++) {
            final String group = SettingsCatalog.GROUPS[i];

            LinearLayout card = new LinearLayout(getActivity());
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(android.view.Gravity.CENTER_VERTICAL);
            int pad = dp(16);
            card.setPadding(pad, dp(12), pad, dp(12));
            card.setBackgroundResource(R.drawable.bg_card_balance);
            card.setForeground(getResources().getDrawable(R.drawable.bg_ripple_24, null));
            card.setClickable(true);
            card.setFocusable(true);

            android.widget.ImageView icon = new android.widget.ImageView(getActivity());
            icon.setImageResource(SettingsCatalog.GROUP_ICONS[i]);
            icon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            ThemeUtils.tintIconFixed(icon, palette[i % palette.length]);
            card.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));

            LinearLayout texts = new LinearLayout(getActivity());
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(getActivity());
            title.setText(SettingsCatalog.GROUP_TITLES[i]);
            title.setTextSize(16f);
            title.getPaint().setFakeBoldText(true);
            title.setTextColor(ThemeUtils.textPrimary(getActivity()));
            TextView sub = new TextView(getActivity());
            sub.setText(SettingsCatalog.GROUP_SUBTITLES[i]);
            sub.setTextSize(12f);
            sub.setLineSpacing(0f, 1.15f);
            sub.setTextColor(ThemeUtils.textSecondary(getActivity()));
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2);
            texts.addView(title);
            texts.addView(sub, subLp);

            LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            textLp.leftMargin = dp(14);
            card.addView(texts, textLp);

            card.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.showSettingsGroup(group);
            });

            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = dp(10);
            box.addView(card, cardLp);
        }
    }

    private void bindContent(View view) {
        View back = view.findViewById(R.id.settings_home_back);
        if (back != null) {
            // 首页是根页面时没有可返回的栈，不能留一个点了没反应的箭头；从其他页面推进来时仍然显示返回。
            boolean canGoBack = getFragmentManager() != null
                    && getFragmentManager().getBackStackEntryCount() > 0;
            back.setVisibility(canGoBack ? View.VISIBLE : View.GONE);
            if (canGoBack) {
                back.setOnClickListener(x -> getFragmentManager().popBackStack());
            }
        }
        bindDevEntry(view);

        buildGroups(view);
        bindSearch(view);
    }

    private void bindSearch(View view) {
        final EditText search = view.findViewById(R.id.et_settings_search);
        final LinearLayout results = view.findViewById(R.id.settings_search_results);
        if (search == null || results == null) return;
        ThemeUtils.searchField(search);
        final LinearLayout groups = view.findViewById(R.id.settings_groups);
        searchItems = buildSearchItems();
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                final String q = e.toString().trim().toLowerCase(java.util.Locale.getDefault());
                if (pendingSearch != null) searchHandler.removeCallbacks(pendingSearch);
                if (q.isEmpty()) {
                    results.setVisibility(View.GONE);
                    results.removeAllViews();
                    showGroups(groups, View.VISIBLE);
                    return;
                }
                showGroups(groups, View.GONE);
                pendingSearch = () -> {
                    if (!isAdded() || getActivity() == null) return;
                    renderSearchResults(results, q);
                };
                // 每次按键都重建整页索引会拖慢主线程，合并输入后再过滤。
                searchHandler.postDelayed(pendingSearch, 160);
            }
        });
    }

    private void renderSearchResults(LinearLayout results, String q) {
        results.removeAllViews();
        results.setVisibility(View.VISIBLE);
        java.util.List<SearchItem> items = searchItems;
        if (items == null) return;
        int shown = 0;
        for (SearchItem item : items) {
            if (shown >= 14) break;
            if (!item.label.toLowerCase(java.util.Locale.getDefault()).contains(q)) continue;
            final SearchItem hit = item;
            TextView row = new TextView(getActivity());
            row.setText(item.groupTitle + (item.row == null ? "" : " · " + item.label));
            row.setTextSize(14);
            row.setTextColor(ThemeUtils.textPrimary(getActivity()));
            row.setPadding(dp(16), dp(13), dp(16), dp(13));
            android.graphics.drawable.GradientDrawable bg =
                    new android.graphics.drawable.GradientDrawable();
            bg.setColor(ThemeUtils.inputBg(getActivity()));
            bg.setCornerRadius(dp(14));
            row.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            row.setLayoutParams(lp);
            row.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.showSettingsGroup(hit.group, hit.row);
            });
            results.addView(row);
            shown++;
        }
        if (shown == 0) {
            TextView empty = new TextView(getActivity());
            empty.setText(R.string.settings_search_empty);
            empty.setTextSize(13);
            empty.setTextColor(ThemeUtils.textSecondary(getActivity()));
            empty.setPadding(dp(16), dp(16), dp(16), dp(16));
            results.addView(empty);
        }
    }

    private java.util.List<SearchItem> buildSearchItems() {
        java.util.List<SearchItem> items = new java.util.ArrayList<>();
        // 详情页布局只用来读每个功能行的标题；不绑事件、不显示。
        View detail = LayoutInflater.from(getActivity())
                .inflate(R.layout.fragment_settings, null, false);
        for (int i = 0; i < SettingsCatalog.GROUPS.length; i++) {
            String group = SettingsCatalog.GROUPS[i];
            String groupTitle = getString(SettingsCatalog.GROUP_TITLES[i]);
            items.add(new SearchItem(groupTitle, group, null, groupTitle));
            for (String rowName : SettingsCatalog.rowsOf(group)) {
                int id = getResources().getIdentifier(rowName, "id", getActivity().getPackageName());
                if (id == 0) continue;
                View row = detail.findViewById(id);
                if (row == null) continue;
                String label = firstText(row);
                if (label == null || label.trim().isEmpty()) continue;
                items.add(new SearchItem(label, group, rowName, groupTitle));
            }
        }
        return items;
    }

    private String firstText(View view) {
        if (view instanceof TextView) {
            CharSequence t = ((TextView) view).getText();
            if (t != null && t.toString().trim().length() > 0) return t.toString();
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                String t = firstText(g.getChildAt(i));
                if (t != null) return t;
            }
        }
        return null;
    }

    private static final class SearchItem {
        final String label;
        final String group;
        final String row;
        final String groupTitle;

        SearchItem(String label, String group, String row, String groupTitle) {
            this.label = label;
            this.group = group;
            this.row = row;
            this.groupTitle = groupTitle;
        }
    }

    /** 搜索时把分类卡片整体收起，清空后恢复。 */
    private void showGroups(LinearLayout box, int visibility) {
        if (box == null) return;
        for (int i = 0; i < box.getChildCount(); i++) box.getChildAt(i).setVisibility(visibility);
        box.setVisibility(visibility == View.VISIBLE ? View.VISIBLE : View.GONE);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
