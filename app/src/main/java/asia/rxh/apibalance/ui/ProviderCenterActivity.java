package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.BalanceHistoryStore;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.model.CustomProviderStore;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.MoneyFmt;
import asia.rxh.apibalance.util.ProviderVisuals;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** 查余额中心：服务商选择、密钥状态、Kimi 区域和自定义入口。 */
public class ProviderCenterActivity extends Activity {

    public static final String EXTRA_CURRENT = "current_provider";
    public static final String EXTRA_PICK = "pick_provider";
    private static final int REQ_CUSTOM = 3101;

    private int currentProviderId = ProviderConfig.PROVIDER_DEEPSEEK;
    private static final String STATE_FILTER_TYPE = "filter_type";
    private int filterType = -1;
    private LinearLayout body;
    private ThemeSpec spec;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        spec = ThemeManager.spec(this);
        setTheme(ThemeManager.themeRes(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_provider_center);
        Adaptive.applyRootPageWidth(this);

        currentProviderId = getIntent() == null ? ProviderConfig.PROVIDER_DEEPSEEK
                : getIntent().getIntExtra(EXTRA_CURRENT, ProviderConfig.PROVIDER_DEEPSEEK);
        if (savedInstanceState != null) {
            filterType = savedInstanceState.getInt(STATE_FILTER_TYPE, -1);
        }

        View root = findViewById(R.id.pc_root);
        if (root != null) root.setBackgroundColor(spec.bg);
        View top = findViewById(R.id.pc_top);
        if (top != null) top.setBackgroundColor(spec.bg);
        WindowInsetsUtil.applyTopInset(top);
        TextView title = findViewById(R.id.pc_title);
        if (title != null) {
            title.setText(R.string.query_balance);
            title.setTextColor(spec.textPrimary);
            title.setTypeface(typeface(true));
        }
        View back = findViewById(R.id.pc_back);
        if (back != null) {
            back.setOnClickListener(v -> finish());
            ImageView icon = back.findViewById(R.id.pc_back_icon);
            if (icon != null) icon.setColorFilter(spec.textSecondary);
        }

        body = findViewById(R.id.pc_body);
        build();
        ThemeUtils.applySystemBars(this);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_FILTER_TYPE, filterType);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_CUSTOM && resultCode == RESULT_OK) {
            // 保存完就把这一条带回余额页；没有 Key 时登录页会接住。
            int savedId = data == null ? 0
                    : data.getIntExtra(CustomProviderActivity.EXTRA_SAVED_ID, 0);
            pick(savedId > 0 ? savedId : ProviderConfig.PROVIDER_CUSTOM);
        }
    }

    private void build() {
        if (body == null) return;
        body.removeAllViews();
        body.setPadding(dp(16), 0, dp(16), dp(28));

        TextView hint = label(getString(R.string.provider_center_hint), 12, spec.textSecondary, false);
        hint.setLineSpacing(dp(2), 1f);
        hint.setPadding(0, dp(4), 0, dp(12));
        body.addView(hint);

        body.addView(currentCard());

        // 区域切换只对 Kimi 有意义：以前它固定挂在页面底部，选别家也摆着，像没做完的半成品。
        // 现在只在选中 Kimi 时出现，而且紧跟当前服务商卡片，不用滚到最下面去找。
        if (currentProviderId == ProviderConfig.PROVIDER_KIMI) {
            section(getString(R.string.provider_center_kimi_region));
            body.addView(kimiRegionCard());
        }

        section(getString(R.string.select_provider));
        body.addView(typeFilterRow());
        body.addView(providerGrid());

        section(getString(R.string.custom_title));
        body.addView(customSection());
    }

    private View currentCard() {
        ProviderConfig.Provider p = ProviderConfig.get(this, currentProviderId);
        boolean saved = hasKey(currentProviderId);

        LinearLayout card = card(spec.card, spec.accent, 2, 18);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setOrientation(LinearLayout.HORIZONTAL);
        TextView current = label(getString(R.string.current_provider, p.name), 15,
                spec.textPrimary, true);
        head.addView(current, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(chip(saved ? getString(R.string.e_032) : getString(R.string.e_033), saved));
        card.addView(head);

        TextView mode = label(p.modeLabel, 12, spec.textSecondary, false);
        mode.setPadding(0, dp(4), 0, dp(8));
        card.addView(mode);

        TextView last = label(lastSnapshotText(), 12, spec.textSecondary, false);
        last.setPadding(0, 0, 0, dp(12));
        card.addView(last);

        TextView query = label(getString(R.string.query_balance), 13, spec.onAccent, true);
        query.setGravity(Gravity.CENTER);
        query.setPadding(dp(14), dp(8), dp(14), dp(8));
        query.setBackground(shape(spec.accent, 0, 0, 10));
        query.setOnClickListener(v -> pick(currentProviderId));
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.gravity = Gravity.END;
        card.addView(query, qlp);
        return card;
    }

    /** 服务商分类：按查询形态过滤；横向可滚动，小屏/大字体/英文长标签不再挤成多行或被裁。 */
    private View typeFilterRow() {
        android.widget.HorizontalScrollView scroller = new android.widget.HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setFillViewport(true);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 0, 0, dp(10));
        int[] types = {-1, ProviderConfig.TYPE_BALANCE, ProviderConfig.TYPE_COST,
                ProviderConfig.TYPE_QUOTA, ProviderConfig.TYPE_CREDIT};
        int[] labels = {R.string.pc_type_all, R.string.pc_type_balance,
                R.string.pc_type_cost, R.string.pc_type_quota, R.string.pc_type_credit};
        for (int i = 0; i < types.length; i++) {
            final int type = types[i];
            boolean selected = filterType == type;
            TextView chip = label(getString(labels[i]), 11,
                    selected ? spec.onAccent : spec.textSecondary, selected);
            chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            chip.setBackground(shape(selected ? spec.accent : spec.surfaceVariant,
                    selected ? 0 : spec.outline, selected ? 0 : 1, 10));
            chip.setOnClickListener(v -> {
                filterType = type;
                build();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = dp(6);
            row.addView(chip, lp);
        }
        scroller.addView(row, new android.widget.HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroller;
    }

    /** 网格列数随窗口变化：手表/极窄分屏 1 列，手机 2 列，平板 3–4 列。 */
    private int gridColumns() {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        if (widthDp < 280) return 1;
        if (widthDp < 600) return 2;
        if (widthDp < 900) return 3;
        return 4;
    }

    private View providerGrid() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);

        List<Integer> filtered = new java.util.ArrayList<>();
        for (int id : ProviderConfig.pickableIds()) {
            ProviderConfig.Provider p = ProviderConfig.get(this, id);
            if (filterType < 0 || p.type == filterType) filtered.add(id);
        }
        int[] ids = new int[filtered.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = filtered.get(i);
        if (ids.length == 0) {
            TextView empty = label(getString(R.string.pc_type_empty), 12, spec.textSecondary, false);
            empty.setPadding(dp(4), dp(10), dp(4), dp(10));
            grid.addView(empty);
            return grid;
        }
        int cols = gridColumns();
        int gap = dp(8);
        LinearLayout line = null;
        for (int i = 0; i < ids.length; i++) {
            int col = i % cols;
            if (col == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            final int pid = ids[i];
            View cell = providerCell(pid);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.topMargin = dp(i < cols ? 4 : 8);
            if (col > 0) lp.leftMargin = gap;
            line.addView(cell, lp);
            boolean rowEnd = col == cols - 1 || i == ids.length - 1;
            if (rowEnd) {
                for (int c = col + 1; c < cols; c++) {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, 1, 1f);
                    sp.leftMargin = gap;
                    line.addView(spacer, sp);
                }
            }
        }
        return grid;
    }

    private View providerCell(int pid) {
        ProviderConfig.Provider p = ProviderConfig.get(this, pid);
        boolean saved = hasKey(pid);
        boolean current = pid == currentProviderId;

        LinearLayout card = card(spec.card, current ? spec.accent : spec.outline,
                current ? 2 : Math.max(1, spec.borderWidthDp), 18);
        card.setPadding(dp(14), dp(14), dp(14), dp(13));
        card.setElevation(dp(1));
        card.setOnClickListener(v -> pick(pid));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.addView(badge(p), new LinearLayout.LayoutParams(dp(36), dp(36)));

        TextView name = label(p.name, 14, spec.textPrimary, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = dp(8);
        head.addView(name, nlp);
        if (current) head.addView(label("✓", 13, spec.accent, true));
        card.addView(head);

        TextView mode = label(p.modeLabel, 11, spec.textSecondary, false);
        mode.setSingleLine(true);
        mode.setEllipsize(TextUtils.TruncateAt.END);
        mode.setPadding(0, dp(7), 0, dp(6));
        card.addView(mode);

        LinearLayout status = new LinearLayout(this);
        status.setGravity(Gravity.CENTER_VERTICAL);
        status.setOrientation(LinearLayout.HORIZONTAL);
        TextView dot = label("●", 8, saved ? spec.success : spec.textDisabled, false);
        status.addView(dot);
        TextView state = label(saved ? getString(R.string.e_032) : getString(R.string.e_033),
                10, saved ? spec.textSecondary : spec.textDisabled, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = dp(4);
        status.addView(state, slp);
        card.addView(status);
        return card;
    }

    private View kimiRegionCard() {
        LinearLayout card = card(spec.card, spec.outline, Math.max(1, spec.borderWidthDp), 14);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView sub = label("api.moonshot.cn / api.moonshot.ai", 10, spec.textSecondary, false);
        sub.setPadding(0, 0, 0, dp(8));
        card.addView(sub);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int region = AppPrefs.getKimiRegion(this);
        row.addView(regionChip(getString(R.string.provider_center_kimi_cn), region == 0, 0),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        right.leftMargin = dp(8);
        row.addView(regionChip(getString(R.string.provider_center_kimi_intl), region == 1, 1), right);
        card.addView(row);
        return card;
    }

    private View regionChip(String text, boolean selected, int region) {
        TextView chip = label(text, 12, selected ? spec.onAccent : spec.textSecondary, selected);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(10), dp(9), dp(10), dp(9));
        chip.setBackground(shape(selected ? spec.accent : spec.surfaceVariant,
                selected ? 0 : spec.outline, selected ? 0 : 1, 10));
        chip.setOnClickListener(v -> {
            AppPrefs.setKimiRegion(this, region);
            build();
        });
        return chip;
    }

    /** 自定义服务商区块：可以有多条，各自独立配置、独立 Key。 */
    private View customSection() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        java.util.List<CustomProviderStore.Item> items = CustomProviderStore.list(this);
        for (final CustomProviderStore.Item it : items) {
            wrap.addView(customRow(it));
        }
        wrap.addView(addCustomRow());
        return wrap;
    }

    private View customRow(final CustomProviderStore.Item it) {
        boolean current = currentProviderId == it.id;
        LinearLayout card = card(spec.card, current ? spec.accent : spec.outline,
                current ? 2 : Math.max(1, spec.borderWidthDp), 14);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(8);
        card.setLayoutParams(clp);
        card.setOnClickListener(v -> pick(it.id));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(badgeForCustom(), new LinearLayout.LayoutParams(dp(32), dp(32)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(10);
        TextView title = label(it.name, 13, spec.textPrimary, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(title);
        TextView sub = label(it.isOneApi()
                        ? getString(R.string.mode_oneapi) : it.currency,
                10, spec.textSecondary, false);
        sub.setPadding(0, dp(3), 0, 0);
        texts.addView(sub);
        row.addView(texts, tlp);

        TextView edit = label(getString(R.string.custom_edit), 12, spec.accent, true);
        edit.setPadding(dp(10), dp(6), dp(4), dp(6));
        edit.setOnClickListener(v -> openCustomEditor(it.id));
        row.addView(edit);

        TextView del = label(getString(R.string.custom_delete), 12, spec.textSecondary, false);
        del.setPadding(dp(6), dp(6), 0, dp(6));
        del.setOnClickListener(v -> confirmDeleteCustom(it));
        row.addView(del);

        card.addView(row);
        return card;
    }

    private View addCustomRow() {
        LinearLayout card = card(spec.surfaceVariant, spec.outline, 1, 14);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setOnClickListener(v -> openCustomEditor(0));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView plus = label("+", 18, spec.textSecondary, false);
        plus.setGravity(Gravity.CENTER);
        row.addView(plus, new LinearLayout.LayoutParams(dp(32), dp(32)));
        TextView text = label(getString(R.string.custom_add), 13, spec.textPrimary, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(10);
        row.addView(text, lp);
        card.addView(row);
        return card;
    }

    private void confirmDeleteCustom(final CustomProviderStore.Item it) {
        UiDialog.showConfirm(this, getString(R.string.custom_delete),
                getString(R.string.custom_delete_confirm),
                getString(R.string.custom_delete), getString(R.string.j_016),
                () -> {
                    CustomProviderStore.remove(this, it.id);
                    if (currentProviderId == it.id) {
                        currentProviderId = ProviderConfig.PROVIDER_DEEPSEEK;
                    }
                    build();
                    android.widget.Toast.makeText(this, getString(R.string.custom_deleted),
                            android.widget.Toast.LENGTH_SHORT).show();
                }, null);
    }

    private void openCustomEditor(int id) {
        Intent it = new Intent(this, CustomProviderActivity.class);
        if (id > 0) it.putExtra(CustomProviderActivity.EXTRA_ID, id);
        startActivityForResult(it, REQ_CUSTOM);
    }

    private void pick(int pid) {
        Intent data = new Intent();
        data.putExtra(EXTRA_PICK, pid);
        setResult(RESULT_OK, data);
        finish();
    }

    private boolean hasKey(int pid) {
        String key = CryptoManager.read(this, MainActivity.providerKeyName(pid));
        return key != null && !key.trim().isEmpty();
    }

    private String lastSnapshotText() {
        List<BalanceHistoryStore.HistoryItem> all = BalanceHistoryStore.getAll(this);
        for (int i = all.size() - 1; i >= 0; i--) {
            BalanceHistoryStore.HistoryItem item = all.get(i);
            if (item.providerId != currentProviderId) continue;
            String amount = PrivacyPrefs.isHideBalance(this)
                    ? "****" : MoneyFmt.format(item.total) + " " + item.currency;
            String when = new java.text.SimpleDateFormat("MM-dd HH:mm",
                    java.util.Locale.getDefault()).format(new java.util.Date(item.ts));
            return getString(R.string.provider_center_last, amount + " · " + when);
        }
        return getString(R.string.provider_center_never);
    }

    private View badge(ProviderConfig.Provider p) {
        return ProviderVisuals.badge(this, p.id, 32);
    }

    private TextView badgeForCustom() {
        TextView b = label(getString(R.string.provider_custom_badge), 12, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(shape(0xFF6B7280, 0, 0, 16));
        return b;
    }

    private TextView chip(String text, boolean active) {
        TextView chip = label(text, 10, active ? spec.onAccentContainer : spec.textSecondary, false);
        chip.setPadding(dp(8), dp(4), dp(8), dp(4));
        chip.setBackground(shape(active ? spec.accentContainer : spec.surfaceVariant, 0, 0, 8));
        return chip;
    }

    private void section(String title) {
        // 跟主题中心一致：分组标题用 accent，不依赖 sectionText（Y2K 的 sectionText 是白字，只在深蓝标题栏上可读，放在银灰页面上会看不见）。
        TextView t = label(title, 12, spec.accent, true);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(20), 0, dp(8));
        body.addView(t);
    }

    private LinearLayout card(int fill, int stroke, int strokeDp, int radiusDp) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackground(shape(fill, stroke, strokeDp, radiusDp));
        return v;
    }

    private GradientDrawable shape(int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        if (strokeDp > 0) d.setStroke(dp(strokeDp), stroke);
        // 复古 2000 / Holo 这类直角主题不要被这里强行圆角。
        int radius = spec != null && spec.cornerDp <= 2f ? 0 : radiusDp;
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView label(String text, int sizeSp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(sizeSp);
        v.setTextColor(color);
        v.setTypeface(typeface(bold));
        return v;
    }

    private Typeface typeface(boolean bold) {
        int style = bold ? Typeface.BOLD : Typeface.NORMAL;
        if (spec != null && spec.font == ThemeSpec.FONT_SERIF) return Typeface.create(Typeface.SERIF, style);
        if (spec != null && spec.font == ThemeSpec.FONT_MONO) return Typeface.create(Typeface.MONOSPACE, style);
        return Typeface.create(Typeface.SANS_SERIF, style);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
