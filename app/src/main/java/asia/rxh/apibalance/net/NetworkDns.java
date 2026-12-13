package asia.rxh.apibalance.net;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.data.AppPrefs;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.util.Log;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Dns;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.dnsoverhttps.DnsOverHttps;

/**
 * DNS 与 IP 协议策略。
 *
 * <p>默认完全跟随系统；自定义 DoH 只作用于本应用，不修改系统 DNS。
 * IPv4/IPv6 的“优先”会先只查首选协议族，失败后再查另一族，避免 IPv6 黑洞时
 * 把两个地址都塞给连接层后一直等到超时。严格 only 模式只用于排障，不做回落。</p>
 */
public final class NetworkDns {

    public static final int DNS_SYSTEM = 0;
    public static final int DNS_DOH = 1;

    public static final int IP_AUTO = 0;
    public static final int IP_V4_FIRST = 1;
    public static final int IP_V6_FIRST = 2;
    public static final int IP_V4_ONLY = 3;
    public static final int IP_V6_ONLY = 4;

    private static volatile DnsOverHttps doh;
    private static volatile String dohKey;

    private NetworkDns() {
    }

    public static String normalizeDohUrl(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.isEmpty()) return null;
        if (!value.contains("://")) value = "https://" + value;
        HttpUrl url = HttpUrl.parse(value);
        if (url == null || !"https".equals(url.scheme())) return null;
        if (url.host() == null || url.host().isEmpty()) return null;
        if (url.username().length() > 0 || url.password().length() > 0) return null;
        if (url.encodedPath().isEmpty() || "/".equals(url.encodedPath())) {
            url = url.newBuilder().encodedPath("/dns-query").build();
        }
        return url.toString();
    }

    public static boolean isValidDohUrl(String raw) {
        return normalizeDohUrl(raw) != null;
    }

    public static String dohSummary(Context ctx) {
        if (AppPrefs.getDnsMode(ctx) != DNS_DOH) return "system";
        String url = normalizeDohUrl(AppPrefs.getDohUrl(ctx));
        if (url == null) return "system";
        try {
            HttpUrl u = HttpUrl.parse(url);
            return u == null ? "system" : u.host();
        } catch (Throwable ignored) {
            return "system";
        }
    }

    /** 当前设置对应的 DNS；forcedIpMode 小于 0 时使用用户设置。 */
    public static Dns dnsFor(Context ctx, int forcedIpMode) {
        int ipMode = forcedIpMode >= 0 ? forcedIpMode : AppPrefs.getIpMode(ctx);
        Dns base = baseDns(ctx);
        return hostname -> {
            List<InetAddress> resolved = base.lookup(hostname);
            List<InetAddress> ordered = order(resolved, ipMode);
            if (BuildConfig.DEBUG) {
                Log.d("APIBalance-Net", "dns host=" + hostname + " mode=" + ipMode
                        + " -> " + addresses(ordered));
            }
            return ordered;
        };
    }

    private static Dns baseDns(Context ctx) {
        if (AppPrefs.getDnsMode(ctx) != DNS_DOH) return Dns.SYSTEM;
        String url = normalizeDohUrl(AppPrefs.getDohUrl(ctx));
        if (url == null) return Dns.SYSTEM;
        Dns primary = dohFor(ctx, url);
        return new FallbackDns(primary, Dns.SYSTEM, url);
    }

    private static DnsOverHttps dohFor(Context ctx, String url) {
        String key = url + "|" + proxyKey(ctx);
        DnsOverHttps hit = doh;
        if (hit != null && key.equals(dohKey)) return hit;
        synchronized (NetworkDns.class) {
            if (doh != null && key.equals(dohKey)) return doh;
            OkHttpClient.Builder bootstrap = new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .writeTimeout(10, TimeUnit.SECONDS);
            if (AppPrefs.isProxyEnabled(ctx) && !AppPrefs.getProxyHost(ctx).isEmpty()) {
                boolean socks = AppPrefs.getProxyType(ctx) == 1;
                bootstrap.proxy(new Proxy(socks ? Proxy.Type.SOCKS : Proxy.Type.HTTP,
                        new InetSocketAddress(AppPrefs.getProxyHost(ctx),
                                AppPrefs.getProxyPort(ctx))));
                if (!socks && !AppPrefs.getProxyUser(ctx).isEmpty()) {
                    final String pu = AppPrefs.getProxyUser(ctx);
                    final String pp = AppPrefs.getProxyPass(ctx);
                    bootstrap.proxyAuthenticator((route, response) -> response.request().newBuilder()
                            .header("Proxy-Authorization", okhttp3.Credentials.basic(pu, pp)).build());
                }
                if (socks) NetworkClient.installSocksAuth(ctx);
            }
            DnsOverHttps built = new DnsOverHttps.Builder()
                    .client(bootstrap.build())
                    .url(HttpUrl.get(url))
                    .includeIPv6(true)
                    .build();
            doh = built;
            dohKey = key;
            return built;
        }
    }

    private static String proxyKey(Context ctx) {
        if (!AppPrefs.isProxyEnabled(ctx)) return "direct";
        return AppPrefs.getProxyType(ctx) + ":" + AppPrefs.getProxyHost(ctx)
                + ":" + AppPrefs.getProxyPort(ctx);
    }

    /**
     * 把解析结果按策略过滤/排序。严格 only 模式找不到对应协议族时抛 UnknownHostException，
     * 让 UI 能显示“无 A/AAAA 记录”，而不是拿空地址去做一次无意义的连接。
     */
    static List<InetAddress> order(List<InetAddress> input, int mode) throws UnknownHostException {
        if (input == null || input.isEmpty()) {
            throw new UnknownHostException("empty DNS answer");
        }
        List<InetAddress> v4 = new ArrayList<>();
        List<InetAddress> v6 = new ArrayList<>();
        for (InetAddress address : input) {
            if (address instanceof Inet4Address) v4.add(address);
            else if (address instanceof Inet6Address) v6.add(address);
        }
        switch (mode) {
            case IP_V4_ONLY:
                if (v4.isEmpty()) throw new UnknownHostException("no IPv4 (A) record");
                return v4;
            case IP_V6_ONLY:
                if (v6.isEmpty()) throw new UnknownHostException("no IPv6 (AAAA) record");
                return v6;
            case IP_V4_FIRST:
                return concat(v4, v6);
            case IP_V6_FIRST:
                return concat(v6, v4);
            case IP_AUTO:
            default:
                return new ArrayList<>(input);
        }
    }

    private static List<InetAddress> concat(List<InetAddress> first, List<InetAddress> second) {
        List<InetAddress> out = new ArrayList<>();
        out.addAll(first);
        out.addAll(second);
        return out;
    }

    /** 首选模式先用单协议族，避免把坏掉的协议族一起交给连接层。 */
    static int initialMode(int configured) {
        if (configured == IP_V4_FIRST) return IP_V4_ONLY;
        if (configured == IP_V6_FIRST) return IP_V6_ONLY;
        return configured;
    }

    /** 失败后允许尝试的另一个协议族；自动/强制模式不额外回落。 */
    static int fallbackMode(int configured) {
        if (configured == IP_V4_FIRST) return IP_V6_ONLY;
        if (configured == IP_V6_FIRST) return IP_V4_ONLY;
        return -1;
    }

    static boolean isCustom(Context ctx) {
        return AppPrefs.getDnsMode(ctx) == DNS_DOH || AppPrefs.getIpMode(ctx) != IP_AUTO;
    }

    /** OkHttp 客户端缓存键要包含 DNS/协议设置，否则切换设置后仍复用旧连接。 */
    static String cacheKey(Context ctx, int forcedIpMode) {
        int ipMode = forcedIpMode >= 0 ? forcedIpMode : AppPrefs.getIpMode(ctx);
        return AppPrefs.getDnsMode(ctx) + "|" + AppPrefs.getDohUrl(ctx) + "|" + ipMode;
    }

    public static String ipLabel(Context ctx) {
        return ipLabel(AppPrefs.getIpMode(ctx));
    }

    static String ipLabel(int mode) {
        switch (mode) {
            case IP_V4_FIRST:
                return "IPv4 first";
            case IP_V6_FIRST:
                return "IPv6 first";
            case IP_V4_ONLY:
                return "IPv4 only";
            case IP_V6_ONLY:
                return "IPv6 only";
            case IP_AUTO:
            default:
                return "auto";
        }
    }

    private static String addresses(List<InetAddress> list) {
        if (list == null || list.isEmpty()) return "[]";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) out.append(", ");
            InetAddress a = list.get(i);
            out.append(a instanceof Inet4Address ? "v4:" : "v6:")
                    .append(a.getHostAddress());
        }
        return out.append(']').toString();
    }

    private static final class FallbackDns implements Dns {
        private final Dns primary;
        private final Dns fallback;
        private final String label;

        FallbackDns(Dns primary, Dns fallback, String label) {
            this.primary = primary;
            this.fallback = fallback;
            this.label = label;
        }

        @Override
        public List<InetAddress> lookup(String hostname) throws UnknownHostException {
            try {
                List<InetAddress> result = primary.lookup(hostname);
                if (result != null && !result.isEmpty()) {
                    if (BuildConfig.DEBUG) {
                        Log.d("APIBalance-Net", "DoH ok " + hostname + " -> " + addresses(result));
                    }
                    return result;
                }
            } catch (UnknownHostException e) {
                if (BuildConfig.DEBUG) {
                    Log.w("APIBalance-Net", "DoH failed for " + hostname + " (" + label
                            + "), falling back to system DNS", e);
                }
            }
            return fallback.lookup(hostname);
        }
    }
}
