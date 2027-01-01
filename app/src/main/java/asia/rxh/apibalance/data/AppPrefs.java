package asia.rxh.apibalance.data;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.NetworkDns;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.SharedPreferences;

/** 统一设置项管理：超时、重试、主题、隐私开关、多币种、汇率等。 */
public final class AppPrefs {

    private static final String PREFS = "settings";

    private static final String KEY_TIMEOUT = "timeout_sec";
    private static final String KEY_RETRY = "retry_count";
    private static final String KEY_CURRENCY = "display_currency"; // 0=自动 1=CNY 2=USD
    private static final String KEY_PROXY = "proxy_enabled";
    private static final String KEY_PROXY_HOST = "proxy_host";
    private static final String KEY_PROXY_PORT = "proxy_port";
    private static final String KEY_NO_SCREENSHOT = "priv_noscreenshot";
    private static final String KEY_NO_NOTIFY = "priv_nonotify";
    private static final String KEY_HIDE_RECENTS = "priv_hiderecents";
    private static final String KEY_ALERT_ENABLED = "alert_enabled";
    private static final String KEY_ALERT_THRESHOLD = "alert_threshold";
    private static final String KEY_AUTO_REFRESH = "auto_refresh";
    private static final String KEY_QUIET_START = "quiet_start";
    private static final String KEY_QUIET_END = "quiet_end";
    private static final String KEY_QUIET_ENABLED = "quiet_enabled";
    private static final String KEY_STICKY_NOTIFY = "sticky_notify";
    private static final String KEY_USER_AGENT = "user_agent";
    private static final String KEY_REQ_LOG = "req_log";
    private static final String KEY_FONT_SIZE = "font_size"; // 0=小 1=中 2=大
    private static final String KEY_BG_PATH = "bg_path";
    private static final String KEY_FLOAT = "float_win";
    private static final String KEY_REFRESH_INTERVAL = "refresh_interval_sec";

    private AppPrefs() {
    }

    /**
     * 应用内字号与系统辅助功能字号的叠加值。
     * 默认档（1.0）直接沿用系统字号；放大/缩小档也乘上系统字号，避免用户开了系统大字体后在 App 里失效。
     */
    public static float getEffectiveFontScale(Context c) {
        float systemScale = 1f;
        try {
            systemScale = android.content.res.Resources.getSystem()
                    .getConfiguration().fontScale;
        } catch (Throwable ignored) {
            systemScale = 1f;
        }
        if (systemScale <= 0f) systemScale = 1f;
        float appScale = getFontScale(c);
        if (Math.abs(appScale - 1f) < 0.001f) return systemScale;
        float scale = appScale * systemScale;
        if (scale < 0.85f) scale = 0.85f;
        if (scale > 2.0f) scale = 2.0f;
        return scale;
    }

    /** 按用户选择的语言与字号包一层 Configuration，给各 Activity 的 attachBaseContext 用。 */
    public static Context wrapLocale(Context base) {
        try {
            int lang = getLanguage(base);
            float appScale = getFontScale(base);
            boolean applyFont = Math.abs(appScale - 1f) > 0.001f;
            if ((lang < 1 || lang > 5) && !applyFont) return base;
            android.content.res.Configuration cfg =
                    new android.content.res.Configuration(base.getResources().getConfiguration());
            if (lang == 2) {
                cfg.setLocale(new java.util.Locale("en"));
            } else if (lang == 3) {
                cfg.setLocale(java.util.Locale.TRADITIONAL_CHINESE);
            } else if (lang == 4) {
                // 萌语：独立资源目录 values-b+zh+MEOW
                cfg.setLocale(java.util.Locale.forLanguageTag("zh-MEOW"));
            } else if (lang == 5) {
                cfg.setLocale(new java.util.Locale("eo"));
            } else if (lang == 1) {
                cfg.setLocale(new java.util.Locale("zh"));
            }
            if (applyFont) {
                cfg.fontScale = getEffectiveFontScale(base);
            }
            return base.createConfigurationContext(cfg);
        } catch (Throwable t) {
            return base;
        }
    }

    static SharedPreferences sp(Context c) {
        // 直接使用传入 Context（attachBaseContext 阶段 applicationContext 可能不可靠）
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // 统一读写入口：只在这里拼 key 和 SharedPreferences 编辑操作，设置项方法只关心默认值和业务含义。

    private static boolean readBool(Context c, String key, boolean def) {
        return sp(c).getBoolean(key, def);
    }

    private static void writeBool(Context c, String key, boolean value) {
        sp(c).edit().putBoolean(key, value).apply();
    }

    private static int readInt(Context c, String key, int def) {
        return sp(c).getInt(key, def);
    }

    private static void writeInt(Context c, String key, int value) {
        sp(c).edit().putInt(key, value).apply();
    }

    private static long readLong(Context c, String key, long def) {
        return sp(c).getLong(key, def);
    }

    private static void writeLong(Context c, String key, long value) {
        sp(c).edit().putLong(key, value).apply();
    }

    private static float readFloat(Context c, String key, float def) {
        return sp(c).getFloat(key, def);
    }

    private static void writeFloat(Context c, String key, float value) {
        sp(c).edit().putFloat(key, value).apply();
    }

    private static String readString(Context c, String key, String def) {
        return sp(c).getString(key, def);
    }

    private static void writeString(Context c, String key, String value) {
        sp(c).edit().putString(key, value).apply();
    }

    // ---- 超时/重试 ----
    public static int getTimeoutSec(Context c) {
        return readInt(c, KEY_TIMEOUT, 15);
    }

    public static void setTimeoutSec(Context c, int sec) {
        writeInt(c, KEY_TIMEOUT, sec);
    }

    public static int getRetryCount(Context c) {
        return readInt(c, KEY_RETRY, 0);
    }

    public static void setRetryCount(Context c, int n) {
        writeInt(c, KEY_RETRY, n);
    }

    // ---- 多币种显示 ----
    public static int getDisplayCurrency(Context c) {
        return readInt(c, KEY_CURRENCY, 0);
    }

    public static void setDisplayCurrency(Context c, int mode) {
        writeInt(c, KEY_CURRENCY, mode);
    }

    // ---- 代理 ----
    public static boolean isProxyEnabled(Context c) {
        return readBool(c, KEY_PROXY, false);
    }

    public static void setProxyEnabled(Context c, boolean b) {
        writeBool(c, KEY_PROXY, b);
    }

    public static String getProxyHost(Context c) {
        return readString(c, KEY_PROXY_HOST, "127.0.0.1");
    }

    public static void setProxyHost(Context c, String h) {
        writeString(c, KEY_PROXY_HOST, h);
    }

    public static int getProxyPort(Context c) {
        return readInt(c, KEY_PROXY_PORT, 7890);
    }

    public static void setProxyPort(Context c, int p) {
        writeInt(c, KEY_PROXY_PORT, p);
    }

    /** 0=HTTP，1=SOCKS5；默认 HTTP，兼容旧版本只有 host/port 的配置。 */
    public static int getProxyType(Context c) {
        // 旧版本存过 2（HTTPS 代理），这条链路从来没实现过，读出来一律按 HTTP 处理。
        return readInt(c, "proxy_type", 0) == 1 ? 1 : 0;
    }

    public static void setProxyType(Context c, int type) {
        writeInt(c, "proxy_type", type == 1 ? 1 : 0);
    }

    // ---- DNS / IP 协议（只影响本应用，不改系统设置） ----
    public static int getDnsMode(Context c) {
        return readInt(c, "dns_mode", NetworkDns.DNS_SYSTEM);
    }

    public static void setDnsMode(Context c, int mode) {
        writeInt(c, "dns_mode", mode == NetworkDns.DNS_DOH
                ? NetworkDns.DNS_DOH : NetworkDns.DNS_SYSTEM);
    }

    public static String getDohUrl(Context c) {
        return readString(c, "doh_url", "");
    }

    public static void setDohUrl(Context c, String url) {
        writeString(c, "doh_url", url == null ? "" : url.trim());
    }

    public static int getIpMode(Context c) {
        int mode = readInt(c, "ip_mode", NetworkDns.IP_AUTO);
        return mode >= NetworkDns.IP_AUTO && mode <= NetworkDns.IP_V6_ONLY
                ? mode : NetworkDns.IP_AUTO;
    }

    public static void setIpMode(Context c, int mode) {
        if (mode < NetworkDns.IP_AUTO || mode > NetworkDns.IP_V6_ONLY) {
            mode = NetworkDns.IP_AUTO;
        }
        writeInt(c, "ip_mode", mode);
    }

    // ---- 隐私开关 ----
    public static boolean noScreenshot(Context c) {
        return readBool(c, KEY_NO_SCREENSHOT, false);
    }

    public static void setNoScreenshot(Context c, boolean b) {
        writeBool(c, KEY_NO_SCREENSHOT, b);
    }

    public static boolean noNotify(Context c) {
        return readBool(c, KEY_NO_NOTIFY, false);
    }

    public static void setNoNotify(Context c, boolean b) {
        writeBool(c, KEY_NO_NOTIFY, b);
    }

    public static boolean hideRecents(Context c) {
        return readBool(c, KEY_HIDE_RECENTS, false);
    }

    public static void setHideRecents(Context c, boolean b) {
        writeBool(c, KEY_HIDE_RECENTS, b);
    }

    // ---- 余额提醒 ----
    public static boolean isAlertEnabled(Context c) {
        return readBool(c, KEY_ALERT_ENABLED, false);
    }

    public static void setAlertEnabled(Context c, boolean b) {
        writeBool(c, KEY_ALERT_ENABLED, b);
    }

    /** 锁屏连续输错限制：默认开启，用户可在设置里关掉。 */
    public static boolean isLockLimitEnabled(Context c) {
        return readBool(c, "lock_limit_enabled", true);
    }

    public static void setLockLimitEnabled(Context c, boolean enabled) {
        writeBool(c, "lock_limit_enabled", enabled);
    }

    public static double getAlertThreshold(Context c) {
        return readFloat(c, KEY_ALERT_THRESHOLD, 10f);
    }

    public static void setAlertThreshold(Context c, double v) {
        writeFloat(c, KEY_ALERT_THRESHOLD, (float) v);
    }

    /**
     * 配额类服务商（Codex / Kimi Code / GLM Coding 这类按窗口给额度的）没有金额余额，
     * 用百分比判断「快用完」，阈值固定 20%：再高会天天响，再低就来不及切换。
     */
    public static final int QUOTA_ALERT_PERCENT = 20;

    /** 上次见到的配额百分比，用来判断窗口有没有重置过。 */
    public static int getQuotaLastPercent(Context c, int providerId) {
        return readInt(c, "quota_last_pct_" + providerId, -1);
    }

    public static void setQuotaLastPercent(Context c, int providerId, int pct) {
        writeInt(c, "quota_last_pct_" + providerId, pct);
    }

    /** 这一轮低配额提醒是否已经发过，避免每 15 分钟重复响。 */
    public static boolean isQuotaLowSent(Context c, int providerId) {
        return readBool(c, "quota_low_sent_" + providerId, false);
    }

    public static void setQuotaLowSent(Context c, int providerId, boolean sent) {
        writeBool(c, "quota_low_sent_" + providerId, sent);
    }

    // ---- 后台刷新退避 ----
    /** 连续失败次数：成功清零，失败累加，调度按 2 的幂延后。 */
    public static int getRefreshFails(Context c) {
        return readInt(c, "refresh_fails", 0);
    }

    public static void setRefreshFails(Context c, int n) {
        writeInt(c, "refresh_fails", Math.max(n, 0));
    }

    public static int bumpRefreshFails(Context c) {
        int n = getRefreshFails(c) + 1;
        setRefreshFails(c, n);
        return n;
    }

    // ---- 定时刷新 ----
    public static boolean isAutoRefresh(Context c) {
        return readBool(c, KEY_AUTO_REFRESH, false);
    }

    public static void setAutoRefresh(Context c, boolean b) {
        writeBool(c, KEY_AUTO_REFRESH, b);
    }

    // ---- 静音时段 ----
    public static boolean isQuietEnabled(Context c) {
        return readBool(c, KEY_QUIET_ENABLED, false);
    }

    public static void setQuietEnabled(Context c, boolean b) {
        writeBool(c, KEY_QUIET_ENABLED, b);
    }

    public static int getQuietStart(Context c) {
        return readInt(c, KEY_QUIET_START, 23); // 23:00
    }

    public static void setQuietStart(Context c, int h) {
        writeInt(c, KEY_QUIET_START, h);
    }

    public static int getQuietEnd(Context c) {
        return readInt(c, KEY_QUIET_END, 7); // 07:00
    }

    public static void setQuietEnd(Context c, int h) {
        writeInt(c, KEY_QUIET_END, h);
    }

    public static boolean inQuietHours(Context c) {
        if (!isQuietEnabled(c)) return false;
        int now = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        int start = getQuietStart(c);
        int end = getQuietEnd(c);
        // 24:00 是合法的结束点：0:00–24:00 表示全天静音。
        if (end >= 24) return now >= start;
        if (start == end) return false;
        if (start < end) {
            return now >= start && now < end;
        } else {
            return now >= start || now < end; // 跨午夜
        }
    }

    // ---- 常驻通知 ----
    public static boolean isStickyNotify(Context c) {
        return readBool(c, KEY_STICKY_NOTIFY, false);
    }

    public static void setStickyNotify(Context c, boolean b) {
        writeBool(c, KEY_STICKY_NOTIFY, b);
    }

    // ---- UA / 日志 ---- TLS 证书校验恒开启（安全要求），不再提供关闭开关

    /** 默认 UA：应用名/版本号，全部动态取，不写死任何版本。 */
    public static String defaultUserAgent(Context c) {
        String label = "APIBalance";
        try {
            android.content.pm.ApplicationInfo ai = c.getApplicationInfo();
            label = String.valueOf(ai.loadLabel(c.getPackageManager()));
        } catch (Throwable diagErr) {
            Diag.w("AppPrefs", diagErr);
        }
        return label + "/" + BuildConfig.VERSION_NAME;
    }

    /** 用户自定义的趣味卡片文案；为空则用内置文案。 */
    public static String getCustomQuip(Context c) {
        return readString(c, "custom_quip", "");
    }

    public static void setCustomQuip(Context c, String q) {
        writeString(c, "custom_quip", q == null ? "" : q);
    }

    /** 代理鉴权（部分企业代理需要账号密码）。 */
    public static String getProxyUser(Context c) {
        return readString(c, "proxy_user", "");
    }

    public static void setProxyUser(Context c, String u) {
        writeString(c, "proxy_user", u == null ? "" : u);
    }

    public static String getProxyPass(Context c) {
        return readString(c, "proxy_pass", "");
    }

    public static void setProxyPass(Context c, String pw) {
        writeString(c, "proxy_pass", pw == null ? "" : pw);
    }

    /** 用户昵称（仅本机保存）。未设置时返回空串，界面显示 NULL。 */
    /** 是否使用旧版设置界面（「我的」页可一键切回旧版）。 */
    /** 清空本模块记录的全部设置（恢复出厂用）。 */
    public static void clearAll(Context c) {
        sp(c).edit().clear().apply();
    }

    /** 屏蔽更新提示的截止时间戳；0 表示未屏蔽。 */
    public static long getMuteUpdateUntil(Context c) {
        return readLong(c, "mute_update_until", 0L);
    }

    public static void setMuteUpdateUntil(Context c, long until) {
        writeLong(c, "mute_update_until", until);
    }

    public static boolean isUpdateMuted(Context c) {
        return System.currentTimeMillis() < getMuteUpdateUntil(c);
    }

    /** 屏蔽公告提示的截止时间戳；0 表示未屏蔽。 */
    public static long getMuteNoticeUntil(Context c) {
        return readLong(c, "mute_notice_until", 0L);
    }

    public static void setMuteNoticeUntil(Context c, long until) {
        writeLong(c, "mute_notice_until", until);
    }

    public static boolean isNoticeMuted(Context c) {
        return System.currentTimeMillis() < getMuteNoticeUntil(c);
    }

    /** 是否已经提示过「长按可自定义峰谷文案」。 */
    public static boolean isQuipHintShown(Context c) {
        return readBool(c, "quip_hint_shown", false);
    }

    public static void setQuipHintShown(Context c, boolean shown) {
        writeBool(c, "quip_hint_shown", shown);
    }

    public static boolean isLegacyUi(Context c) {
        // 默认走新版设置：老版长列表仍保留，可在引导页最后一屏或设置里切回去
        return readBool(c, "legacy_ui", false);
    }

    public static void setLegacyUi(Context c, boolean legacy) {
        writeBool(c, "legacy_ui", legacy);
    }

    public static String getNickname(Context c) {
        return readString(c, "nickname", "");
    }

    public static void setNickname(Context c, String n) {
        writeString(c, "nickname", n == null ? "" : n);
    }

    public static String getUserAgent(Context c) {
        String v = readString(c, KEY_USER_AGENT, null);
        // 旧版本存下来的 "APIBalance/1.x.x" 视为未自定义：跟随当前版本号重新生成
        if (v == null || v.trim().isEmpty() || v.matches("APIBalance/[0-9]+(\\.[0-9]+)*")) {
            return defaultUserAgent(c);
        }
        return v;
    }

    public static void setUserAgent(Context c, String ua) {
        writeString(c, KEY_USER_AGENT, ua);
    }

    public static boolean isReqLog(Context c) {
        return readBool(c, KEY_REQ_LOG, false);
    }

    public static void setReqLog(Context c, boolean b) {
        writeBool(c, KEY_REQ_LOG, b);
    }

    // ---- 字体大小 ----
    public static int getFontSize(Context c) {
        return readInt(c, KEY_FONT_SIZE, 1);
    }

    public static void setFontSize(Context c, int v) {
        writeInt(c, KEY_FONT_SIZE, v);
    }

    public static float getFontScale(Context c) {
        int v = getFontSize(c);
        return v == 0 ? 0.9f : v == 2 ? 1.2f : 1.0f;
    }

    // ---- 自定义背景 ----
    public static String getBgPath(Context c) {
        return readString(c, KEY_BG_PATH, null);
    }

    public static void setBgPath(Context c, String p) {
        writeString(c, KEY_BG_PATH, p);
    }

    // ---- 悬浮窗 ----
    public static boolean isFloatWin(Context c) {
        return readBool(c, KEY_FLOAT, false);
    }

    public static void setFloatWin(Context c, boolean b) {
        writeBool(c, KEY_FLOAT, b);
    }

    // ---- 刷新间隔（秒）----
    public static int getRefreshIntervalSec(Context c) {
        return readInt(c, KEY_REFRESH_INTERVAL, 3600); // 默认 1 小时
    }

    public static void setRefreshIntervalSec(Context c, int sec) {
        writeInt(c, KEY_REFRESH_INTERVAL, sec);
    }

    /**
     * 真正生效的刷新间隔。小于 60 秒（手动刷新或旧版本残留值）一律回落到 1 小时。
     * 定时闹钟与开机恢复都必须走这里，否则会出现「重启后每分钟请求一次」。
     */
    public static int getEffectiveRefreshIntervalSec(Context c) {
        int sec = getRefreshIntervalSec(c);
        return sec < 60 ? 3600 : sec;
    }

    // ---- 当前服务商 ----
    /**
     * 服务商选择存在 balance_prefs（历史原因，与 settings 分文件存放）。
     * 主界面、悬浮球、小组件、后台刷新统一从这里读，避免各处各写一份键名。
     */
    public static int getProviderId(Context c) {
        return c.getSharedPreferences("balance_prefs", Context.MODE_PRIVATE)
                .getInt("provider_id", ProviderConfig.PROVIDER_DEEPSEEK);
    }

    // ---- 语言：0=跟随系统 1=中文 2=English ----
    private static final String KEY_LANG = "language";
    private static final String KEY_LAST_UPDATE_CHECK = "last_update_check";

    public static int getLanguage(Context c) {
        return readInt(c, KEY_LANG, 0);
    }


    public static void setLanguage(Context c, int lang) {
        writeInt(c, KEY_LANG, lang);
    }

    public static long getLastUpdateCheck(Context c) {
        return readLong(c, KEY_LAST_UPDATE_CHECK, 0);
    }

    public static void setLastUpdateCheck(Context c, long t) {
        writeLong(c, KEY_LAST_UPDATE_CHECK, t);
    }

    // ---- 自定义汇率（URL + 约定 JSON，用户提供地址）----
    private static final String KEY_RATE_JSON = "rate_json";
    private static final String KEY_RATE_URL = "rate_url";
    private static final String KEY_RATE_HTTP = "rate_http";

    /** 用户自定义汇率 JSON（从用户提供的 URL 拉取缓存），如 {"usd_cny": 7.20}。 */
    public static String getRateJson(Context c) {
        return readString(c, KEY_RATE_JSON, null);
    }

    public static void setRateJson(Context c, String json) {
        writeString(c, KEY_RATE_JSON, json);
    }

    /** 用户提供的汇率 JSON 地址（约定的 JSON 格式：{"usd_cny": 7.20}）。 */
    public static String getRateUrl(Context c) {
        return readString(c, KEY_RATE_URL, null);
    }

    public static void setRateUrl(Context c, String url) {
        writeString(c, KEY_RATE_URL, url);
    }

    /** 调试开关：只允许汇率请求使用 HTTP，默认关闭。 */
    public static boolean isRateHttpAllowed(Context c) {
        return readBool(c, KEY_RATE_HTTP, false);
    }

    public static void setRateHttpAllowed(Context c, boolean allowed) {
        writeBool(c, KEY_RATE_HTTP, allowed);
    }

    /** 解析用户汇率（USD→CNY）。JSON 无效或缺失时返回默认 7.2。 */
    public static double getUsdCnyRate(Context c) {
        return parseUsdCnyRate(getRateJson(c));
    }

    /** 纯解析逻辑，方便单测覆盖异常 JSON 与边界值。 */
    static double parseUsdCnyRate(String json) {
        if (json == null || json.trim().isEmpty()) return 7.2;
        try {
            com.google.gson.JsonElement root =
                    com.google.gson.JsonParser.parseString(json);
            if (!root.isJsonObject()) return 7.2;
            com.google.gson.JsonElement value = root.getAsJsonObject().get("usd_cny");
            if (value == null || !value.isJsonPrimitive()) return 7.2;
            double rate = Double.parseDouble(value.getAsString());
            if (rate > 0.1 && rate < 100) return rate;
        } catch (Exception ignored) {
            // 用户填错地址或接口返回非 JSON 时静默回退默认汇率，页面仍可用。
        }
        return 7.2;
    }

    // ---- 定时自动深色 ----
    private static final String KEY_AUTO_DARK = "auto_dark";
    private static final String KEY_AUTO_DARK_START = "auto_dark_start";
    private static final String KEY_AUTO_DARK_END = "auto_dark_end";

    public static boolean isAutoDark(Context c) {
        return readBool(c, KEY_AUTO_DARK, false);
    }

    public static void setAutoDark(Context c, boolean b) {
        writeBool(c, KEY_AUTO_DARK, b);
    }

    public static int getAutoDarkStart(Context c) {
        return readInt(c, KEY_AUTO_DARK_START, 22);
    }

    public static int getAutoDarkEnd(Context c) {
        return readInt(c, KEY_AUTO_DARK_END, 7);
    }

    public static void setAutoDarkStart(Context c, int h) {
        writeInt(c, KEY_AUTO_DARK_START, h);
    }

    public static void setAutoDarkEnd(Context c, int h) {
        writeInt(c, KEY_AUTO_DARK_END, h);
    }

    public static boolean inAutoDarkHours(Context c) {
        if (!isAutoDark(c)) return false;
        int now = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        int start = getAutoDarkStart(c);
        int end = getAutoDarkEnd(c);
        if (start <= end) {
            return now >= start && now < end;
        }
        return now >= start || now < end; // 跨午夜
    }

    // ---- 定时自动锁（0=关闭 1/5/15 分钟）----
    private static final String KEY_AUTO_LOCK_MIN = "auto_lock_minutes";

    public static int getAutoLockMinutes(Context c) {
        return readInt(c, KEY_AUTO_LOCK_MIN, 0);
    }

    public static void setAutoLockMinutes(Context c, int minutes) {
        writeInt(c, KEY_AUTO_LOCK_MIN, minutes);
    }

    // ---- 首次引导 / 专业模式 ----
    private static final String KEY_ONBOARDING_DONE = "onboarding_done";
    private static final String KEY_PRO_MODE = "pro_mode";

    public static boolean isOnboardingDone(Context c) {
        return readBool(c, KEY_ONBOARDING_DONE, false);
    }

    public static void setOnboardingDone(Context c, boolean b) {
        sp(c).edit().putBoolean(KEY_ONBOARDING_DONE, b).commit();
    }

    /** 用户协议与隐私政策版本。 */
    public static final String LEGAL_VERSION = "2.0";

    /** 当前版本协议是否已被用户接受。 */
    public static boolean isLegalAccepted(Context c) {
        return LEGAL_VERSION.equals(readString(c, "legal_version", ""));
    }

    /** 记录用户已同意当前版本协议。 */
    public static void acceptLegal(Context c) {
        sp(c).edit().putString("legal_version", LEGAL_VERSION).commit();
    }

    public static boolean isProMode(Context c) {
        // 专业模式默认关闭；必须阅读并同意免责声明后才开启。
        return readBool(c, KEY_PRO_MODE, false);
    }

    public static void setProMode(Context c, boolean b) {
        writeBool(c, KEY_PRO_MODE, b);
    }

    // ---- Kimi 开放平台区域：0=国内 api.moonshot.cn，1=国际 api.moonshot.ai ----
    private static final String KEY_KIMI_REGION = "kimi_region";

    public static int getKimiRegion(Context c) {
        return readInt(c, KEY_KIMI_REGION, 0);
    }

    public static void setKimiRegion(Context c, int region) {
        writeInt(c, KEY_KIMI_REGION, region == 1 ? 1 : 0);
    }

    // ---- 自定义供应商配置 ----
    private static final String KEY_CUSTOM_NAME = "custom_provider_name";
    private static final String KEY_CUSTOM_URL = "custom_provider_url";
    private static final String KEY_CUSTOM_AUTH = "custom_provider_auth"; // 0=Bearer 1=x-api-key
    private static final String KEY_CUSTOM_CURRENCY = "custom_provider_currency";
    private static final String KEY_CUSTOM_PATH = "custom_provider_path"; // 余额字段 JSON 路径
    private static final String KEY_CUSTOM_MODE = "custom_provider_mode"; // 0=单接口 1=One-API 两段式

    public static final int CUSTOM_MODE_SINGLE = 0;
    public static final int CUSTOM_MODE_ONEAPI = 1;

    public static String getCustomProviderName(Context c) {
        return readString(c, KEY_CUSTOM_NAME, "");
    }

    public static void setCustomProviderName(Context c, String v) {
        writeString(c, KEY_CUSTOM_NAME, v);
    }

    public static String getCustomProviderUrl(Context c) {
        return readString(c, KEY_CUSTOM_URL, "");
    }

    public static void setCustomProviderUrl(Context c, String v) {
        writeString(c, KEY_CUSTOM_URL, v);
    }

    public static int getCustomProviderAuth(Context c) {
        return readInt(c, KEY_CUSTOM_AUTH, ProviderConfig.AUTH_BEARER);
    }

    public static void setCustomProviderAuth(Context c, int v) {
        writeInt(c, KEY_CUSTOM_AUTH, v);
    }

    public static String getCustomProviderCurrency(Context c) {
        return readString(c, KEY_CUSTOM_CURRENCY, "CNY");
    }

    public static void setCustomProviderCurrency(Context c, String v) {
        writeString(c, KEY_CUSTOM_CURRENCY, v);
    }

    public static String getCustomProviderPath(Context c) {
        return readString(c, KEY_CUSTOM_PATH, "");
    }

    public static void setCustomProviderPath(Context c, String v) {
        writeString(c, KEY_CUSTOM_PATH, v);
    }

    public static int getCustomProviderMode(Context c) {
        return readInt(c, KEY_CUSTOM_MODE, CUSTOM_MODE_SINGLE);
    }

    public static void setCustomProviderMode(Context c, int v) {
        writeInt(c, KEY_CUSTOM_MODE, v == CUSTOM_MODE_ONEAPI
                ? CUSTOM_MODE_ONEAPI : CUSTOM_MODE_SINGLE);
    }

    /** 是否已配置自定义供应商（名称与 URL 均非空）。 */
    public static boolean hasCustomProvider(Context c) {
        return !getCustomProviderName(c).trim().isEmpty() && !getCustomProviderUrl(c).trim().isEmpty();
    }

    /** 我的页自定义头像（SAF 授权后的 URI）。 */
    public static String getAvatarUri(Context c) {
        return readString(c, "avatar_uri", "");
    }

    public static void setAvatarUri(Context c, String uri) {
        writeString(c, "avatar_uri", uri == null ? "" : uri);
    }

    /** 上次运行的版本号，用于识别强制降级。 */
    public static int getLastVersionCode(Context c) {
        return readInt(c, "last_version_code", 0);
    }

    public static void setLastVersionCode(Context c, int v) {
        writeInt(c, "last_version_code", v);
    }

    // ===== 分享文案模板 =====
    public static int getShareTpl(Context c) {
        return readInt(c, "share_tpl", 0);
    }

    public static void setShareTpl(Context c, int v) {
        writeInt(c, "share_tpl", v);
    }

    public static String getShareTplCustom(Context c) {
        return readString(c, "share_tpl_custom", "");
    }

    public static void setShareTplCustom(Context c, String v) {
        writeString(c, "share_tpl_custom", v == null ? "" : v);
    }

    /** 实验性功能：MD3 组件开关（v1.5）。 */
    public static boolean isExperimentalMd3(Context c) {
        return readBool(c, "exp_md3", false);
    }

    public static void setExperimentalMd3(Context c, boolean on) {
        writeBool(c, "exp_md3", on);
    }

    /** 分享卡片配色：0 深蓝 / 1 粉色 / 2 极简白 / 3 跟随主题强调色（v1.5）。 */
    public static int getShareCardStyle(Context c) {
        return readInt(c, "share_card_style", 0);
    }

    public static void setShareCardStyle(Context c, int v) {
        writeInt(c, "share_card_style", v);
    }

    /** 崩溃页紧急备份：在「备份与恢复」页开启后允许无密码导出，关闭时只能凭密码导出。key 保留旧名避免升级丢偏好。 */
    public static boolean isEmergencyBackup(Context c) {
        return readBool(c, "exp_emergency_backup", false);
    }

    public static void setEmergencyBackup(Context c, boolean on) {
        writeBool(c, "exp_emergency_backup", on);
    }

    /** 设置页响应式布局，仅在平板/折叠屏且本开关开启时生效。 */
    public static boolean isResponsiveSettings(Context c) {
        return readBool(c, "exp_responsive_settings", false);
    }

    public static void setResponsiveSettings(Context c, boolean on) {
        writeBool(c, "exp_responsive_settings", on);
    }

    /** 设置页导航位置：0 左、1 上、2 右。 */
    public static int getSettingsNavPosition(Context c) {
        return readInt(c, "settings_nav_position", 0);
    }

    public static void setSettingsNavPosition(Context c, int pos) {
        writeInt(c, "settings_nav_position", pos);
    }

    /** 设置分类进入时的逐项滑入动画；关闭后沿用整体淡入。 */
    public static boolean isSettingsStagger(Context c) {
        return readBool(c, "settings_stagger", true);
    }

    public static void setSettingsStagger(Context c, boolean on) {
        writeBool(c, "settings_stagger", on);
    }

    /** 返回二次确认：默认开启，避免侧滑一次就退出桌面。 */
    public static boolean isBackGuard(Context c) {
        return readBool(c, "back_guard", true);
    }

    public static void setBackGuard(Context c, boolean on) {
        writeBool(c, "back_guard", on);
    }

    /** 悬浮窗面板自定义背景（SAF URI）。 */
    public static String getFloatBgUri(Context c) {
        return readString(c, "float_bg_uri", "");
    }

    public static void setFloatBgUri(Context c, String uri) {
        writeString(c, "float_bg_uri", uri == null ? "" : uri);
    }

    // ---- 悬浮窗自定义样式：形状 / 大小 / 配色 / 透明度 / 面板风格 ----
    public static int getFloatStyle(Context c) { return readInt(c, "float_style", 0); }
    public static void setFloatStyle(Context c, int v) { writeInt(c, "float_style", v); }
    public static int getFloatSizeIdx(Context c) { return readInt(c, "float_size", 1); }
    public static void setFloatSizeIdx(Context c, int v) { writeInt(c, "float_size", v); }
    public static int getFloatOpacity(Context c) { return readInt(c, "float_opacity", 88); }
    public static void setFloatOpacity(Context c, int v) { writeInt(c, "float_opacity", clampFloatOpacity(v)); }

    static int clampFloatOpacity(int v) {
        return Math.max(30, Math.min(100, v));
    }
    public static int getFloatColor(Context c) { return readInt(c, "float_color", 0); }
    public static void setFloatColor(Context c, int v) { writeInt(c, "float_color", v); }
    public static int getFloatPanelStyle(Context c) { return readInt(c, "float_panel_style", 0); }
    public static void setFloatPanelStyle(Context c, int v) { writeInt(c, "float_panel_style", v); }
}


