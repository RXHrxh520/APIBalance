package asia.rxh.apibalance;

import asia.rxh.apibalance.data.PrefsMigrator;
import asia.rxh.apibalance.debug.CrashHandler;
import asia.rxh.apibalance.service.FloatingWindowService;
import asia.rxh.apibalance.ui.DevicePreflight;
import asia.rxh.apibalance.ui.TvFocus;
import asia.rxh.apibalance.util.Diag;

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
        // 先给诊断日志装上上下文，后面任何地方记录失败才不会丢。
        Diag.init(this);
        CrashHandler.install(this);
        PrefsMigrator.migrate(this);
        // 启动预检：把本机关键能力过一遍（电视端首次启动会展示结果说明）。
        DevicePreflight.run(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { }
            @Override public void onActivityStarted(Activity a) {
                startedActivities++;
                if (startedActivities == 1) FloatingWindowService.setAppForeground(true);
            }
            @Override public void onActivityResumed(Activity a) {
                // 电视/遥控器形态下给窗口补焦点能力；手机平板内部直接返回，不改任何行为。
                TvFocus.installActivity(a);
            }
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
