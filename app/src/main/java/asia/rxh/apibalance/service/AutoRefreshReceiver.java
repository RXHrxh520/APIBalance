package asia.rxh.apibalance.service;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.ui.BalanceFragment;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.MoneyFmt;
import asia.rxh.apibalance.util.Notifier;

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
        if (!manual && !AppPrefs.isAutoRefresh(context)) return;
        final Context ctx = context.getApplicationContext();

        final int providerId = AppPrefs.getProviderId(ctx);
        String key = CryptoManager.read(ctx, "provider_" + providerId + "_api_key");
        if (key == null || key.isEmpty()) return;

        // goAsync() 让 onReceive 返回后线程仍可存活，避免后台刷新被中途终止（B7）
        final PendingResult pendingResult = goAsync();
        AppExecutors.io().execute(() -> {
            try {
                ProviderConfig.Provider p = ProviderConfig.get(ctx, providerId);
                ProviderConfig.BalanceResult result = NetworkClient.fetch(ctx, providerId, key);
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
                if (!noMoney && AppPrefs.isAlertEnabled(ctx) && result.totalBalance < threshold) {
                    Notifier.notifyBalance(ctx, ctx.getString(R.string.j_116),
                            p.name + ctx.getString(R.string.j_117) + PrivacyPrefs.maskBalance(ctx, shown)
                                    + ctx.getString(R.string.j_118) + PrivacyPrefs.maskBalance(ctx, MoneyFmt.format(threshold) + " " + result.currency));
                } else {
                    Notifier.notifyBalance(ctx, ctx.getString(R.string.j_134),
                            p.name + ctx.getString(R.string.j_135) + PrivacyPrefs.maskBalance(ctx, shown));
                }
            } catch (Exception e) {
                // 以前这里完全静默：用户开着自动刷新却从不更新，日志里也找不到任何线索
                android.util.Log.w("AutoRefresh", "后台刷新失败 provider=" + providerId, e);
            } finally {
                if (pendingResult != null) pendingResult.finish();
            }
        });
    }
}
