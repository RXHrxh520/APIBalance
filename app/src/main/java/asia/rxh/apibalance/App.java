package asia.rxh.apibalance;

import asia.rxh.apibalance.data.PrefsMigrator;
import asia.rxh.apibalance.service.FloatingWindowService;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/** 进程启动第一步：把 1.0 时代 ds_ 前缀的旧配置搬到新文件名下，再让各处读取。 */
public class App extends Application {

    /** 前台 Activity 计数：悬浮球只在 App 退到后台后显示，避免压住设置页文字。 */
    private int startedActivities;

    @Override
    public void onCreate() {
        super.onCreate();
        PrefsMigrator.migrate(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { }
            @Override public void onActivityStarted(Activity a) {
                startedActivities++;
                if (startedActivities == 1) FloatingWindowService.setAppForeground(true);
            }
            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityStopped(Activity a) {
                if (startedActivities > 0) startedActivities--;
                if (startedActivities == 0) FloatingWindowService.setAppForeground(false);
            }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }
}
