package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.os.Build;
import android.os.UserManager;

/**
 * 开机后的用户加密存储就绪检查。
 *
 * <p>设备刚开机、用户刚解锁的一小段时间里，部分 ROM 会先亮出桌面，
 * 此时应用进程可能已经能启动，但 Credential Encrypted 存储还没真正可用，
 * 读 SharedPreferences 会抛 {@code IllegalStateException}。启动入口先问这里，
 * 未就绪就显示等待页并在解锁/可读后重建，不要碰任何偏好设置。</p>
 */
public final class StorageReadiness {

    private StorageReadiness() {
    }

    public static boolean isUserUnlocked(Context c) {
        if (c == null) return false;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return true;
        try {
            UserManager um = (UserManager) c.getSystemService(Context.USER_SERVICE);
            return um == null || um.isUserUnlocked();
        } catch (Throwable diagErr) {
            Diag.w("StorageReadiness.user", diagErr);
            return false;
        }
    }

    /** 用户已解锁且应用私有偏好可读才返回 true。 */
    public static boolean isReady(Context c) {
        if (c == null || !isUserUnlocked(c)) return false;
        try {
            Context app = c.getApplicationContext();
            if (app == null) app = c;
            app.getSharedPreferences("balance_prefs", Context.MODE_PRIVATE).getAll();
            return true;
        } catch (Throwable diagErr) {
            Diag.w("StorageReadiness.store", diagErr);
            return false;
        }
    }
}
