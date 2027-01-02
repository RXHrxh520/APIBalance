package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.view.View;
import android.widget.Switch;
import android.widget.TextView;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.net.FxRateFetcher;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.LocalNetworkPermission;

/**
 * 设置页的网络与汇率分区绑定：超时重试、显示币种、代理、高级网络和网络诊断。
 *
 * <p>从 SettingsBinder 拆出，保持原有控件 ID、弹窗回调与刷新摘要的时机不变。</p>
 */
final class NetworkSettingsBinder {

    private NetworkSettingsBinder() {
    }

    static void bindTimeoutAndRetry(SettingsFragment host, View view) {
        View btnTimeout = view.findViewById(R.id.btn_timeout);
        View btnRetry = view.findViewById(R.id.btn_retry);
        TextView tvRetryDesc = view.findViewById(R.id.tv_retry_desc);
        TextView tvTimeoutDesc = view.findViewById(R.id.tv_timeout_desc);
        if (btnTimeout != null) {
            btnTimeout.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                final int cur = AppPrefs.getTimeoutSec(act);
                String[] timeouts = {host.getString(R.string.j_029), host.getString(R.string.j_030), host.getString(R.string.j_031), host.getString(R.string.j_032)};
                int sel = cur == 10 ? 0 : cur == 30 ? 2 : cur == 60 ? 3 : 1;
                UiDialog.showPickerWithDesc(act, host.getString(R.string.j_033),
                        host.getString(R.string.j_034), timeouts, sel, w -> {
                    int sec = w == 0 ? 10 : w == 2 ? 30 : w == 3 ? 60 : 15;
                    AppPrefs.setTimeoutSec(act, sec);
                    if (tvTimeoutDesc != null) tvTimeoutDesc.setText(SettingsSummaries.timeout(host.requireCtx()));
                });
            });
        }
        if (btnRetry != null) {
            if (tvRetryDesc != null) tvRetryDesc.setText(SettingsSummaries.retry(host.requireCtx()));
            btnRetry.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                String[] retries = {"0", "1", "2", "3", "5"};
                int curRetry = AppPrefs.getRetryCount(act);
                int retrySel = 0;
                for (int i = 0; i < retries.length; i++) {
                    if (Integer.parseInt(retries[i]) == curRetry) retrySel = i;
                }
                UiDialog.showPickerWithDesc(act, host.getString(R.string.retry_title),
                        host.getString(R.string.retry_desc), retries, retrySel, r -> {
                            AppPrefs.setRetryCount(act, Integer.parseInt(retries[r]));
                            if (tvRetryDesc != null) tvRetryDesc.setText(SettingsSummaries.retry(host.requireCtx()));
                            if (tvTimeoutDesc != null) tvTimeoutDesc.setText(SettingsSummaries.timeout(host.requireCtx()));
                        });
            });
        }
    }


    static void bindCurrency(SettingsFragment host, View view) {
        View btnCurrency = view.findViewById(R.id.btn_currency);
        TextView tvCurrencyDesc = view.findViewById(R.id.tv_currency_desc);
        if (btnCurrency != null) {
            btnCurrency.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                String[] modes = {host.getString(R.string.j_005), "CNY", "USD", host.getString(R.string.rate_custom), host.getString(R.string.rate_refresh)};
                UiDialog.showPickerWithDesc(act, host.getString(R.string.j_035),
                        host.getString(R.string.rate_desc), modes, AppPrefs.getDisplayCurrency(act), w -> {
                    if (w == 3) {
                        // 自定义汇率：用户填写「汇率 JSON 地址」，App 拉取该地址并解析 {"usd_cny": 7.2}
                        UiDialog.showInputWithDesc(act, host.getString(R.string.rate_title),
                                host.getString(R.string.rate_url_desc), host.getString(R.string.rate_url_hint), AppPrefs.getRateUrl(act), url -> {
                            if (url == null || url.trim().isEmpty()) {
                                AppPrefs.setRateUrl(act, null);
                                android.widget.Toast.makeText(act, host.getString(R.string.rate_cleared), android.widget.Toast.LENGTH_SHORT).show();
                                return;
                            }
                            AppPrefs.setRateUrl(act, url.trim());
                            LocalNetworkPermission.onConfigChanged(act);
                            LocalNetworkPermission.promptIfNeeded(act);
                            android.widget.Toast.makeText(act, host.getString(R.string.rate_fetching), android.widget.Toast.LENGTH_SHORT).show();
                            AppExecutors.io().execute(() -> {
                                final double rate = FxRateFetcher.fetch(act);
                                act.runOnUiThread(() -> {
                                    if (rate > 0) {
                                        android.widget.Toast.makeText(act,
                                                host.getString(R.string.rate_saved) + rate, android.widget.Toast.LENGTH_SHORT).show();
                                    } else {
                                        android.widget.Toast.makeText(act,
                                                host.getString(R.string.rate_invalid), android.widget.Toast.LENGTH_SHORT).show();
                                    }
                                });
                            });
                        });
                        return;
                    }
                    if (w == 4) {
                        if (AppPrefs.getRateUrl(act) == null) {
                            android.widget.Toast.makeText(act, host.getString(R.string.rate_no_url), android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        android.widget.Toast.makeText(act, host.getString(R.string.rate_fetching), android.widget.Toast.LENGTH_SHORT).show();
                        AppExecutors.io().execute(() -> {
                            final double rate = FxRateFetcher.fetch(act);
                            act.runOnUiThread(() -> {
                                if (rate > 0) {
                                    android.widget.Toast.makeText(act,
                                            host.getString(R.string.rate_saved) + rate, android.widget.Toast.LENGTH_SHORT).show();
                                } else {
                                    android.widget.Toast.makeText(act,
                                            host.getString(R.string.rate_invalid), android.widget.Toast.LENGTH_SHORT).show();
                                }
                            });
                        });
                        return;
                    }
                    AppPrefs.setDisplayCurrency(act, w);
                    if (tvCurrencyDesc != null)
                        tvCurrencyDesc.setText(w == 1 ? "CNY" : w == 2 ? "USD" : host.getString(R.string.j_005));
                });
            });
        }
    }


    static void bindProxy(SettingsFragment host, View view) {
        View btnProxy = view.findViewById(R.id.btn_proxy);
        Switch swProxy = view.findViewById(R.id.sw_proxy);
        TextView tvProxyDesc = view.findViewById(R.id.tv_proxy_desc);
        if (btnProxy != null && swProxy != null) {
            swProxy.setChecked(AppPrefs.isProxyEnabled(host.getActivity()));
            if (tvProxyDesc != null) tvProxyDesc.setText(SettingsSummaries.proxy(host.requireCtx()));
            swProxy.setOnCheckedChangeListener((b, isChecked) -> {
                AppPrefs.setProxyEnabled(host.getActivity(), isChecked);
                if (tvProxyDesc != null) tvProxyDesc.setText(SettingsSummaries.proxy(host.requireCtx()));
                if (isChecked && host.getActivity() instanceof MainActivity) {
                    MainActivity act = (MainActivity) host.getActivity();
                    LocalNetworkPermission.onConfigChanged(act);
                    LocalNetworkPermission.promptIfNeeded(act);
                }
            });
            btnProxy.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                UiDialog.showProxyEditor(act, host.getString(R.string.j_039),
                        host.getString(R.string.j_040),
                        AppPrefs.getProxyHost(act), AppPrefs.getProxyPort(act),
                        AppPrefs.getProxyUser(act), AppPrefs.getProxyPass(act),
                        AppPrefs.getProxyType(act), (proxyHost, port, user, pass, type) -> {
                            AppPrefs.setProxyHost(act, proxyHost);
                            AppPrefs.setProxyPort(act, port);
                            AppPrefs.setProxyUser(act, user);
                            AppPrefs.setProxyPass(act, pass);
                            AppPrefs.setProxyType(act, type);
                            if (tvProxyDesc != null) tvProxyDesc.setText(SettingsSummaries.proxy(host.requireCtx()));
                            LocalNetworkPermission.onConfigChanged(act);
                            LocalNetworkPermission.promptIfNeeded(act);
                        });
            });
        }
    }


    static void bindAdvancedNetwork(SettingsFragment host, View view) {
        View btnAdvancedNet = view.findViewById(R.id.btn_advanced_net);
        if (btnAdvancedNet != null) {
            btnAdvancedNet.setOnClickListener(v -> AdvancedNetworkPanel.show(host.getActivity()));
        }
    }


    static void bindNetwork(SettingsFragment host, View view) {
        View btnNetwork = view.findViewById(R.id.btn_network);
        TextView tvNetworkDesc = view.findViewById(R.id.tv_network_desc);
        if (btnNetwork != null) {
            if (tvNetworkDesc != null) tvNetworkDesc.setText(SettingsSummaries.network(host.requireCtx()));
            btnNetwork.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                NetworkSettingsPanel.show(act, () -> {
                    if (tvNetworkDesc != null && host.getActivity() != null) {
                        tvNetworkDesc.setText(SettingsSummaries.network(host.requireCtx()));
                    }
                });
            });
        }
    }

}
