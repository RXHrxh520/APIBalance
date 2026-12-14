package asia.rxh.apibalance.service;

import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.util.Diag;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 开机后恢复定时刷新。 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !"android.intent.action.QUICKBOOT_POWERON".equals(action)) {
            return;
        }
        if (!AppPrefs.isAutoRefresh(context)) return;
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am == null) {
                Diag.w("BootReceiver", "AlarmManager 不可用，开机后无法恢复定时刷新");
                return;
            }
            Intent i = new Intent(context, AutoRefreshReceiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(context, 0, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            // 与主界面共用同一套间隔规则，否则重启后会把「手动/历史残留值」当成 60 秒。
            long interval = AppPrefs.getEffectiveRefreshIntervalSec(context) * 1000L;
            long first = System.currentTimeMillis() + 60 * 1000L;
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, first, interval, pi);
        } catch (Throwable t) {
            // 闹钟注册失败不能让开机广播崩掉，但必须留下记录。
            Diag.w("BootReceiver", t);
        }
    }
}
