package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.LocalNetworkPermission;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.net.NetworkDns;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.List;

import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;

/** 网络设置：DNS（系统/DoH）与 IPv4/IPv6 协议偏好，默认全部跟随系统。 */
public final class NetworkSettingsPanel {

    private NetworkSettingsPanel() {
    }

    static Dialog show(Context ctx) {
        return show(ctx, null);
    }

    static Dialog show(final Context ctx, final Runnable onDismiss) {
        final Dialog dialog = new Dialog(ctx);
        if (onDismiss != null) dialog.setOnDismissListener(d -> onDismiss.run());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(ctx, 20);
        root.setPadding(pad, pad, pad, dp(ctx, 14));
        root.setBackground(round(ctx, ThemeUtils.cardBg(ctx), 22));

        TextView title = new TextView(ctx);
        title.setText(R.string.net_settings_title);
        title.setTextSize(18);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(ThemeUtils.textPrimary(ctx));
        root.addView(title);

        TextView hint = new TextView(ctx);
        hint.setText(R.string.net_dns_choose_desc);
        hint.setTextSize(12);
        hint.setTextColor(ThemeUtils.textSecondary(ctx));
        hint.setPadding(0, dp(ctx, 6), 0, dp(ctx, 8));
        root.addView(hint);

        final TextView dnsValue = new TextView(ctx);
        final TextView ipValue = new TextView(ctx);
        root.addView(dnsRow(ctx, dnsValue));
        root.addView(divider(ctx));
        root.addView(ipRow(ctx, ipValue));
        root.addView(divider(ctx));
        root.addView(diagRow(ctx));
        root.addView(divider(ctx));
        root.addView(resetRow(ctx, dnsValue, ipValue));

        refreshDns(ctx, dnsValue);
        refreshIp(ctx, ipValue);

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
        } catch (Throwable diagErr) { Diag.w("NetworkSettingsPanel", diagErr); }
        try {
            dialog.show();
            TvFocus.installDialog(dialog);
        } catch (Throwable diagErr) { Diag.w("NetworkSettingsPanel", diagErr); }
        return dialog;
    }

    private static View dnsRow(final Context ctx, final TextView value) {
        LinearLayout row = row(ctx);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(ctx, R.string.net_dns_title, 15, ThemeUtils.textPrimary(ctx), true));
        value.setTextSize(12);
        value.setTextColor(ThemeUtils.textSecondary(ctx));
        texts.addView(value);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(chevron(ctx));
        row.setOnClickListener(v -> {
            String[] options = {ctx.getString(R.string.net_dns_system),
                    ctx.getString(R.string.net_dns_doh)};
            int selected = AppPrefs.getDnsMode(ctx) == NetworkDns.DNS_DOH ? 1 : 0;
            UiDialog.showPickerWithDesc(ctx, ctx.getString(R.string.net_dns_choose),
                    ctx.getString(R.string.net_dns_choose_desc), options, selected, which -> {
                        if (which == 0) {
                            AppPrefs.setDnsMode(ctx, NetworkDns.DNS_SYSTEM);
                            AppPrefs.setDohUrl(ctx, "");
                            refreshDns(ctx, value);
                            toast(ctx, R.string.net_saved);
                        } else {
                            editDoh(ctx, value);
                        }
                    });
        });
        return row;
    }

    private static void editDoh(final Context ctx, final TextView value) {
        String initial = AppPrefs.getDohUrl(ctx);
        if (!NetworkDns.isValidDohUrl(initial)) initial = "";
        UiDialog.showInputWithDesc(ctx, ctx.getString(R.string.net_dns_custom_title),
                ctx.getString(R.string.net_dns_custom_desc),
                ctx.getString(R.string.net_dns_custom_hint), initial, text -> {
                    String normalized = NetworkDns.normalizeDohUrl(text);
                    if (normalized == null) {
                        toast(ctx, R.string.net_dns_invalid);
                        return;
                    }
                    AppPrefs.setDohUrl(ctx, normalized);
                    AppPrefs.setDnsMode(ctx, NetworkDns.DNS_DOH);
                    refreshDns(ctx, value);
                    toast(ctx, R.string.net_saved);
                    LocalNetworkPermission.onConfigChanged(ctx);
                    if (ctx instanceof android.app.Activity) {
                        LocalNetworkPermission.promptIfNeeded((android.app.Activity) ctx);
                    }
                });
    }

    private static View ipRow(final Context ctx, final TextView value) {
        LinearLayout row = row(ctx);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(ctx, R.string.net_ip_title, 15, ThemeUtils.textPrimary(ctx), true));
        value.setTextSize(12);
        value.setTextColor(ThemeUtils.textSecondary(ctx));
        texts.addView(value);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(chevron(ctx));
        row.setOnClickListener(v -> {
            String[] options = {
                    ctx.getString(R.string.net_ip_auto),
                    ctx.getString(R.string.net_ip_v4_first),
                    ctx.getString(R.string.net_ip_v6_first),
                    ctx.getString(R.string.net_ip_v4_only),
                    ctx.getString(R.string.net_ip_v6_only)
            };
            UiDialog.showPickerWithDesc(ctx, ctx.getString(R.string.net_ip_choose),
                    ctx.getString(R.string.net_ip_choose_desc), options,
                    AppPrefs.getIpMode(ctx), which -> {
                        AppPrefs.setIpMode(ctx, which);
                        refreshIp(ctx, value);
                        toast(ctx, R.string.net_saved);
                    });
        });
        return row;
    }

    private static View diagRow(final Context ctx) {
        LinearLayout row = row(ctx);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(ctx, R.string.net_diag_title, 15, ThemeUtils.textPrimary(ctx), true));
        texts.addView(text(ctx, R.string.net_diag_desc, 12, ThemeUtils.textSecondary(ctx), false));
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(chevron(ctx));
        row.setOnClickListener(v -> runDiagnostics(ctx));
        return row;
    }

    private static View resetRow(final Context ctx, final TextView dnsValue,
                                 final TextView ipValue) {
        LinearLayout row = row(ctx);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(ctx, R.string.net_reset, 15, ThemeUtils.textPrimary(ctx), true));
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(v -> {
            AppPrefs.setDnsMode(ctx, NetworkDns.DNS_SYSTEM);
            AppPrefs.setDohUrl(ctx, "");
            AppPrefs.setIpMode(ctx, NetworkDns.IP_AUTO);
            refreshDns(ctx, dnsValue);
            refreshIp(ctx, ipValue);
            toast(ctx, R.string.net_reset_done);
        });
        return row;
    }

    private static void refreshDns(Context ctx, TextView value) {
        if (AppPrefs.getDnsMode(ctx) != NetworkDns.DNS_DOH) {
            value.setText(R.string.net_dns_system);
            return;
        }
        String url = NetworkDns.normalizeDohUrl(AppPrefs.getDohUrl(ctx));
        if (url == null) {
            value.setText(R.string.net_dns_unconfigured);
            return;
        }
        HttpUrl parsed = HttpUrl.parse(url);
        value.setText(parsed == null ? ctx.getString(R.string.net_dns_unconfigured)
                : "DoH · " + parsed.host());
    }

    private static void refreshIp(Context ctx, TextView value) {
        value.setText(ipLabel(ctx, AppPrefs.getIpMode(ctx)));
    }

    static String ipLabel(Context ctx, int mode) {
        switch (mode) {
            case NetworkDns.IP_V4_FIRST:
                return ctx.getString(R.string.net_ip_v4_first);
            case NetworkDns.IP_V6_FIRST:
                return ctx.getString(R.string.net_ip_v6_first);
            case NetworkDns.IP_V4_ONLY:
                return ctx.getString(R.string.net_ip_v4_only);
            case NetworkDns.IP_V6_ONLY:
                return ctx.getString(R.string.net_ip_v6_only);
            case NetworkDns.IP_AUTO:
            default:
                return ctx.getString(R.string.net_ip_auto);
        }
    }

    static void runDiagnostics(final Context ctx) {
        Toast.makeText(ctx, R.string.net_diag_running, Toast.LENGTH_SHORT).show();
        final Handler main = new Handler(Looper.getMainLooper());
        AppExecutors.io().execute(() -> {
            StringBuilder out = new StringBuilder();
            out.append("DNS: ").append(NetworkDns.dohSummary(ctx)).append('\n');
            out.append("IP: ").append(NetworkDns.ipLabel(ctx)).append('\n');
            String[] hosts = {"api.github.com", "api.deepseek.com"};
            for (String host : hosts) {
                long start = System.currentTimeMillis();
                try {
                    List<InetAddress> addresses = NetworkDns.dnsFor(ctx, -1).lookup(host);
                    out.append(host).append(" -> ").append(format(addresses))
                            .append(" (").append(System.currentTimeMillis() - start)
                            .append("ms)\n");
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d("APIBalance-Net", "diag dns " + host + " "
                                + format(addresses) + " "
                                + (System.currentTimeMillis() - start) + "ms");
                    }
                } catch (Throwable t) {
                    out.append(host).append(" -> FAIL ").append(t.getClass().getSimpleName())
                            .append('\n');
                    if (BuildConfig.DEBUG) {
                        android.util.Log.w("APIBalance-Net", "diag dns failed " + host, t);
                    }
                }
            }

            long start = System.currentTimeMillis();
            try {
                Request request = new Request.Builder()
                        .url("https://api.github.com/zen")
                        .header("User-Agent", AppPrefs.getUserAgent(ctx))
                        .build();
                try (Response response = NetworkClient.http(ctx).newCall(request).execute()) {
                    String body = response.body() == null ? "" : response.body().string();
                    if (body.length() > 160) body = body.substring(0, 160) + "…";
                    out.append("GET api.github.com/zen -> HTTP ").append(response.code())
                            .append(" (").append(System.currentTimeMillis() - start)
                            .append("ms)\n").append(body).append('\n');
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d("APIBalance-Net", "diag http " + response.code()
                                + " " + (System.currentTimeMillis() - start) + "ms");
                    }
                }
            } catch (Throwable t) {
                out.append("GET api.github.com/zen -> FAIL ")
                        .append(t.getClass().getSimpleName()).append('\n');
                if (BuildConfig.DEBUG) {
                    android.util.Log.w("APIBalance-Net", "diag http failed", t);
                }
            }

            start = System.currentTimeMillis();
            try {
                Request request = new Request.Builder()
                        .url("https://api.deepseek.com/user/balance")
                        .header("User-Agent", AppPrefs.getUserAgent(ctx))
                        .build();
                try (Response response = NetworkClient.http(ctx).newCall(request).execute()) {
                    int code = response.code();
                    out.append("GET api.deepseek.com/user/balance -> HTTP ").append(code);
                    // 探针不带 Key，401/403 只说明 TLS 与 HTTP 都通了，别让用户以为网络或 Key 坏了。
                    if (code == 401 || code == 403) out.append(ctx.getString(R.string.net_probe_unauth_expected));
                    out.append(" (").append(System.currentTimeMillis() - start).append("ms)\n");
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d("APIBalance-Net", "diag provider " + response.code()
                                + " " + (System.currentTimeMillis() - start) + "ms");
                    }
                }
            } catch (Throwable t) {
                out.append("GET api.deepseek.com/user/balance -> FAIL ")
                        .append(t.getClass().getSimpleName()).append('\n');
                if (BuildConfig.DEBUG) {
                    android.util.Log.w("APIBalance-Net", "diag provider failed", t);
                }
            }
            final String result = out.toString();
            main.post(() -> UiDialog.showInfo(ctx, ctx.getString(R.string.net_diag_done), result));
        });
    }

    private static String format(List<InetAddress> addresses) {
        StringBuilder out = new StringBuilder();
        for (InetAddress a : addresses) {
            if (out.length() > 0) out.append(", ");
            out.append(a instanceof Inet4Address ? "v4:" : a instanceof Inet6Address ? "v6:" : "?")
                    .append(a.getHostAddress());
        }
        return out.toString();
    }

    private static void toast(Context ctx, int res) {
        Toast.makeText(ctx, res, Toast.LENGTH_SHORT).show();
    }

    private static ImageView chevron(Context ctx) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(R.drawable.ic_chevron_right);
        iv.setColorFilter(ThemeUtils.textSecondary(ctx));
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20)));
        return iv;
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

    private static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(ThemeUtils.divider(ctx));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, (int) ctx.getResources().getDisplayMetrics().density));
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
