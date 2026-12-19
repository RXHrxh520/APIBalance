package asia.rxh.apibalance.debug;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.StorageReadiness;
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
        String message = throwable.getClass().getSimpleName();
        String trace = "";
        try {
            String rawMsg = throwable.getMessage();
            if (rawMsg != null && !rawMsg.isEmpty()) message = rawMsg;
            StringWriter sw = new StringWriter();
            throwable.printStackTrace(new PrintWriter(sw));
            trace = sw.toString();
            if (trace.length() > 8000) {
                trace = trace.substring(0, 8000) + appContext.getString(R.string.f_026);
            }
            SharedPreferences prefs = appContext.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE);
            prefs.edit()
                    .putBoolean(KEY_HAS_CRASH, true)
                    .putString(KEY_CRASH_MSG, message)
                    .putString(KEY_CRASH_TRACE, trace)
                    .putLong(KEY_CRASH_TIME, System.currentTimeMillis())
                    .commit();
        } catch (Throwable diagErr) {
            Diag.w("CrashHandler.save", diagErr);
        }

        try {
            // 开机尚未解锁/加密存储未就绪时不要启 CrashActivity，它还会读偏好；
            // 交给系统默认处理器结束进程，下次正常启动再展示错误。
            if (StorageReadiness.isReady(appContext)) {
                Intent intent = new Intent(appContext, CrashActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                intent.putExtra("crash_message", message);
                intent.putExtra("crash_trace", trace);
                appContext.startActivity(intent);
            }
        } catch (Throwable diagErr) {
            Diag.w("CrashHandler.launch", diagErr);
        }

        try { Thread.sleep(500); } catch (Throwable ignored) { }

        try {
            if (defaultHandler != null && defaultHandler != this) {
                defaultHandler.uncaughtException(thread, throwable);
            } else {
                Process.killProcess(Process.myPid());
            }
        } catch (Throwable ignored) {
            Process.killProcess(Process.myPid());
        }
    }

    public static boolean hasPendingCrash(Context context) {
        try {
            return context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                    .getBoolean(KEY_HAS_CRASH, false);
        } catch (Throwable diagErr) {
            Diag.w("CrashHandler.read", diagErr);
            return false;
        }
    }

    public static String[] getCrashInfo(Context context) {
        try {
            SharedPreferences prefs = context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE);
            return new String[]{
                    prefs.getString(KEY_CRASH_MSG, context.getString(R.string.f_039)),
                    prefs.getString(KEY_CRASH_TRACE, context.getString(R.string.f_040)),
                    String.valueOf(prefs.getLong(KEY_CRASH_TIME, 0))
            };
        } catch (Throwable diagErr) {
            Diag.w("CrashHandler.read", diagErr);
            return new String[]{
                    context.getString(R.string.f_039),
                    context.getString(R.string.f_040),
                    "0"
            };
        }
    }

    public static void clearCrash(Context context) {
        try {
            context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                    .edit().clear().commit();
        } catch (Throwable diagErr) {
            Diag.w("CrashHandler.clear", diagErr);
        }
    }
}
