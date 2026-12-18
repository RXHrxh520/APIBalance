package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.debug.CrashHandler;
import asia.rxh.apibalance.debug.ProQuiz;
import asia.rxh.apibalance.debug.UpdateNotice;
import asia.rxh.apibalance.model.RemoteConfig;
import asia.rxh.apibalance.net.UpdateChecker;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.EnvChecker;

/**
 * 主界面启动阶段的辅助任务：待办弹窗、崩溃/公告/更新检查、窗口标志与协议提示。
 * 不接管页面路由，失败路径全部保持和原实现一致。
 */
final class MainStartup {

    private static final String PREFS_NAME = "balance_prefs";

    private MainStartup() {
    }

    /** 待办的专业模式答题：等布局完成再弹，onCreate 里直接弹会被吞掉。 */
    static void handlePendingQuiz(MainActivity activity) {
        if (!AppPrefs.isPendingProQuiz(activity)) return;
        AppPrefs.setPendingProQuiz(activity, false);
        final View quizRoot = activity.findViewById(android.R.id.content);
        if (quizRoot != null) {
            quizRoot.post(() -> ProQuiz.start(activity,
                    () -> AppPrefs.setProMode(activity, true)));
        }
    }

    /** 崩溃捕获、仓库公告与版本更新说明。@return true 表示检测到上次崩溃并已跳转 */
    static boolean handleStartupTasks(MainActivity activity) {
        CrashHandler.install(activity.getApplicationContext());
        // 启动时刷新仓库公告；失败时保留上次缓存，不阻塞首页。
        RemoteConfig.refresh(activity);
        // 每次版本更新后展示一次更新说明；失败按 6 小时间隔最多重试三次。
        UpdateNotice.check(activity);

        if (CrashHandler.hasPendingCrash(activity.getApplicationContext())) {
            String[] crashInfo = CrashHandler.getCrashInfo(activity.getApplicationContext());
            Intent crashIntent = new Intent(activity, CrashActivity.class);
            crashIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            crashIntent.putExtra("crash_message", crashInfo[0]);
            crashIntent.putExtra("crash_trace", crashInfo[1]);
            activity.startActivity(crashIntent);
            activity.finish();
            return true;
        }
        return false;
    }

    static void applyWindowFlags(Activity activity) {
        Window window = activity.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.setStatusBarColor(android.graphics.Color.TRANSPARENT);
            window.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        } else {
            window.setStatusBarColor(0x00000000);
        }
    }

    /** 协议版本化与开源声明，只在需要时弹一次。 */
    static void handleLegalAndNotice(final MainActivity activity) {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE);
        // 协议版本化：已安装用户升级后必须重新阅读并同意，避免新协议只对新装生效
        boolean legalPending = AppPrefs.isOnboardingDone(activity) && !AppPrefs.isLegalAccepted(activity);
        if (legalPending) {
            showLegalUpdateDialog(activity);
        }
        if (!legalPending && !prefs.getBoolean("oss_notice_shown", false)) {
            prefs.edit().putBoolean("oss_notice_shown", true).apply();
            UiDialog.showConfirm(activity, activity.getString(R.string.j_136),
                    activity.getString(R.string.j_137),
                    activity.getString(R.string.j_138), null, null, null);
        }
    }

    /** 协议更新后向已安装用户重新征得同意；不同意直接退出。 */
    private static void showLegalUpdateDialog(final MainActivity activity) {
        String body = activity.getString(R.string.agreement_user) + "\n\n"
                + activity.getString(R.string.agreement_privacy);
        UiDialog.showConfirm(activity,
                activity.getString(R.string.agreement_title),
                body,
                activity.getString(R.string.agreement_agree),
                activity.getString(R.string.agreement_reject),
                () -> AppPrefs.acceptLegal(activity),
                activity::finish);
    }

    /** 启动静默检查更新（24 小时节流，有新版才提示）。 */
    static void checkUpdateQuietly(MainActivity activity) {
        try {
            long lastCheck = AppPrefs.getLastUpdateCheck(activity);
            if (System.currentTimeMillis() - lastCheck > 24L * 3600 * 1000) {
                AppPrefs.setLastUpdateCheck(activity, System.currentTimeMillis());
                UpdateChecker.check(activity, false);
            }
        } catch (Exception diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /** 运行时完整性 + 环境风险检测（只在本地进行，不采集任何信息）。 */
    static void checkIntegrityQuietly(MainActivity activity) {
        try {
            EnvChecker.markChecked(activity);
            checkDowngrade(activity);
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /** 数据结构比当前版本新 —— 说明用户装了旧版，引导去恢复。 */
    private static void checkDowngrade(final MainActivity activity) {
        try {
            int cur = activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0).versionCode;
            int last = AppPrefs.getLastVersionCode(activity);
            if (last > cur) {
                UiDialog.showConfirm(activity, activity.getString(R.string.backup_downgrade),
                        activity.getString(R.string.backup_downgrade_desc),
                        activity.getString(R.string.backup_restore), activity.getString(R.string.h_004),
                        () -> {
                            try {
                                activity.startActivity(new Intent(activity, BackupActivity.class));
                            } catch (Throwable diagErr) {
                                Diag.w("MainActivity", diagErr);
                            }
                        }, null);
            }
            AppPrefs.setLastVersionCode(activity, cur);
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /** 长按桌面图标「卸载」进入的引导页，处理完必须清掉 action。 */
    static void handleUninstallAction(MainActivity activity) {
        String startAction = activity.getIntent() != null ? activity.getIntent().getAction() : null;
        if (MainActivity.ACTION_UNINSTALL.equals(startAction)) {
            // 处理完必须清掉，否则 recreate()/重启后会再跳一次卸载页
            activity.getIntent().setAction(null);
            activity.startActivity(new Intent(activity, UninstallActivity.class));
        }
    }

    static void maybeNightGreeting(MainActivity activity) {
        NightGreeting.showIfDue(activity);
    }
}