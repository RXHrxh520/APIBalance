package asia.rxh.apibalance.ui;

import android.content.Context;

import java.util.Locale;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.net.NetworkDns;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 设置页每行右側那句灰色摘要。
 *
 * <p>它们只读偏好、拼字符串，跟 Fragment 生命周期无关，原来混在 onCreateView 隔壁，
 * 改一句文案要翻八百行的视图代码。现在集中在这里，一眼能看完所有摘要的来源。</p>
 */
public final class SettingsSummaries {

    private SettingsSummaries() {
    }

    public static String timeout(Context c) {
        if (c == null) return "";
        return c.getString(R.string.timeout_summary, AppPrefs.getTimeoutSec(c));
    }

    public static String retry(Context c) {
        if (c == null) return "";
        return c.getString(R.string.retry_summary, AppPrefs.getRetryCount(c));
    }

    /** 静音时段摘要：补齐前导零，并明确显示所选结束时间。 */
    public static String quiet(Context c) {
        if (c == null) return "";
        return c.getString(R.string.quiet_summary,
                hourLabel(AppPrefs.getQuietStart(c)), hourLabel(AppPrefs.getQuietEnd(c)));
    }

    public static String hourLabel(int hour) {
        return String.format(Locale.US, "%02d:00", Math.max(0, Math.min(24, hour)));
    }

    public static String proxy(Context c) {
        if (c == null) return "";
        String state = AppPrefs.isProxyEnabled(c)
                ? c.getString(R.string.j_037) : c.getString(R.string.j_038);
        String type = AppPrefs.getProxyType(c) == 1 ? "SOCKS5" : "HTTP";
        return state + " · " + type + " " + AppPrefs.getProxyHost(c)
                + ":" + AppPrefs.getProxyPort(c);
    }

    public static String network(Context c) {
        if (c == null) return "";
        String dns = c.getString(R.string.net_dns_system);
        if (AppPrefs.getDnsMode(c) == NetworkDns.DNS_DOH) {
            String host = NetworkDns.dohSummary(c);
            dns = "system".equals(host) ? c.getString(R.string.net_dns_unconfigured)
                    : "DoH · " + host;
        }
        return dns + " · " + NetworkSettingsPanel.ipLabel(c, AppPrefs.getIpMode(c));
    }
}