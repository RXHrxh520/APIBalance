package asia.rxh.apibalance;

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
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/**
 * 高级网络设置面板：三项都是普通设置，不再塞进“请选择一项”的列表弹窗。
 * 从 SettingsFragment 抽出，避免设置页继续膨胀。
 */
final class AdvancedNetworkPanel {

    private AdvancedNetworkPanel() {
    }

    static void show(final Context ctx) {
        if (ctx == null) return;
        final Dialog dialog = new Dialog(ctx);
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

        root.addView(uaRow(ctx, dialog));
        root.addView(logRow(ctx));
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
        } catch (Throwable ignored) {
        }
        try {
            dialog.show();
        } catch (Throwable ignored) {
        }
    }

    private static View uaRow(final Context ctx, final Dialog dialog) {
        LinearLayout row = row(ctx);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(ctx, R.string.j_052, 15, ThemeUtils.textPrimary(ctx), true);
        final TextView value = text(ctx, 0, 12, ThemeUtils.textSecondary(ctx), false);
        value.setText(shortUa(AppPrefs.getUserAgent(ctx)));
        texts.addView(title);
        texts.addView(value);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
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
        texts.addView(text(ctx, R.string.j_053, 15, ThemeUtils.textPrimary(ctx), true));
        TextView desc = text(ctx, R.string.req_log_desc, 12, ThemeUtils.textSecondary(ctx), false);
        texts.addView(desc);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final Switch sw = new Switch(ctx);
        sw.setChecked(AppPrefs.isReqLog(ctx));
        sw.setOnCheckedChangeListener((b, on) -> AppPrefs.setReqLog(ctx, on));
        row.addView(sw);
        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        return row;
    }

    private static View intervalRow(final Context ctx) {
        LinearLayout row = row(ctx);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(ctx, R.string.j_054, 15, ThemeUtils.textPrimary(ctx), true));
        final TextView value = text(ctx, 0, 12, ThemeUtils.textSecondary(ctx), false);
        value.setText(intervalLabel(ctx));
        texts.addView(value);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(v -> {
            String[] intervals = {ctx.getString(R.string.j_057), ctx.getString(R.string.j_058),
                    ctx.getString(R.string.j_059), ctx.getString(R.string.j_060),
                    ctx.getString(R.string.j_061), ctx.getString(R.string.j_062),
                    ctx.getString(R.string.j_063)};
            UiDialog.showPickerWithDesc(ctx, ctx.getString(R.string.j_064),
                    ctx.getString(R.string.j_065), intervals, 0, i -> {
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
                                        } catch (Exception ignored) {
                                        }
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
        if (sec >= 3600) return (sec / 3600) + " h";
        if (sec >= 60) return (sec / 60) + " min";
        return sec + " s";
    }

    private static String shortUa(String ua) {
        if (ua == null || ua.trim().isEmpty()) return "APIBalance";
        return ua.length() > 34 ? ua.substring(0, 31) + "…" : ua;
    }

    private static LinearLayout row(Context ctx) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(ctx, 14), dp(ctx, 13), dp(ctx, 12), dp(ctx, 13));
        row.setBackground(round(ctx, ThemeUtils.inputBg(ctx), 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 8);
        row.setLayoutParams(lp);
        return row;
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
