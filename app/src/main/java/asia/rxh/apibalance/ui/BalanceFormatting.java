package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.util.MoneyFmt;

/** 余额页的文案拼接、币种换算与金额格式化，独立于 Fragment 视图生命周期。 */
final class BalanceFormatting {

    private BalanceFormatting() {
    }

    static String appendFooter(String base, String footer) {
        if (footer == null || footer.trim().isEmpty()) return base;
        return base + " · " + footer.trim();
    }

    static String costWindowLabel(Context context, ProviderConfig.Provider provider) {
        return provider != null && provider.id == ProviderConfig.PROVIDER_OPENAI
                ? context.getString(R.string.cost_window_30d)
                : context.getString(R.string.cost_since_month);
    }

    /** 按用户设置的币种显示换算：自动识别 / 强制 CNY / 强制 USD。近似汇率 1 USD = 7.2 CNY（离线参考）。 */
    static String currencyLabel(Context context, String currency) {
        int mode = AppPrefs.getDisplayCurrency(context);
        if (mode == 1) return "CNY";
        if (mode == 2) return "USD";
        return currency;
    }

    static double[] convertBalance(Context context, ProviderConfig.BalanceResult r) {
        // 成本是平台自己的计费口径，按汇率换成别的货币只会让数字对不上账单
        if (r != null && r.dailyCosts != null) {
            return new double[]{r.totalBalance, 0, 0};
        }
        double total = r.totalBalance;
        double granted = r.grantedBalance;
        double topped = r.toppedUpBalance;
        int mode = AppPrefs.getDisplayCurrency(context);
        // 用户自定义汇率（JSON）优先，否则离线近似 7.2
        final double rate = AppPrefs.getUsdCnyRate(context);
        if (mode == 1 && "USD".equals(r.currency)) {
            // 强制 CNY：USD -> CNY
            total *= rate; granted *= rate; topped *= rate;
        } else if (mode == 2 && "CNY".equals(r.currency)) {
            // 强制 USD：CNY -> USD
            total /= rate; granted /= rate; topped /= rate;
        }
        return new double[]{total, granted, topped};
    }

    static String formatBalance(Context context, double d) {
        if (context != null && PrivacyPrefs.isHideBalance(context)) {
            return "****";
        }
        return MoneyFmt.format(d);
    }
}
