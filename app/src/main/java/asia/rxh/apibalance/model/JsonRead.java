package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import asia.rxh.apibalance.util.Diag;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 读接口返回的 JSON 时反复要用的取值动作：空值兜底、数字/字符串互转、按路径取值。
 *
 * <p>这些方法原来堆在 ProviderConfig 里，和 22 家供应商的解析逻辑混在一起，
 * 看一家供应商的字段要跨过一堆通用工具。工具归工具，解析归解析。</p>
 */
public final class JsonRead {

    private JsonRead() {
    }

    public static JsonObject object(JsonObject parent, String key) {
        if (parent == null) return null;
        JsonElement el = parent.get(key);
        return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
    }

    public static double num(JsonObject o, String key) {
        return primitiveNumber(o == null ? null : o.get(key), 0);
    }

    public static double dbl(JsonObject o, String key, double def) {
        JsonElement v = o == null ? null : o.get(key);
        if (v == null || v.isJsonNull() || !v.isJsonPrimitive()) return def;
        if (v.getAsJsonPrimitive().isNumber()) return v.getAsDouble();
        if (v.getAsJsonPrimitive().isString()) {
            try { return Double.parseDouble(v.getAsString().trim()); } catch (Exception diagErr) { Diag.w("ProviderConfig", diagErr); }
        }
        return def;
    }

    public static double primitiveNumber(JsonElement v, double def) {
        if (v == null || v.isJsonNull() || !v.isJsonPrimitive()) return def;
        if (v.getAsJsonPrimitive().isNumber()) return v.getAsDouble();
        if (v.getAsJsonPrimitive().isString()) {
            try { return Double.parseDouble(v.getAsString().trim()); } catch (Exception diagErr) { Diag.w("ProviderConfig", diagErr); }
        }
        return def;
    }

    public static String str(JsonObject o, String key, String def) {
        JsonElement v = o == null ? null : o.get(key);
        if (v == null || v.isJsonNull() || !v.isJsonPrimitive()) return def;
        return v.getAsJsonPrimitive().isString() ? v.getAsString() : def;
    }

    public static String rawText(JsonObject o, String key) {
        JsonElement v = o == null ? null : o.get(key);
        if (v == null || v.isJsonNull() || !v.isJsonPrimitive()) return "";
        return v.getAsJsonPrimitive().getAsString();
    }

    public static double sumAmounts(JsonElement node) {
        double sum = 0;
        if (node == null || node.isJsonNull()) return sum;
        if (node.isJsonObject()) {
            JsonObject o = node.getAsJsonObject();
            JsonElement amt = o.get("amount");
            if (amt != null && amt.isJsonPrimitive()) {
                if (amt.getAsJsonPrimitive().isNumber()) sum += amt.getAsDouble();
                else if (amt.getAsJsonPrimitive().isString()) {
                    try { sum += Double.parseDouble(amt.getAsString().trim()); } catch (Exception diagErr) { Diag.w("ProviderConfig", diagErr); }
                }
            }
            for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                if (!"amount".equals(e.getKey())) sum += sumAmounts(e.getValue());
            }
        } else if (node.isJsonArray()) {
            for (JsonElement e : node.getAsJsonArray()) sum += sumAmounts(e);
        }
        return sum;
    }

    public static String normalizeCurrency(String c) {
        if (c == null) return "CNY";
        String u = c.trim().toUpperCase(Locale.US);
        return u.contains("USD") ? "USD" : "CNY";
    }

    public static double valueAtPath(JsonObject root, String path) throws Exception {
        JsonElement cur = root;
        Matcher m = Pattern.compile("([^.\\[\\]]+)|\\[(\\d+)\\]").matcher(path);
        while (m.find()) {
            if (cur == null || cur.isJsonNull()) {
                throw new IllegalStateException("余额字段路径不存在：" + path);
            }
            if (m.group(1) != null) {
                String key = m.group(1);
                if (!cur.isJsonObject() || !cur.getAsJsonObject().has(key)) {
                    throw new IllegalStateException("余额字段路径不存在：" + path);
                }
                cur = cur.getAsJsonObject().get(key);
            } else {
                int idx = Integer.parseInt(m.group(2));
                if (!cur.isJsonArray()) {
                    throw new IllegalStateException("余额字段路径不是数组：" + path);
                }
                JsonArray arr = cur.getAsJsonArray();
                if (idx < 0 || idx >= arr.size()) {
                    throw new IllegalStateException("余额字段路径下标越界：" + path);
                }
                cur = arr.get(idx);
            }
        }
        if (cur == null || !cur.isJsonPrimitive() || !cur.getAsJsonPrimitive().isNumber()) {
            throw new IllegalStateException("余额字段不是数字：" + path);
        }
        return cur.getAsDouble();
    }
}
