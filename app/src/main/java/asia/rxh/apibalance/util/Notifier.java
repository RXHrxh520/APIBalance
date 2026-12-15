package asia.rxh.apibalance.util;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.service.AutoRefreshReceiver;
import asia.rxh.apibalance.ui.MainActivity;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/** 通知工具：余额提醒 / 定时刷新结果。 */
public final class Notifier {

    private static final String CHANNEL_ID = "balance_alerts";

    private Notifier() {
    }

    private static void ensureChannel(Context c) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, c.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(ch);
        }
    }

    public static void notifyBalance(Context c, String title, String text) {
        notifyBalance(c, title, text, 1001);
    }

    public static void notifyBalance(Context c, String title, String text, int id) {
        if (AppPrefs.noNotify(c)) return; // 隐私：禁用通知
        boolean quiet = AppPrefs.inQuietHours(c);
        ensureChannel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
                c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return;
        }
        // 静音时段：用低重要度通道（不响铃）
        String channel = quiet ? CHANNEL_QUIET : CHANNEL_ID;
        ensureQuietChannel(c);
        Intent i = new Intent(c, MainActivity.class);
        // 主界面是 standard 启动模式：不带这两个标志时，每点一次通知都会新建一个实例，
        // 用户按返回键要连按好几次才能退出。SINGLE_TOP + CLEAR_TOP 保证只回到已有实例。
        i.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, channel)
                : new Notification.Builder(c);
        Notification.Builder nb = b.setSmallIcon(R.drawable.ic_wallet)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setOngoing(id == 1002);
        // 仅常驻通知(id==1002)带刷新按钮，普通提醒保持简洁
        if (id == 1002) {
            nb.addAction(R.drawable.ic_refresh, c.getString(R.string.j_131), refreshPendingIntent(c));
        }
        Notification n = nb.build();
        nm.notify(id, n);
    }

    private static final String CHANNEL_QUIET = "balance_quiet";
    private static void ensureQuietChannel(Context c) {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_QUIET, c.getString(R.string.j_132), NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        }
    }

    /** 常驻余额通知（更新余额内容）。 */
    public static void showSticky(Context c, String provider, String balanceText) {
        if (!AppPrefs.isStickyNotify(c)) return;
        notifyBalance(c, "APIBalance", provider + c.getString(R.string.j_133) + PrivacyPrefs.maskBalance(c, balanceText), 1002);
    }

    /**
     * 常驻通知：优先取当前服务商的最近一条历史，没有就退回全局最新一条。
     * 这段挑数据、配币种符号的活儿原来在 MainActivity 里，跟界面没关系，搬过来。
     */
    public static void showStickyFor(Context c, int providerId) {
        java.util.List<asia.rxh.apibalance.data.BalanceHistoryStore.HistoryItem> items =
                asia.rxh.apibalance.data.BalanceHistoryStore.getAll(c);
        asia.rxh.apibalance.data.BalanceHistoryStore.HistoryItem last = null;
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).providerId == providerId) {
                last = items.get(i);
                break;
            }
        }
        if (last == null && !items.isEmpty()) last = items.get(items.size() - 1);
        if (last == null) {
            showSticky(c, "APIBalance", c.getString(R.string.j_139));
            return;
        }
        String symbol = "CNY".equals(last.currency) ? "\u00a5" : "$";
        showSticky(c, asia.rxh.apibalance.model.ProviderConfig.get(c, last.providerId).name,
                asia.rxh.apibalance.util.MoneyFmt.withSymbol(symbol, last.total));
    }

    public static void cancelSticky(Context c) {
        c.getSystemService(NotificationManager.class).cancel(1002);
    }

    private static PendingIntent refreshPendingIntent(Context c) {
        Intent i = new Intent(c, AutoRefreshReceiver.class);
        i.setAction("REFRESH");
        return PendingIntent.getBroadcast(c, 999, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
