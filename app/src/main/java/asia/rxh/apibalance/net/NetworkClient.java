package asia.rxh.apibalance.net;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.debug.DebugFixtures;
import asia.rxh.apibalance.model.ProviderConfig;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import okhttp3.Call;
import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * 统一网络请求层：余额查询的所有请求（前台/后台定时刷新）都走这里，保证代理、超时、重试、UA、认证方式等设置行为一致。
 * TLS 证书校验恒开启，不允许关闭（设置里也不提供开关）。
 */
public final class NetworkClient {

    private NetworkClient() {
    }

    /** 多次重建客户端（切换代理/超时）时复用连接池，避免旧连接被闲置线程占着不放。 */
    private static final ConnectionPool SHARED_POOL = new ConnectionPool(5, 5, TimeUnit.MINUTES);

    /** 统一的 OkHttp 调度参数：给批量/并发刷新留余量，但不让单主机无限排队。 */
    private static OkHttpClient.Builder tuned(OkHttpClient.Builder b, int timeoutSec) {
        RequestPolicy.applyTimeouts(b, timeoutSec);
        Dispatcher dispatcher = new Dispatcher();
        dispatcher.setMaxRequests(32);
        dispatcher.setMaxRequestsPerHost(8);
        return b.dispatcher(dispatcher)
                .connectionPool(SHARED_POOL)
                .retryOnConnectionFailure(true);
    }

    public static final class HttpException extends Exception {
        public final int code;
        public final String body;

        HttpException(int code, String body) {
            super("HTTP " + code);
            this.code = code;
            this.body = body;
        }
    }

    public static final class ParseException extends Exception {
        public ParseException(String msg) {
            super(msg);
        }
    }

    public static final class UnsupportedException extends Exception {
        public final String providerName;

        UnsupportedException(Context ctx, String providerName) {
            super(providerName + ctx.getString(R.string.x_002));
            this.providerName = providerName;
        }
    }

    public static ProviderConfig.BalanceResult fetch(Context ctx, int providerId, String apiKey) throws Exception {
        return fetch(ctx, providerId, apiKey, null);
    }

    /** 可取消版本：切换服务商/离开页面时传入的 Cancel 会中止当前 Call 和后续重试。 */
    public static ProviderConfig.BalanceResult fetch(Context ctx, int providerId, String apiKey,
            RequestCancel cancel) throws Exception {
        return fetchProvider(ctx, ProviderConfig.get(ctx, providerId), apiKey, cancel);
    }

    /** 内部入口：允许 One-API 两段式构造临时 Provider，但仍复用同一套网络/认证/重试。 */
    static ProviderConfig.BalanceResult fetchProvider(Context ctx,
            ProviderConfig.Provider provider, String apiKey) throws Exception {
        return fetchProvider(ctx, provider, apiKey, null);
    }

    static ProviderConfig.BalanceResult fetchProvider(Context ctx,
            ProviderConfig.Provider provider, String apiKey, RequestCancel cancel) throws Exception {
        RequestCancel.throwIfCancelled(cancel);
        try {
            return fetchProviderOnce(ctx, provider, apiKey, cancel);
        } catch (Exception first) {
            if (RequestCancel.isCanceled(first) || RequestCancel.isCancelled(cancel)) throw first;
            // 硅基流动有国内站和国际站两套域名，key 归属决定哪套能通；
            // 国内站失败时换国际站再试一次，仍失败就报原始错误。
            ProviderConfig.Provider alt = alternateProvider(provider);
            if (alt == null) throw first;
            try {
                return fetchProviderOnce(ctx, alt, apiKey, cancel);
            } catch (Exception ignored) {
                if (RequestCancel.isCanceled(ignored) || RequestCancel.isCancelled(cancel)) throw ignored;
                throw first;
            }
        }
    }

    /** 备用站点；只为已知双域名服务商返回，其余返回 null。 */
    private static ProviderConfig.Provider alternateProvider(ProviderConfig.Provider p) {
        if (p.id == ProviderConfig.PROVIDER_SILICONFLOW
                && p.balanceUrl.contains("api.siliconflow.cn")) {
            return new ProviderConfig.Provider(p.id, p.name, p.keyPrefixes,
                    p.balanceUrl.replace("api.siliconflow.cn", "api.siliconflow.com"),
                    p.authType, "USD", p.type, p.balancePath, p.modeLabel);
        }
        return null;
    }

    private static ProviderConfig.BalanceResult fetchProviderOnce(Context ctx,
            ProviderConfig.Provider provider, String apiKey, RequestCancel cancel) throws Exception {
        RequestCancel.throwIfCancelled(cancel);
        if (!provider.isQuerySupported()) {
            throw new UnsupportedException(ctx, provider.name);
        }
        if (ProviderConfig.isOneApiCustom(ctx, provider.id)) {
            return OneApiBilling.fetch(ctx, provider, apiKey, cancel);
        }
        // Debug 夹具：仍走 provider.parse()，保证验证的是真实解析与 UI，而不是硬编码结果。
        if (DebugFixtures.isEnabled(provider.id)) {
            String fixture = DebugFixtures.jsonFor(provider.id);
            if (fixture != null) return provider.parse(ctx, fixture);
        }
        if (okHttpAvailable()) {
            try {
                return fetchViaOkHttp(ctx, provider, apiKey, cancel);
            } catch (HttpException | ParseException | UnsupportedException e) {
                throw e;
            } catch (java.io.IOException e) {
                throw e;
            } catch (Throwable diagErr) {
                // OKHttp 运行时不可用（或被裁剪）时走内置实现，但要知道是哪一步挂的。
                Diag.w("NetworkClient.okhttp", diagErr);
            }
        }
        return fetchViaHttpUrlConnection(ctx, provider, apiKey, cancel);
    }

    private static boolean okHttpAvailable() {
        try {
            Class.forName("okhttp3.OkHttpClient");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static ProviderConfig.BalanceResult fetchViaOkHttp(Context ctx,
            ProviderConfig.Provider provider, String apiKey, RequestCancel cancel) throws Exception {
        RequestCancel.throwIfCancelled(cancel);
        int timeoutSec = RequestPolicy.timeoutSec(AppPrefs.getTimeoutSec(ctx));
        int retryCount = RequestPolicy.retryCount(AppPrefs.getRetryCount(ctx));
        int configuredIpMode = AppPrefs.getIpMode(ctx);
        int activeIpMode = NetworkDns.initialMode(configuredIpMode);
        int fallbackIpMode = NetworkDns.fallbackMode(configuredIpMode);
        OkHttpClient client = buildOkHttpClient(ctx, timeoutSec, true, activeIpMode);
        Request request = buildRequest(ctx, provider, apiKey);
        int attempt = 0;
        boolean proxyFallbackDone = !AppPrefs.isProxyEnabled(ctx);
        boolean ipFallbackDone = fallbackIpMode < 0;
        boolean openRouterKeyFallback = false;

        if (BuildConfig.DEBUG) {
            android.util.Log.d("APIBalance-Net", "fetch " + provider.name
                    + " dns=" + AppPrefs.getDnsMode(ctx) + " ip=" + activeIpMode);
        }

        while (true) {
            RequestCancel.throwIfCancelled(cancel);
            long started = System.currentTimeMillis();
            Call call = client.newCall(request);
            if (!cancelRegister(call, cancel)) throw new RequestCancel.CanceledException();
            try (Response resp = call.execute()) {
                int code = resp.code();
                if (BuildConfig.DEBUG) {
                    android.util.Log.d("APIBalance-Net", "http " + code + " "
                            + (System.currentTimeMillis() - started) + "ms "
                            + resp.request().url().host());
                }
                if (code == 200) {
                    String json = resp.body() == null ? "" : resp.body().string();
                    return parseBody(ctx, provider, json);
                } else if (code == 401) {
                    if (provider.id == ProviderConfig.PROVIDER_OPENROUTER && !openRouterKeyFallback) {
                        openRouterKeyFallback = true;
                        request = request.newBuilder()
                                .url("https://openrouter.ai/api/v1/key").build();
                        continue;
                    }
                    throw new HttpException(401, null);
                } else if (code == 429) {
                    if (attempt < retryCount) {
                        long waitMs = RequestPolicy.retryAfterMs(resp.header("Retry-After"));
                        attempt++;
                        RequestPolicy.sleep(waitMs, cancel);
                        continue;
                    }
                    throw new HttpException(429, null);
                } else {
                    String body = resp.body() == null ? null : resp.body().string();
                    if (attempt < retryCount && RequestPolicy.retryableStatus(code)) {
                        attempt++;
                        RequestPolicy.sleep(RequestPolicy.backoffMs(attempt), cancel);
                        continue;
                    }
                    throw new HttpException(code, truncate(body, 200));
                }
            } catch (java.io.IOException ioe) {
                if (RequestCancel.isCanceled(ioe) || RequestCancel.isCancelled(cancel)) throw ioe;
                if (BuildConfig.DEBUG) {
                    android.util.Log.w("APIBalance-Net", "io " + ioe.getClass().getSimpleName()
                            + " after " + (System.currentTimeMillis() - started) + "ms"
                            + " ip=" + activeIpMode + " proxy=" + AppPrefs.isProxyEnabled(ctx));
                }
                // 代理失败先摘掉代理再试一次；代理关掉后仍失败，再尝试另一协议族。
                if (!proxyFallbackDone) {
                    proxyFallbackDone = true;
                    client = buildOkHttpClient(ctx, timeoutSec, false, activeIpMode);
                    continue;
                }
                if (!ipFallbackDone) {
                    ipFallbackDone = true;
                    activeIpMode = fallbackIpMode;
                    client = buildOkHttpClient(ctx, timeoutSec, false, activeIpMode);
                    continue;
                }
                if (ioe instanceof SocketTimeoutException && attempt < retryCount) {
                    attempt++;
                    RequestPolicy.sleep(RequestPolicy.backoffMs(attempt), cancel);
                    continue;
                }
                throw ioe;
            } finally {
                cancelUnregister(call, cancel);
            }
        }
    }

    private static boolean cancelRegister(Call call, RequestCancel cancel) {
        return cancel == null || cancel.register(call);
    }

    private static void cancelUnregister(Call call, RequestCancel cancel) {
        if (cancel != null) cancel.unregister(call);
    }

    private static volatile OkHttpClient GENERIC_HTTP;
    private static volatile OkHttpClient GENERIC_HTTP_PROXY;
    private static volatile String GENERIC_HTTP_PROXY_KEY;

    public static OkHttpClient http() {
        OkHttpClient c = GENERIC_HTTP;
        if (c == null) {
            synchronized (NetworkClient.class) {
                c = GENERIC_HTTP;
                if (c == null) {
                    c = tuned(new OkHttpClient.Builder(), RequestPolicy.DEFAULT_TIMEOUT_SEC)
                            .build();
                    GENERIC_HTTP = c;
                }
            }
        }
        return c;
    }

    /**
     * SOCKS5 的账号密码只能由 JVM 的 SOCKS 实现读取，OkHttp 没有对应 API。
     * 不装这个认证器，界面上填的用户名密码等于没填，带认证的 SOCKS5 必然握手失败。
     */
    static void installSocksAuth(Context ctx) {
        String user = AppPrefs.getProxyUser(ctx);
        if (user == null || user.isEmpty()) return;
        try {
            java.net.Authenticator.setDefault(new SocksAuth(user, AppPrefs.getProxyPass(ctx)));
        } catch (Throwable diagErr) {
            Diag.w("NetworkClient", diagErr);
        }
    }

    /** 只接管代理认证；服务端 401 必须返回 null 放行。名字被 proguard-rules.pro 固定住。 */
    static final class SocksAuth extends java.net.Authenticator {
        private final String user;
        private final String pass;

        SocksAuth(String user, String pass) {
            this.user = user;
            this.pass = pass == null ? "" : pass;
        }

        @Override
        protected java.net.PasswordAuthentication getPasswordAuthentication() {
            if (getRequestorType() != java.net.Authenticator.RequestorType.PROXY) return null;
            return new java.net.PasswordAuthentication(user, pass.toCharArray());
        }
    }

    /** 通用请求客户端（GitHub 公开接口、公告、头像下载）。 */
    public static OkHttpClient http(Context ctx) {
        if (ctx == null) return http();
        boolean proxyOn = AppPrefs.isProxyEnabled(ctx);
        if (!proxyOn && !NetworkDns.isCustom(ctx)) return http();
        boolean socks = AppPrefs.getProxyType(ctx) == 1;
        final String user = AppPrefs.getProxyUser(ctx);
        final String pass = AppPrefs.getProxyPass(ctx);
        String key = proxyOn + ":" + AppPrefs.getProxyHost(ctx) + ":" + AppPrefs.getProxyPort(ctx)
                + ":" + (socks ? 1 : 0) + ":" + user
                + "|" + NetworkDns.cacheKey(ctx, -1);
        OkHttpClient cached = GENERIC_HTTP_PROXY;
        if (cached != null && key.equals(GENERIC_HTTP_PROXY_KEY)) return cached;
        synchronized (NetworkClient.class) {
            if (GENERIC_HTTP_PROXY != null && key.equals(GENERIC_HTTP_PROXY_KEY)) {
                return GENERIC_HTTP_PROXY;
            }
            OkHttpClient.Builder b = tuned(new OkHttpClient.Builder(), RequestPolicy.DEFAULT_TIMEOUT_SEC)
                    .dns(NetworkDns.dnsFor(ctx, -1));
            if (proxyOn) {
                b.proxy(new Proxy(socks ? Proxy.Type.SOCKS : Proxy.Type.HTTP,
                        new InetSocketAddress(AppPrefs.getProxyHost(ctx),
                                AppPrefs.getProxyPort(ctx))));
                if (!socks && !user.isEmpty()) {
                    b.proxyAuthenticator((route, response) -> response.request().newBuilder()
                            .header("Proxy-Authorization", okhttp3.Credentials.basic(user, pass)).build());
                }
                if (socks) installSocksAuth(ctx);
            }
            GENERIC_HTTP_PROXY = b.build();
            GENERIC_HTTP_PROXY_KEY = key;
            return GENERIC_HTTP_PROXY;
        }
    }

    private static volatile OkHttpClient FETCH_HTTP;
    private static volatile String FETCH_HTTP_KEY;

    private static OkHttpClient buildOkHttpClient(Context ctx, int timeoutSec) {
        return buildOkHttpClient(ctx, timeoutSec, true, -1);
    }

    private static synchronized OkHttpClient buildOkHttpClient(Context ctx, int timeoutSec,
            boolean useProxy) {
        return buildOkHttpClient(ctx, timeoutSec, useProxy, -1);
    }

    private static synchronized OkHttpClient buildOkHttpClient(Context ctx, int timeoutSec,
            boolean useProxy, int ipModeOverride) {
        boolean proxyOn = useProxy && AppPrefs.isProxyEnabled(ctx);
        String key = timeoutSec + "|" + proxyOn + "|" + (proxyOn
                ? AppPrefs.getProxyHost(ctx) + ":" + AppPrefs.getProxyPort(ctx) + ":"
                + AppPrefs.getProxyType(ctx) + ":" + AppPrefs.getProxyUser(ctx)
                : "") + "|" + NetworkDns.cacheKey(ctx, ipModeOverride);
        OkHttpClient cached = FETCH_HTTP;
        if (cached != null && key.equals(FETCH_HTTP_KEY)) return cached;

        OkHttpClient.Builder b = tuned(new OkHttpClient.Builder(), timeoutSec)
                .dns(NetworkDns.dnsFor(ctx, ipModeOverride));
        if (proxyOn) {
            boolean socks = AppPrefs.getProxyType(ctx) == 1;
            b.proxy(new Proxy(socks ? Proxy.Type.SOCKS : Proxy.Type.HTTP,
                    new InetSocketAddress(AppPrefs.getProxyHost(ctx), AppPrefs.getProxyPort(ctx))));
            // SOCKS5 的账号密码由 JVM 的 SOCKS 认证器处理；HTTP 代理走 proxyAuthenticator。
            if (!socks && !AppPrefs.getProxyUser(ctx).isEmpty()) {
                final String pu = AppPrefs.getProxyUser(ctx);
                final String pp = AppPrefs.getProxyPass(ctx);
                b.proxyAuthenticator((route, response) -> response.request().newBuilder()
                        .header("Proxy-Authorization", okhttp3.Credentials.basic(pu, pp)).build());
            }
            if (socks) installSocksAuth(ctx);
        }
        OkHttpClient built = b.build();
        FETCH_HTTP = built;
        FETCH_HTTP_KEY = key;
        return built;
    }

    private static Request buildRequest(Context ctx, ProviderConfig.Provider provider, String apiKey) {
        String clean = cleanKey(apiKey);
        Request.Builder rb = new Request.Builder()
                .url(buildUrl(ctx, provider))
                .header("Accept", "application/json")
                .header("User-Agent", AppPrefs.getUserAgent(ctx));
        switch (provider.authType) {
            case ProviderConfig.AUTH_X_API_KEY:
                rb.header("x-api-key", clean);
                rb.header("anthropic-version", ProviderConfig.ANTHROPIC_VERSION);
                break;
            case ProviderConfig.AUTH_RAW:
                rb.header("Authorization", clean);
                break;
            case ProviderConfig.AUTH_GLM:
                rb.header("Authorization", GlmAuth.authorization(clean));
                break;
            case ProviderConfig.AUTH_CODEX: {
                String[] parts = clean.split("\\|", 2);
                rb.header("Authorization", "Bearer " + parts[0].trim());
                rb.header("User-Agent", "codex-cli");
                if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                    rb.header("ChatGPT-Account-Id", parts[1].trim());
                }
                break;
            }
            case ProviderConfig.AUTH_VOLC: {
                String[] parts = clean.split("\\|", 2);
                if (parts.length < 2) {
                    throw new IllegalArgumentException("VOLC_CREDENTIAL_FORMAT");
                }
                Map<String, String> headers = VolcSigner.headers(parts[0].trim(), parts[1].trim());
                for (Map.Entry<String, String> e : headers.entrySet()) {
                    rb.header(e.getKey(), e.getValue());
                }
                break;
            }
            case ProviderConfig.AUTH_COOKIE:
                rb.header("Cookie", cookieHeader(apiKey));
                rb.header("User-Agent", BROWSER_UA);
                rb.header("Accept-Language", COOKIE_LANG);
                String ref = refererOf(provider.balanceUrl);
                if (ref != null) rb.header("Referer", ref);
                break;
            default:
                rb.header("Authorization", "Bearer " + clean);
                break;
        }
        return rb.build();
    }

    /** 调试页/探测按钮统一拿当前生效的地址，避免 Kimi 区域或新端点仍走旧静态值。 */
    public static String endpointFor(Context ctx, ProviderConfig.Provider provider) {
        return buildUrl(ctx, provider);
    }

    private static String buildUrl(Context ctx, ProviderConfig.Provider provider) {
        String balanceUrl = provider.balanceUrl;
        if (provider.id == ProviderConfig.PROVIDER_KIMI) {
            String host = AppPrefs.getKimiRegion(ctx) == 1
                    ? "https://api.moonshot.ai" : "https://api.moonshot.cn";
            balanceUrl = host + "/v1/users/me/balance";
        }
        HttpUrl base = HttpUrl.parse(balanceUrl);
        if (base == null) return balanceUrl;
        HttpUrl.Builder b = base.newBuilder();
        long now = System.currentTimeMillis();
        if (provider.id == ProviderConfig.PROVIDER_ANTHROPIC) {
            Calendar start = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            start.set(Calendar.DAY_OF_MONTH, 1);
            start.set(Calendar.HOUR_OF_DAY, 0);
            start.set(Calendar.MINUTE, 0);
            start.set(Calendar.SECOND, 0);
            start.set(Calendar.MILLISECOND, 0);
            b.addQueryParameter("starting_at", iso(start.getTime()));
            b.addQueryParameter("ending_at", iso(new Date(now + 24L * 60 * 60 * 1000)));
            b.addQueryParameter("bucket_width", "1d");
            b.addQueryParameter("limit", "31");
        } else if (provider.id == ProviderConfig.PROVIDER_OPENAI) {
            long start = (now - 30L * 24 * 60 * 60 * 1000) / 1000L;
            long end = now / 1000L;
            b.addQueryParameter("start_time", String.valueOf(start));
            b.addQueryParameter("end_time", String.valueOf(end));
            b.addQueryParameter("bucket_width", "1d");
            b.addQueryParameter("limit", "31");
        }
        return b.build().toString();
    }

    private static String iso(Date date) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(date);
    }

    /** 网页登录态的固定 UA：服务端会按 UA 判定是不是浏览器会话，用 App 的 UA 会被直接踢回登录页。 */
    private static final String BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/131.0.0.0 Safari/537.36";
    private static final String COOKIE_LANG = "zh-CN,zh;q=0.9,en;q=0.8";

    /**
     * Cookie 允许从浏览器开发者工具整段粘贴：可能是 "a=1; b=2"，也可能一行一个。
     * 这里统一拆开再拼成合法的一条，顺便去掉误带的 "Cookie:" 前缀。
     */
    private static String cookieHeader(String raw) {
        if (raw == null) return "";
        String s = raw.replace("\r", "\n").trim();
        if (s.regionMatches(true, 0, "Cookie:", 0, 7)) s = s.substring(7);
        StringBuilder sb = new StringBuilder();
        for (String line : s.split("\n")) {
            String part = line.trim();
            if (part.regionMatches(true, 0, "Cookie:", 0, 7)) part = part.substring(7).trim();
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append("; ");
            sb.append(part);
        }
        return sb.toString();
    }

    /** 网页接口普遍校验 Referer 是否同站，拿请求地址的 scheme://host 兜底。 */
    private static String refererOf(String url) {
        if (url == null || url.trim().isEmpty()) return null;
        try {
            java.net.URI u = java.net.URI.create(url);
            String scheme = u.getScheme() == null ? "https" : u.getScheme();
            String host = u.getHost();
            return host == null ? url : scheme + "://" + host + "/";
        } catch (Exception e) {
            return url;
        }
    }

    private static String cleanKey(String key) {
        if (key == null) return "";
        String k = key.trim();
        if (k.regionMatches(true, 0, "Bearer ", 0, 7)) k = k.substring(7).trim();
        if (k.regionMatches(true, 0, "Authorization:", 0, 14)) {
            k = k.substring(14).trim();
        }
        return k;
    }

    private static ProviderConfig.BalanceResult fetchViaHttpUrlConnection(Context ctx,
            ProviderConfig.Provider provider, String apiKey, RequestCancel cancel) throws Exception {
        RequestCancel.throwIfCancelled(cancel);
        int timeoutSec = RequestPolicy.timeoutSec(AppPrefs.getTimeoutSec(ctx));
        int retryCount = RequestPolicy.retryCount(AppPrefs.getRetryCount(ctx));
        int attempt = 0;
        String clean = cleanKey(apiKey);

        while (true) {
            RequestCancel.throwIfCancelled(cancel);
            HttpURLConnection conn = null;
            try {
                URL url = new URL(buildUrl(ctx, provider));
                if (AppPrefs.isProxyEnabled(ctx)) {
                    Proxy proxy = new Proxy(AppPrefs.getProxyType(ctx) == 1
                            ? Proxy.Type.SOCKS : Proxy.Type.HTTP,
                            new InetSocketAddress(AppPrefs.getProxyHost(ctx), AppPrefs.getProxyPort(ctx)));
                    conn = (HttpURLConnection) url.openConnection(proxy);
                    if (AppPrefs.getProxyType(ctx) != 1 && !AppPrefs.getProxyUser(ctx).isEmpty()) {
                        String raw = AppPrefs.getProxyUser(ctx) + ":" + AppPrefs.getProxyPass(ctx);
                        conn.setRequestProperty("Proxy-Authorization", "Basic "
                                + android.util.Base64.encodeToString(raw.getBytes("UTF-8"),
                                android.util.Base64.NO_WRAP));
                    }
                    if (AppPrefs.getProxyType(ctx) == 1) installSocksAuth(ctx);
                } else {
                    conn = (HttpURLConnection) url.openConnection();
                }
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("User-Agent", AppPrefs.getUserAgent(ctx));
                applyAuth(conn, provider, clean);
                conn.setConnectTimeout(timeoutSec * 1000);
                conn.setReadTimeout(timeoutSec * 1000);
                if (cancel != null) {
                    if (!cancel.register(conn)) throw new RequestCancel.CanceledException();
                }

                int responseCode = conn.getResponseCode();
                if (responseCode == 200) {
                    String json = readStream(conn.getInputStream());
                    return parseBody(ctx, provider, json);
                } else if (responseCode == 401) {
                    throw new HttpException(401, null);
                } else if (responseCode == 429) {
                    if (attempt < retryCount) {
                        long waitMs = RequestPolicy.retryAfterMs(conn.getHeaderField("Retry-After"));
                        attempt++;
                        RequestPolicy.sleep(waitMs, cancel);
                        continue;
                    }
                    throw new HttpException(429, null);
                } else {
                    InputStream es = conn.getErrorStream();
                    String body = es == null ? null : readStream(es);
                    if (attempt < retryCount && RequestPolicy.retryableStatus(responseCode)) {
                        attempt++;
                        RequestPolicy.sleep(RequestPolicy.backoffMs(attempt), cancel);
                        continue;
                    }
                    throw new HttpException(responseCode, truncate(body, 200));
                }
            } catch (RequestCancel.CanceledException e) {
                throw e;
            } catch (java.io.IOException e) {
                if (RequestCancel.isCanceled(e) || RequestCancel.isCancelled(cancel)) throw e;
                if (e instanceof SocketTimeoutException && attempt < retryCount) {
                    attempt++;
                    RequestPolicy.sleep(RequestPolicy.backoffMs(attempt), cancel);
                    continue;
                }
                throw e;
            } finally {
                if (conn != null) {
                    if (cancel != null) cancel.unregister(conn);
                    conn.disconnect();
                }
            }
        }
    }

    private static void applyAuth(HttpURLConnection conn, ProviderConfig.Provider provider, String key) {
        switch (provider.authType) {
            case ProviderConfig.AUTH_X_API_KEY:
                conn.setRequestProperty("x-api-key", key);
                conn.setRequestProperty("anthropic-version", ProviderConfig.ANTHROPIC_VERSION);
                break;
            case ProviderConfig.AUTH_RAW:
                conn.setRequestProperty("Authorization", key);
                break;
            case ProviderConfig.AUTH_GLM:
                conn.setRequestProperty("Authorization", GlmAuth.authorization(key));
                break;
            case ProviderConfig.AUTH_CODEX: {
                String[] parts = key.split("\\|", 2);
                conn.setRequestProperty("Authorization", "Bearer " + parts[0].trim());
                conn.setRequestProperty("User-Agent", "codex-cli");
                if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                    conn.setRequestProperty("ChatGPT-Account-Id", parts[1].trim());
                }
                break;
            }
            case ProviderConfig.AUTH_VOLC: {
                String[] parts = key.split("\\|", 2);
                if (parts.length < 2) throw new IllegalArgumentException("VOLC_CREDENTIAL_FORMAT");
                for (Map.Entry<String, String> e
                        : VolcSigner.headers(parts[0].trim(), parts[1].trim()).entrySet()) {
                    conn.setRequestProperty(e.getKey(), e.getValue());
                }
                break;
            }
            case ProviderConfig.AUTH_COOKIE:
                conn.setRequestProperty("Cookie", cookieHeader(key));
                conn.setRequestProperty("User-Agent", BROWSER_UA);
                conn.setRequestProperty("Accept-Language", COOKIE_LANG);
                String ref = refererOf(provider.balanceUrl);
                if (ref != null) conn.setRequestProperty("Referer", ref);
                break;
            default:
                conn.setRequestProperty("Authorization", "Bearer " + key);
                break;
        }
    }

    /** 火山引擎签名：HMAC-SHA256，固定 billing 服务的 QueryBalanceAcct。 */
    static final class VolcSigner {
        private static final String HOST = ProviderConfig.VOLC_BILLING_HOST;
        private static final String QUERY = "Action=QueryBalanceAcct&Version=2022-01-01";
        private static final String REGION = "cn-north-1";
        private static final String SERVICE = "billing";

        static Map<String, String> headers(String ak, String sk) {
            try {
                String xDate = utcDate();
                String shortDate = xDate.substring(0, 8);
                String payloadHash = sha256Hex("");
                String canonicalHeaders = "host:" + HOST + "\n"
                        + "x-content-sha256:" + payloadHash + "\n"
                        + "x-date:" + xDate + "\n";
                String signedHeaders = "host;x-content-sha256;x-date";
                String canonicalRequest = "GET\n/\n" + QUERY + "\n" + canonicalHeaders
                        + "\n" + signedHeaders + "\n" + payloadHash;
                String scope = shortDate + "/" + REGION + "/" + SERVICE + "/request";
                String stringToSign = "HMAC-SHA256\n" + xDate + "\n" + scope + "\n"
                        + sha256Hex(canonicalRequest);
                byte[] kDate = hmac(sk.getBytes(StandardCharsets.UTF_8),
                        shortDate.getBytes(StandardCharsets.UTF_8));
                byte[] kRegion = hmac(kDate, REGION.getBytes(StandardCharsets.UTF_8));
                byte[] kService = hmac(kRegion, SERVICE.getBytes(StandardCharsets.UTF_8));
                byte[] kSigning = hmac(kService, "request".getBytes(StandardCharsets.UTF_8));
                String signature = hex(hmac(kSigning, stringToSign.getBytes(StandardCharsets.UTF_8)));
                Map<String, String> out = new HashMap<>();
                out.put("X-Date", xDate);
                out.put("X-Content-Sha256", payloadHash);
                out.put("Authorization", "HMAC-SHA256 Credential=" + ak + "/" + scope
                        + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature);
                return out;
            } catch (Throwable t) {
                throw new IllegalStateException("VOLC_SIGN_FAILED");
            }
        }

        private static String utcDate() {
            SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.format(new Date());
        }
    }

    private static byte[] hmac(byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha256Hex(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hex(byte[] data) {
        StringBuilder sb = new StringBuilder(data.length * 2);
        for (byte b : data) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    private static String readStream(InputStream is) throws Exception {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            return sb.toString();
        }
    }

    /** 两条传输链路共用同一套响应解析与异常归一化，避免错误文案分叉。 */
    private static ProviderConfig.BalanceResult parseBody(Context ctx,
            ProviderConfig.Provider provider, String json) throws ParseException {
        try {
            return provider.parse(ctx, json);
        } catch (Exception parseEx) {
            throw new ParseException(parseEx.getMessage() == null
                    ? "unknown" : parseEx.getMessage());
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

}
