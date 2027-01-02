package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

import java.security.KeyStore;
import java.util.List;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;

/**
 * 启动环境预检：进程初始化时把本机关键能力过一遍，电视端首次启动时把结果明确告诉用户。
 *
 * <p>目的不是拦路，而是尽到检查义务：哪些能力可用、哪些不可用会带来什么影响，用户一眼能看到，
 * 不会装了之后才发现悬浮球没权限、没有输入法或者密钥库读不了。</p>
 */
public final class DevicePreflight {

    private static final String PREFS = "device_preflight";
    private static final String KEY_SHOWN_VERSION = "tv_report_shown_version";
    private static final String KEY_KBD_TIP_VERSION = "kbd_tip_shown_version";

    private static volatile Report sCached;
    private static boolean sReportScheduled;

    private DevicePreflight() {
    }

    /** 一次预检的结果快照：只含布尔值，不持有 Context，不会泄漏。 */
    public static final class Report {
        public final boolean tv;
        public final boolean touchscreen;
        public final boolean dpad;
        public final boolean network;
        public final boolean keystore;
        public final boolean inputMethod;
        public final boolean notifications;
        public final boolean overlay;
        public final boolean fingerprint;
        public final boolean storage;
        public final boolean canInstall;

        Report(boolean tv, boolean touchscreen, boolean dpad, boolean network,
               boolean keystore, boolean inputMethod, boolean notifications,
               boolean overlay, boolean fingerprint, boolean storage, boolean canInstall) {
            this.tv = tv;
            this.touchscreen = touchscreen;
            this.dpad = dpad;
            this.network = network;
            this.keystore = keystore;
            this.inputMethod = inputMethod;
            this.notifications = notifications;
            this.overlay = overlay;
            this.fingerprint = fingerprint;
            this.storage = storage;
            this.canInstall = canInstall;
        }

        public boolean hasCoreProblem() {
            return !network || !keystore || !inputMethod;
        }

        public String toLogString() {
            return "tv=" + tv + " touch=" + touchscreen + " dpad=" + dpad
                    + " net=" + network + " keystore=" + keystore + " ime=" + inputMethod
                    + " notify=" + notifications + " overlay=" + overlay
                    + " finger=" + fingerprint + " storage=" + storage + " install=" + canInstall;
        }
    }

    /** 执行预检并缓存结果；任何单项失败都只记日志，不阻塞启动。 */
    public static Report run(Context context) {
        if (context == null) return sCached;
        Context app = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;

        boolean tv = TvFocus.isTv(app);

        PackageManager pm = app.getPackageManager();
        boolean touch = false;
        boolean finger = false;
        try {
            if (pm != null) {
                touch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
                finger = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT);
            }
        } catch (Throwable t) {
            Diag.w("DevicePreflight.pm", t);
        }

        boolean dpad = false;
        try {
            Configuration cfg = app.getResources().getConfiguration();
            dpad = cfg.navigation == Configuration.NAVIGATION_DPAD
                    || cfg.navigation == Configuration.NAVIGATION_TRACKBALL;
        } catch (Throwable t) {
            Diag.w("DevicePreflight.dpad", t);
        }

        boolean network = false;
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    app.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                NetworkCapabilities caps = active == null ? null : cm.getNetworkCapabilities(active);
                network = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            }
        } catch (Throwable t) {
            Diag.w("DevicePreflight.network", t);
        }

        boolean keystore = false;
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            keystore = true;
        } catch (Throwable t) {
            Diag.w("DevicePreflight.keystore", t);
        }

        boolean inputMethod = false;
        try {
            InputMethodManager imm = (InputMethodManager)
                    app.getSystemService(Context.INPUT_METHOD_SERVICE);
            List<InputMethodInfo> list = imm == null ? null : imm.getEnabledInputMethodList();
            inputMethod = list != null && !list.isEmpty();
        } catch (Throwable t) {
            Diag.w("DevicePreflight.ime", t);
        }

        boolean notifications = false;
        try {
            notifications = asia.rxh.apibalance.util.NotifyCompat.areNotificationsEnabled(app);
        } catch (Throwable t) {
            Diag.w("DevicePreflight.notify", t);
        }

        boolean overlay = false;
        try {
            overlay = Settings.canDrawOverlays(app);
        } catch (Throwable t) {
            Diag.w("DevicePreflight.overlay", t);
        }

        boolean storage = false;
        try {
            storage = Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState());
        } catch (Throwable t) {
            Diag.w("DevicePreflight.storage", t);
        }

        boolean canInstall = true;
        if (BuildConfig.ENABLE_SELF_UPDATE) {
            canInstall = false;
            try {
                // Android 8 才有「安装未知应用」分应用授权；6/7 上直接看全局未知来源开关，没有就放行尝试
                if (Build.VERSION.SDK_INT >= 26) {
                    canInstall = pm != null && pm.canRequestPackageInstalls();
                } else {
                    canInstall = pm == null || pm.checkPermission(
                            android.Manifest.permission.REQUEST_INSTALL_PACKAGES, app.getPackageName())
                            == android.content.pm.PackageManager.PERMISSION_GRANTED
                            || android.provider.Settings.Secure.getInt(app.getContentResolver(),
                            android.provider.Settings.Secure.INSTALL_NON_MARKET_APPS, 1) == 1;
                }
            } catch (Throwable t) {
                Diag.w("DevicePreflight.install", t);
            }
        }

        Report report = new Report(tv, touch, dpad, network, keystore, inputMethod,
                notifications, overlay, finger, storage, canInstall);
        sCached = report;
        if (tv) Diag.w("DevicePreflight", report.toLogString());
        return report;
    }

    public static Report get(Context c) {
        Report r = sCached;
        return r != null ? r : run(c);
    }

    /**
     * 电视端每个版本首次启动时弹一次预检报告。
     * 避开页面正在显示的其它弹窗（协议、更新说明等），避免互相顶掉。
     */
    public static void showTvReportOnce(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        try {
            if (!TvFocus.isTv(activity)) return;
            final SharedPreferences sp = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (sp.getInt(KEY_SHOWN_VERSION, -1) == BuildConfig.VERSION_CODE) return;
            if (sReportScheduled) return;
            sReportScheduled = true;
            final Handler handler = new Handler(Looper.getMainLooper());
            final int[] tries = {0};
            final Runnable[] task = new Runnable[1];
            task[0] = new Runnable() {
                @Override
                public void run() {
                    try {
                        if (activity.isFinishing() || activity.isDestroyed()) {
                            sReportScheduled = false;
                            return;
                        }
                        if (sp.getInt(KEY_SHOWN_VERSION, -1) == BuildConfig.VERSION_CODE) {
                            sReportScheduled = false;
                            return;
                        }
                        Dialog active = UiDialog.activeForDebug();
                        if (active != null && active.isShowing() && tries[0] < 12) {
                            tries[0]++;
                            handler.postDelayed(task[0], 1000L);
                            return;
                        }
                        sReportScheduled = false;
                        sp.edit().putInt(KEY_SHOWN_VERSION, BuildConfig.VERSION_CODE).apply();
                        Report r = get(activity);
                        UiDialog.showInfo(activity, activity.getString(R.string.preflight_title),
                                buildMessage(activity, r));
                    } catch (Throwable t) {
                        sReportScheduled = false;
                        Diag.w("DevicePreflight.show", t);
                    }
                }
            };
            handler.postDelayed(task[0], 700L);
        } catch (Throwable t) {
            sReportScheduled = false;
            Diag.w("DevicePreflight.show", t);
        }
    }

    /**
     * 硬件键盘 / 桌面形态每个版本首次启动提示一次快捷键。
     * 电视端已有完整预检弹窗，这里不重复打扰。
     */
    public static void showKeyboardTipOnce(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        try {
            if (TvFocus.isTv(activity) || !TvFocus.isKeyboardUi(activity)) return;
            SharedPreferences sp = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (sp.getInt(KEY_KBD_TIP_VERSION, -1) == BuildConfig.VERSION_CODE) return;
            sp.edit().putInt(KEY_KBD_TIP_VERSION, BuildConfig.VERSION_CODE).apply();
            android.widget.Toast.makeText(activity, activity.getString(R.string.kbd_mode_tip),
                    android.widget.Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Diag.w("DevicePreflight.showKeyboardTipOnce", t);
        }
    }

    private static String buildMessage(Context c, Report r) {
        StringBuilder sb = new StringBuilder();
        sb.append(c.getString(R.string.preflight_intro)).append('\n');
        sb.append(c.getString(R.string.preflight_device_tv)).append('\n');
        sb.append(c.getString(r.dpad ? R.string.preflight_remote_ok
                : R.string.preflight_remote_missing)).append('\n');
        sb.append(c.getString(r.touchscreen ? R.string.preflight_touch_present
                : R.string.preflight_touch_none)).append('\n');
        sb.append(c.getString(r.network ? R.string.preflight_network_ok
                : R.string.preflight_network_off)).append('\n');
        sb.append(c.getString(r.keystore ? R.string.preflight_keystore_ok
                : R.string.preflight_keystore_fail)).append('\n');
        sb.append(c.getString(r.inputMethod ? R.string.preflight_ime_ok
                : R.string.preflight_ime_missing)).append('\n');
        sb.append(c.getString(r.notifications ? R.string.preflight_notify_on
                : R.string.preflight_notify_off)).append('\n');
        sb.append(c.getString(r.overlay ? R.string.preflight_overlay_ok
                : R.string.preflight_overlay_off)).append('\n');
        sb.append(c.getString(r.fingerprint ? R.string.preflight_biometric_ok
                : R.string.preflight_biometric_off)).append('\n');
        sb.append(c.getString(r.storage ? R.string.preflight_storage_ok
                : R.string.preflight_storage_off)).append('\n');
        sb.append(c.getString(r.canInstall ? R.string.preflight_install_ok
                : R.string.preflight_install_off)).append("\n\n");
        sb.append(c.getString(R.string.preflight_tips));
        return sb.toString();
    }
}