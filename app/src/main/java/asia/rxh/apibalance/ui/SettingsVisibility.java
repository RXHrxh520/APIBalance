package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.model.SettingsCatalog;

/**
 * 两套设置界面共用的解析/显隐控制：
 * 新版分类详情与旧版整页都使用同一份 fragment_settings 布局、同一套 SettingsCatalog，
 * 这里只扫描一次行与分段标题，之后分类筛选、专业模式显隐、旧版搜索都只更新可见性，
 * 不再反复用 getIdentifier 查 ID，也不会互相覆盖状态。
 */
final class SettingsVisibility {

    private static final class RowEntry {
        final View view;
        final SettingsCatalog.RowDef def;
        final String corpus;
        boolean visible;

        RowEntry(View view, SettingsCatalog.RowDef def, String corpus) {
            this.view = view;
            this.def = def;
            this.corpus = corpus;
        }
    }

    private static final class HeaderEntry {
        final View header;
        final List<RowEntry> rows = new ArrayList<RowEntry>();

        HeaderEntry(View header) {
            this.header = header;
        }
    }

    private final Activity activity;
    private final View root;
    private final String groupFilter;
    private final int filterGroupIndex;
    private final List<RowEntry> rows = new ArrayList<RowEntry>();
    private final List<HeaderEntry> headers = new ArrayList<HeaderEntry>();
    private final View footer;
    private TextView emptyView;
    private String query = "";
    private int visibleCount;

    private SettingsVisibility(Activity activity, View root, String rawFilter) {
        this.activity = activity;
        this.root = root;
        this.groupFilter = SettingsCatalog.normalizeGroup(rawFilter);
        this.filterGroupIndex = SettingsCatalog.groupIndexOf(this.groupFilter);
        this.footer = root.findViewById(R.id.tv_oss_footer);

        View body = root.findViewById(R.id.settings_body);
        if (!(body instanceof ViewGroup)) return;
        ViewGroup list = (ViewGroup) body;
        HeaderEntry currentHeader = null;
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            int id = child.getId();
            SettingsCatalog.RowDef def = SettingsCatalog.rowById(id);
            if (def != null) {
                RowEntry entry = new RowEntry(child, def, collectText(child));
                rows.add(entry);
                if (currentHeader != null) currentHeader.rows.add(entry);
            } else if (isSectionHeader(id)) {
                currentHeader = new HeaderEntry(child);
                headers.add(currentHeader);
            }
        }
    }

    static SettingsVisibility create(Activity activity, View root, String rawFilter) {
        return new SettingsVisibility(activity, root, rawFilter);
    }

    void setEmptyView(TextView empty) {
        emptyView = empty;
        apply();
    }

    void setQuery(String raw) {
        query = raw == null ? "" : raw;
        apply();
    }

    /** 专业模式切换、页面恢复、搜索输入都走这一处，保证最终状态一致。 */
    void apply() {
        if (activity == null || root == null) return;
        boolean filtering = groupFilter != null && filterGroupIndex >= 0;
        boolean proOn = AppPrefs.isProMode(activity);
        String q = query.trim().toLowerCase(Locale.ROOT);
        boolean searching = !q.isEmpty();
        int shown = 0;
        for (int i = 0; i < rows.size(); i++) {
            RowEntry entry = rows.get(i);
            boolean on = (!filtering || entry.def.groupIndex == filterGroupIndex)
                    && (!entry.def.pro || proOn)
                    && (!searching || entry.corpus.contains(q));
            entry.visible = on;
            setVisible(entry.view, on);
            if (on) shown++;
        }
        for (int i = 0; i < headers.size(); i++) {
            HeaderEntry h = headers.get(i);
            boolean any = false;
            for (int k = 0; k < h.rows.size(); k++) {
                if (h.rows.get(k).visible) { any = true; break; }
            }
            setVisible(h.header, !filtering && !searching && any);
        }
        if (footer != null) setVisible(footer, !filtering && !searching);
        if (emptyView != null) setVisible(emptyView, searching && shown == 0);
        visibleCount = shown;
    }

    int visibleCount() {
        return visibleCount;
    }

    private static void setVisible(View v, boolean visible) {
        int want = visible ? View.VISIBLE : View.GONE;
        if (v != null && v.getVisibility() != want) v.setVisibility(want);
    }

    private static boolean isSectionHeader(int id) {
        if (id == 0) return false;
        int[] ids = SettingsCatalog.sectionHeaderIds();
        for (int i = 0; i < ids.length; i++) if (ids[i] == id) return true;
        return false;
    }

    private static String collectText(View v) {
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
}
