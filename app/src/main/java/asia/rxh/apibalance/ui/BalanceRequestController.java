package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.net.RequestCancel;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.ErrorText;
import asia.rxh.apibalance.util.Notifier;

/**
 * 余额请求控制器：负责网络线程、请求序号、旧请求取消与主线程回调。
 * 从 MainActivity 抽离，避免主界面继续承担网络调度细节。
 */
final class BalanceRequestController {

    private final MainActivity activity;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    /** 每次查询递增；回调前比对，避免快速切服务商时旧结果覆盖新页面。 */
    private final java.util.concurrent.atomic.AtomicInteger fetchSeq =
            new java.util.concurrent.atomic.AtomicInteger();
    private final Object lock = new Object();
    private RequestCancel active;

    BalanceRequestController(MainActivity activity) {
        this.activity = activity;
    }

    /** 放弃当前余额请求：切换服务商、切页、退出登录或销毁页面时调用。 */
    void cancel() {
        fetchSeq.incrementAndGet();
        final RequestCancel old;
        synchronized (lock) {
            old = active;
            active = null;
        }
        if (old != null) old.cancel();
    }

    void fetch(final String apiKey, final int providerId, final BalanceFetchListener listener) {
        final int seq = fetchSeq.incrementAndGet();
        final RequestCancel cancel = new RequestCancel();
        final RequestCancel previous;
        synchronized (lock) {
            previous = active;
            active = cancel;
        }
        if (previous != null) previous.cancel();
        AppExecutors.io().execute(() -> {
            if (cancel.isCancelled()) return;
            try {
                ProviderConfig.BalanceResult result =
                        NetworkClient.fetch(activity, providerId, apiKey, cancel);
                if (cancel.isCancelled()) return;
                mainHandler.post(() -> {
                    if (!isCurrent(seq, cancel)) return;
                    listener.onSuccess(providerId, result);
                });
            } catch (Exception e) {
                if (RequestCancel.isCanceled(e) || cancel.isCancelled()) return;
                final String friendly = ErrorText.message(activity, providerId, e);
                if (e instanceof NetworkClient.HttpException
                        && ((NetworkClient.HttpException) e).code == 401) {
                    final ProviderConfig.Provider provider =
                            ProviderConfig.get(activity, providerId);
                    mainHandler.post(() -> {
                        if (!isCurrent(seq, cancel)) return;
                        listener.onError(friendly);
                        Notifier.notifyBalance(activity, activity.getString(R.string.j_140),
                                provider.name + activity.getString(R.string.j_141));
                    });
                } else if (e instanceof NetworkClient.ParseException) {
                    final ProviderConfig.Provider provider =
                            ProviderConfig.get(activity, providerId);
                    mainHandler.post(() -> {
                        if (!isCurrent(seq, cancel)) return;
                        listener.onError(friendly);
                        Notifier.notifyBalance(activity, activity.getString(R.string.j_142),
                                provider.name + activity.getString(R.string.j_143));
                    });
                } else {
                    if (AppPrefs.isReqLog(activity)) {
                        Log.d("APIBalance", "request failed: " + e.getClass().getSimpleName());
                    }
                    mainHandler.post(() -> {
                        if (!isCurrent(seq, cancel)) return;
                        listener.onError(friendly);
                    });
                }
            }
        });
    }

    private boolean isCurrent(int seq, RequestCancel cancel) {
        return seq == fetchSeq.get() && !cancel.isCancelled();
    }
}