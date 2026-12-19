package asia.rxh.apibalance.service;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.ui.BalanceFragment;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.MoneyFmt;
import asia.rxh.apibalance.util.Notifier;
import asia.rxh.apibalance.util.StorageReadiness;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 定时刷新：后台查询余额，低于阈值发通知。统一走 {@link NetworkClient}。 */
public class AutoRefreshReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        // 小组件「刷新」是手动触发：不看自动刷新总开关，否则按钮就是个死键
        boolean manual = intent != null && "REFRESH".equals(intent.getAction());
        final Context ctx;
        final int providerId;
        final String key;
        try {
            if (!StorageReadiness.isReady(context)) return;
            if (!manual && !AppPrefs.isAutoRefresh(context)) return;
            ctx = context.getApplicationContext();
            providerId = AppPrefs.getProviderId(ctx);
            key = CryptoManager.read(ctx, "provider_" + providerId + "_api_key");
        } catch (Throwable t) {
            Diag.w("AutoRefreshReceiver.start", t);
            return;
        }
        if (key == null || key.isEmpty()) return;

        // goAsync() 让 onReceive 返回后线程仍可存活，避免后台刷新被中途终止（B7）
        final PendingResult pendingResult = goAsync();
        AppExecutors.io().execute(() -> {
            boolean ok = false;
            try {
                ProviderConfig.Provider p = ProviderConfig.get(ctx, providerId);
                ProviderConfig.BalanceResult result = NetworkClient.fetch(ctx, providerId, key);
                ok = true;
                if (manual) {
                    // 手动刷新只更新界面，不发通知，避免每次点一下都响一声
                    BalanceWidgetProvider.updateAll(ctx);
                    return;
                }
                double thresholdCny = AppPrefs.getAlertThreshold(ctx);
                double threshold = "USD".equals(result.currency)
                        ? thresholdCny / AppPrefs.getUsdCnyRate(ctx) : thresholdCny;
                // 配额/额度型服务商（Kimi Code、GLM Coding、Codex 等）没有「余额」概念：
                // totalBalance 恒为 0，直接和阈值比较会一直判定「余额不足」，每轮刷新都弹提醒。
                // 与 BalanceFragment 前台判断保持同一规则。
                boolean noMoney = result.isQuota() || result.isCredit();
                String shown = noMoney && result.mainValue != null && !result.mainValue.isEmpty()
                        ? result.mainValue
                        : MoneyFmt.format(result.totalBalance) + " " + result.currency;
                boolean quotaNotified = notifyQuota(ctx, providerId, p.name, result);
                if (!noMoney && AppPrefs.isAlertEnabled(ctx) && result.totalBalance < threshold) {
                    Notifier.notifyBalance(ctx, ctx.getString(R.string.j_116),
                            p.name + ctx.getString(R.string.j_117) + PrivacyPrefs.maskBalance(ctx, shown)
                                    + ctx.getString(R.string.j_118) + PrivacyPrefs.maskBalance(ctx, MoneyFmt.format(threshold) + " " + result.currency));
                } else if (!quotaNotified) {
                    Notifier.notifyBalance(ctx, ctx.getString(R.string.j_134),
                            p.name + ctx.getString(R.string.j_135) + PrivacyPrefs.maskBalance(ctx, shown));
                }
            } catch (Exception e) {
                // 以前这里完全静默：用户开着自动刷新却从不更新，日志里也找不到任何线索
                android.util.Log.w("AutoRefresh", "后台刷新失败 provider=" + providerId, e);
            } finally {
                try {
                    // 手动刷新不改排期，否则点一下小组件就把整条节奏打乱
                    if (!manual) RefreshScheduler.scheduleAfterRun(ctx, ok);
                } catch (Throwable t) {
                    Diag.w("AutoRefreshReceiver.finish", t);
                }
                if (pendingResult != null) pendingResult.finish();
            }
        });
    }

    /**
     * 配额类服务商的提醒：百分比低于阈值提醒一次，窗口重置后清标记并提醒一次。
     * 只有接口真的给了百分比才判断，没给就什么都不发，避免凭空报「配额不足」。
     */
    private static boolean notifyQuota(Context ctx, int providerId, String name,
                                       ProviderConfig.BalanceResult result) {
        if (!result.isQuota() || result.mainPercent < 0) return false;
        int pct = result.mainPercent;
        int last = AppPrefs.getQuotaLastPercent(ctx, providerId);
        boolean sent = AppPrefs.isQuotaLowSent(ctx, providerId);

        if (!AppPrefs.isAlertEnabled(ctx)) {
            AppPrefs.setQuotaLastPercent(ctx, providerId, pct);
            return false;
        }
        boolean alerted = false;
        // 回升一大截说明进了新窗口：清了标记再提醒一次重置，之后低配额可以再报一遍
        if (last >= 0 && pct - last >= 25) {
            AppPrefs.setQuotaLowSent(ctx, providerId, false);
            sent = false;
            Notifier.notifyBalance(ctx, ctx.getString(R.string.quota_alert_reset_title),
                    ctx.getString(R.string.quota_alert_reset, name), 3000 + providerId);
            alerted = true;
        }
        if (!sent && pct <= AppPrefs.QUOTA_ALERT_PERCENT) {
            Notifier.notifyBalance(ctx, ctx.getString(R.string.quota_alert_low_title),
                    ctx.getString(R.string.quota_alert_low, name, pct), 4000 + providerId);
            AppPrefs.setQuotaLowSent(ctx, providerId, true);
            alerted = true;
        }
        AppPrefs.setQuotaLastPercent(ctx, providerId, pct);
        return alerted;
    }
}