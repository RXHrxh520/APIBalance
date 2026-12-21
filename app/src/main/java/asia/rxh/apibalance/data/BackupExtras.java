package asia.rxh.apibalance.data;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 备份包里的新版数据扩展（extra.txt）。
 *
 * 老版本只认识 keys.txt（C/P/A 凭据）；新版本把「新版新增、且不含安全开关」的用户数据放进
 * 同目录的 extra.txt：
 * - 余额历史、Token 用量（都是 JSON 数组，新版新增的存储）
 * - 主题风格/强调色、昵称、头像 URI、语言、显示货币、字体大小、设置导航位置等纯展示/内容偏好
 *
 * 安全边界：锁屏开关、隐藏余额、防截屏、代理、提醒阈值、调试/实验开关、Pro 标记等行为与安全偏好
 * 一律不导出、也不恢复；恢复时按白名单逐条校验类型，伪造 extra.txt 也改不了这些开关。
 * 旧版 App 解包时只认 keys.txt，会自然忽略 extra.txt，所以新备份仍能在旧版恢复凭据。
 */
public final class BackupExtras {

    public static final String ENTRY = "extra.txt";
    public static final int MAX_SIZE_BYTES = 6 * 1024 * 1024;

    private static final String PREF_SETTINGS = "settings";
    private static final String PREF_THEME = "theme";
    private static final String PREF_HISTORY = "balance_history";
    private static final String PREF_USAGE = "token_usage";

    private static final Map<String, Character> ALLOWED_PREFS = new HashMap<String, Character>();

    static {
        // settings: 只放纯展示/内容偏好，键名与类型必须精确匹配
        ALLOWED_PREFS.put(PREF_SETTINGS + "/nickname", 's');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/avatar_uri", 's');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/language", 'i');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/display_currency", 'i');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/font_size", 'i');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/settings_nav_position", 'i');
        ALLOWED_PREFS.put(PREF_SETTINGS + "/kimi_region", 'i');
        // theme: 仅风格与强调色
        ALLOWED_PREFS.put(PREF_THEME + "/style_index", 'i');
        ALLOWED_PREFS.put(PREF_THEME + "/color_index", 'i');
    }

    private static final Map<String, String> ALLOWED_JSON = new HashMap<String, String>();

    static {
        ALLOWED_JSON.put(PREF_HISTORY + "/history", "array");
        ALLOWED_JSON.put(PREF_USAGE + "/usage", "array");
    }

    private BackupExtras() {
    }

    /** 判断某个 SharedPreferences 键是否允许进入备份：供单测与恢复白名单共用。 */
    public static boolean isAllowedPref(String file, String key, char type) {
        if (file == null || key == null) return false;
        Character expected = ALLOWED_PREFS.get(file + "/" + key);
        return expected != null && expected.charValue() == type;
    }

    /** 生成 extra.txt 文本；没有任何可备份数据时返回空串（调用方不写该条目）。 */
    public static String collect(Context ctx) {
        if (ctx == null) return "";
        Context app = ctx.getApplicationContext();
        StringBuilder sb = new StringBuilder();
        sb.append("# APIBalance extras v1\n");

        // 1) 余额历史与 Token 用量：整段 JSON 数组，读取时仍会严格 parse 校验
        collectJson(app, sb, PREF_HISTORY, "history");
        collectJson(app, sb, PREF_USAGE, "usage");

        // 2) 白名单偏好（主题/昵称/语言/显示/字体/导航）
        for (String spec : ALLOWED_PREFS.keySet()) {
            int slash = spec.indexOf('/');
            String file = spec.substring(0, slash);
            String key = spec.substring(slash + 1);
            char type = ALLOWED_PREFS.get(spec);
            SharedPreferences sp;
            try {
                sp = app.getSharedPreferences(file, Context.MODE_PRIVATE);
            } catch (Throwable t) {
                continue;
            }
            if (!sp.contains(key)) continue;
            try {
                if (type == 'i') {
                    int v = sp.getInt(key, 0);
                    sb.append("S\t").append(file).append('\t').append(key)
                            .append("\ti\t").append(b64(String.valueOf(v))).append('\n');
                } else {
                    String v = sp.getString(key, null);
                    if (v == null) continue;
                    sb.append("S\t").append(file).append('\t').append(key)
                            .append("\ts\t").append(b64(v)).append('\n');
                }
            } catch (Throwable ignored) {
                // 类型损坏的旧偏好跳过，不要让整份备份失败
            }
        }
        // 只有标题行不算有效数据
        return sb.length() > 24 ? sb.toString() : "";
    }

    private static void collectJson(Context app, StringBuilder sb, String file, String key) {
        try {
            SharedPreferences sp = app.getSharedPreferences(file, Context.MODE_PRIVATE);
            String raw = sp.getString(key, null);
            if (raw == null || raw.trim().isEmpty() || raw.length() > MAX_SIZE_BYTES) return;
            new JSONArray(raw); // 只导出合法 JSON 数组
            sb.append("D\t").append(file).append('\t').append(key)
                    .append('\t').append(b64(raw)).append('\n');
        } catch (Throwable ignored) {
        }
    }

    /**
     * 恢复 extra.txt：逐条按白名单校验，非法/未知条目计入 failed。
     * 使用 commit() 同步落盘，避免恢复后立刻杀进程重启时异步 apply 尚未写完。
     */
    public static int restore(Context ctx, String text) {
        if (ctx == null || text == null) return 1;
        Context app = ctx.getApplicationContext();
        int failed = 0;
        for (String line : text.split("\n")) {
            if (line.trim().isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\t");
            try {
                if ("D".equals(p[0]) && p.length >= 4) {
                    String file = p[1];
                    String key = p[2];
                    String kind = ALLOWED_JSON.get(file + "/" + key);
                    if (!"array".equals(kind)) {
                        failed++;
                        continue;
                    }
                    if (p[3].length() > MAX_SIZE_BYTES * 2) {
                        failed++;
                        continue;
                    }
                    String raw = unb64(p[3]);
                    if (raw.length() > MAX_SIZE_BYTES) {
                        failed++;
                        continue;
                    }
                    new JSONArray(raw); // 非 JSON 数组直接算失败，绝不写入
                    boolean ok = app.getSharedPreferences(file, Context.MODE_PRIVATE)
                            .edit().putString(key, raw).commit();
                    if (!ok) failed++;
                } else if ("S".equals(p[0]) && p.length >= 5) {
                    String file = p[1];
                    String key = p[2];
                    char type = p[3].length() == 1 ? p[3].charAt(0) : '?';
                    if (!isAllowedPref(file, key, type)) {
                        failed++;
                        continue;
                    }
                    String val = unb64(p[4]);
                    SharedPreferences.Editor ed = app.getSharedPreferences(file, Context.MODE_PRIVATE).edit();
                    if (type == 'i') {
                        ed.putInt(key, Integer.parseInt(val.trim()));
                    } else {
                        if (val.length() > 2048) {
                            failed++;
                            continue;
                        }
                        ed.putString(key, val);
                    }
                    if (!ed.commit()) failed++;
                } else {
                    failed++;
                }
            } catch (Throwable t) {
                failed++;
            }
        }
        return failed;
    }

    private static String b64(String s) {
        return Base64.encodeToString(s.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    private static String unb64(String s) throws UnsupportedEncodingException {
        return new String(Base64.decode(s, Base64.NO_WRAP), "UTF-8");
    }
}