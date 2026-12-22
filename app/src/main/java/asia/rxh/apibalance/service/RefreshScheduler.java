package asia.rxh.apibalance.service;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.util.Diag;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 后台刷新的排期中心。
 *
 * <p>以前用 {@code setInexactRepeating} 定死间隔：一次失败也要等满一小时，失败多了没人知道，
 * 而且重复闹钟在 Doze 里会被整段推迟。这里改成「跑完再排下一次」的一次性闹钟：
 * 成功按用户设置的间隔，失败按 2 的幂退避（最多 4 倍），并用 {@code setAndAllowWhileIdle}
 * 让它在浅睡时也能醒一次。</p>
 */
public final class RefreshScheduler {

    private static final int REQ_CODE = 0;
    /** 最慢只退到 4 倍间隔，否则一次网络抖动会把刷新拖成一天一次。 */
    private static final int MAX_BACKOFF_SHIFT = 2;

    private RefreshScheduler() {
    }

    /** 正常排期：距离现在一个完整间隔。 */
    public static void scheduleNormal(Context ctx) {
        long interval = AppPrefs.getEffectiveRefreshIntervalSec(ctx) * 1000L;
        schedule(ctx, interval);
    }

    /** 立即排一次首刷（开启开关、开机恢复时用），之后再按结果滚动。 */
    public static void scheduleFirst(Context ctx) {
        schedule(ctx, 60 * 1000L);
    }

    /** 按本次结果滚动：成功清零退避，失败累加并按 2 的幂放大间隔。 */
    public static void scheduleAfterRun(Context ctx, boolean success) {
        if (!AppPrefs.isAutoRefresh(ctx)) {
            cancel(ctx);
            return;
        }
        long interval = AppPrefs.getEffectiveRefreshIntervalSec(ctx) * 1000L;
        if (success) {
            AppPrefs.setRefreshFails(ctx, 0);
            schedule(ctx, interval);
            return;
        }
        int fails = Math.min(AppPrefs.bumpRefreshFails(ctx), MAX_BACKOFF_SHIFT);
        long delay = interval << fails;
        Diag.w("RefreshScheduler", "连续失败 " + AppPrefs.getRefreshFails(ctx)
                + " 次，下次刷新推迟到 " + (delay / 1000L) + " 秒后");
        schedule(ctx, delay);
    }

    public static void cancel(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        try {
            am.cancel(pending(ctx));
        } catch (Throwable t) {
            Diag.w("RefreshScheduler", t);
        }
    }

    private static void schedule(Context ctx, long delayMs) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            Diag.w("RefreshScheduler", "AlarmManager 不可用，无法排下一次刷新");
            return;
        }
        long at = System.currentTimeMillis() + Math.max(delayMs, 60 * 1000L);
        try {
            // minSdk 23，setAndAllowWhileIdle 从 Android 6 起可用；它在浅睡配额内也能唤醒一次
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx));
        } catch (Throwable t) {
            Diag.w("RefreshScheduler", t);
        }
    }

    private static PendingIntent pending(Context ctx) {
        Intent i = new Intent(ctx, AutoRefreshReceiver.class);
        return PendingIntent.getBroadcast(ctx, REQ_CODE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
