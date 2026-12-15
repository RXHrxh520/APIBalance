package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.debug.CrashHandler;
import asia.rxh.apibalance.debug.EggChat;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.ThemeCatalog;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.net.UpdateChecker;
import asia.rxh.apibalance.util.DevGate;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.Dialog;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 隐藏的 Dev 工具面板：Dev 模式开启时才可见（版本号连点 / dev_key / dev.txt 都可开启）。 */
@SuppressLint("SetTextI18n")
public class DevPanelActivity extends Activity {

    private LinearLayout body;
    private ThemeSpec spec;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (!DevGate.isEnabled(this)) {
            super.onCreate(savedInstanceState);
            finish();
            return;
        }
        spec = ThemeManager.spec(this);
        setTheme(ThemeManager.themeRes(this));
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(spec.bg);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(16), 0, dp(12), 0);
        top.setBackgroundColor(spec.bg);
        TextView title = new TextView(this);
        title.setText(R.string.dev_title);
        title.setTextSize(19);
        title.setTextColor(spec.textPrimary);
        title.setTypeface(null, Typeface.BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0, dp(56), 1f));
        TextView close = new TextView(this);
        close.setText("×");
        close.setTextSize(24);
        close.setTextColor(spec.textSecondary);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(10), 0, dp(10), 0);
        close.setOnClickListener(v -> finish());
        top.addView(close, new LinearLayout.LayoutParams(dp(44), dp(56)));
        root.addView(top);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), 0, dp(16), dp(32));
        scroll.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        ThemeUtils.applySystemBars(this);
        build();
    }

    private void build() {
        section("主题");
        action("当前主题与色板", "主题 id、token、对比度一次看全", this::showThemeDump);
        action("主题对比度自检", "8 套主题 × 正文/副文/强调/分节", this::showContrastReport);
        action("强制 Material You", "默认主题", () -> forceTheme(ThemeCatalog.T_MATERIAL_YOU));
        action("强制 Android 4.4", "Holo 黑 + 全息蓝", () -> forceTheme(ThemeCatalog.T_KITKAT));
        action("强制 Android 5.1", "Material 深色 + teal", () -> forceTheme(ThemeCatalog.T_LOLLIPOP));
        action("强制 Android 8.0", "Material 浅色 + teal", () -> forceTheme(ThemeCatalog.T_OREO));
        action("强制复古 2000", "千禧年网页风", () -> forceTheme(ThemeCatalog.T_Y2K));
        action("强制 Code CLI", "终端黑 + 荧光绿", () -> forceTheme(ThemeCatalog.T_CODE));
        action("强制粉色（并解锁）", "隐藏主题", () -> {
            AppPrefs.setPink(this, true);
            forceTheme(ThemeCatalog.T_PINK);
        });
        action("强制崩坏（并解锁）", "隐藏主题", () -> {
            AppPrefs.setHorror(this, true);
            forceTheme(ThemeCatalog.T_HORROR);
        });
        action("强调色循环 +1", "测试 8 色在所有主题下的对比度", () -> {
            int ci = ThemePrefs.getColorIndex(this);
            ThemePrefs.setColorIndex(this, (ci + 1) % ThemeCatalog.accents().length);
            recreate();
        });
        action("强调色恢复跟随主题", "", () -> {
            ThemePrefs.setColorIndex(this, -1);
            recreate();
        });
        action("重置主题设置", "Material You + 紫色 + 跟随系统", () -> {
            ThemeManager.setTheme(this, ThemeCatalog.T_MATERIAL_YOU);
            ThemePrefs.setColorIndex(this, -1);
            ThemeManager.setNightMode(this, 0);
            recreate();
        });
        action("打开主题中心", "", () -> startActivity(
                new Intent(this, ThemeCenterActivity.class)));

        section("显示");
        action("切换明暗模式", "跟随系统 / 浅色 / 深色", () -> {
            int mode = (ThemeManager.getNightMode(this) + 1) % 3;
            ThemeManager.setNightMode(this, mode);
            toast("night mode = " + mode);
            recreate();
        });
        action("字体缩放循环", "0.9 / 1.0 / 1.2", () -> {
            int v = (AppPrefs.getFontSize(this) + 1) % 3;
            AppPrefs.setFontSize(this, v);
            toast("font size = " + v);
            recreate();
        });
        action("屏幕与密度", "", this::showScreenInfo);
        action("设备与构建信息", "", this::showBuildInfo);
        action("内存信息", "", this::showMemory);
        action("字体/语言信息", "", this::showLocaleInfo);
        action("打开系统应用设置", "权限、通知、语言都在这里", this::openAppSettings);
        action("打开开发者选项", "布局边界、动画缩放等", () -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
            } catch (Throwable t) {
                toast("打不开开发者选项");
            }
        });

        section("运行时");
        action("SharedPreferences 全量 dump", "settings / balance_prefs / theme / android_theme", this::showPrefs);
        action("缓存大小与清理", "", this::showCache);
        action("权限状态", "通知 / 悬浮窗 / 精确闹钟 / 电池优化", this::showPermissions);
        action("View 树 dump", "当前页面类名、id、尺寸", this::showViewTree);
        action("当前 Intent / 任务栈", "", this::showIntentInfo);
        action("复制构建信息到剪贴板", "", this::copyBuildInfo);

        section("网络与更新");
        action("网络连通性", "GitHub / Gitee / DeepSeek", this::runNetworkTest);
        action("DNS 解析", "github / gitee / 当前服务商端点", this::runDnsTest);
        action("检查更新", "走 UpdateChecker 的双源逻辑", () -> UpdateChecker.check(this, true));
        action("更新弹窗宽度测试", "验证 92% 宽度和 7dp 进度条", this::showDialogWidthTest);

        section("崩溃与彩蛋");
        action("触发一次测试崩溃", "带 [测试崩溃] 标记，CrashActivity 会脱敏展示", () -> {
            throw new RuntimeException("[测试崩溃] DevPanel");
        });
        action("查看最近崩溃", "", this::showCrash);
        action("清除崩溃记录", "", () -> {
            CrashHandler.clearCrash(this);
            toast("已清除");
        });
        action("解锁/锁定粉色主题", "", () -> {
            AppPrefs.setPink(this, !AppPrefs.isPink(this));
            toast("pink = " + AppPrefs.isPink(this));
            recreate();
        });
        action("解锁/锁定崩坏主题", "", () -> {
            AppPrefs.setHorror(this, !AppPrefs.isHorror(this));
            toast("horror = " + AppPrefs.isHorror(this));
            recreate();
        });
        action("重置彩蛋状态", "", () -> {
            AppPrefs.clearEggLog(this);
            AppPrefs.setHorror(this, false);
            AppPrefs.setPink(this, false);
            AppPrefs.setBrokenTapped(this, false);
            EggChat.resetState();
            toast("彩蛋已重置");
            recreate();
        });
        action("打开安全中心", "", () -> startActivity(
                new Intent(this, SecurityCenterActivity.class)));
        action("打开备份页", "", () -> startActivity(
                new Intent(this, BackupActivity.class)));
        action("打开引导页", "", () -> startActivity(
                new Intent(this, OnboardingActivity.class)));

        section("Dev");
        action(getString(R.string.dev_close), "隐藏入口，直到下次带 dev_key 启动", () -> {
            DevGate.disable(this);
            toast(getString(R.string.dev_closed));
            finish();
        });
    }

    private void section(String title) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(12);
        t.setTextColor(spec.accent);
        t.setTypeface(null, Typeface.BOLD);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(4), dp(22), dp(4), dp(4));
        body.addView(t);
    }

    private void action(String title, String desc, Runnable r) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(11), dp(14), dp(11));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(spec.card);
        bg.setCornerRadius(dp(14));
        bg.setStroke(Math.max(1, dp(1)), spec.divider);
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(7);
        card.setLayoutParams(lp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(14);
        t.setTextColor(spec.textPrimary);
        card.addView(t);
        if (desc != null && !desc.isEmpty()) {
            TextView d = new TextView(this);
            d.setText(desc);
            d.setTextSize(11);
            d.setTextColor(spec.textSecondary);
            d.setPadding(0, dp(2), 0, 0);
            card.addView(d);
        }
        card.setClickable(true);
        card.setFocusable(false);
        card.setOnClickListener(v -> {
            try {
                r.run();
            } catch (Throwable e) {
                showText("执行失败", String.valueOf(e));
            }
        });
        body.addView(card);
    }

    private void forceTheme(int id) {
        ThemeManager.setTheme(this, id);
        toast(ThemeManager.name(this, id));
        recreate();
    }

    private void showThemeDump() {
        ThemeSpec s = ThemeUtils.spec(this);
        StringBuilder b = new StringBuilder();
        b.append("id = ").append(ThemeManager.themeId(this)).append(" (")
                .append(ThemeManager.name(this, ThemeManager.themeId(this))).append(")\n");
        b.append("dark = ").append(s.dark).append("\n");
        b.append(String.format(Locale.US, "bg=%08X card=%08X surface=%08X input=%08X\n",
                s.bg, s.card, s.surface, s.input));
        b.append(String.format(Locale.US, "text=%08X sub=%08X disabled=%08X\n",
                s.textPrimary, s.textSecondary, s.textDisabled));
        b.append(String.format(Locale.US, "accent=%08X onAccent=%08X container=%08X\n",
                s.accent, s.onAccent, s.accentContainer));
        b.append(String.format(Locale.US, "section=%08X sectionText=%08X\n",
                s.section, s.sectionText));
        b.append(String.format(Locale.US, "corner=%.1fdp border=%ddp\n", s.cornerDp, s.borderWidthDp));
        b.append(String.format(Locale.US, "contrast text/bg=%.2f sub/bg=%.2f accent/bg=%.2f onAccent/accent=%.2f",
                ThemeSpec.contrast(s.textPrimary, s.bg), ThemeSpec.contrast(s.textSecondary, s.bg),
                ThemeSpec.contrast(s.accent, s.bg), ThemeSpec.contrast(s.onAccent, s.accent)));
        showText("当前主题", b.toString());
    }

    private void showContrastReport() {
        StringBuilder b = new StringBuilder();
        int fail = 0;
        for (int id = 0; id < ThemeCatalog.COUNT; id++) {
            ThemeSpec s = ThemeCatalog.spec(id, ThemeCatalog.isDark(id, ThemeManager.isNight(this)));
            float tp = ThemeSpec.contrast(s.textPrimary, s.bg);
            float ts = ThemeSpec.contrast(s.textSecondary, s.bg);
            float ac = ThemeSpec.contrast(s.accent, s.bg);
            float oa = ThemeSpec.contrast(s.onAccent, s.accent);
            float st = ThemeSpec.contrast(s.sectionText, s.section);
            boolean ok = tp >= 4.5f && ts >= 3f && ac >= 3f && oa >= 4.5f && st >= 4.5f;
            if (!ok) fail++;
            b.append(ok ? "✓ " : "✗ ").append(ThemeManager.name(this, id)).append("  ")
                    .append(String.format(Locale.US, "正文%.1f 副文%.1f 强调%.1f 按钮%.1f 分节%.1f\n",
                            tp, ts, ac, oa, st));
        }
        b.append("\n失败 ").append(fail).append(" / ").append(ThemeCatalog.COUNT);
        showText("主题对比度", b.toString());
    }

    private void showScreenInfo() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        StringBuilder b = new StringBuilder();
        b.append("size = ").append(dm.widthPixels).append(" × ").append(dm.heightPixels).append("\n");
        b.append("density = ").append(dm.density).append(" (").append(dm.densityDpi).append(" dpi)\n");
        b.append("scaledDensity = ").append(dm.scaledDensity).append("\n");
        b.append("fontScale = ").append(getResources().getConfiguration().fontScale).append("\n");
        b.append("smallestWidth = ").append(getResources().getConfiguration().smallestScreenWidthDp).append("dp\n");
        b.append("orientation = ").append(getResources().getConfiguration().orientation);
        showText("屏幕", b.toString());
    }

    private void showBuildInfo() {
        StringBuilder b = new StringBuilder();
        b.append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
        b.append("Android ").append(Build.VERSION.RELEASE).append(" / API ").append(Build.VERSION.SDK_INT).append("\n");
        b.append("ABI: ").append(Arrays.toString(Build.SUPPORTED_ABIS)).append("\n");
        b.append("app: ").append(BuildConfig.VERSION_NAME).append(" (").append(BuildConfig.VERSION_CODE).append(")\n");
        b.append("build: ").append(BuildConfig.BUILD_TIME).append("\n");
        b.append("package: ").append(getPackageName()).append("\n");
        b.append("debug: ").append(BuildConfig.DEBUG);
        showText("构建信息", b.toString());
    }

    private void showMemory() {
        Runtime rt = Runtime.getRuntime();
        StringBuilder b = new StringBuilder();
        b.append("JVM max = ").append(rt.maxMemory() / 1024 / 1024).append(" MB\n");
        b.append("JVM total = ").append(rt.totalMemory() / 1024 / 1024).append(" MB\n");
        b.append("JVM free = ").append(rt.freeMemory() / 1024 / 1024).append(" MB\n");
        try {
            android.app.ActivityManager am = (android.app.ActivityManager)
                    getSystemService(Context.ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            b.append("system avail = ").append(mi.availMem / 1024 / 1024).append(" MB\n");
            b.append("system total = ").append(mi.totalMem / 1024 / 1024).append(" MB\n");
            b.append("lowMemory = ").append(mi.lowMemory);
        } catch (Throwable t) {
            b.append("system memory unavailable");
        }
        showText("内存", b.toString());
    }

    private void showLocaleInfo() {
        android.content.res.Configuration cfg = getResources().getConfiguration();
        StringBuilder b = new StringBuilder();
        b.append("locale = ").append(cfg.getLocales().get(0)).append("\n");
        b.append("app language = ").append(AppPrefs.getLanguage(this)).append("\n");
        b.append("font size = ").append(AppPrefs.getFontSize(this)).append("\n");
        b.append("night mode = ").append(ThemeManager.getNightMode(this));
        showText("语言与字体", b.toString());
    }

    private void openAppSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            toast("打不开应用设置");
        }
    }

    private void showPrefs() {
        StringBuilder b = new StringBuilder();
        String[] names = {"settings", "balance_prefs", "theme", "android_theme", "privacy"};
        for (String name : names) {
            SharedPreferences sp = getSharedPreferences(name, MODE_PRIVATE);
            b.append("[").append(name).append("]\n");
            Map<String, ?> all = sp.getAll();
            if (all.isEmpty()) b.append("  (empty)\n");
            int n = 0;
            for (Map.Entry<String, ?> e : all.entrySet()) {
                if (n++ > 40) {
                    b.append("  ...\n");
                    break;
                }
                String v = String.valueOf(e.getValue());
                if (v.length() > 80) v = v.substring(0, 80) + "…";
                b.append("  ").append(e.getKey()).append(" = ").append(v).append("\n");
            }
            b.append("\n");
        }
        showText("SharedPreferences", b.toString());
    }

    private void showCache() {
        long size = dirSize(getCacheDir()) + dirSize(getExternalCacheDir());
        UiDialog.showConfirm(this, "缓存", "当前缓存 " + (size / 1024) + " KB",
                "清理", null, () -> {
                    delete(getCacheDir());
                    delete(getExternalCacheDir());
                    toast("已清理");
                }, null);
    }

    private void showPermissions() {
        StringBuilder b = new StringBuilder();
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            b.append("通知: ").append(nm != null && nm.areNotificationsEnabled() ? "开" : "关").append("\n");
        } catch (Throwable t) {
            b.append("通知: ?\n");
        }
        b.append("悬浮窗: ").append(Settings.canDrawOverlays(this) ? "开" : "关").append("\n");
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            b.append("精确闹钟: ").append(am != null && am.canScheduleExactAlarms() ? "开" : "关").append("\n");
        }
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        b.append("忽略电池优化: ")
                .append(pm != null && pm.isIgnoringBatteryOptimizations(getPackageName()) ? "是" : "否")
                .append("\n");
        b.append("POST_NOTIFICATIONS: ").append(checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                == android.content.pm.PackageManager.PERMISSION_GRANTED ? "授予" : "未授予");
        showText("权限", b.toString());
    }

    private void showViewTree() {
        View root = getWindow().getDecorView();
        StringBuilder b = new StringBuilder();
        dumpView(root, 0, b);
        if (b.length() > 12000) b.setLength(12000);
        showText("View 树", b.toString());
    }

    private void dumpView(View v, int depth, StringBuilder b) {
        if (depth > 8) return;
        for (int i = 0; i < depth; i++) b.append("  ");
        b.append(v.getClass().getSimpleName());
        if (v.getId() != View.NO_ID) {
            try {
                b.append("#").append(getResources().getResourceEntryName(v.getId()));
            } catch (Throwable ignored) {
                b.append("#").append(v.getId());
            }
        }
        b.append(" ").append(v.getWidth()).append("×").append(v.getHeight());
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.length() > 0) {
                String s = t.toString().replace('\n', ' ');
                b.append(" \"").append(s.length() > 24 ? s.substring(0, 24) + "…" : s).append("\"");
            }
        }
        b.append("\n");
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dumpView(g.getChildAt(i), depth + 1, b);
        }
    }

    private void showIntentInfo() {
        Intent i = getIntent();
        StringBuilder b = new StringBuilder();
        b.append("component = ").append(getComponentName()).append("\n");
        b.append("taskId = ").append(getTaskId()).append("\n");
        b.append("action = ").append(i == null ? null : i.getAction()).append("\n");
        b.append("extras = ").append(i == null || i.getExtras() == null ? "{}" : i.getExtras().keySet()).append("\n");
        b.append("dev_key = ").append(i == null ? null : i.getStringExtra(DevGate.EXTRA_KEY));
        showText("Intent", b.toString());
    }

    private void copyBuildInfo() {
        String s = Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ") / " + BuildConfig.VERSION_NAME
                + " (" + BuildConfig.VERSION_CODE + ") / " + BuildConfig.BUILD_TIME;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("APIBalance", s));
        toast("已复制");
    }

    private void runNetworkTest() {
        toast("测试中…");
        new Thread(() -> {
            StringBuilder b = new StringBuilder();
            java.util.LinkedHashSet<String> urlSet = new java.util.LinkedHashSet<>();
            urlSet.add("https://github.com");
            urlSet.add("https://gitee.com");
            for (ProviderConfig.Provider p : ProviderConfig.list()) {
                urlSet.add(NetworkClient.endpointFor(this, p));
            }
            String[] urls = urlSet.toArray(new String[0]);
            for (String u : urls) {
                long t0 = System.currentTimeMillis();
                try {
                    HttpURLConnection conn = (HttpURLConnection) new URL(u).openConnection();
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(6000);
                    conn.setRequestMethod("GET");
                    int code = conn.getResponseCode();
                    b.append(u).append("  ").append(code).append("  ")
                            .append(System.currentTimeMillis() - t0).append("ms\n");
                    conn.disconnect();
                } catch (Throwable e) {
                    b.append(u).append("  FAIL  ").append(e.getClass().getSimpleName())
                            .append("  ").append(System.currentTimeMillis() - t0).append("ms\n");
                }
            }
            runOnUiThread(() -> showText("网络", b.toString()));
        }, "dev-net").start();
    }

    private void runDnsTest() {
        toast("解析中…");
        new Thread(() -> {
            StringBuilder b = new StringBuilder();
            java.util.LinkedHashSet<String> hostSet = new java.util.LinkedHashSet<>();
            hostSet.add("github.com");
            hostSet.add("gitee.com");
            hostSet.add("www.baidu.com");
            for (ProviderConfig.Provider p : ProviderConfig.list()) {
                try {
                    hostSet.add(new java.net.URL(NetworkClient.endpointFor(this, p)).getHost());
                } catch (Throwable diagErr) { Diag.w("DevPanelActivity", diagErr); }
            }
            String[] hosts = hostSet.toArray(new String[0]);
            for (String h : hosts) {
                try {
                    InetAddress[] all = InetAddress.getAllByName(h);
                    b.append(h).append(" → ");
                    for (int i = 0; i < all.length && i < 3; i++) {
                        if (i > 0) b.append(", ");
                        b.append(all[i].getHostAddress());
                    }
                    b.append("\n");
                } catch (Throwable e) {
                    b.append(h).append(" → FAIL ").append(e.getClass().getSimpleName()).append("\n");
                }
            }
            runOnUiThread(() -> showText("DNS", b.toString()));
        }, "dev-dns").start();
    }

    private void showDialogWidthTest() {
        Dialog d = new Dialog(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(22), dp(20), dp(22), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(spec.card);
        bg.setCornerRadius(dp(18));
        col.setBackground(bg);

        TextView t = new TextView(this);
        t.setText("更新弹窗宽度测试");
        t.setTextSize(16);
        t.setTextColor(spec.textPrimary);
        col.addView(t);

        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(38);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(7));
        blp.topMargin = dp(16);
        col.addView(bar, blp);

        TextView pct = new TextView(this);
        pct.setText("38% · 宽度应为屏幕的 92%");
        pct.setTextSize(12);
        pct.setTextColor(spec.textSecondary);
        pct.setPadding(0, dp(8), 0, 0);
        col.addView(pct);

        TextView close = new TextView(this);
        close.setText("关闭");
        close.setTextColor(spec.accent);
        close.setTextSize(14);
        close.setGravity(Gravity.END);
        close.setPadding(0, dp(14), 0, 0);
        close.setOnClickListener(v -> d.dismiss());
        col.addView(close);

        d.setContentView(col);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(bg);
            w.setGravity(Gravity.CENTER);
            w.setLayout(UiDialog.dialogWidth(this), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    private void showCrash() {
        String[] info = CrashHandler.getCrashInfo(this);
        if (info == null || info.length == 0) {
            showText("崩溃记录", "没有记录");
            return;
        }
        showText("崩溃记录", android.text.TextUtils.join("\n", info));
    }

    private void showText(String title, String content) {
        UiDialog.showConfirm(this, title, content, getString(R.string.h_004), null, null, null);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private long dirSize(java.io.File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long n = 0;
        java.io.File[] list = f.listFiles();
        if (list != null) for (java.io.File x : list) n += dirSize(x);
        return n;
    }

    private void delete(java.io.File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            java.io.File[] list = f.listFiles();
            if (list != null) for (java.io.File x : list) delete(x);
        }
        f.delete();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
