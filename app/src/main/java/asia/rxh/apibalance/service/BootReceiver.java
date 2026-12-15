package asia.rxh.apibalance.service;

import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.util.Diag;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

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
            // 开机只负责把「第一枪」安上，之后每次刷新结束自己排下一次（可按失败退避）。
            RefreshScheduler.scheduleFirst(context);
        } catch (Throwable t) {
            // 闹钟注册失败不能让开机广播崩掉，但必须留下记录。
            Diag.w("BootReceiver", t);
        }
    }
}
