package asia.rxh.apibalance.data;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import asia.rxh.apibalance.util.Diag;
import android.content.SharedPreferences;

import java.util.Map;

/** 老版本用的是 ds_ 前缀的 SharedPreferences 文件，1.5.4 起统一换成不带前缀的名字。 */
public final class PrefsMigrator {

    private static final String MARKER = "migrated_v2";
    private static final String MARKER_FILE = "migration_meta";

    private static final String[][] MAP = {
            {"ds_settings", "settings"},
            {"ds_privacy", "privacy"},
            {"ds_accounts", "accounts"},
            {"ds_secure_prefs", "secure_prefs"},
            {"ds_balance_prefs", "balance_prefs"},
            {"ds_env", "env"},
            {"ds_onb_tmp", "onboarding_tmp"},
            {"ds_app_prefs", "app_prefs"},
            {"ds_backup_prefs", "backup_prefs"},
            {"ds_theme", "theme"},
            {"ds_debug_prefs", "debug_prefs"},
            {"ds_android_theme", "android_theme"},
            {"ds_balance_history", "balance_history"},
            {"ds_crash_prefs", "crash_prefs"},
            {"ds_token_usage", "token_usage"},
    };

    private PrefsMigrator() {
    }

    public static void migrate(Context ctx) {
        if (ctx == null) return;
        try {
            Context app = ctx.getApplicationContext();
            SharedPreferences meta = app.getSharedPreferences(MARKER_FILE, Context.MODE_PRIVATE);
            if (meta.getBoolean(MARKER, false)) return;
            boolean ok = true;
            for (String[] pair : MAP) {
                // 任一文件复制失败就不写完成标记，下次启动重试。
                if (!copy(app, pair[0], pair[1])) ok = false;
            }
            if (ok) {
                meta.edit().putBoolean(MARKER, true).commit();
            } else {
                android.util.Log.w("PrefsMigrator", "存在未完成的迁移，下次启动重试");
            }
        } catch (Throwable diagErr) {
            Diag.w("PrefsMigrator", diagErr);
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean copy(Context ctx, String from, String to) {
        try {
            SharedPreferences oldSp = ctx.getSharedPreferences(from, Context.MODE_PRIVATE);
            Map<String, ?> all = oldSp.getAll();
            if (all.isEmpty()) return true;
            SharedPreferences newSp = ctx.getSharedPreferences(to, Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = newSp.edit();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                String key = e.getKey();
                if (newSp.contains(key)) continue;   // 已有的不动
                Object v = e.getValue();
                if (v instanceof String) editor.putString(key, (String) v);
                else if (v instanceof Integer) editor.putInt(key, (Integer) v);
                else if (v instanceof Long) editor.putLong(key, (Long) v);
                else if (v instanceof Float) editor.putFloat(key, (Float) v);
                else if (v instanceof Boolean) editor.putBoolean(key, (Boolean) v);
                else if (v instanceof java.util.Set) {
                    //noinspection unchecked
                    editor.putStringSet(key, (java.util.Set<String>) v);
                }
            }
            editor.commit();
            return true;
        } catch (Throwable t) {
            android.util.Log.w("PrefsMigrator", "copy failed: " + from + " -> " + to, t);
            return false;
        }
    }
}
