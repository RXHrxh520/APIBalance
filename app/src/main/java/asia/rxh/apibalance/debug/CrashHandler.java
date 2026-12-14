package asia.rxh.apibalance.debug;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.ui.CrashActivity;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Process;

import java.io.PrintWriter;
import java.io.StringWriter;

public class CrashHandler implements Thread.UncaughtExceptionHandler {

    private static final String CRASH_PREFS = "crash_prefs";
    static final String KEY_HAS_CRASH = "has_crash";
    static final String KEY_CRASH_MSG = "crash_message";
    static final String KEY_CRASH_TRACE = "crash_trace";
    static final String KEY_CRASH_TIME = "crash_time";

    private final Context appContext;
    private final Thread.UncaughtExceptionHandler defaultHandler;

    public static void install(Context context) {
        Thread.UncaughtExceptionHandler current = Thread.getDefaultUncaughtExceptionHandler();
        if (!(current instanceof CrashHandler)) {
            Thread.setDefaultUncaughtExceptionHandler(new CrashHandler(context, current));
        }
    }

    private CrashHandler(Context context, Thread.UncaughtExceptionHandler defaultHandler) {
        this.appContext = context.getApplicationContext();
        this.defaultHandler = defaultHandler;
    }

    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        // 1. 解析异常
        String message = throwable.getMessage();
        if (message == null || message.isEmpty()) {
            message = throwable.getClass().getSimpleName();
        }
        StringWriter sw = new StringWriter();
        throwable.printStackTrace(new PrintWriter(sw));
        String trace = sw.toString();

        // 截断过长堆栈；2000 字符会切断调用链，放宽到 8000
        if (trace.length() > 8000) {
            trace = trace.substring(0, 8000) + appContext.getString(R.string.f_026);
        }

        // 2. 保存到 SharedPreferences（进程安全）
        SharedPreferences prefs = appContext.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE);
        prefs.edit()
                .putBoolean(KEY_HAS_CRASH, true)
                .putString(KEY_CRASH_MSG, message)
                .putString(KEY_CRASH_TRACE, trace)
                .putLong(KEY_CRASH_TIME, System.currentTimeMillis())
                .commit(); // 同步写入，确保不丢失

        // 3. 尝试启动 CrashActivity
        try {
            Intent intent = new Intent(appContext, CrashActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            intent.putExtra("crash_message", message);
            intent.putExtra("crash_trace", trace);
            appContext.startActivity(intent);
        } catch (Exception diagErr) {
            // 弹出失败不影响记录：下次启动仍会检测到，但要留下失败原因。
            Diag.w("CrashHandler.launch", diagErr);
        }

        // 4. 等待一小会让 Activity 有机会启动，然后交给默认处理器（杀死进程）
        try { Thread.sleep(500); } catch (InterruptedException diagErr) { Diag.w("CrashHandler", diagErr); }

        if (defaultHandler != null && defaultHandler != this) {
            defaultHandler.uncaughtException(thread, throwable);
        } else {
            Process.killProcess(Process.myPid());
        }
    }

    public static boolean hasPendingCrash(Context context) {
        return context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_HAS_CRASH, false);
    }

    public static String[] getCrashInfo(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE);
        return new String[]{
                prefs.getString(KEY_CRASH_MSG, context.getString(R.string.f_039)),
                prefs.getString(KEY_CRASH_TRACE, context.getString(R.string.f_040)),
                String.valueOf(prefs.getLong(KEY_CRASH_TIME, 0))
        };
    }

    public static void clearCrash(Context context) {
        context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .edit().clear().commit();
    }
}
