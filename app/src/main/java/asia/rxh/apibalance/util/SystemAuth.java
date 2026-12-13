package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** 系统锁屏认证：只借用系统确认界面，不接触、不保存用户的锁屏密码。 */
public final class SystemAuth {

    private SystemAuth() {
    }

    public static boolean isDeviceSecure(Context c) {
        if (c == null) return false;
        try {
            KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && (Build.VERSION.SDK_INT < 23 || km.isDeviceSecure());
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static Intent confirmIntent(Context c, String title, String description) {
        if (c == null) return null;
        try {
            KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            if (km == null) return null;
            if (Build.VERSION.SDK_INT >= 29) {
                return km.createConfirmDeviceCredentialIntent(title, description);
            }
            return km.createConfirmDeviceCredentialIntent(title, description);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
