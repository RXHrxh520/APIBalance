package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Process;

/** 通知权限/开关查询的低版本兼容：API 24 才有 areNotificationsEnabled，API 23 退回 AppOps。 */
public final class NotifyCompat {

    private static final String OP_POST_NOTIFICATION = "android:post_notification";

    private NotifyCompat() {
    }

    public static boolean areNotificationsEnabled(Context c) {
        if (c == null) return false;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return false;
            if (Build.VERSION.SDK_INT >= 24) return nm.areNotificationsEnabled();
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return true;
            int mode = ops.checkOpNoThrow(OP_POST_NOTIFICATION, Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED || mode == AppOpsManager.MODE_DEFAULT;
        } catch (Throwable t) {
            return true;
        }
    }

    /** Android 13+ 才需要运行时 POST_NOTIFICATIONS；低版本这里返回 true。 */
    public static boolean hasRuntimePermission(Context c) {
        if (c == null) return false;
        if (Build.VERSION.SDK_INT < 33) return true;
        return c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }
}