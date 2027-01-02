package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;

import java.util.List;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.model.CustomProviderStore;
import asia.rxh.apibalance.net.NetworkDns;
import asia.rxh.apibalance.ui.UiDialog;

/**
 * Android 17（API 37）本地网络权限兼容。
 *
 * <p>targetSdk 37 起，访问局域网/回环地址默认需要 ACCESS_LOCAL_NETWORK。
 * 只有用户真的配置了本地代理、本地自定义服务商、本地汇率地址或本地 DoH 时才申请，
 * 公共官方接口不触发权限弹窗。检查逻辑集中在这里，避免各个网络入口各写一套判断。</p>
 */
public final class LocalNetworkPermission {

    /** 系统权限名；写字符串而不是引用新 SDK 常量，保持低版本编译/运行兼容。 */
    private static final String PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK";
    private static final int REQUEST_CODE = 3701;
    private static final String PREFS = "local_network_permission";
    private static final String KEY_PROMPTED = "prompted";
    private static boolean promptedThisProcess;

    private LocalNetworkPermission() {
    }

    public static boolean isSupported() {
        return Build.VERSION.SDK_INT >= 37;
    }

    public static boolean isGranted(Context ctx) {
        if (ctx == null) return true;
        if (!isSupported()) return true;
        return ctx.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    /** 当前保存的代理、自定义服务商、汇率地址或 DoH 是否指向本地网络。 */
    public static boolean configNeedsLocalNetwork(Context ctx) {
        if (ctx == null) return false;
        if (AppPrefs.isProxyEnabled(ctx) && isLocalHost(AppPrefs.getProxyHost(ctx))) return true;
        if (isLocalUrl(AppPrefs.getCustomProviderUrl(ctx))) return true;
        if (isLocalUrl(AppPrefs.getRateUrl(ctx))) return true;
        if (AppPrefs.getDnsMode(ctx) == NetworkDns.DNS_DOH
                && isLocalUrl(AppPrefs.getDohUrl(ctx))) return true;
        try {
            List<CustomProviderStore.Item> items = CustomProviderStore.list(ctx);
            for (CustomProviderStore.Item item : items) {
                if (item != null && isLocalUrl(item.url)) return true;
            }
        } catch (Throwable t) {
            Diag.w("LocalNetworkPermission.items", t);
        }
        return false;
    }

    public static boolean isLocalUrl(String rawUrl) {
        String host = hostOf(rawUrl);
        return isLocalHost(host);
    }

    public static String hostOf(String rawUrl) {
        if (rawUrl == null) return null;
        String value = rawUrl.trim();
        if (value.isEmpty()) return null;
        try {
            Uri uri = Uri.parse(value.contains("://") ? value : "https://" + value);
            String host = uri.getHost();
            if (host != null && !host.isEmpty()) return host;
        } catch (Throwable ignored) {
            // 解析失败时退回手工拆 host，避免仅因为缺协议头漏掉本地地址。
        }
        int scheme = value.indexOf("://");
        if (scheme >= 0) value = value.substring(scheme + 3);
        int slash = value.indexOf('/');
        if (slash >= 0) value = value.substring(0, slash);
        int at = value.lastIndexOf('@');
        if (at >= 0) value = value.substring(at + 1);
        if (value.startsWith("[") && value.contains("]")) {
            return value.substring(1, value.indexOf(']'));
        }
        int colon = value.indexOf(':');
        if (colon >= 0 && value.indexOf(':', colon + 1) < 0) value = value.substring(0, colon);
        return value.isEmpty() ? null : value;
    }

    /**
     * 是否是本地/局域网主机。只做字面判断，不在这里解析 DNS，避免检查设置时卡网络。
     * 单段主机名（如 nas、router）在局域网里通常由本地 DNS/mDNS 解析，也按本地处理。
     */
    public static boolean isLocalHost(String rawHost) {
        if (rawHost == null) return false;
        String host = rawHost.trim().toLowerCase(java.util.Locale.ROOT);
        if (host.startsWith("[") && host.endsWith("]") && host.length() > 2) {
            host = host.substring(1, host.length() - 1);
        }
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (host.isEmpty()) return false;
        if ("localhost".equals(host) || host.endsWith(".localhost")
                || host.endsWith(".local") || host.endsWith(".localdomain")
                || "home.arpa".equals(host) || host.endsWith(".home.arpa")) {
            return true;
        }
        if (isIpv4(host)) return isLocalIpv4(host);
        if (host.indexOf(':') >= 0) return isLocalIpv6(host);
        return host.indexOf('.') < 0;
    }

    private static boolean isIpv4(String host) {
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) return false;
        for (String p : parts) {
            if (p.isEmpty() || p.length() > 3) return false;
            for (int i = 0; i < p.length(); i++) {
                char c = p.charAt(i);
                if (c < '0' || c > '9') return false;
            }
            if (Integer.parseInt(p) > 255) return false;
        }
        return true;
    }

    private static boolean isLocalIpv4(String host) {
        String[] parts = host.split("\\.");
        int a = Integer.parseInt(parts[0]);
        int b = Integer.parseInt(parts[1]);
        return a == 10 || a == 127 || a == 0
                || (a == 172 && b >= 16 && b <= 31)
                || (a == 192 && b == 168)
                || (a == 169 && b == 254);
    }

    private static boolean isLocalIpv6(String host) {
        if ("::1".equals(host) || "::".equals(host)) return true;
        if (host.startsWith("fe8") || host.startsWith("fe9") || host.startsWith("fea")
                || host.startsWith("feb")) return true;
        if (host.startsWith("fc") || host.startsWith("fd")) return true;
        if (host.startsWith("::ffff:")) return isLocalIpv4OrFalse(host.substring(7));
        return false;
    }

    private static boolean isLocalIpv4OrFalse(String v4) {
        return isIpv4(v4) && isLocalIpv4(v4);
    }

    /**
     * 在界面回到前台或用户改完网络设置后调用。只在需要时弹一次说明并申请系统权限；
     * 本进程内用户拒绝或取消过就不再反复打扰，可去系统设置重新授权。
     */
    public static void promptIfNeeded(Activity activity) {
        if (activity == null) return;
        if (!isSupported() || isGranted(activity) || !configNeedsLocalNetwork(activity)) return;
        if (promptedThisProcess) return;
        try {
            if (activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_PROMPTED, false)) {
                return;
            }
        } catch (Throwable ignored) {
            // 读不到标记时退回进程内只提示一次。
        }
        promptedThisProcess = true;
        try {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putBoolean(KEY_PROMPTED, true).apply();
        } catch (Throwable ignored) {
            // 标记写失败不影响本次申请。
        }
        UiDialog.showConfirm(activity,
                activity.getString(R.string.local_net_title),
                activity.getString(R.string.local_net_message),
                activity.getString(R.string.local_net_allow),
                activity.getString(R.string.dlg_cancel),
                () -> {
                    try {
                        activity.requestPermissions(new String[]{PERMISSION}, REQUEST_CODE);
                    } catch (Throwable t) {
                        Diag.w("LocalNetworkPermission.request", t);
                    }
                },
                null);
    }

    /** 用户新保存/切换本地网络配置后允许再提示一次。 */
    public static void onConfigChanged(Context ctx) {
        promptedThisProcess = false;
        if (ctx == null) return;
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().remove(KEY_PROMPTED).apply();
        } catch (Throwable ignored) {
            // 清标记失败时最坏只是本次进程内不再重复提示。
        }
    }

    public static void onRequestPermissionsResult(Activity activity, int requestCode, int[] grantResults) {
        if (activity == null || requestCode != REQUEST_CODE) return;
        boolean granted = grantResults != null && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            try {
                Toast.makeText(activity, activity.getString(R.string.local_net_denied),
                        Toast.LENGTH_LONG).show();
            } catch (Throwable ignored) {
                // 页面刚好销毁时不强弹 Toast。
            }
        }
    }
}
