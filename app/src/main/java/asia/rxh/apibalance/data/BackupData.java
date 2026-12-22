package asia.rxh.apibalance.data;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import asia.rxh.apibalance.model.AccountManager;
import asia.rxh.apibalance.model.CustomProviderStore;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.util.CryptoManager;

import org.json.JSONArray;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 新版备份数据（唯一格式）：加密 zip 里只有一个 data.txt。
 *
 * <p>不读取旧版 keys.txt / extra.txt，也不兼容旧版“pid\tBase64”行。文件必须先有固定版本头；
 * 每一行都按固定列数、固定类型校验，未知或非法行会让整份备份在写入任何数据前失败，
 * 避免伪造备份夹带隐藏条目或借旧格式解析器绕过白名单。</p>
 *
 * <p>记录类型：C 自定义服务商、P 服务商主 Key、A 多账户、D JSON 数据、S 白名单偏好。
 * 锁屏、隐藏余额、防截屏、代理、提醒、实验/调试、Pro 等行为/安全开关一律不导出、不恢复。</p>
 */
public final class BackupData {

    public static final String ENTRY = "data.txt";
    public static final String HEADER = "# APIBalance backup data v4";
    public static final int MAX_SIZE_BYTES = 16 * 1024 * 1024;
    public static final int MAX_LINES = 50000;

    private static final String PREF_SETTINGS = "settings";
    private static final String PREF_THEME = "theme";
    private static final String PREF_HISTORY = "balance_history";
    private static final String PREF_USAGE = "token_usage";
    private static final int MAX_PREF_STRING_BYTES = 2048;
    private static final Pattern B64 = Pattern.compile("^[A-Za-z0-9+/]*={0,2}$");

    private static final Map<String, Character> ALLOWED_PREFS = new HashMap<String, Character>();
    private static final Map<String, String> ALLOWED_JSON = new HashMap<String, String>();

    static {
        ALLOWED_PREFS.put(PREF_SETTINGS + "/nickname", 's');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/avatar_uri", 's');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/language", 'i');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/display_currency", 'i');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/font_size", 'i');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/settings_nav_position", 'i');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/kimi_region", 'i');
        ALLOWED_PREFS.put(PREF_THEME + "/style_index", 'i');
        ALLOWED_PREFS.put(PREF_THEME + "/color_index", 'i');

        ALLOWED_JSON.put(PREF_HISTORY + "/history", "array");
        ALLOWED_JSON.put(PREF_USAGE + "/usage", "array");
    }

    private BackupData() {
    }

    /** 白名单判断，供单测与恢复共用。 */
    public static boolean isAllowedPref(String file, String key, char type) {
        if (file == null || key == null) return false;
        Character expected = ALLOWED_PREFS.get(file + "/" + key);
        return expected != null && expected.charValue() == type;
    }

    /** 解析后的一条记录。只保存已经过结构校验的原始字段，真正写盘在 restore() 中进行。 */
    static final class Record {
        char type;
        int providerId;
        String file;
        String key;
        char valueType;
        String b64a;
        String b64b;
    }

    /** 生成新格式备份文本；编码失败或超出体积上限会明确抛错，不会静默漏掉数据。 */
    public static String collect(Context ctx) throws IOException {
        if (ctx == null) throw new IOException("no context");
        Context app = ctx.getApplicationContext();
        StringBuilder sb = new StringBuilder(256);
        sb.append(HEADER).append('\n');

        List<CustomProviderStore.Item> customs = CustomProviderStore.list(app);
        Set<Integer> providerIds = new LinkedHashSet<Integer>();
        for (int pid = 0; pid <= ProviderConfig.PROVIDER_MAX; pid++) providerIds.add(pid);
        for (CustomProviderStore.Item it : customs) {
            if (it == null || !ProviderConfig.isCustomId(it.id)) continue;
            String encoded = CustomProviderStore.encode(it);
            if (encoded == null || encoded.isEmpty()) throw new IOException("custom encode failed");
            sb.append("C\t").append(it.id).append('\t').append(b64(encoded)).append('\n');
            providerIds.add(it.id);
        }
        for (int pid : providerIds) {
            String v = safeRead(app, "provider_" + pid + "_api_key");
            if (v == null || v.isEmpty()) continue;
            sb.append("P\t").append(pid).append('\t').append(b64(v)).append('\n');
        }
        // 多账户不依赖主 Key 是否存在，单独遍历所有服务商，避免漏掉只有子账户的配置
        for (int pid : providerIds) {
            List<AccountManager.Account> accounts = AccountManager.getAccounts(app, pid);
            for (AccountManager.Account a : accounts) {
                if (a == null || a.name == null || a.name.trim().isEmpty()
                        || a.key == null || a.key.isEmpty()) continue;
                sb.append("A\t").append(pid).append('\t')
                        .append(b64(a.name)).append('\t').append(b64(a.key)).append('\n');
            }
        }

        collectJson(app, sb, PREF_HISTORY, "history");
        collectJson(app, sb, PREF_USAGE, "usage");
        for (String spec : ALLOWED_PREFS.keySet()) {
            int slash = spec.indexOf('/');
            String file = spec.substring(0, slash);
            String key = spec.substring(slash + 1);
            char type = ALLOWED_PREFS.get(spec);
            SharedPreferences sp = app.getSharedPreferences(file, Context.MODE_PRIVATE);
            if (!sp.contains(key)) continue;
            try {
                String val = type == 'i'
                        ? String.valueOf(sp.getInt(key, 0))
                        : sp.getString(key, null);
                if (val == null) continue;
                if (type == 's' && val.getBytes(StandardCharsets.UTF_8).length > MAX_PREF_STRING_BYTES) continue;
                sb.append("S\t").append(file).append('\t').append(key)
                        .append('\t').append(type).append('\t').append(b64(val)).append('\n');
            } catch (Throwable ignored) {
                // 类型损坏的本机偏好跳过，不影响其余条目
            }
        }
        if (sb.toString().getBytes(StandardCharsets.UTF_8).length > MAX_SIZE_BYTES) {
            throw new IOException("backup data too large");
        }
        return sb.toString();
    }

    private static void collectJson(Context app, StringBuilder sb, String file, String key) {
        try {
            SharedPreferences sp = app.getSharedPreferences(file, Context.MODE_PRIVATE);
            String raw = sp.getString(key, null);
            if (raw == null || raw.trim().isEmpty()) return;
            if (raw.getBytes(StandardCharsets.UTF_8).length > MAX_SIZE_BYTES) return;
            new JSONArray(raw);
            sb.append("D\t").append(file).append('\t').append(key)
                    .append('\t').append(b64(raw)).append('\n');
        } catch (Throwable ignored) {
        }
    }

    private static String safeRead(Context ctx, String key) {
        try {
            return CryptoManager.read(ctx, key);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 严格解析整份文本：先完整校验，再允许任何写入。任何一行非法都会让整份备份被拒绝。
     * 不在解析阶段使用 android.util.Base64，方便 JVM 单测覆盖结构校验。
     */
    static List<Record> parse(String text) throws IOException {
        if (text == null) throw new IOException("empty backup");
        if (text.getBytes(StandardCharsets.UTF_8).length > MAX_SIZE_BYTES) {
            throw new IOException("backup too large");
        }
        String[] lines = text.split("\n", -1);
        if (lines.length == 0 || !HEADER.equals(lines[0])) {
            throw new IOException("unsupported backup data header");
        }
        if (lines.length > MAX_LINES) throw new IOException("too many lines");

        List<Record> out = new ArrayList<Record>();
        Set<Integer> customIds = new HashSet<Integer>();
        Set<Integer> mainKeys = new HashSet<Integer>();
        Set<String> accounts = new HashSet<String>();
        Set<String> dataKeys = new HashSet<String>();
        Set<String> prefKeys = new HashSet<String>();

        // 第一遍：结构、类型、白名单、唯一性
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            if (line.isEmpty()) continue;
            if (line.length() > MAX_SIZE_BYTES * 2) throw new IOException("line too long");
            if (line.charAt(0) == '#') throw new IOException("unexpected comment");
            String[] p = line.split("\t", -1);
            Record r = new Record();
            r.type = p[0].length() == 1 ? p[0].charAt(0) : '?';
            if (r.type == 'C') {
                if (p.length != 3) throw new IOException("bad C record");
                r.providerId = parseIntStrict(p[1]);
                if (!ProviderConfig.isCustomId(r.providerId)) throw new IOException("bad custom id");
                requireB64(p[2], false);
                if (!customIds.add(r.providerId)) throw new IOException("duplicate custom id");
                r.b64a = p[2];
            } else if (r.type == 'P') {
                if (p.length != 3) throw new IOException("bad P record");
                r.providerId = parseIntStrict(p[1]);
                if (!isProviderRange(r.providerId)) throw new IOException("bad provider id");
                requireB64(p[2], false);
                if (!mainKeys.add(r.providerId)) throw new IOException("duplicate provider key");
                r.b64a = p[2];
            } else if (r.type == 'A') {
                if (p.length != 4) throw new IOException("bad A record");
                r.providerId = parseIntStrict(p[1]);
                if (!isProviderRange(r.providerId)) throw new IOException("bad provider id");
                requireB64(p[2], false);
                requireB64(p[3], false);
                if (!accounts.add(r.providerId + "\t" + p[2])) throw new IOException("duplicate account");
                r.b64a = p[2];
                r.b64b = p[3];
            } else if (r.type == 'D') {
                if (p.length != 4) throw new IOException("bad D record");
                r.file = p[1];
                r.key = p[2];
                if (!"array".equals(ALLOWED_JSON.get(r.file + "/" + r.key))) throw new IOException("json not allowed");
                requireB64(p[3], false);
                if (!dataKeys.add(r.file + "/" + r.key)) throw new IOException("duplicate json");
                r.b64a = p[3];
            } else if (r.type == 'S') {
                if (p.length != 5) throw new IOException("bad S record");
                r.file = p[1];
                r.key = p[2];
                r.valueType = p[3].length() == 1 ? p[3].charAt(0) : '?';
                if (!isAllowedPref(r.file, r.key, r.valueType)) throw new IOException("pref not allowed");
                requireB64(p[4], r.valueType == 's');
                if (!prefKeys.add(r.file + "/" + r.key)) throw new IOException("duplicate pref");
                r.b64a = p[4];
            } else {
                throw new IOException("unknown record");
            }
            out.add(r);
        }

        // 第二遍：自定义服务商的 Key/账户必须指向本备份里声明过的自定义配置
        for (Record r : out) {
            if ((r.type == 'P' || r.type == 'A') && ProviderConfig.isCustomId(r.providerId)
                    && !customIds.contains(r.providerId)) {
                throw new IOException("key without custom provider");
            }
        }
        return out;
    }

    /**
     * 恢复整份新格式备份：先 parse 通过后按 C → P → A → D/S 顺序写入。
     * 返回写盘失败条数；结构非法会直接抛 IOException，此时不会写入任何偏好或 Key。
     */
    public static int restore(Context ctx, String text) throws IOException {
        if (ctx == null) throw new IOException("no context");
        List<Record> records = parse(text);
        Context app = ctx.getApplicationContext();
        int failed = 0;
        for (Record r : records) {
            if (r.type != 'C') continue;
            try {
                String json = unb64(r.b64a);
                CustomProviderStore.Item it = CustomProviderStore.decode(json);
                if (it == null || it.id != r.providerId || !CustomProviderStore.restore(app, it)) failed++;
            } catch (Throwable t) {
                failed++;
            }
        }
        for (Record r : records) {
            if (r.type != 'P') continue;
            try {
                if (!CryptoManager.save(app, "provider_" + r.providerId + "_api_key", unb64(r.b64a))) failed++;
            } catch (Throwable t) {
                failed++;
            }
        }
        for (Record r : records) {
            if (r.type != 'A') continue;
            try {
                if (!AccountManager.saveAccount(app, r.providerId, unb64(r.b64a), unb64(r.b64b))) failed++;
            } catch (Throwable t) {
                failed++;
            }
        }
        for (Record r : records) {
            try {
                if (r.type == 'D') {
                    String raw = unb64(r.b64a);
                    if (raw.getBytes(StandardCharsets.UTF_8).length > MAX_SIZE_BYTES) {
                        failed++;
                        continue;
                    }
                    new JSONArray(raw);
                    if (!app.getSharedPreferences(r.file, Context.MODE_PRIVATE)
                            .edit().putString(r.key, raw).commit()) failed++;
                } else if (r.type == 'S') {
                    String val = unb64(r.b64a);
                    SharedPreferences.Editor ed = app.getSharedPreferences(r.file, Context.MODE_PRIVATE).edit();
                    if (r.valueType == 'i') {
                        ed.putInt(r.key, Integer.parseInt(val.trim()));
                    } else {
                        if (val.getBytes(StandardCharsets.UTF_8).length > MAX_PREF_STRING_BYTES) {
                            failed++;
                            continue;
                        }
                        ed.putString(r.key, val);
                    }
                    if (!ed.commit()) failed++;
                }
            } catch (Throwable t) {
                failed++;
            }
        }
        return failed;
    }

    private static boolean isProviderRange(int id) {
        return (id >= 0 && id <= ProviderConfig.PROVIDER_MAX) || ProviderConfig.isCustomId(id);
    }

    private static int parseIntStrict(String s) throws IOException {
        if (s == null || s.isEmpty() || s.length() > 3) throw new IOException("bad int");
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch < '0' || ch > '9') throw new IOException("bad int");
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new IOException("bad int");
        }
    }

    private static void requireB64(String s, boolean allowEmpty) throws IOException {
        if (s == null) throw new IOException("missing base64");
        if (s.isEmpty()) {
            if (!allowEmpty) throw new IOException("empty value");
            return;
        }
        if ((s.length() & 3) != 0 || !B64.matcher(s).matches()) throw new IOException("bad base64");
    }

    private static String b64(String s) {
        return Base64.encodeToString(s.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    private static String unb64(String s) throws IOException {
        try {
            return new String(Base64.decode(s, Base64.NO_WRAP), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new IOException("bad base64", e);
        }
    }
}
