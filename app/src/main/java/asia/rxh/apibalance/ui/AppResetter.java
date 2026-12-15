package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;

import java.io.File;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.Shortcuts;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 「卸载」和「清空重来」两件破坏性操作。
 * 原来长在 MainActivity 里，五百行里夹着删库和杀进程，谁都不敢碰；单独放一处才看得清顺序。
 */
public final class AppResetter {

    /** 可能落盘的 SharedPreferences 名：老版本用过好几套前缀，清不干净就会「重启后设置又回来了」。 */
    private static final String[] PREFS_NAMES = {
            "onboarding_tmp", "secure_prefs", "privacy", "app_prefs", "theme", "settings",
            "accounts", "balance_prefs", "env", "debug_prefs", "android_theme",
            "balance_history", "crash_prefs", "ds_onb_tmp", "ds_secure_prefs", "ds_privacy",
            "ds_app_prefs", "ds_theme", "rxh_env_baseline", "ds_history"
    };

    private static final String[] DATA_DIRS = {
            "shared_prefs", "databases", "files", "cache", "no_backup", "app_webview", "code_cache"
    };

    private AppResetter() {
    }

    /** 卸载入口：先说点软话，用户确认后再交给系统卸载器。 */
    public static void showUninstallPrompt(Activity a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) {
            int rid = a.getResources().getIdentifier("uninstall_" + i, "string", a.getPackageName());
            if (rid != 0) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(a.getString(rid));
            }
        }
        UiDialog.showConfirm(a, a.getString(R.string.uninstall_title), sb.toString(),
                a.getString(R.string.uninstall_go), a.getString(R.string.uninstall_keep),
                () -> uninstall(a), null);
    }

    private static void uninstall(Activity a) {
        try {
            a.startActivity(new Intent(Intent.ACTION_DELETE,
                    Uri.parse("package:" + a.getPackageName())));
        } catch (Throwable t) {
            Diag.w("AppResetter.uninstall", t);
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("package:" + a.getPackageName())));
            } catch (Throwable t2) {
                // 两条路都走不通时不能再无声：用户点「卸载」后什么都没发生是最糟的体验。
                Diag.w("AppResetter.uninstall.view", t2);
                Toast.makeText(a, a.getString(R.string.uninstall_failed), Toast.LENGTH_LONG).show();
            }
        }
    }

    /** 清空本应用的全部数据，然后回到首屏重新起来。 */
    public static void wipe(Activity a) {
        clearAll(a);
        try {
            Intent it = new Intent(a, MainActivity.class);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            a.startActivity(it);
            a.finish();
            android.os.Process.killProcess(android.os.Process.myPid());
        } catch (Throwable t) {
            Diag.w("AppResetter.wipe", t);
        }
    }

    private static void clearAll(Context c) {
        try {
            // 1) 私有目录整包
            File dataDir = c.getFilesDir().getParentFile();
            for (String name : DATA_DIRS) {
                deleteRecursive(new File(dataDir, name));
            }
            // 2) 数据库文件本身（有的还挂在 -journal/-wal 上）
            try {
                String[] dbs = c.databaseList();
                if (dbs != null) {
                    for (String db : dbs) c.deleteDatabase(db);
                }
            } catch (Throwable t) {
                Diag.w("AppResetter.databases", t);
            }
            // 3) 外部私有目录
            try {
                deleteRecursive(c.getExternalFilesDir(null));
                deleteRecursive(c.getExternalCacheDir());
            } catch (Throwable t) {
                Diag.w("AppResetter.external", t);
            }
            // 4) 其它可能落盘的位置
            for (String name : PREFS_NAMES) {
                try {
                    SharedPreferences p = c.getSharedPreferences(name, Context.MODE_PRIVATE);
                    p.edit().clear().commit();
                } catch (Throwable t) {
                    Diag.w("AppResetter.prefs " + name, t);
                }
                try {
                    c.deleteDatabase(name + ".db");
                } catch (Throwable t) {
                    Diag.w("AppResetter.db " + name, t);
                }
            }
            // 5) 快捷方式
            Shortcuts.removeAll(c);
        } catch (Throwable t) {
            Diag.w("AppResetter.clearAll", t);
        }
    }

    private static void deleteRecursive(File f) {
        try {
            if (f == null || !f.exists()) return;
            if (f.isDirectory()) {
                File[] kids = f.listFiles();
                if (kids != null) {
                    for (File k : kids) deleteRecursive(k);
                }
            }
            f.delete();
        } catch (Throwable t) {
            Diag.w("AppResetter.deleteRecursive", t);
        }
    }
}