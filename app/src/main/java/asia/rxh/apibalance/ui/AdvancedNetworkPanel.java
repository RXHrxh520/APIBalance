package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** 高级网络设置面板：三项都是普通设置，不再塞进“请选择一项”的列表弹窗。 */
public final class AdvancedNetworkPanel {

    private AdvancedNetworkPanel() {
    }

    static void show(final Context ctx) {
        show(ctx, null);
    }

    static void show(final Context ctx, final Runnable onDismiss) {
        if (ctx == null) return;
        final Dialog dialog = new Dialog(ctx);
        if (onDismiss != null) dialog.setOnDismissListener(d -> onDismiss.run());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(ctx, 20);
        root.setPadding(pad, pad, pad, dp(ctx, 14));
        root.setBackground(round(ctx, ThemeUtils.cardBg(ctx), 22));

        TextView title = new TextView(ctx);
        title.setText(R.string.j_055);
        title.setTextSize(18);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(ThemeUtils.textPrimary(ctx));
        root.addView(title);

        TextView hint = new TextView(ctx);
        hint.setText(R.string.advanced_net_hint);
        hint.setTextSize(12);
        hint.setTextColor(ThemeUtils.textSecondary(ctx));
        hint.setPadding(0, dp(ctx, 6), 0, dp(ctx, 8));
        root.addView(hint);

        // 三项属于同一组设置：用分隔线而不是三个独立胶囊，避免看起来像三张卡。
        root.addView(uaRow(ctx, dialog));
        root.addView(divider(ctx));
        root.addView(logRow(ctx));
        root.addView(divider(ctx));
        root.addView(intervalRow(ctx));

        TextView done = new TextView(ctx);
        done.setText(R.string.h_004);
        done.setTextSize(14);
        done.setGravity(Gravity.CENTER);
        done.setTextColor(ThemeUtils.accent(ctx));
        done.setPadding(0, dp(ctx, 16), 0, dp(ctx, 6));
        done.setOnClickListener(v -> dialog.dismiss());
        root.addView(done);

        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        try {
            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new GradientDrawable());
                w.setGravity(Gravity.CENTER);
                w.setLayout(UiDialog.dialogWidth(ctx), ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        } catch (Throwable diagErr) { Diag.w("AdvancedNetworkPanel", diagErr); }
        try {
            dialog.show();
            TvFocus.installDialog(dialog);
        } catch (Throwable diagErr) { Diag.w("AdvancedNetworkPanel", diagErr); }
    }

    private static View uaRow(final Context ctx, final Dialog dialog) {
        LinearLayout row = row(ctx);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(ctx, R.string.adv_ua_title, 15, ThemeUtils.textPrimary(ctx), true);
        final TextView value = text(ctx, 0, 12, ThemeUtils.textSecondary(ctx), false);
        value.setText(shortUa(AppPrefs.getUserAgent(ctx)));
        texts.addView(title);
        texts.addView(value);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(chevron(ctx));
        row.setOnClickListener(v -> UiDialog.showInputWithDesc(ctx, ctx.getString(R.string.j_052),
                ctx.getString(R.string.j_056), ctx.getString(R.string.j_056),
                AppPrefs.getUserAgent(ctx), ua -> {
                    AppPrefs.setUserAgent(ctx, ua);
                    value.setText(shortUa(ua));
                }));
        return row;
    }

    private static View logRow(final Context ctx) {
        LinearLayout row = row(ctx);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(ctx, R.string.adv_log_title, 15, ThemeUtils.textPrimary(ctx), true));
        TextView desc = text(ctx, R.string.req_log_desc, 12, ThemeUtils.textSecondary(ctx), false);
        texts.addView(desc);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final Switch sw = new Switch(ctx);
        sw.setChecked(AppPrefs.isReqLog(ctx));
        sw.setOnCheckedChangeListener((b, on) -> AppPrefs.setReqLog(ctx, on));
        row.addView(sw);
        ThemeUtils.tintSwitches(row);
        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        return row;
    }

    private static View intervalRow(final Context ctx) {
        LinearLayout row = row(ctx);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(ctx, R.string.adv_interval_title, 15, ThemeUtils.textPrimary(ctx), true));
        final TextView value = text(ctx, 0, 12, ThemeUtils.textSecondary(ctx), false);
        value.setText(intervalLabel(ctx));
        texts.addView(value);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(chevron(ctx));
        row.setOnClickListener(v -> {
            String[] intervals = {ctx.getString(R.string.j_057), ctx.getString(R.string.j_058),
                    ctx.getString(R.string.j_059), ctx.getString(R.string.j_060),
                    ctx.getString(R.string.j_061), ctx.getString(R.string.j_062),
                    ctx.getString(R.string.j_063)};
            UiDialog.showActions(ctx, ctx.getString(R.string.j_064),
                    ctx.getString(R.string.j_065), intervals, i -> {
                        MainActivity ma = ctx instanceof MainActivity ? (MainActivity) ctx : null;
                        if (i == 0) {
                            AppPrefs.setAutoRefresh(ctx, false);
                            if (ma != null) ma.scheduleAutoRefresh(false);
                        } else if (i == 6) {
                            UiDialog.showInput(ctx, ctx.getString(R.string.j_066),
                                    ctx.getString(R.string.j_067),
                                    String.valueOf(AppPrefs.getRefreshIntervalSec(ctx)), s -> {
                                        try {
                                            int sec = Math.max(60, Integer.parseInt(s));
                                            AppPrefs.setRefreshIntervalSec(ctx, sec);
                                            AppPrefs.setAutoRefresh(ctx, true);
                                            if (ma != null) ma.scheduleAutoRefresh(true);
                                            value.setText(intervalLabel(ctx));
                                        } catch (Exception diagErr) { Diag.w("AdvancedNetworkPanel", diagErr); }
                                    });
                            return;
                        } else {
                            int sec = i == 1 ? 60 : i == 2 ? 300 : i == 3 ? 900
                                    : i == 4 ? 1800 : 3600;
                            AppPrefs.setAutoRefresh(ctx, true);
                            AppPrefs.setRefreshIntervalSec(ctx, sec);
                            if (ma != null) ma.scheduleAutoRefresh(true);
                        }
                        value.setText(intervalLabel(ctx));
                    });
        });
        return row;
    }

    private static String intervalLabel(Context ctx) {
        if (!AppPrefs.isAutoRefresh(ctx)) return ctx.getString(R.string.j_057);
        int sec = AppPrefs.getRefreshIntervalSec(ctx);
        if (sec < 60) return ctx.getString(R.string.interval_hour, 1);
        if (sec >= 3600) return ctx.getString(R.string.interval_hour, sec / 3600);
        if (sec >= 60) return ctx.getString(R.string.interval_min, sec / 60);
        return ctx.getString(R.string.interval_sec, sec);
    }


    private static ImageView chevron(Context ctx) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(R.drawable.ic_chevron_right);
        iv.setColorFilter(ThemeUtils.textSecondary(ctx));
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20)));
        return iv;
    }

    private static String shortUa(String ua) {
        if (ua == null || ua.trim().isEmpty()) return "APIBalance";
        return ua.length() > 34 ? ua.substring(0, 31) + "…" : ua;
    }

    private static LinearLayout row(Context ctx) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 12), dp(ctx, 14));
        row.setBackgroundResource(R.drawable.bg_ripple_24);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    /** 同一张设置卡内的细分隔线，左侧留出文字对齐线。 */
    private static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(ThemeUtils.divider(ctx));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, (int) ctx.getResources().getDisplayMetrics().density));
        lp.leftMargin = dp(ctx, 14);
        v.setLayoutParams(lp);
        return v;
    }

    private static TextView text(Context ctx, int res, int size, int color, boolean bold) {
        TextView tv = new TextView(ctx);
        if (res != 0) tv.setText(res);
        tv.setTextSize(size);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(null, android.graphics.Typeface.BOLD);
        return tv;
    }

    private static GradientDrawable round(Context ctx, int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusDp * ctx.getResources().getDisplayMetrics().density);
        return d;
    }

    private static int dp(Context ctx, int v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }
}
