package asia.rxh.apibalance.util;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.ui.MainActivity;
import asia.rxh.apibalance.ui.UiDialog;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.io.File;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/** 运行环境与完整性检测。 */
public final class EnvChecker {

    /**
     * 正式发布证书的 SHA-256 指纹，用来提示"这个包是不是官方签的"。
     *
     * 注意：这个检查跑在同一个 APK 里，重打包者改掉常量或改掉本方法就能绕过，
     * 它只能当减速带/提示，不能当成安全边界，也不要在文案里承诺"无法重打包"。
     */
    public static final String OFFICIAL_CERT_SHA256 =
            "08:8E:E5:FA:C5:2E:7F:9A:8B:89:7D:6E:D9:E9:9E:E2:22:B1:F8:46:18:4D:74:19:22:DE:A6:6D:DA:BB:92:9A";

    /** 当前安装包实际的签名指纹（SHA-256）。 */
    public static String currentCertSha256(Context c) {
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(
                    c.getPackageName(), android.content.pm.PackageManager.GET_SIGNATURES);
            if (pi.signatures == null || pi.signatures.length == 0) return null;
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(pi.signatures[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < d.length; i++) {
                if (i > 0) sb.append(':');
                sb.append(String.format(java.util.Locale.US, "%02X", d[i]));
            }
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    /** 是不是官方证书签的。 */
    public static boolean signatureIsOfficial(Context c) {
        String cur = currentCertSha256(c);
        return cur != null && cur.equalsIgnoreCase(OFFICIAL_CERT_SHA256);
    }


    public static final class Report {
        public final List<String> risks = new ArrayList<String>();
        public boolean tampered;

        public boolean hasRisk() {
            return !risks.isEmpty();
        }
    }

    private static final String PREF = "rxh_env_baseline";

    private EnvChecker() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 执行全部检测，任何单项异常都不会影响其它项。 */
    public static Report check(Context c) {
        Report r = new Report();
        if (c == null) return r;
        try { checkRoot(r); } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        try { checkTee(r); } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        try { checkSignature(c, r); } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        try { checkFiles(c, r); } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        try { checkDebugger(c, r); } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        try { checkEmulator(r); } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        try { checkHook(r); } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        return r;
    }

    /** 运行中的代码路径是否就是安装包自身（防外挂式补丁）。 */
    private static boolean apkIntact(Context c) {
        try {
            String src = c.getApplicationInfo().sourceDir;
            String code = c.getPackageCodePath();
            if (src == null || code == null) return false;
            if (!src.equals(code)) return false;
            java.io.File f = new java.io.File(code);
            return f.exists() && f.length() > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 安装来源的真实包名，读不到就说明系统没给。 */
    private static String installerName(Context c) {
        try {
            String p = c.getPackageManager().getInstallerPackageName(c.getPackageName());
            if (p == null || p.trim().isEmpty()) {
                return c.getString(R.string.env_sc_installer_none);
            }
            return c.getString(R.string.env_sc_installer_value, p);
        } catch (Throwable t) {
            return c.getString(R.string.env_sc_installer_none);
        }
    }

    /** 把风险标识翻译成用户看得懂的文案。 */
    public static String label(Context c, String key) {
        int id;
        if ("root".equals(key)) id = R.string.env_root;
        else if ("tee".equals(key)) id = R.string.env_tee;
        else if ("sig".equals(key)) id = R.string.env_sig;
        else if ("file".equals(key)) id = R.string.env_file;
        else if ("debug".equals(key)) id = R.string.env_debug;
        else if ("emu".equals(key)) id = R.string.env_emu;
        else if ("hook".equals(key)) id = R.string.env_hook;
        else id = R.string.env_ok;
        return c.getString(id);
    }

    /** 记录一次检测时间（供安全中心显示）。纯展示用途，用 apply 即可，不必同步写盘。 */
    public static void markChecked(Context c) {
        try {
            c.getSharedPreferences("env", Context.MODE_PRIVATE).edit()
                    .putLong("last_check", System.currentTimeMillis()).apply();
        } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
    }

    /**
     * 安全中心用的详细报告：逐项列出检测结果。
     *
     * 判定口径：只有确实影响本应用安全的（签名不符、APK 被改、SELinux 关闭、正式包可调试）算 warn；
     * 开发者选项、ADB、代理、无障碍、未知来源、root/模拟器这类环境特征算 info，如实说明但不判异常。
     */

    // ================= 隐私优先的全面体检（不申请任何权限）=================

    /** 每条检测：{名称, 状态 ok/warn/unknown, 实测到什么, 为什么重要}。 */
    private static void add(java.util.List<String[]> out, String label, String state,
                            String found, String why) {
        out.add(new String[]{label, state, found, why});
    }

    /** 环境类项目：开启是客观事实，不是故障，统一按提示处理。 */
    private static String soft(String state) {
        return "warn".equals(state) ? "info" : state;
    }

    private static boolean risksHas(Report r, String k) {
        return r != null && r.risks != null && r.risks.contains(k);
    }

    /**
     * 状态分四档：ok 正常、info 提示、warn 异常、unknown 读不到。
     * 开发者选项、ADB、代理这类环境项归 info，说明白了但不算异常。
     */
    public static String stateText(Context c, String state) {
        if ("ok".equals(state)) return c.getString(R.string.sec_ok);
        if ("info".equals(state)) return c.getString(R.string.sec_info);
        if ("warn".equals(state)) return c.getString(R.string.sec_warn);
        return c.getString(R.string.sec_unknown);
    }

    /** 安全中心列表用的状态图标，颜色由 {@link #colorOf} 单独给。 */
    public static int iconOf(String state) {
        if ("ok".equals(state)) return R.drawable.ic_sec_state_ok;
        if ("info".equals(state)) return R.drawable.ic_sec_state_info;
        if ("warn".equals(state)) return R.drawable.ic_sec_state_warn;
        return R.drawable.ic_sec_state_unknown;
    }

    public static int colorOf(String state) {
        if ("ok".equals(state)) return 0xFF10B981;
        if ("info".equals(state)) return 0xFF64748B;
        if ("warn".equals(state)) return 0xFFEF4444;
        return 0xFFF59E0B;
    }

    /** 全部检测；测不出来的返回 unknown，绝不为了检测去要权限。 */
    public static java.util.List<String[]> scanAll(Context c) {
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        if (c == null) return out;
        Report r;
        try {
            r = check(c);
        } catch (Throwable t) {
            r = null;
        }
        // 只与正式发布证书比对；首次运行记录的签名可被仿冒包自行写入。
        final boolean sigOk = signatureIsOfficial(c);
        final String curSig = currentCertSha256(c);
        add(out, c.getString(R.string.env_sc_sig),
                sigOk ? "ok" : "warn",
                sigOk ? c.getString(R.string.env_sc_sig_ok)
                        : c.getString(R.string.env_sc_sig_warn,
                        curSig == null ? c.getString(R.string.env_sc_read_failed)
                                : curSig.substring(0, Math.min(17, curSig.length())) + "…"),
                c.getString(R.string.env_sc_why_sig));
        add(out, c.getString(R.string.env_sc_tee),
                risksHas(r, "tee") ? "info" : "ok",
                c.getString(risksHas(r, "tee") ? R.string.env_sc_tee_warn : R.string.env_sc_tee_ok),
                c.getString(R.string.env_sc_why_tee));
        add(out, c.getString(R.string.env_sc_root),
                risksHas(r, "root") ? "info" : "ok",
                c.getString(risksHas(r, "root") ? R.string.env_sc_root_warn : R.string.env_sc_root_ok),
                c.getString(R.string.env_sc_why_root));
        add(out, c.getString(R.string.env_sc_hook),
                risksHas(r, "hook") ? "info" : "ok",
                c.getString(risksHas(r, "hook") ? R.string.env_sc_hook_warn : R.string.env_sc_hook_ok),
                c.getString(R.string.env_sc_why_hook));
        add(out, c.getString(R.string.env_sc_emu),
                risksHas(r, "emulator") ? "info" : "ok",
                c.getString(risksHas(r, "emulator") ? R.string.env_sc_emu_warn : R.string.env_sc_emu_ok),
                c.getString(R.string.env_sc_why_emu));
        final boolean dbgConn = android.os.Debug.isDebuggerConnected();
        final boolean dbgRisk = risksHas(r, "debug");
        add(out, c.getString(R.string.env_sc_debug),
                (dbgConn || dbgRisk) ? "info" : "ok",
                c.getString(dbgConn ? R.string.env_sc_debug_warn
                        : (dbgRisk ? R.string.env_sc_debug_trace : R.string.env_sc_debug_ok)),
                c.getString(R.string.env_sc_why_debug));
        add(out, c.getString(R.string.env_sc_apk),
                apkIntact(c) ? "ok" : "warn",
                c.getString(apkIntact(c) ? R.string.env_sc_apk_ok : R.string.env_sc_apk_warn),
                c.getString(R.string.env_sc_why_apk));
        String debuggable = debuggableState(c);
        // 文案先按原始状态取，否则降档后会把“已打开”显示成“已关闭”
        String debuggableText = c.getString("warn".equals(debuggable)
                ? R.string.env_sc_debuggable_on : R.string.env_sc_debuggable_off);
        // 调试构建自带 FLAG_DEBUGGABLE 是必然的；正式构建出现才说明包被改过
        if ("warn".equals(debuggable) && BuildConfig.DEBUG) debuggable = "info";
        add(out, c.getString(R.string.env_sc_debuggable), debuggable,
                debuggableText,
                c.getString(R.string.env_sc_why_debuggable));
        add(out, c.getString(R.string.env_sc_installer), installerState(c),
                installerName(c),
                c.getString(R.string.env_sc_why_installer));
        add(out, c.getString(R.string.env_sc_devopt),
                soft(globalFlag(c, "development_settings_enabled")),
                flagFound(c, "development_settings_enabled"),
                c.getString(R.string.env_sc_why_devopt));
        add(out, c.getString(R.string.env_sc_adb),
                soft(globalFlag(c, "adb_enabled")),
                flagFound(c, "adb_enabled"),
                c.getString(R.string.env_sc_why_adb));
        String unknown = unknownSourcesState(c);
        add(out, c.getString(R.string.env_sc_unknown_sources), soft(unknown),
                c.getString("warn".equals(unknown)
                        ? R.string.env_sc_unknown_allow : R.string.env_sc_unknown_deny),
                c.getString(R.string.env_sc_why_unknown));
        String access = accessibilityState(c);
        add(out, c.getString(R.string.env_sc_accessibility), soft(access),
                c.getString("warn".equals(access)
                        ? R.string.env_sc_access_on : R.string.env_sc_access_off),
                c.getString(R.string.env_sc_why_accessibility));
        String selinux = selinuxState();
        add(out, c.getString(R.string.env_sc_selinux), selinux,
                c.getString("ok".equals(selinux) ? R.string.env_sc_selinux_enforcing
                        : ("warn".equals(selinux) ? R.string.env_sc_selinux_permissive
                        : R.string.env_sc_selinux_unknown)),
                c.getString(R.string.env_sc_why_selinux));
        String lock = lockState(c);
        add(out, c.getString(R.string.env_sc_lock), lock,
                c.getString("warn".equals(lock) ? R.string.env_sc_lock_none : R.string.env_sc_lock_set),
                c.getString(R.string.env_sc_why_lock));
        add(out, c.getString(R.string.env_sc_time),
                soft(autoTimeState(c)),
                flagFound(c, "auto_time"),
                c.getString(R.string.env_sc_why_time));
        String proxy = proxyState();
        add(out, c.getString(R.string.env_sc_proxy), soft(proxy),
                c.getString("warn".equals(proxy) ? R.string.env_sc_proxy_on : R.string.env_sc_proxy_off),
                c.getString(R.string.env_sc_why_proxy));
        // 悬浮窗是本应用自己要用的（悬浮球），不能再把它当风险项报出来
        boolean ovl = false;
        try {
            ovl = android.provider.Settings.canDrawOverlays(c);
        } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        add(out, c.getString(R.string.env_sc_overlay), "ok",
                c.getString(ovl ? R.string.env_sc_overlay_on : R.string.env_sc_overlay_off),
                c.getString(R.string.env_sc_why_overlay));
        String device = (android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL).trim();
        add(out, c.getString(R.string.env_sc_device),
                device.isEmpty() ? "unknown" : "ok",
                device.isEmpty() ? c.getString(R.string.env_sc_read_failed) : device,
                c.getString(R.string.env_sc_why_device));
        return out;
    }

    private static String flagFound(Context c, String key) {
        try {
            int v = android.provider.Settings.Global.getInt(c.getContentResolver(), key, -1);
            if (v < 0) return c.getString(R.string.env_sc_flag_unreadable);
            return v == 0 ? c.getString(R.string.env_sc_flag_off)
                    : c.getString(R.string.env_sc_flag_on);
        } catch (Throwable t) {
            return c.getString(R.string.env_sc_flag_unreadable);
        }
    }

    private static String debuggableState(Context c) {
        try {
            android.content.pm.ApplicationInfo ai = c.getApplicationInfo();
            return (ai.flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0 ? "warn" : "ok";
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private static String installerState(Context c) {
        try {
            String pkg;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.content.pm.InstallSourceInfo i = c.getPackageManager().getInstallSourceInfo(c.getPackageName());
                pkg = i == null ? null : i.getInstallingPackageName();
            } else {
                pkg = c.getPackageManager().getInstallerPackageName(c.getPackageName());
            }
            if (pkg == null || pkg.isEmpty()) return "unknown";
            return "ok";
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private static String globalFlag(Context c, String key) {
        try {
            int v = android.provider.Settings.Global.getInt(c.getContentResolver(), key, -1);
            if (v < 0) return "unknown";
            return v == 0 ? "ok" : "warn";
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private static String unknownSourcesState(Context c) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                return c.getPackageManager().canRequestPackageInstalls() ? "warn" : "ok";
            }
            return "unknown";
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private static String accessibilityState(Context c) {
        try {
            String v = android.provider.Settings.Secure.getString(c.getContentResolver(),
                    android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (v == null) return "unknown";
            return v.trim().isEmpty() ? "ok" : "warn";
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private static String selinuxState() {
        try {
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader("/sys/fs/selinux/enforce"));
            String line = br.readLine();
            br.close();
            if (line == null) return "unknown";
            return "1".equals(line.trim()) ? "ok" : "warn";
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private static String lockState(Context c) {
        try {
            android.app.KeyguardManager km = (android.app.KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            if (km == null) return "unknown";
            return km.isDeviceSecure() ? "ok" : "warn";
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private static String autoTimeState(Context c) {
        return globalFlag(c, "auto_time");
    }

    private static String proxyState() {
        try {
            String h = System.getProperty("http.proxyHost");
            return (h == null || h.isEmpty()) ? "ok" : "warn";
        } catch (Throwable t) {
            return "unknown";
        }
    }



    /** 渲染成纯文本报告（每项都带说明），状态用文字而不是符号。 */
    public static String render(java.util.List<String[]> rows, Context c) {
        StringBuilder sb = new StringBuilder();
        int okN = 0, infoN = 0, warnN = 0, unkN = 0;
        for (String[] p : rows) {
            String st = p.length > 1 ? p[1] : "unknown";
            if ("ok".equals(st)) okN++;
            else if ("info".equals(st)) infoN++;
            else if ("warn".equals(st)) warnN++;
            else unkN++;
            sb.append("[").append(stateText(c, st)).append("]  ").append(p[0]).append("\n");
            if (p.length > 2 && p[2] != null) {
                sb.append("     ").append(c == null ? "" : c.getString(R.string.sec_found)).append(p[2]).append("\n");
            }
            if (p.length > 3 && p[3] != null) {
                sb.append("     ").append(c == null ? "" : c.getString(R.string.sec_why)).append(p[3]).append("\n");
            }
        }
        sb.append("\n").append(c == null ? "" : c.getString(R.string.sec_sum, okN, infoN, warnN, unkN));
        sb.append("\n\n");
        if (c != null) sb.append(c.getString(R.string.env_privacy));
        return sb.toString();
    }

    public static void warnIfNeeded(final Activity act) {
        if (act == null) return;
        final Report r = check(act);
        StringBuilder sb = new StringBuilder();
        if (!r.hasRisk()) sb.append(act.getString(R.string.env_ok));
        for (String k : r.risks) {
            if (sb.length() > 0) sb.append("\n");
            sb.append("· ").append(label(act, k));
        }
        sb.append("\n\n").append(act.getString(R.string.env_privacy));
        final String body = sb.toString();
        act.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!r.hasRisk()) {
                        UiDialog.showConfirm(act, act.getString(R.string.env_title),
                                act.getString(R.string.env_ok) + "\n\n" + act.getString(R.string.env_privacy),
                                act.getString(R.string.h_004), null, null, null);
                        return;
                    }
                    if (r.tampered) {
                        UiDialog.showConfirm(act, act.getString(R.string.env_warn_title),
                                act.getString(R.string.env_warn_body) + "\n\n" + body,
                                act.getString(R.string.h_004), null, null, null);
                    } else {
                        UiDialog.showConfirm(act, act.getString(R.string.env_title), body,
                                act.getString(R.string.h_004), null, null, null);
                    }
                } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
            }
        });
    }

    private static void add(Report r, String key) {
        if (!r.risks.contains(key)) r.risks.add(key);
    }

    private static void checkRoot(Report r) {
        String[] paths = {"/system/app/Superuser.apk", "/sbin/su", "/system/bin/su",
                "/system/xbin/su", "/data/local/xbin/su", "/data/local/bin/su",
                "/system/sd/xbin/su", "/system/bin/failsafe/su", "/data/local/su",
                "/su/bin/su", "/sbin/.magisk", "/data/adb/magisk"};
        for (String p : paths) {
            try {
                if (new File(p).exists()) {
                    add(r, "root");
                    return;
                }
            } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        }
        String tags = Build.TAGS;
        if (tags != null && tags.contains("test-keys")) add(r, "root");
    }

    /** TEE：能生成硬件内保护的密钥说明可信执行环境正常。 */
    private static void checkTee(Report r) {
        try {
            java.security.KeyStore ks = java.security.KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            javax.crypto.KeyGenerator kg = javax.crypto.KeyGenerator.getInstance(
                    "HmacSHA256", "AndroidKeyStore");
            kg.init(new android.security.keystore.KeyGenParameterSpec.Builder("rxh_tee_probe",
                    android.security.keystore.KeyProperties.PURPOSE_SIGN).build());
            javax.crypto.SecretKey key = kg.generateKey();
            javax.crypto.SecretKeyFactory f = javax.crypto.SecretKeyFactory.getInstance(
                    key.getAlgorithm(), "AndroidKeyStore");
            android.security.keystore.KeyInfo info = (android.security.keystore.KeyInfo)
                    f.getKeySpec(key, android.security.keystore.KeyInfo.class);
            ks.deleteEntry("rxh_tee_probe");
            if (!info.isInsideSecureHardware()) add(r, "tee");
        } catch (Throwable t) {
            add(r, "tee");
        }
    }

    /** 签名：首次运行记录基线，之后若发生变化即认为安装包被篡改。 */
    private static void checkSignature(Context c, Report r) throws Exception {
        Signature[] sigs = null;
        PackageManager pm = c.getPackageManager();
        if (Build.VERSION.SDK_INT >= 28) {
            PackageInfo pi = pm.getPackageInfo(c.getPackageName(),
                    PackageManager.GET_SIGNING_CERTIFICATES);
            if (pi.signingInfo != null) sigs = pi.signingInfo.getApkContentsSigners();
        } else {
            PackageInfo pi = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
            sigs = pi.signatures;
        }
        if (sigs == null || sigs.length == 0) return;
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        StringBuilder sb = new StringBuilder();
        for (Signature s : sigs) sb.append(hex(md.digest(s.toByteArray())));
        String cur = sb.toString();
        String known = sp(c).getString("sig", null);
        if (known == null) {
            sp(c).edit().putString("sig", cur).apply();
        } else if (!known.equals(cur)) {
            add(r, "sig");
            r.tampered = true;
        }
    }

    /** 文件：记录基线体积，版本变化或安装包被系统重新写入（正常升级 / 重装）时 重新建立基线，避免把正常升级误判成篡改。 */
    private static void checkFiles(Context c, Report r) throws Exception {
        ApplicationInfo ai = c.getApplicationInfo();
        File apk = new File(ai.sourceDir);
        int ver = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        long baseTs = sp(c).getLong("ts", 0L);
        String cur = apk.length() + ":" + apk.lastModified();
        String knownVer = sp(c).getString("ver", "");
        if (baseTs == 0L || apk.lastModified() > baseTs || !String.valueOf(ver).equals(knownVer)) {
            sp(c).edit().putString("ver", String.valueOf(ver)).putString("apk", cur)
                    .putLong("ts", System.currentTimeMillis()).apply();
            return;
        }
        String known = sp(c).getString("apk", null);
        if (known != null && !known.equals(cur)) {
            add(r, "file");
            r.tampered = true;
        }
    }

    private static void checkDebugger(Context c, Report r) {
        if ((c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) add(r, "debug");
        try {
            if (android.os.Debug.isDebuggerConnected()) add(r, "debug");
        } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
    }

    private static void checkEmulator(Report r) {
        String fp = Build.FINGERPRINT == null ? "" : Build.FINGERPRINT.toLowerCase(java.util.Locale.US);
        String model = Build.MODEL == null ? "" : Build.MODEL.toLowerCase(java.util.Locale.US);
        String hw = Build.HARDWARE == null ? "" : Build.HARDWARE.toLowerCase(java.util.Locale.US);
        // 注意风险键必须与展示层一致（"emulator"）；此前写入 "emu"，导致安全中心永远显示“模拟器 traces · OK”，检测形同虚设。
        if (fp.startsWith("generic") || fp.contains("generic_") || fp.contains("vbox")
                || fp.contains("emulator") || fp.contains("sdk_")
                || model.contains("sdk") || model.contains("emulator") || model.contains("atd")
                || hw.contains("goldfish") || hw.contains("ranchu")) {
            add(r, "emulator");
        }
    }

    private static void checkHook(Report r) {
        String[] classes = {"de.robv.android.xposed.XposedBridge",
                "de.robv.android.xposed.XC_MethodHook", "org.lsposed.lspd.core.Main",
                "com.saurik.substrate.MS", "eu.chainfire.supersu.MainActivity"};
        for (String n : classes) {
            try {
                Class.forName(n);
                add(r, "hook");
                return;
            } catch (Throwable diagErr) { Diag.w("EnvChecker", diagErr); }
        }
        try {
            throw new Exception("probe");
        } catch (Exception e) {
            for (StackTraceElement el : e.getStackTrace()) {
                String cn = el.getClassName().toLowerCase(java.util.Locale.US);
                if (cn.contains("xposed") || cn.contains("substrate")) {
                    add(r, "hook");
                    return;
                }
            }
        }
    }

    private static String hex(byte[] data) {
        StringBuilder sb = new StringBuilder();
        for (byte b : data) sb.append(String.format(java.util.Locale.US, "%02x", b));
        return sb.toString();
    }
}
