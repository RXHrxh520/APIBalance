package asia.rxh.apibalance.util;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.NetworkClient;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;

/** 把 HTTP、网络、解析异常翻译成用户能理解的短句。 */
public final class ErrorText {

    private ErrorText() {
    }

    public static String message(Context ctx, int providerId, Throwable error) {
        if (ctx == null) return "";
        ProviderConfig.Provider provider = ProviderConfig.get(ctx, providerId);
        String hint = keyHint(ctx, provider);

        if (error instanceof NetworkClient.HttpException) {
            NetworkClient.HttpException http = (NetworkClient.HttpException) error;
            if (http.code == 401) {
                return hint + " " + ctx.getString(R.string.err_key_invalid);
            }
            if (http.code == 400) {
                return hint + " " + ctx.getString(R.string.err_bad_request);
            }
            if (http.code == 402) {
                return ctx.getString(R.string.err_insufficient);
            }
            if (http.code == 403) {
                String b = http.body == null ? "" : http.body.trim();
                return hint + " " + ctx.getString(R.string.err_forbidden) + (b.isEmpty() ? "" : " · " + b);
            }
            if (http.code == 404) {
                return ctx.getString(R.string.err_endpoint_missing, provider.name);
            }
            if (http.code == 429) {
                return ctx.getString(R.string.err_too_frequent);
            }
            // 400 / 403 / 其它状态：把服务商返回的原文带出来，否则用户只能看到“请求失败”
            String body = http.body == null ? "" : http.body.trim();
            if (!body.isEmpty()) {
                return hint + " HTTP " + http.code + " · " + body;
            }
            if (http.code >= 500) {
                return ctx.getString(R.string.err_server_busy);
            }
            return ctx.getString(R.string.err_http_code, http.code);
        }
        if (error instanceof NetworkClient.ParseException) {
            return ctx.getString(R.string.err_parse_simple, provider.name);
        }
        if (error instanceof NetworkClient.UnsupportedException) {
            return ctx.getString(R.string.err_unsupported, provider.name);
        }
        // 证书问题要排在超时/连不上之前：安卓在 TLS 握手阶段就掐断，
        // 用户看到“连不上”会以为是网络或本程序的锅。
        if (isCertificateFailure(error) && provider != null) {
            return ctx.getString(R.string.err_cert_expired, provider.name);
        }
        if (isTlsHandshakeFailure(error)) {
            return ctx.getString(R.string.err_tls_handshake,
                    provider != null ? provider.name : "");
        }
        if (error instanceof java.net.SocketTimeoutException) {
            return ctx.getString(R.string.err_timeout);
        }
        if (error instanceof java.net.UnknownHostException
                || error instanceof java.net.ConnectException) {
            return ctx.getString(R.string.err_no_network);
        }
        // 连接被重置/管道断开：代理不稳或被中途掐断，和“连不上”不是一回事。
        if (error instanceof java.net.SocketException) {
            String m = String.valueOf(error.getMessage()).toLowerCase(java.util.Locale.US);
            if (m.contains("reset") || m.contains("broken pipe") || m.contains("closed")) {
                return ctx.getString(R.string.err_conn_reset);
            }
        }
        String raw = error == null ? "" : String.valueOf(error.getMessage());
        if (raw.contains("VOLC_CREDENTIAL_FORMAT")) {
            return ctx.getString(R.string.err_volc_credential);
        }
        if (raw.contains("VOLC_SIGN_FAILED")) {
            return ctx.getString(R.string.err_volc_sign);
        }
        return ctx.getString(R.string.err_network_short);
    }

    /**
     * 证书类失败：安卓在 TLS 握手段就会掐断，最外层通常是 SSLHandshakeException，
     * 真正的原因藏在 cause 链里的 CertificateExpiredException / CertPathValidatorException。
     * 这里只认证书相关特征，不把普通 TLS 错误一并吞掉。
     */
    static boolean isCertificateFailure(Throwable error) {
        Throwable t = error;
        for (int depth = 0; t != null && depth < 8; depth++) {
            if (t instanceof java.security.cert.CertificateExpiredException) return true;
            if (t instanceof java.security.cert.CertPathValidatorException) return true;
            if (t instanceof javax.net.ssl.SSLHandshakeException) {
                String m = String.valueOf(t.getMessage()).toLowerCase(java.util.Locale.US);
                // 只把明确指向证书/信任链/主机名的握手失败当成证书问题；
                // “SSL handshake aborted / protocol version”这类低版本协议或套件失败
                // 不能误报成证书过期，具体由 err_tls_handshake 提示。
                if (m.contains("cert") || m.contains("trust") || m.contains("hostname")
                        || m.contains("unknown ca") || m.contains("bad certificate")) return true;
            }
            Throwable cause = t.getCause();
            if (cause == t) break;
            t = cause;
        }
        return false;
    }

    /** TLS 握手阶段失败（证书问题已被上面单独识别，这里只剩协议/套件/中间设备等）。 */
    static boolean isTlsHandshakeFailure(Throwable error) {
        Throwable t = error;
        for (int depth = 0; t != null && depth < 8; depth++) {
            if (t instanceof javax.net.ssl.SSLHandshakeException) return true;
            Throwable cause = t.getCause();
            if (cause == t) break;
            t = cause;
        }
        return false;
    }

    private static String keyHint(Context ctx, ProviderConfig.Provider provider) {
        if (provider == null) return "";
        switch (provider.id) {
            case ProviderConfig.PROVIDER_ANTHROPIC:
                return ctx.getString(R.string.err_hint_anthropic);
            case ProviderConfig.PROVIDER_OPENAI:
                return ctx.getString(R.string.err_hint_openai);
            case ProviderConfig.PROVIDER_CODEX:
                return ctx.getString(R.string.err_hint_codex);
            case ProviderConfig.PROVIDER_VOLCENGINE:
                return ctx.getString(R.string.err_hint_volc);
            case ProviderConfig.PROVIDER_GLM_CODE:
                return ctx.getString(R.string.err_hint_glm_code);
            case ProviderConfig.PROVIDER_KIMI_CODE:
                return ctx.getString(R.string.err_hint_kimi_code);
            default:
                return "";
        }
    }
}
