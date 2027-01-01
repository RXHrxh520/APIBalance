package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.model.ThemeCatalog;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.util.AppIconManager;
import asia.rxh.apibalance.util.PeakOffpeak;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 主题中心：一套外观 = 主题 + 强调色 + 明暗模式。 */
public class ThemeCenterActivity extends Activity {

    private LinearLayout body;
    private TextView tvQuipSub;
    private ThemeSpec spec;
    private static int pendingScroll = -1;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        spec = ThemeManager.spec(this);
        setTheme(ThemeManager.themeRes(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_theme_center);
        Adaptive.applyRootPageWidth(this);

        View root = findViewById(R.id.tc_root);
        if (root != null) root.setBackgroundColor(spec.bg);
        View top = findViewById(R.id.tc_top);
        if (top != null) top.setBackgroundColor(spec.bg);
        WindowInsetsUtil.applyTopInset(top);

        View back = findViewById(R.id.tc_back);
        if (back != null) {
            back.setOnClickListener(v -> finish());
            ImageView icon = back.findViewById(R.id.tc_back_icon);
            if (icon != null) icon.setColorFilter(spec.textSecondary);
        }
        TextView title = findViewById(R.id.tc_title);
        if (title != null) {
            title.setText(R.string.theme_center_title);
            title.setTextColor(spec.textPrimary);
        }

        body = findViewById(R.id.tc_body);
        build();
        ThemeUtils.applySystemBars(this);
        if (pendingScroll < 0 && savedInstanceState != null) {
            pendingScroll = savedInstanceState.getInt(STATE_SCROLL, -1);
        }
        if (pendingScroll >= 0 && body != null) {
            final int y = pendingScroll;
            pendingScroll = -1;
            View p = (View) body.getParent();
            if (p != null) p.post(() -> p.scrollTo(0, y));
        }
    }

    private void build() {
        body.removeAllViews();
        body.setPadding(dp(16), 0, dp(16), dp(32));

        body.addView(previewCard());
        section(R.string.tc_theme_pick, R.string.tc_theme_pick_desc);
        body.addView(themeGrid());

        section(R.string.tc_color, R.string.tc_color_desc);
        body.addView(colorRow());

        section(R.string.tc_display, R.string.tc_display_desc);
        body.addView(row(R.drawable.ic_dark_mode, getString(R.string.tc_dark_mode),
                darkModeValue(), null, v -> pickDarkMode()));

        section(R.string.tc_personal, R.string.tc_personal_desc);
        body.addView(row(R.drawable.ic_image, getString(R.string.j_050),
                getString(R.string.j_051), null, v -> pickBackground()));
        body.addView(row(R.drawable.ic_android, getString(R.string.h_070),
                getString(R.string.h_071), null, v -> pickIcon()));

        section(R.string.tc_text, R.string.tc_text_desc);
        String q = AppPrefs.getCustomQuip(this);
        String shown = TextUtils.isEmpty(q) ? getString(R.string.tc_copy_quip_desc)
                : PeakOffpeak.displayQuip(this);
        View quipRow = row(R.drawable.ic_n_palette, getString(R.string.tc_copy_quip),
                shown, null, v -> editQuip());
        tvQuipSub = subtitleOf(quipRow);
        body.addView(quipRow);
        body.addView(row(R.drawable.ic_format_size, getString(R.string.tc_copy_pick),
                getString(R.string.tc_copy_pick_desc), null, v -> pickBuiltinQuip()));

        TextView reset = new TextView(this);
        reset.setText(R.string.tc_reset);
        reset.setTextColor(spec.accent);
        reset.setTextSize(14);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(0, dp(24), 0, dp(4));
        reset.setOnClickListener(v -> confirmReset());
        body.addView(reset);

        TextView about = new TextView(this);
        about.setText(R.string.tc_about);
        about.setTextColor(spec.textDisabled);
        about.setTextSize(11);
        about.setGravity(Gravity.CENTER);
        about.setPadding(dp(12), dp(8), dp(12), 0);
        body.addView(about);
    }

    private View previewCard() {
        LinearLayout card = card(spec.card, spec.outline, 1, 20);
        card.setPadding(dp(14), dp(12), dp(14), dp(14));
        card.setTag(R.id.tag_theme_skip, Boolean.TRUE);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = label(getString(R.string.tc_preview), 13, spec.textPrimary, true);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = label(getString(R.string.tc_applied), 11, spec.accent, true);
        head.addView(badge);
        card.addView(head);

        TextView sub = label(getString(R.string.tc_preview_desc), 11, spec.textSecondary, false);
        sub.setPadding(0, dp(2), 0, dp(10));
        card.addView(sub);

        LinearLayout phone = new LinearLayout(this);
        phone.setOrientation(LinearLayout.VERTICAL);
        phone.setPadding(dp(10), dp(8), dp(10), dp(10));
        phone.setBackground(shape(spec.bg, 0, 0, 14));
        card.addView(phone);

        LinearLayout status = new LinearLayout(this);
        status.setGravity(Gravity.CENTER_VERTICAL);
        TextView time = label("9:41", 9, spec.textSecondary, false);
        status.addView(time, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        status.addView(label("● ● ●", 8, spec.textDisabled, false));
        phone.addView(status);

        LinearLayout mini = new LinearLayout(this);
        mini.setGravity(Gravity.CENTER_VERTICAL);
        mini.setPadding(dp(10), dp(8), dp(10), dp(8));
        mini.setBackground(shape(spec.surfaceVariant, spec.divider, 1, 10));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(6);
        phone.addView(mini, mlp);
        TextView provider = label("DeepSeek", 10, spec.textSecondary, false);
        mini.addView(provider, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        mini.addView(label("¥ 128.66", 16, spec.accent, true));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(8);
        phone.addView(buttons, blp);

        TextView primary = label(getString(R.string.theme_preview_refresh), 10, spec.onAccent, true);
        primary.setGravity(Gravity.CENTER);
        primary.setPadding(dp(12), dp(6), dp(12), dp(6));
        primary.setBackground(shape(spec.accent, 0, 0, 8));
        buttons.addView(primary);

        TextView ghost = label(getString(R.string.theme_preview_details), 10, spec.accent, false);
        ghost.setGravity(Gravity.CENTER);
        ghost.setPadding(dp(12), dp(6), dp(12), dp(6));
        ghost.setBackground(shape(spec.card, spec.outline, 1, 8));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.leftMargin = dp(8);
        buttons.addView(ghost, glp);

        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(10);
        phone.addView(nav, nlp);
        nav.addView(label(getString(R.string.nav_tab_balance), 9, spec.accent, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nav.addView(label(getString(R.string.nav_tab_trend), 9, spec.textSecondary, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nav.addView(label(getString(R.string.mine_title), 9, spec.textSecondary, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return card;
    }

    private int gridColumns() {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        if (widthDp < 280) return 1;
        if (widthDp < 600) return 2;
        if (widthDp < 900) return 3;
        return 4;
    }

    private View themeGrid() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        int[] ids = visibleThemes();
        int current = ThemeManager.themeId(this);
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
            final int id = ids[i];
            View cell = themeCell(id, current == id);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.topMargin = dp(i < cols ? 4 : 8);
            if (col > 0) lp.leftMargin = gap;
            line.addView(cell, lp);
            if (col == cols - 1 || i == ids.length - 1) {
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

    private View themeCell(final int id, boolean selected) {
        ThemeSpec ts = ThemeCatalog.spec(id, ThemeCatalog.isDark(id, ThemeManager.isNight(this)));
        LinearLayout card = card(spec.card, selected ? spec.accent : spec.divider,
                selected ? 2 : 1, 16);
        card.setPadding(dp(8), dp(8), dp(8), dp(10));
        card.setClickable(true);
        card.setFocusable(false);
        card.setForeground(ripple(spec.accent, 16));

        FrameLayout preview = new FrameLayout(this);
        preview.setBackground(shape(ts.bg, 0, 0, 10));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        card.addView(preview, plp);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(8), dp(8), dp(8), dp(6));
        preview.addView(inner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout line1 = new LinearLayout(this);
        line1.setGravity(Gravity.CENTER_VERTICAL);
        TextView aa = label("Aa", 13, ts.textPrimary, true);
        if (ts.font == ThemeSpec.FONT_SERIF) aa.setTypeface(Typeface.SERIF, Typeface.BOLD);
        if (ts.font == ThemeSpec.FONT_MONO) aa.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        line1.addView(aa, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView dot = label("●", 9, ts.accent, false);
        dot.setTag(R.id.tag_theme_skip, Boolean.TRUE);
        line1.addView(dot);
        inner.addView(line1);

        TextView bar = new TextView(this);
        bar.setBackground(shape(ts.card, ts.borderWidthDp > 0 ? ts.borderColor : 0,
                ts.borderWidthDp > 0 ? 1 : 0, Math.max(0, ts.cornerDp / 2)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(12));
        blp.topMargin = dp(4);
        inner.addView(bar, blp);

        TextView stripe = new TextView(this);
        stripe.setBackground(shape(ts.accent, 0, 0, 2));
        stripe.setTag(R.id.tag_theme_skip, Boolean.TRUE);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        slp.topMargin = dp(4);
        inner.addView(stripe, slp);

        TextView name = label(ThemeManager.name(this, id), 12, spec.textPrimary, true);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(dp(2), dp(7), dp(2), 0);
        card.addView(name);

        if (selected) {
            TextView check = label("✓", 11, spec.onAccent, true);
            check.setGravity(Gravity.CENTER);
            check.setBackground(shape(spec.accent, 0, 0, 9));
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(18), dp(18));
            clp.gravity = Gravity.END | Gravity.TOP;
            clp.topMargin = dp(4);
            clp.rightMargin = dp(4);
            preview.addView(check, clp);
        }

        card.setOnClickListener(v -> {
            ThemeManager.setTheme(this, id);
            restart();
        });
        return card;
    }

    private View colorRow() {
        HorizontalScrollView sc = new HorizontalScrollView(this);
        sc.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(2), 0, dp(2));
        sc.addView(row, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int current = ThemePrefs.getColorIndex(this);
        row.addView(colorChip(0, current < 0, spec.accent, getString(R.string.tc_color_default), true));

        int[] colors = ThemeCatalog.accents();
        String[] names = ThemePrefs.colorNames(this);
        for (int i = 0; i < colors.length; i++) {
            row.addView(colorChip(i, current == i, colors[i],
                    i < names.length ? names[i] : "", false));
        }
        return sc;
    }

    private View colorChip(final int index, boolean selected, int color, String name, boolean pill) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER);
        wrap.setPadding(dp(5), 0, dp(5), 0);

        FrameLayout dot = new FrameLayout(this);
        int size = pill ? dp(40) : dp(36);
        dot.setBackground(shape(pill ? spec.accentContainer : color,
                selected ? spec.textPrimary : 0, selected ? 2 : 0, pill ? 12 : 18));
        if (!pill) dot.setTag(R.id.tag_theme_skip, Boolean.TRUE);
        if (pill) dot.setMinimumWidth(dp(78));
        wrap.addView(dot, pill
                ? new LinearLayout.LayoutParams(dp(78), size)
                : new LinearLayout.LayoutParams(size, size));

        if (pill) {
            TextView t = label(name, 10, spec.onAccentContainer, true);
            t.setGravity(Gravity.CENTER);
            dot.addView(t, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else if (selected) {
            TextView check = label("✓", 14, ThemeSpec.bestOn(color), true);
            check.setGravity(Gravity.CENTER);
            dot.addView(check, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        TextView caption = label(pill ? "" : name, 9, spec.textSecondary, false);
        caption.setGravity(Gravity.CENTER);
        caption.setMaxLines(1);
        caption.setPadding(0, dp(3), 0, 0);
        wrap.addView(caption);

        wrap.setClickable(true);
        wrap.setFocusable(false);
        wrap.setOnClickListener(v -> {
            ThemePrefs.setColorIndex(this, pill ? -1 : index);
            restart();
        });
        return wrap;
    }

    private View row(int iconRes, String title, String subtitle, String value,
                     View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackground(shape(spec.card, spec.divider, 1, 16));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setClickable(true);
        card.setFocusable(false);
        card.setForeground(ripple(spec.accent, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.setLayoutParams(lp);

        if (iconRes != 0) {
            ImageView icon = new ImageView(this);
            icon.setImageResource(iconRes);
            icon.setColorFilter(spec.accent);
            card.addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));
        }

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = iconRes != 0 ? dp(12) : 0;
        card.addView(texts, tlp);
        texts.addView(label(title, 15, spec.textPrimary, false));
        if (!TextUtils.isEmpty(subtitle)) {
            TextView sub = label(subtitle, 11, spec.textSecondary, false);
            sub.setPadding(0, dp(2), 0, 0);
            sub.setMaxLines(1);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(sub);
        }

        if (!TextUtils.isEmpty(value)) {
            TextView v = label(value, 12, spec.textSecondary, false);
            v.setPadding(dp(8), 0, 0, 0);
            card.addView(v);
        }
        card.addView(label("›", 20, spec.textDisabled, false));
        card.setOnClickListener(click);
        return card;
    }

    private void section(int titleRes, int descRes) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(4), dp(22), dp(4), dp(2));
        TextView t = label(getString(titleRes), 12, spec.accent, true);
        t.setLetterSpacing(0.08f);
        col.addView(t);
        TextView d = label(getString(descRes), 11, spec.textSecondary, false);
        d.setPadding(0, dp(2), 0, 0);
        col.addView(d);
        body.addView(col);
    }

    private String darkModeValue() {
        int mode = ThemeManager.getNightMode(this);
        if (mode == 1) return getString(R.string.tc_dark_light);
        if (mode == 2) return getString(R.string.tc_dark_dark);
        return getString(R.string.tc_dark_follow);
    }

    private void pickDarkMode() {
        String[] opts = {getString(R.string.tc_dark_follow), getString(R.string.tc_dark_light),
                getString(R.string.tc_dark_dark)};
        UiDialog.showPickerWithDesc(this, getString(R.string.tc_dark_mode),
                getString(R.string.tc_display_desc), opts, ThemeManager.getNightMode(this), i -> {
                    ThemeManager.setNightMode(this, i);
                    if (ThemeManager.themeId(this) != ThemeCatalog.T_MATERIAL_YOU) {
                        android.widget.Toast.makeText(this, getString(R.string.tc_dark_fixed),
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                    restart();
                });
    }

    private void confirmReset() {
        UiDialog.showConfirm(this, getString(R.string.tc_reset), getString(R.string.tc_reset_desc),
                getString(R.string.tc_reset), null, () -> {
                    ThemeManager.setTheme(this, ThemeCatalog.T_MATERIAL_YOU);
                    ThemePrefs.setColorIndex(this, -1);
                    ThemeManager.setNightMode(this, 0);
                    AppPrefs.setBgPath(this, null);
                    AppIconManager.clear(this);
                    new java.io.File(getFilesDir(), "custom_bg.png").delete();
                    restart();
                }, null);
    }

    private void editQuip() {
        UiDialog.showInputWithDesc(this, getString(R.string.quip_edit_title),
                getString(R.string.quip_edit_hint), getString(R.string.quip_edit_field),
                AppPrefs.getCustomQuip(this), t -> {
                    AppPrefs.setCustomQuip(this, t == null ? "" : t.trim());
                    android.widget.Toast.makeText(this, getString(R.string.tc_saved),
                            android.widget.Toast.LENGTH_SHORT).show();
                    refreshQuipRow();
                });
    }

    private void pickBuiltinQuip() {
        final String[] q = PeakOffpeak.quipsForCurrentPeriod(this);
        UiDialog.showPickerWithDesc(this, getString(R.string.quip_edit_title),
                getString(R.string.tc_quip_pick), q, -1, i -> {
                    AppPrefs.setCustomQuip(this, q[i]);
                    android.widget.Toast.makeText(this, getString(R.string.tc_saved),
                            android.widget.Toast.LENGTH_SHORT).show();
                    refreshQuipRow();
                });
    }

    private void pickBackground() {
        String[] opts = {getString(R.string.j_048), getString(R.string.j_049)};
        UiDialog.showActions(this, getString(R.string.j_050), getString(R.string.j_051),
                opts, w -> {
                    if (w == 0) {
                        // 先走系统文档选择器，没有 DocumentsUI 的 ROM 再退回普通选图。
                        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        pick.addCategory(Intent.CATEGORY_OPENABLE);
                        pick.setType("image/*");
                        try {
                            startActivityForResult(pick, REQ_BG);
                        } catch (Throwable diagErr) {
                            Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                            fallback.setType("image/*");
                            try {
                                startActivityForResult(fallback, REQ_BG);
                            } catch (Throwable diagErr2) {
                                Diag.w("ThemeCenterActivity", diagErr2);
                                android.widget.Toast.makeText(this, getString(R.string.j_097),
                                        android.widget.Toast.LENGTH_SHORT).show();
                            }
                        }
                    } else {
                        AppPrefs.setBgPath(this, null);
                        restart();
                    }
                });
    }

    private void pickIcon() {
        String[] opts = {getString(R.string.h_068), getString(R.string.h_069)};
        UiDialog.showPickerWithDesc(this, getString(R.string.h_070), getString(R.string.h_071),
                opts, -1, w -> {
                    if (w == 0) {
                        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                        pick.setType("image/*");
                        try {
                            startActivityForResult(pick, REQ_ICON);
                        } catch (Throwable diagErr) { Diag.w("ThemeCenterActivity", diagErr); }
                    } else {
                        AppIconManager.clear(this);
                        android.widget.Toast.makeText(this, getString(R.string.h_072),
                                android.widget.Toast.LENGTH_SHORT).show();
                        restart();
                    }
                });
    }

    private int[] visibleThemes() {
        // 列表由主题注册表推导，不再在这里手写数组
        return ThemeManager.visibleThemes();
    }

    private TextView label(String text, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout card(int fill, int stroke, int strokeDp, float corner) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackground(shape(fill, stroke, strokeDp, corner));
        return v;
    }

    private GradientDrawable shape(int fill, int stroke, int strokeDp, float corner) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(corner));
        if (strokeDp > 0) g.setStroke(Math.max(1, dp(strokeDp)), stroke);
        return g;
    }

    private Drawable ripple(int color, float corner) {
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(dp(corner));
        mask.setColor(0xFFFFFFFF);
        return new RippleDrawable(ColorStateList.valueOf(ThemeSpec.withAlpha(color, 0x33)),
                null, mask);
    }

    private static final int REQ_BG = 1001;
    private static final int REQ_ICON = 1002;

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            if (req == REQ_ICON) {
                try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
                    if (in != null && AppIconManager.save(this, in)) {
                        restart();
                    } else {
                        android.widget.Toast.makeText(this, getString(R.string.j_097),
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                }
                return;
            }
            if (req == REQ_BG) {
                java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                if (in == null) {
                    android.widget.Toast.makeText(this, getString(R.string.j_097),
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                java.io.File out = new java.io.File(getFilesDir(), "custom_bg.png");
                try (java.io.InputStream src = in;
                     java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = src.read(buf)) != -1) fos.write(buf, 0, n);
                    fos.flush();
                }
                AppPrefs.setBgPath(this, android.net.Uri.fromFile(out).toString());
                restart();
            }
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, getString(R.string.j_097),
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    /** 行布局是 [图标] + [标题/副标题]，副标题是文字列里的第二个 TextView。 */
    private TextView subtitleOf(View card) {
        if (!(card instanceof LinearLayout)) return null;
        LinearLayout ll = (LinearLayout) card;
        for (int i = 0; i < ll.getChildCount(); i++) {
            View child = ll.getChildAt(i);
            if (!(child instanceof LinearLayout)) continue;
            LinearLayout col = (LinearLayout) child;
            if (col.getChildCount() > 1 && col.getChildAt(1) instanceof TextView) {
                return (TextView) col.getChildAt(1);
            }
        }
        return null;
    }

    /**
     * 换一句话而已，没必要 recreate 整个页面——那一闪是整页重建造成的。
     * 这里只改这一行的副标题，并让宿主在返回时刷新一次首页文案。
     */
    private void refreshQuipRow() {
        String q = AppPrefs.getCustomQuip(this);
        String shown = TextUtils.isEmpty(q) ? getString(R.string.tc_copy_quip_desc)
                : PeakOffpeak.displayQuip(this);
        if (tvQuipSub != null) tvQuipSub.setText(shown);
        setResult(RESULT_OK);
    }

    private static final String STATE_SCROLL = "tc_scroll";

    private int currentScrollY() {
        View p = body == null ? null : (View) body.getParent();
        return p instanceof ScrollView ? ((ScrollView) p).getScrollY() : -1;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        int y = pendingScroll >= 0 ? pendingScroll : currentScrollY();
        if (y >= 0) outState.putInt(STATE_SCROLL, y);
    }

    private void restart() {
        // 通知宿主 MainActivity：主题/配色/图标/背景已变化，返回时整页重建，
        // 避免只刷新主题中心、主界面仍停留在旧配色。
        int y = currentScrollY();
        if (y >= 0) pendingScroll = y;
        setResult(RESULT_OK);
        recreate();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
