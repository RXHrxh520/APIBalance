package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.TextView;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.StorageReadiness;

/**
 * 开机瞬间加密存储未就绪时的等待与自动恢复逻辑。
 * 从 MainActivity 抽离，避免生命周期代码被设备解锁广播和重试定时器淹没。
 */
final class StorageWaitController {

    private final MainActivity activity;
    private boolean waiting;
    private BroadcastReceiver unlockReceiver;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable retry = new Runnable() {
        @Override
        public void run() {
            if (!waiting) return;
            if (StorageReadiness.isReady(activity)) {
                stop();
                activity.recreate();
            } else {
                handler.postDelayed(this, 250);
            }
        }
    };

    StorageWaitController(MainActivity activity) {
        this.activity = activity;
    }

    boolean isWaiting() {
        return waiting;
    }

    /** 存储未就绪时的轻量等待页，不依赖主题/偏好，解锁后自动重建进入正常首页。 */
    void show() {
        waiting = true;
        TextView tv = new TextView(activity);
        tv.setText(R.string.boot_storage_waiting);
        tv.setTextColor(0xFF49454F);
        tv.setTextSize(15);
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundColor(0xFFF6F3FA);
        int pad = Math.round(24 * activity.getResources().getDisplayMetrics().density);
        tv.setPadding(pad, pad, pad, pad);
        activity.setContentView(tv);
        if (unlockReceiver == null) {
            unlockReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (!waiting) return;
                    if (StorageReadiness.isReady(activity)) {
                        stop();
                        activity.recreate();
                    }
                }
            };
            try {
                // ACTION_USER_UNLOCKED 是 Android 7（API 24）才加入的；Android 6 由下面的轮询兜底
                if (Build.VERSION.SDK_INT >= 24) {
                    IntentFilter filter = new IntentFilter(Intent.ACTION_USER_UNLOCKED);
                    if (Build.VERSION.SDK_INT >= 33) {
                        activity.registerReceiver(unlockReceiver, filter,
                                Context.RECEIVER_NOT_EXPORTED);
                    } else {
                        activity.registerReceiver(unlockReceiver, filter);
                    }
                }
            } catch (Throwable diagErr) {
                Diag.w("MainActivity.unlockReceiver", diagErr);
            }
        }
        handler.removeCallbacks(retry);
        handler.postDelayed(retry, 250);
    }

    void onPause() {
        if (waiting) handler.removeCallbacks(retry);
    }

    void onResume() {
        if (!waiting) return;
        handler.removeCallbacks(retry);
        handler.postDelayed(retry, 250);
    }

    void stop() {
        waiting = false;
        handler.removeCallbacks(retry);
        if (unlockReceiver != null) {
            try {
                activity.unregisterReceiver(unlockReceiver);
            } catch (Throwable ignored) {
            }
            unlockReceiver = null;
        }
    }
}