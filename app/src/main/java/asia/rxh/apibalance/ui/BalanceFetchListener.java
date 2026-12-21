package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import asia.rxh.apibalance.model.ProviderConfig;

/** 余额请求回调，由主界面转交给当前页面处理。 */
public interface BalanceFetchListener {
    void onSuccess(int providerId, ProviderConfig.BalanceResult result);
    void onError(String errorMessage);
}