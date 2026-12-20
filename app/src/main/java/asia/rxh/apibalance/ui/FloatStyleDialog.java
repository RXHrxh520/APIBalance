package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.service.FloatingWindowService;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.util.ThemeUtils;

/** 悬浮球外观自定义：形状 / 大小 / 配色 / 透明度 / 面板风格，改完立即生效。 */
public final class FloatStyleDialog {

    private static final int[] PALETTE = {
            0xFF6750A4, 0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B,
            0xFFEF4444, 0xFFEC4899, 0xFF14B8A6, 0xFF475569};

    private final Activity act;
    private final Dialog dialog;
    private TextView preview;

    private FloatStyleDialog(Activity act) {
        this.act = act;
        dialog = new Dialog(act);
    }

    public static void show(Activity act) {
        if (act == null) return;
        try {
            Dialog dialog = new FloatStyleDialog(act).build();
            dialog.show();
            TvFocus.installDialog(dialog);
        } catch (Throwable diagErr) {
            Diag.w("FloatStyleDialog", diagErr);
        }
    }

    private Dialog build() {
        FrameLayout outside = new FrameLayout(act);
        outside.setPadding(dp(18), dp(24), dp(18), dp(24));
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(ThemeUtils.cardBg(act));
        cardBg.setCornerRadius(dp(24));
        card.setBackground(cardBg);
        card.setElevation(dp(10));
        card.setPadding(dp(18), dp(16), dp(18), dp(14));

        TextView title = new TextView(act);
        title.setText(R.string.float_style_title);
        title.setTextSize(18f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(ThemeUtils.textPrimary(act));
        card.addView(title);

        TextView sub = new TextView(act);
        sub.setText(R.string.float_style_desc);
        sub.setTextSize(12f);
        sub.setTextColor(ThemeUtils.textSecondary(act));
        sub.setPadding(0, dp(2), 0, dp(10));
        card.addView(sub);

        // 实时预览舞台
        FrameLayout stage = new FrameLayout(act);
        GradientDrawable stageBg = new GradientDrawable();
        stageBg.setColor(ThemeUtils.sectionBg(act));
        stageBg.setCornerRadius(dp(16));
        stage.setBackground(stageBg);
        preview = new TextView(act);
        preview.setGravity(Gravity.CENTER);
        preview.setSingleLine(true);
        preview.setIncludeFontPadding(false);
        preview.setPadding(dp(10), 0, dp(10), 0);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.gravity = Gravity.CENTER;
        stage.addView(preview, plp);
        LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(86));
        card.addView(stage, stageLp);

        ScrollView scroll = new ScrollView(act);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(4), 0, dp(4));
        scroll.addView(body);
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(340)));

        // 形状
        addSection(body, R.string.float_shape);
        addChipRow(body, new int[]{R.string.float_shape_pill, R.string.float_shape_circle,
                R.string.float_shape_squircle, R.string.float_shape_glass}, AppPrefs.getFloatStyle(act), new Runnable[]{
                () -> { AppPrefs.setFloatStyle(act, 0); apply(); },
                () -> { AppPrefs.setFloatStyle(act, 1); apply(); },
                () -> { AppPrefs.setFloatStyle(act, 2); apply(); },
                () -> { AppPrefs.setFloatStyle(act, 3); apply(); }});

        // 大小
        addSection(body, R.string.float_size);
        addChipRow(body, new int[]{R.string.float_size_s, R.string.float_size_m,
                R.string.float_size_l}, AppPrefs.getFloatSizeIdx(act), new Runnable[]{
                () -> { AppPrefs.setFloatSizeIdx(act, 0); apply(); },
                () -> { AppPrefs.setFloatSizeIdx(act, 1); apply(); },
                () -> { AppPrefs.setFloatSizeIdx(act, 2); apply(); }});

        // 配色
        addSection(body, R.string.float_color);
        LinearLayout swatches = new LinearLayout(act);
        swatches.setOrientation(LinearLayout.HORIZONTAL);
        swatches.setPadding(0, dp(2), 0, dp(4));
        swatches.setGravity(Gravity.CENTER_VERTICAL);
        // 跟随主题
        TextView themeChip = makeChip(act.getString(R.string.float_color_theme));
        themeChip.setTextSize(11.5f);
        themeChip.setPadding(dp(9), dp(6), dp(9), dp(6));
        themeChip.setOnClickListener(v -> { AppPrefs.setFloatColor(act, 0); apply(); });
        swatches.addView(themeChip);
        for (int i = 0; i < PALETTE.length; i++) {
            final int idx = i + 1;
            View dot = new View(act);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(PALETTE[i]);
            dot.setBackground(d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(21), dp(21));
            lp.leftMargin = dp(5);
            lp.topMargin = dp(5);
            lp.bottomMargin = dp(5);
            dot.setLayoutParams(lp);
            dot.setClickable(true);
            dot.setOnClickListener(v -> { AppPrefs.setFloatColor(act, idx); apply(); });
            swatches.addView(dot);
        }
        body.addView(swatches);

        // 透明度
        addSection(body, R.string.float_opacity);
        SeekBar bar = new SeekBar(act);
        bar.setMax(70);
        bar.setProgress(Math.max(0, Math.min(70, AppPrefs.getFloatOpacity(act) - 30)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                AppPrefs.setFloatOpacity(act, p + 30);
                apply();
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        body.addView(bar);

        // 面板样式
        addSection(body, R.string.float_panel_style);
        addChipRow(body, new int[]{R.string.float_panel_card, R.string.float_panel_outline,
                R.string.float_panel_ticket}, AppPrefs.getFloatPanelStyle(act), new Runnable[]{
                () -> { AppPrefs.setFloatPanelStyle(act, 0); apply(); },
                () -> { AppPrefs.setFloatPanelStyle(act, 1); apply(); },
                () -> { AppPrefs.setFloatPanelStyle(act, 2); apply(); }});

        // 悬浮窗背景：样式弹窗里补回入口，选择图片后由服务立即刷新
        addSection(body, R.string.float_bg_title);
        TextView bgDesc = new TextView(act);
        bgDesc.setText(R.string.float_bg_desc);
        bgDesc.setTextSize(11.5f);
        bgDesc.setTextColor(ThemeUtils.textSecondary(act));
        bgDesc.setPadding(0, 0, 0, dp(6));
        body.addView(bgDesc);
        LinearLayout bgRow = new LinearLayout(act);
        bgRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView pickBg = makeChip(act.getString(R.string.float_bg_pick));
        pickBg.setOnClickListener(v -> {
            dialog.dismiss();
            try {
                act.startActivity(new Intent(act, FloatBgPickerActivity.class));
            } catch (Throwable diagErr) {
                Diag.w("FloatStyleDialog", diagErr);
            }
        });
        bgRow.addView(pickBg);
        TextView resetBg = makeChip(act.getString(R.string.float_bg_reset));
        LinearLayout.LayoutParams rbgLp = (LinearLayout.LayoutParams) resetBg.getLayoutParams();
        rbgLp.leftMargin = dp(8);
        resetBg.setOnClickListener(v -> {
            AppPrefs.setFloatBgUri(act, "");
            apply();
        });
        bgRow.addView(resetBg);
        body.addView(bgRow);

        TextView done = new TextView(act);
        done.setText(R.string.float_style_done);
        done.setTextSize(14f);
        done.setGravity(Gravity.CENTER);
        done.setPadding(0, dp(11), 0, dp(11));
        GradientDrawable doneBg = new GradientDrawable();
        doneBg.setColor(ThemeUtils.accent(act));
        doneBg.setCornerRadius(dp(16));
        done.setTextColor(0xFFFFFFFF);
        done.setBackground(doneBg);
        done.setClickable(true);
        done.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(10);
        card.addView(done, dlp);

        outside.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(outside);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        refreshPreview();
        return dialog;
    }

    private void addSection(LinearLayout parent, int titleRes) {
        TextView t = new TextView(act);
        t.setText(titleRes);
        t.setTextSize(13f);
        t.setTextColor(ThemeUtils.textSecondary(act));
        t.setPadding(0, dp(12), 0, dp(6));
        parent.addView(t);
    }

    private void addChipRow(LinearLayout parent, int[] labels, int active, Runnable[] actions) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            TextView chip = makeChip(act.getString(labels[i]));
            final int idx = i;
            chip.setOnClickListener(v -> {
                actions[idx].run();
                markChipRow(row, idx);
            });
            if (i > 0) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) chip.getLayoutParams();
                if (lp != null) lp.leftMargin = dp(8);
            }
            row.addView(chip);
        }
        row.setTag(labels);
        parent.addView(row);
        markChipRow(row, active);
    }

    private void markChipRow(LinearLayout row, int active) {
        int accent = ThemeUtils.accent(act);
        int accentContainer = ThemeUtils.accentContainer(act);
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            boolean on = i == active;
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(on ? accentContainer : ThemeUtils.inputBg(act));
            bg.setCornerRadius(dp(12));
            if (on) bg.setStroke(dp(1), accent);
            child.setBackground(bg);
            ((TextView) child).setTextColor(on ? ThemeUtils.onAccentContainer(act)
                    : ThemeUtils.textPrimary(act));
        }
    }

    private TextView makeChip(String text) {
        TextView chip = new TextView(act);
        chip.setText(text);
        chip.setTextSize(12.5f);
        chip.setPadding(dp(12), dp(7), dp(12), dp(7));
        chip.setTextColor(ThemeUtils.textPrimary(act));
        chip.setGravity(Gravity.CENTER);
        chip.setSingleLine(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ThemeUtils.inputBg(act));
        bg.setCornerRadius(dp(12));
        chip.setBackground(bg);
        chip.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chip.setLayoutParams(lp);
        return chip;
    }

    /** 写入偏好后立刻通知悬浮窗服务重绘，并把预览一起更新。 */
    private void apply() {
        refreshPreview();
        try {
            if (!AppPrefs.isFloatWin(act)) return;
            Intent i = new Intent(act, FloatingWindowService.class);
            i.setAction("float_style");
            act.startService(i);
        } catch (Throwable diagErr) {
            Diag.w("FloatStyleDialog", diagErr);
        }
    }

    /** 重新渲染弹窗顶部的悬浮球预览。 */
    private void refreshPreview() {
        if (preview == null) return;
        ThemeSpec spec = ThemeUtils.spec(act);
        int style = AppPrefs.getFloatStyle(act);
        int sizeIdx = AppPrefs.getFloatSizeIdx(act);
        int base = sizeIdx <= 0 ? 34 : (sizeIdx >= 2 ? 52 : 42);
        int h = style == 3 ? Math.max(26, base - 10) : (style == 0 ? Math.max(28, base - 6) : base);
        int w = style == 1 || style == 2 ? base : base + 20;
        preview.getLayoutParams().width = dp(w);
        preview.getLayoutParams().height = dp(h);
        int colorPref = AppPrefs.getFloatColor(act);
        int accent = colorPref <= 0 ? spec.accent
                : PALETTE[Math.min(PALETTE.length - 1, colorPref - 1)];
        GradientDrawable bg = new GradientDrawable();
        int textColor;
        if (style == 3) {
            boolean night = (act.getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                    == android.content.res.Configuration.UI_MODE_NIGHT_YES;
            bg.setColor(night ? 0xCC111827 : 0xCCFFFFFF);
            bg.setCornerRadius(dp(h / 2));
            bg.setStroke(dp(1), accent);
            textColor = colorPref <= 0 ? spec.accent : accent;
        } else {
            bg.setOrientation(GradientDrawable.Orientation.TL_BR);
            bg.setColors(new int[]{accent, ThemeSpec.darker(accent)});
            bg.setCornerRadius(style == 2 ? dp(base / 4) : dp(h / 2));
            textColor = 0xFFFFFFFF;
        }
        preview.setBackground(bg);
        preview.setTextColor(textColor);
        boolean narrow = style == 1 || style == 2;
        preview.setTextSize(narrow ? (sizeIdx <= 0 ? 8.5f : 10f)
                : (sizeIdx <= 0 ? 11 : (sizeIdx >= 2 ? 15 : 13)));
        preview.setPadding(narrow ? dp(2) : dp(10), 0, narrow ? dp(2) : dp(10), 0);
        preview.setText("¥18.66");
        preview.setAlpha(AppPrefs.getFloatOpacity(act) / 100f);
        preview.requestLayout();
    }

    private int dp(int v) {
        return (int) (v * act.getResources().getDisplayMetrics().density);
    }
}
