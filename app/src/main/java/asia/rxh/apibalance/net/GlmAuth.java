package asia.rxh.apibalance.net;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.util.Base64;

import java.nio.charset.StandardCharsets;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 智谱（GLM）鉴权，新旧两套密钥都要能用。 */
public final class GlmAuth {

    private GlmAuth() {
    }

    /** 返回应写入 Authorization 头的值。 */
    public static String authorization(String rawKey) {
        String key = rawKey == null ? "" : rawKey.trim();
        if (key.isEmpty()) return "";
        if (!key.contains(".")) {
            // 新版密钥：整串直接用，不加 Bearer
            return key;
        }
        String[] parts = key.split("\\.", 2);
        String id = parts[0].trim();
        String secret = parts.length > 1 ? parts[1].trim() : "";
        if (id.isEmpty() || secret.isEmpty()) return key;
        long now = System.currentTimeMillis() / 1000L;
        String header = "{\"alg\":\"HS256\",\"sign_type\":\"SIGN\"}";
        String payload = "{\"api_key\":\"" + id + "\",\"exp\":" + (now + 3600L)
                + ",\"timestamp\":" + now + "}";
        String h = b64(header);
        String p = b64(payload);
        String signingInput = h + "." + p;
        return signingInput + "." + hmacSha256(signingInput, secret);
    }

    private static String b64(String s) {
        return Base64.encodeToString(s.getBytes(StandardCharsets.UTF_8),
                Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    private static String hmacSha256(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] sig = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.encodeToString(sig,
                    Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        } catch (Exception e) {
            throw new IllegalStateException("GLM_SIGN_FAILED", e);
        }
    }
}
