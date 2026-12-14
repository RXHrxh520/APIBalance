package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.BalanceHistoryStore;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.debug.CrashHandler;
import asia.rxh.apibalance.debug.DebugFixtures;
import asia.rxh.apibalance.debug.DebugScreenshot;
import asia.rxh.apibalance.debug.ProQuiz;
import asia.rxh.apibalance.debug.UpdateNotice;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.RemoteConfig;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.net.NetworkDns;
import asia.rxh.apibalance.net.UpdateChecker;
import asia.rxh.apibalance.service.AutoRefreshReceiver;
import asia.rxh.apibalance.service.FloatingWindowService;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.DevGate;
import asia.rxh.apibalance.util.EnvChecker;
import asia.rxh.apibalance.util.ErrorText;
import asia.rxh.apibalance.util.MoneyFmt;
import asia.rxh.apibalance.util.NavAnim;
import asia.rxh.apibalance.util.Notifier;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Fragment;
import android.app.FragmentTransaction;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "balance_prefs";
    private static final String KEY_API_KEY = "api_key";
    private static final String KEY_PROVIDER = "provider_id";
    private static final String KEY_AUTO_LOGIN = "auto_login";
    private static final String KEY_THEME = "theme_mode"; // 0=跟随系统 1=浅色 2=深色
    private static final String PREFS_DEBUG = "debug_prefs";
    private static final String KEY_DEBUG = "debug_enabled";

    private int currentProviderId = ProviderConfig.PROVIDER_DEEPSEEK;
    private String currentApiKey;
    private Handler mainHandler;
    private long pausedAt = 0;
    private long lastBackAt = 0;

    /** 记录当前已生效的语言，用于检测设置变化后自动重建。 */
    private int appliedLang = -1;
    /** 记录当前已生效的主题签名，用于切换主题/深浅色后自动重建。 */
    private String appliedThemeSig;

    @Override
    protected void attachBaseContext(Context base) {
        // 应用用户选择的语言（0=跟随 1=中文 2=English 3=繁體 4=萌语 5=世界语）
        int lang = AppPrefs.getLanguage(base);
        appliedLang = lang;
        if (lang >= 1 && lang <= 5) {
            android.content.res.Configuration cfg = new android.content.res.Configuration(base.getResources().getConfiguration());
            if (lang == 2) {
                cfg.setLocale(new java.util.Locale("en"));
            } else if (lang == 3) {
                cfg.setLocale(java.util.Locale.TRADITIONAL_CHINESE); // zh-rTW
            } else if (lang == 4) {
                cfg.setLocale(java.util.Locale.forLanguageTag("zh-MEOW")); // 萌语独立资源
            } else if (lang == 5) {
                cfg.setLocale(new java.util.Locale("eo")); // 世界语占位
            } else {
                cfg.setLocale(new java.util.Locale("zh"));
            }
            base = base.createConfigurationContext(cfg);
        }
        super.attachBaseContext(base);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // 只有带 dev_key 启动才打开隐藏的 Dev 入口，平时完全不可见
        DevGate.tryEnable(this, getIntent());
        DevGate.refresh(this);
        applyNightMode();
        setTheme(ThemeManager.themeRes(this));

        super.onCreate(savedInstanceState);
        // 配置变更/主题重建不算“离开应用”，不能因此重新锁屏。
        if (savedInstanceState != null) pausedAt = 0;
        appliedThemeSig = themeSignature();
        unlocked = sessionUnlocked || !PrivacyPrefs.isLockEnabled(this);

        applyFontScale();
        setContentView(R.layout.activity_main);
        applyNavBarPosition();
        applyThemeBars();
        applyRootSurface();
        mainHandler = new Handler(Looper.getMainLooper());
        bindBottomNav();

        if (handleDebugLaunch()) return;
        DebugFixtures.clear();

        registerQuickShortcut();
        handlePendingQuiz();
        if (handleStartupTasks()) return;

        applyWindowFlags();
        applyPrivacyFlags();
        handleLegalAndNotice();
        checkUpdateQuietly();
        checkIntegrityQuietly();
        maybeNightGreeting();
        handleUninstallAction();
        if (handleQuickQuery()) return;
        routeToStart(savedInstanceState);
    }

    /** values-night 跟随系统 uiMode，这里按用户设置覆盖一次。 */
    private void applyNightMode() {
        int themeMode = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getInt(KEY_THEME, 0);
        int nightFlag;
        if (themeMode == 2) {
            nightFlag = Configuration.UI_MODE_NIGHT_YES;
        } else if (themeMode == 1) {
            nightFlag = Configuration.UI_MODE_NIGHT_NO;
        } else if (AppPrefs.inAutoDarkHours(this)) {
            nightFlag = Configuration.UI_MODE_NIGHT_YES;
        } else {
            nightFlag = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        }
        Configuration cfg = new Configuration(getResources().getConfiguration());
        cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | nightFlag;
        getResources().updateConfiguration(cfg, getResources().getDisplayMetrics());
    }

    private void applyFontScale() {
        float scale = AppPrefs.getFontScale(this);
        if (scale != 1.0f) {
            Configuration cfg = new Configuration(getResources().getConfiguration());
            cfg.fontScale = scale;
            getResources().updateConfiguration(cfg, getResources().getDisplayMetrics());
        }
    }

    /** 页面底色、状态栏内边距、自定义背景与底栏刷色。 */
    private void applyRootSurface() {
        // 页面底色统一由当前 ThemeSpec 给，自定义背景图会盖在上面
        View rootView = findViewById(R.id.container);
        if (rootView != null) rootView.setBackgroundColor(ThemeManager.spec(this).bg);
        // edge-to-edge 下给内容区补状态栏高度：所有 Fragment 的返回栏不再压到状态栏里
        WindowInsetsUtil.applyTopPadding(rootView);
        applyCustomBg();
        // 底栏对比度由 highlightTab 按前景/分节色单独算，不让通用刷色器再覆盖。
        View bottomNav = findViewById(R.id.bottom_nav);
        if (bottomNav != null) bottomNav.setTag(R.id.tag_theme_skip, Boolean.TRUE);
        applyBottomNavTheme();
    }

    private void bindBottomNav() {
        try {
            findViewById(R.id.nav_balance).setOnClickListener(v -> switchTab(0));
            findViewById(R.id.nav_trend).setOnClickListener(v -> switchTab(1));
            findViewById(R.id.nav_settings).setOnClickListener(v -> switchTab(2));
        } catch (Exception diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /**
     * Debug 构建的本地夹具预览：必须同时带 dev_key 和 debug_fixture_provider，
     * 直接进入真实 BalanceFragment；NetworkClient 会用预设 JSON 走真实解析与卡片渲染。
     *
     * @return true 表示本次启动已被调试流程接管，后面的正常路由不再执行
     */
    private boolean handleDebugLaunch() {
        int fixturePid = getIntent() == null ? -1
                : getIntent().getIntExtra(DebugFixtures.EXTRA_PROVIDER, -1);
        if (BuildConfig.DEBUG && getIntent() != null
                && getIntent().getBooleanExtra("debug_network_panel", false)
                && DevGate.isEnabled(this)) {
            // 截图/回归专用：允许在启动时预置网络设置，避免模拟器里手点多层弹窗。
            if (getIntent().hasExtra("debug_dns_mode")) {
                AppPrefs.setDnsMode(this, getIntent().getIntExtra("debug_dns_mode",
                        NetworkDns.DNS_SYSTEM));
            }
            if (getIntent().hasExtra("debug_doh_url")) {
                AppPrefs.setDohUrl(this, getIntent().getStringExtra("debug_doh_url"));
            }
            if (getIntent().hasExtra("debug_ip_mode")) {
                AppPrefs.setIpMode(this, getIntent().getIntExtra("debug_ip_mode",
                        NetworkDns.IP_AUTO));
            }
            if (getIntent().hasExtra("debug_proxy_enabled")) {
                AppPrefs.setProxyEnabled(this,
                        getIntent().getBooleanExtra("debug_proxy_enabled", false));
                AppPrefs.setProxyHost(this, getIntent().getStringExtra("debug_proxy_host"));
                AppPrefs.setProxyPort(this, getIntent().getIntExtra("debug_proxy_port", 8118));
                AppPrefs.setProxyType(this, getIntent().getIntExtra("debug_proxy_type", 0));
            }
            final android.app.Dialog panel = NetworkSettingsPanel.show(this);
            final View captureView = panel.getWindow() == null ? null
                    : panel.getWindow().getDecorView();
            if (captureView != null && getIntent().getBooleanExtra("debug_capture", false)) {
                captureView.postDelayed(() -> DebugScreenshot.capture(this, captureView,
                        getIntent().getStringExtra("debug_capture_name")), 900L);
            }
            if (captureView != null && getIntent().getBooleanExtra("debug_network_probe", false)) {
                captureView.postDelayed(() -> NetworkSettingsPanel.runDiagnostics(this), 1200L);
                if (getIntent().getBooleanExtra("debug_probe_capture", false)) {
                    captureView.postDelayed(() -> {
                        android.app.Dialog result = UiDialog.activeForDebug();
                        View view = result == null || result.getWindow() == null
                                ? null : result.getWindow().getDecorView();
                        if (view != null) {
                            DebugScreenshot.capture(this, view,
                                    getIntent().getStringExtra("debug_probe_capture_name"));
                        }
                    }, 35000L);
                }
            }
            return true;
        }
        if (BuildConfig.DEBUG && fixturePid >= 0 && DevGate.isEnabled(this)) {
            DebugFixtures.setPreview(fixturePid);
            currentApiKey = "debug-fixture";
            currentProviderId = fixturePid;
            showBalanceFragment(currentApiKey, currentProviderId, false);
            if (getIntent() != null && getIntent().getBooleanExtra("debug_capture", false)) {
                String captureName = getIntent().getStringExtra("debug_capture_name");
                View captureView = getWindow().getDecorView();
                captureView.postDelayed(() -> DebugScreenshot.capture(this, captureView, captureName), 2200L);
            }
            return true;
        }
        return false;
    }

    /** 待办的专业模式答题：等布局完成再弹，onCreate 里直接弹会被吞掉。 */
    private void handlePendingQuiz() {
        if (!AppPrefs.isPendingProQuiz(this)) return;
        AppPrefs.setPendingProQuiz(this, false);
        final View quizRoot = findViewById(android.R.id.content);
        if (quizRoot != null) {
            quizRoot.post(() -> ProQuiz.start(MainActivity.this,
                    () -> AppPrefs.setProMode(MainActivity.this, true)));
        }
    }

    /** 崩溃捕获、仓库公告与版本更新说明。@return true 表示检测到上次崩溃并已跳转 */
    private boolean handleStartupTasks() {
        CrashHandler.install(getApplicationContext());
        // 启动时刷新仓库公告；失败时保留上次缓存，不阻塞首页。
        RemoteConfig.refresh(this);
        // 每次版本更新后展示一次更新说明；失败按 6 小时间隔最多重试三次。
        UpdateNotice.check(this);

        if (CrashHandler.hasPendingCrash(getApplicationContext())) {
            String[] crashInfo = CrashHandler.getCrashInfo(getApplicationContext());
            Intent crashIntent = new Intent(this, CrashActivity.class);
            crashIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            crashIntent.putExtra("crash_message", crashInfo[0]);
            crashIntent.putExtra("crash_trace", crashInfo[1]);
            startActivity(crashIntent);
            finish();
            return true;
        }
        return false;
    }

    private void applyWindowFlags() {
        Window window = getWindow();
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
    private void handleLegalAndNotice() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        // 协议版本化：已安装用户升级后必须重新阅读并同意，避免新协议只对新装生效
        boolean legalPending = AppPrefs.isOnboardingDone(this) && !AppPrefs.isLegalAccepted(this);
        if (legalPending) {
            showLegalUpdateDialog();
        }
        if (!legalPending && !prefs.getBoolean("oss_notice_shown", false)) {
            prefs.edit().putBoolean("oss_notice_shown", true).apply();
            UiDialog.showConfirm(this, getString(R.string.j_136),
                    getString(R.string.j_137),
                    getString(R.string.j_138), null, null, null);
        }
    }

    /** 启动静默检查更新（24 小时节流，有新版才提示）。 */
    private void checkUpdateQuietly() {
        try {
            long lastCheck = AppPrefs.getLastUpdateCheck(this);
            if (System.currentTimeMillis() - lastCheck > 24L * 3600 * 1000) {
                AppPrefs.setLastUpdateCheck(this, System.currentTimeMillis());
                UpdateChecker.check(this, false);
            }
        } catch (Exception diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /** 运行时完整性 + 环境风险检测（只在本地进行，不采集任何信息）。 */
    private void checkIntegrityQuietly() {
        try {
            EnvChecker.markChecked(this);
            checkDowngrade();
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /** 长按桌面图标「卸载」进入的引导页，处理完必须清掉 action。 */
    private void handleUninstallAction() {
        String startAction = getIntent() != null ? getIntent().getAction() : null;
        if ("asia.rxh.apibalance.UNINSTALL".equals(startAction)) {
            // 处理完必须清掉，否则 recreate()/重启后会再跳一次卸载页
            getIntent().setAction(null);
            startActivity(new android.content.Intent(this, UninstallActivity.class));
        }
    }

    /** 快捷方式「余额查询」直达。@return true 表示已处理并已跳转 */
    private boolean handleQuickQuery() {
        if (!"QUICK_QUERY".equals(getIntent() != null ? getIntent().getAction() : null)) return false;
        int quickPid = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getInt(KEY_PROVIDER, ProviderConfig.PROVIDER_DEEPSEEK);
        String qk = CryptoManager.read(this, getProviderKeyName(quickPid));
        if (qk == null || qk.isEmpty()) {
            quickPid = ProviderConfig.PROVIDER_DEEPSEEK;
            qk = CryptoManager.read(this, getProviderKeyName(quickPid));
        }
        if (qk == null || qk.isEmpty()) return false;
        currentProviderId = quickPid;
        currentApiKey = qk;
        // 安全：启用密码/指纹锁时，快捷方式也必须先验证，不得直接进余额页
        if (PrivacyPrefs.isLockEnabled(this) && !sessionUnlocked) {
            showLockFragment();
        } else {
            showBalanceFragment(qk, currentProviderId, false);
        }
        return true;
    }

    /** 按引导状态、锁屏状态与深链参数决定落到哪个页面。 */
    private void routeToStart(Bundle savedInstanceState) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        currentProviderId = prefs.getInt(KEY_PROVIDER, ProviderConfig.PROVIDER_DEEPSEEK);

        boolean autoLogin = prefs.getBoolean(KEY_AUTO_LOGIN, false);
        String savedKey = CryptoManager.read(this, getProviderKeyName(currentProviderId));
        // 有密文却读不出明文 = 密钥库失效（换机恢复、系统重置 Keystore），不是“用户没配”。
        final boolean keyUnreadable = (savedKey == null || savedKey.isEmpty())
                && CryptoManager.hasStored(this, getProviderKeyName(currentProviderId));

        // 首次引导：新装且无 Key 时进入引导（老用户有 Key 不强制）
        if (!AppPrefs.isOnboardingDone(this)
                && (savedKey == null || savedKey.isEmpty())) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }

        // 有锁时任何入口都先验证；不能因为没开自动登录就绕过锁屏。
        if (PrivacyPrefs.isLockEnabled(this) && !sessionUnlocked) {
            if (autoLogin && savedKey != null && !savedKey.isEmpty()) {
                currentApiKey = savedKey;
            }
            showLockFragment();
            return;
        }

        if (autoLogin && savedKey != null && !savedKey.isEmpty()) {
            currentApiKey = savedKey;
            showBalanceFragment(savedKey, currentProviderId, false);
        } else {
            showLoginFragment(false);
            if (keyUnreadable) {
                android.widget.Toast.makeText(this, getString(R.string.key_read_failed),
                        android.widget.Toast.LENGTH_LONG).show();
            }
        }
        boolean hasDeepGroup = getIntent() != null && getIntent().hasExtra("open_group");
        handleOpenGroup();
        if (!hasDeepGroup && savedInstanceState != null) {
            String route = savedInstanceState.getString(STATE_SETTINGS_ROUTE);
            if (route != null && !route.isEmpty()) {
                if ("home".equals(route)) showSettingsHome();
                else showSettingsGroup(route);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(android.os.Bundle outState) {
        super.onSaveInstanceState(outState);
        try {
            android.app.Fragment f = getFragmentManager().findFragmentById(R.id.container);
            if (f instanceof SettingsHomeFragment) {
                outState.putString(STATE_SETTINGS_ROUTE, "home");
            } else if (f instanceof SettingsFragment) {
                android.os.Bundle args = f.getArguments();
                String group = args == null ? null : args.getString("group");
                if (group != null && !group.isEmpty()) {
                    outState.putString(STATE_SETTINGS_ROUTE, group);
                }
            }
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /** 协议更新后向已安装用户重新征得同意；不同意直接退出。 */
    private void showLegalUpdateDialog() {
        String body = getString(R.string.agreement_user) + "\n\n"
                + getString(R.string.agreement_privacy);
        UiDialog.showConfirm(this,
                getString(R.string.agreement_title),
                body,
                getString(R.string.agreement_agree),
                getString(R.string.agreement_reject),
                () -> AppPrefs.acceptLegal(this),
                this::finish);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!isChangingConfigurations()) {
            pausedAt = System.currentTimeMillis();
        }
    }


    /** 底部标签栏位置：0 底部、1 顶部、2 左侧（竖排）、3 右侧（竖排）。 */
    void applyNavBarPosition() {
        try {
            android.widget.LinearLayout nav =
                    (android.widget.LinearLayout) findViewById(R.id.bottom_nav);
            if (nav == null || !(nav.getParent() instanceof android.widget.LinearLayout)) return;
            android.widget.LinearLayout root = (android.widget.LinearLayout) nav.getParent();
            View container = findViewById(R.id.container);
            int pos = AppPrefs.isResponsiveSettings(this)
                    ? AppPrefs.getSettingsNavPosition(this) : 0;
            root.removeAllViews();
            boolean horizontalBar = (pos == 0 || pos == 1);
            nav.setOrientation(horizontalBar
                    ? android.widget.LinearLayout.HORIZONTAL
                    : android.widget.LinearLayout.VERTICAL);
            applyNavChildLayout(nav, !horizontalBar);
            if (pos == 0) {
                root.setOrientation(android.widget.LinearLayout.VERTICAL);
                root.addView(container, new android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
                root.addView(nav, new android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
            } else if (pos == 1) {
                root.setOrientation(android.widget.LinearLayout.VERTICAL);
                root.addView(nav, new android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
                root.addView(container, new android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            } else if (pos == 2) {
                root.setOrientation(android.widget.LinearLayout.HORIZONTAL);
                root.addView(nav, new android.widget.LinearLayout.LayoutParams(
                        dp(72), android.view.ViewGroup.LayoutParams.MATCH_PARENT));
                root.addView(container, new android.widget.LinearLayout.LayoutParams(
                        0, android.view.ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            } else {
                root.setOrientation(android.widget.LinearLayout.HORIZONTAL);
                root.addView(container, new android.widget.LinearLayout.LayoutParams(
                        0, android.view.ViewGroup.LayoutParams.MATCH_PARENT, 1f));
                root.addView(nav, new android.widget.LinearLayout.LayoutParams(
                        dp(72), android.view.ViewGroup.LayoutParams.MATCH_PARENT));
            }
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /** 横排 tab 用 0dp 宽 + weight 平分；竖排必须改成撑满宽 + 0dp 高 + weight，否则宽为 0 不可见也点不到。 */
    private void applyNavChildLayout(android.widget.LinearLayout nav, boolean vertical) {
        for (int i = 0; i < nav.getChildCount(); i++) {
            View child = nav.getChildAt(i);
            android.widget.LinearLayout.LayoutParams lp;
            if (child.getLayoutParams() instanceof android.widget.LinearLayout.LayoutParams) {
                lp = (android.widget.LinearLayout.LayoutParams) child.getLayoutParams();
            } else {
                lp = new android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT);
            }
            if (vertical) {
                lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = 0;
            } else {
                lp.width = 0;
                lp.height = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
            }
            lp.weight = 1f;
            child.setLayoutParams(lp);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isChangingConfigurations()) return;
        // 语言在别处（引导页/设置页）被改过：重建自身让新语言立刻生效
        if (appliedLang >= 0 && AppPrefs.getLanguage(this) != appliedLang) {
            recreate();
            return;
        }
        String themeSig = themeSignature();
        if (appliedThemeSig != null && !appliedThemeSig.equals(themeSig)) {
            appliedThemeSig = themeSig;
            recreate();
            return;
        }
        applyThemeToVisibleUi();
        try {
            highlightTab((android.widget.LinearLayout) findViewById(R.id.bottom_nav), currentTab);
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
        // 定时自动锁：离开超过设定分钟数后，回来需重新验证
        int minutes = AppPrefs.getAutoLockMinutes(this);
        if (PrivacyPrefs.isLockEnabled(this) && pausedAt > 0 && !unlocked) {
            // 0 表示每次离开都重新验证；留 2 秒容错避免系统弹窗误触发。
            long elapsed = System.currentTimeMillis() - pausedAt;
            long limit = minutes <= 0 ? 2000L : minutes * 60_000L;
            if (elapsed > limit) {
                android.app.Fragment f = getFragmentManager().findFragmentById(R.id.container);
                if (!(f instanceof LockFragment)) {
                    showLockFragment();
                }
            }
        }
    }

    /**
     * 注册长按图标的快捷方式。
     * 卸载项与 shortcuts.xml 里同 ID 一并动态注册：部分桌面在存在动态项时只渲染动态列表，
     * 只靠清单里的静态项会导致「卸载软件」看不到；同 ID 动态项会覆盖静态项，不会重复。
     */
    private void registerQuickShortcut() {
        try {
            if (android.os.Build.VERSION.SDK_INT < 25) return;
            android.content.pm.ShortcutManager sm = getSystemService(android.content.pm.ShortcutManager.class);
            if (sm == null) return;
            int max = sm.getMaxShortcutCountPerActivity();
            if (max <= 0) return;
            java.util.ArrayList<android.content.pm.ShortcutInfo> list = new java.util.ArrayList<>();
            list.add(new android.content.pm.ShortcutInfo.Builder(this, "uninstall_app")
                    .setShortLabel(getString(R.string.uninstall_title))
                    .setLongLabel(getString(R.string.uninstall_title))
                    .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_warn))
                    .setIntent(new Intent(this, MainActivity.class)
                            .setAction("asia.rxh.apibalance.UNINSTALL"))
                    .build());
            if (max > 1) {
                list.add(new android.content.pm.ShortcutInfo.Builder(this, "quick_query")
                        .setShortLabel(getString(R.string.h_051))
                        .setLongLabel(getString(R.string.h_052))
                        .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_wallet))
                        .setIntent(new Intent(this, MainActivity.class).setAction("QUICK_QUERY"))
                        .build());
            }
            sm.setDynamicShortcuts(list);
        } catch (Exception diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && "QUICK_QUERY".equals(intent.getAction())) {
            int quickPid = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    .getInt(KEY_PROVIDER, ProviderConfig.PROVIDER_DEEPSEEK);
            String qk = CryptoManager.read(this, getProviderKeyName(quickPid));
            if (qk == null || qk.isEmpty()) {
                quickPid = ProviderConfig.PROVIDER_DEEPSEEK;
                qk = CryptoManager.read(this, getProviderKeyName(quickPid));
            }
            if (qk != null && !qk.isEmpty()) {
                currentProviderId = quickPid;
                currentApiKey = qk;
                if (PrivacyPrefs.isLockEnabled(this) && !sessionUnlocked) {
                    showLockFragment();
                } else {
                    showBalanceFragment(qk, currentProviderId, true);
                }
            }
        }
    }

    public void showLockFragment() {
        unlocked = false;
        // 安全：锁屏期间隐藏底部导航，避免未解锁就切到趋势/设置
        View nav = findViewById(R.id.bottom_nav);
        if (nav != null) nav.setVisibility(View.GONE);
        LockFragment frag = new LockFragment();
        NavAnim.tab(getFragmentManager().beginTransaction()
                .replace(R.id.container, frag))
                .commitAllowingStateLoss();
    }

    /** 设置页原地更新当前服务商 Key，不跳登录页。 */
    public void updateCurrentKey(String key) {
        currentApiKey = key;
    }

    /** 服务商中心返回：有存档 Key 就直接查余额，没有 Key 再回登录页补录。 */
    public void onProviderPicked(int providerId) {
        currentProviderId = providerId;
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putInt(KEY_PROVIDER, providerId).apply();
        String key = CryptoManager.read(this, providerKeyName(providerId));
        if (key != null && !key.trim().isEmpty()) {
            currentApiKey = key;
            showBalanceFragment(key, providerId, true);
        } else {
            currentApiKey = null;
            showLoginFragment(true);
        }
    }

    /** 锁屏验证通过：进入余额页。 */
    public void onLockPassed() {
        unlocked = true;
        sessionUnlocked = true;
        // 系统认证返回会触发 onResume，需清零计时避免再次锁屏。
        pausedAt = 0;
        updateBottomNavVisibility();
        if (currentApiKey != null && !currentApiKey.isEmpty()) {
            showBalanceFragment(currentApiKey, currentProviderId, true);
        } else {
            showLoginFragment(true);
        }
    }

    public void showLoginFragment(boolean animate) {
        updateBottomNavVisibility();
        LoginFragment frag = new LoginFragment();
        FragmentTransaction ft = getFragmentManager().beginTransaction();
        if (animate) {
            NavAnim.back(ft);
        } else {
            NavAnim.tab(ft);
        }
        ft.replace(R.id.container, frag).commitAllowingStateLoss();
    }

    /** 底部导航可见性：未登录时隐藏（防止未授权进入趋势/设置）。 */
    public void updateBottomNavVisibility() {
        View nav = findViewById(R.id.bottom_nav);
        if (nav != null) {
            boolean loggedIn = currentApiKey != null && !currentApiKey.isEmpty();
            nav.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        }
    }

    public void showBalanceFragment(String apiKey, int providerId, boolean animate) {
        currentApiKey = apiKey;
        currentProviderId = providerId;
        switchTab(0);
    }

    /** 底部导航：0=余额 1=趋势 2=设置 */
    public void switchTab(int tab) {
        android.widget.LinearLayout nav = (android.widget.LinearLayout) findViewById(R.id.bottom_nav);
        if (nav == null) return;
        try {
            if (getFragmentManager().getBackStackEntryCount() > 0) {
                getFragmentManager().popBackStackImmediate(null,
                        android.app.FragmentManager.POP_BACK_STACK_INCLUSIVE);
            }
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
        // 安全：没解锁就一律回锁屏，任何入口都不能绕
        if (!unlocked) {
            showLockFragment();
            return;
        }
        // 安全：未登录时只能待在余额/登录页，趋势和设置都不许直接进
        boolean loggedIn = currentApiKey != null && !currentApiKey.isEmpty();
        if (!loggedIn && tab != 0) {
            tab = 0;
        }
        updateBottomNavVisibility();
        currentTab = tab;
        lastBackAt = 0; // 换页后重新计算“连按两次”，避免上一页的计时误退出
        highlightTab(nav, tab);
        android.app.Fragment f;
        if (tab == 0) {
            if (currentApiKey != null && !currentApiKey.isEmpty()) {
                f = BalanceFragment.newInstance(currentApiKey, currentProviderId);
            } else {
                f = new LoginFragment();
            }
        } else if (tab == 1) {
            f = new HistoryFragment();
        } else {
            f = AppPrefs.isLegacyUi(this) ? new SettingsFragment() : new MineFragment();
        }
        NavAnim.tab(getFragmentManager().beginTransaction().replace(R.id.container, f))
                .commitAllowingStateLoss();
    }

    /** 数据结构比当前版本新 —— 说明用户装了旧版，引导去恢复。 */
    private void checkDowngrade() {
        try {
            int cur = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
            int last = AppPrefs.getLastVersionCode(this);
            if (last > cur) {
                final android.app.Activity self = this;
                UiDialog.showConfirm(this, getString(R.string.backup_downgrade),
                        getString(R.string.backup_downgrade_desc),
                        getString(R.string.backup_restore), getString(R.string.h_004),
                        () -> {
                            try {
                                startActivity(new android.content.Intent(self, BackupActivity.class));
                            } catch (Throwable diagErr) {
                                Diag.w("MainActivity", diagErr);
                            }
                        }, null);
            }
            AppPrefs.setLastVersionCode(this, cur);
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    private void highlightTab(android.widget.LinearLayout nav, int tab) {
        if (nav == null) return;
        TextView[] texts = new TextView[]{
                (TextView) findViewById(R.id.nav_balance_text),
                (TextView) findViewById(R.id.nav_trend_text),
                (TextView) findViewById(R.id.nav_settings_text)
        };
        android.widget.ImageView[] icons = new android.widget.ImageView[]{
                (android.widget.ImageView) findViewById(R.id.nav_balance_icon),
                (android.widget.ImageView) findViewById(R.id.nav_trend_icon),
                (android.widget.ImageView) findViewById(R.id.nav_settings_icon)
        };
        boolean legacy = AppPrefs.isLegacyUi(this);
        if (texts[2] != null) {
            texts[2].setText(legacy ? getString(R.string.nav_tab_settings) : getString(R.string.mine_title));
        }
        if (icons[2] != null) {
            icons[2].setImageResource(legacy ? R.drawable.ic_settings : R.drawable.ic_person);
        }
        int accent = ThemeUtils.navActive(this);
        int secondary = ThemeUtils.navInactive(this);
        for (int i = 0; i < texts.length; i++) {
            boolean active = i == tab;
            if (texts[i] != null) {
                texts[i].setTextColor(active ? accent : secondary);
                texts[i].setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            }
            if (icons[i] != null) {
                icons[i].setColorFilter(active ? accent : secondary);
            }
        }
    }

    private void applyBottomNavTheme() {
        View nav = findViewById(R.id.bottom_nav);
        if (nav != null) {
            nav.setBackgroundColor(ThemeUtils.sectionBg(this));
        }
    }

    private int currentTab = 0;
    private static final String STATE_SETTINGS_ROUTE = "settings_route";
    /** 已解码的自定义背景：只在路径变化或首次进入时解码一次，避免每次 onResume 都在主线程重解码。 */
    private String bgPathCache;
    private android.graphics.drawable.Drawable bgDrawableCache;
    private boolean bgDecoding;
    /** 密码锁是否已通过；未通过时任何跳转都必须先回锁屏。 */
    private static boolean sessionUnlocked = false;
    private boolean unlocked = true;

    public void showSettingsFragment() {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        switchTab(2);
    }

    public void showSettingsHome() {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        SettingsHomeFragment frag = new SettingsHomeFragment();
        getFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.animator.slide_in_right, R.animator.slide_out_left)
                .replace(R.id.container, frag)
                .addToBackStack(null)
                .commitAllowingStateLoss();
    }

    public void showSettingsGroup(String group) {
        showSettingsGroup(group, null);
    }

    /** 打开分类并滚动到指定功能行（设置搜索使用）。 */
    public void showSettingsGroup(String group, String row) {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        SettingsFragment frag = row == null
                ? SettingsFragment.newInstance(group)
                : SettingsFragment.newInstance(group, row);
        getFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.animator.slide_in_right, R.animator.slide_out_left)
                .replace(R.id.container, frag)
                .addToBackStack(null)
                .commitAllowingStateLoss();
    }

    public void showDevelopersFragment() {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        DevelopersFragment frag = new DevelopersFragment();
        getFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.animator.slide_in_right, R.animator.slide_out_left)
                .replace(R.id.container, frag)
                .addToBackStack(null)
                .commitAllowingStateLoss();
    }

    public void showDependenciesFragment() {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        DependenciesFragment frag = new DependenciesFragment();
        getFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.animator.slide_in_right, R.animator.slide_out_left)
                .replace(R.id.container, frag)
                .addToBackStack(null)
                .commitAllowingStateLoss();
    }

    /** 贡献者页面（v1.5：骨架屏，数据后续接入）。 */
    public void showContributorsFragment() {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        ContributorsFragment frag = new ContributorsFragment();
        NavAnim.enter(getFragmentManager()
                .beginTransaction()
                .replace(R.id.container, frag)
                .addToBackStack(null))
                .commitAllowingStateLoss();
    }

    /** 捐赠页面（v1.5：二维码占位，不接真实数据）。 */
    public void showDonateFragment() {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        DonateFragment frag = new DonateFragment();
        NavAnim.enter(getFragmentManager()
                .beginTransaction()
                .replace(R.id.container, frag)
                .addToBackStack(null))
                .commitAllowingStateLoss();
    }

    /** 实验性功能页面（v1.5：MD3 开关，开启前有风险协议）。 */
    public void showExperimentalFragment() {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        ExperimentalFragment frag = new ExperimentalFragment();
        NavAnim.enter(getFragmentManager()
                .beginTransaction()
                .replace(R.id.container, frag)
                .addToBackStack(null))
                .commitAllowingStateLoss();
    }

    public void showShareFragment() {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        ShareFragment frag = new ShareFragment();
        getFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.animator.slide_in_right, R.animator.slide_out_left)
                .replace(R.id.container, frag)
                .addToBackStack(null)
                .commitAllowingStateLoss();
    }

    public void showHistoryFragment() {
        switchTab(1);
    }

    public void showAboutFragment() {

        if (!unlocked) {
            showLockFragment();
            return;
        }
        AboutFragment frag = new AboutFragment();
        getFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.animator.slide_in_right, R.animator.slide_out_left)
                .replace(R.id.container, frag)
                .addToBackStack(null)
                .commitAllowingStateLoss();
    }

    public void showDebugFragment() {
        DebugFragment frag = new DebugFragment();
        getFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.animator.slide_in_right, R.animator.slide_out_left)
                .replace(R.id.container, frag)
                .addToBackStack(null)
                .commitAllowingStateLoss();
    }

    /** 快捷切换服务商：若该服务商已保存 Key 则直接切换，否则回登录页。 */
    public void switchProviderQuick(int newProviderId) {
        String savedKey = CryptoManager.read(this, getProviderKeyName(newProviderId));
        if (savedKey != null && !savedKey.isEmpty()) {
            currentApiKey = savedKey;
            currentProviderId = newProviderId;
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit().putInt(KEY_PROVIDER, newProviderId).apply();
            showBalanceFragment(savedKey, newProviderId, true);
        } else {
            currentProviderId = newProviderId;
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit().putInt(KEY_PROVIDER, newProviderId).apply();
            showLoginFragment(true);
        }
    }

    /** 应用隐私标志：禁止截屏 / 隐藏最近任务。 */
    public void applyPrivacyFlags() {
        if (AppPrefs.noScreenshot(this) || PrivacyPrefs.isLockEnabled(this)) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    /** 开启/关闭定时刷新（每小时后台查询余额）。 */
    public void scheduleAutoRefresh(boolean enable) {
        android.app.AlarmManager am = (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
        Intent i = new Intent(this, AutoRefreshReceiver.class);
        android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(this, 0, i,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
        if (enable) {
            int sec = AppPrefs.getEffectiveRefreshIntervalSec(this);
            long interval = sec * 1000L;
            long first = System.currentTimeMillis() + 60 * 1000L; // 1 分钟后首次
            am.setInexactRepeating(android.app.AlarmManager.RTC_WAKEUP, first, interval, pi);
        } else {
            am.cancel(pi);
        }
    }

    public void showStickyNotify() {
        java.util.List<BalanceHistoryStore.HistoryItem> items =
                BalanceHistoryStore.getAll(this);
        BalanceHistoryStore.HistoryItem last = null;
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).providerId == currentProviderId) {
                last = items.get(i);
                break;
            }
        }
        if (last == null && !items.isEmpty()) last = items.get(items.size() - 1);
        if (last != null) {
            String symbol = "CNY".equals(last.currency) ? "¥" : "$";
            Notifier.showSticky(this, ProviderConfig.get(this, last.providerId).name,
                    MoneyFmt.withSymbol(symbol, last.total));
        } else {
            Notifier.showSticky(this, "APIBalance", getString(R.string.j_139));
        }
    }

    /** 状态栏/导航栏跟着当前主题走。 */
    public void applyThemeBars() {
        ThemeUtils.applySystemBars(this);
    }

    /** 主题变化但没有重建 Activity 时，就地刷新可见界面。 */
    private void applyThemeToVisibleUi() {
        View container = findViewById(R.id.container);
        if (container == null) return;
        ThemeUtils.apply(container);
        // 背景图最后应用，并清掉 ThemeUtils 缓存的旧背景。
        applyCustomBg();
        applyBottomNavTheme();
        applyThemeBars();
        // 悬浮球是常驻服务，切主题时也要跟着换色，不能等下次重启。
        if (AppPrefs.isFloatWin(this)) {
            try {
                startService(new android.content.Intent(this, FloatingWindowService.class)
                        .setAction("theme"));
            } catch (Throwable diagErr) {
                Diag.w("MainActivity", diagErr);
            }
        }
    }

    /** 应用自定义背景图（无则恢复主题背景）。供选图后即时刷新、onResume 复刷调用。 */
    public void applyCustomBg() {
        View root = findViewById(R.id.container);
        if (root == null) return;
        String bgPath = AppPrefs.getBgPath(this);
        // 背景换了，ThemeUtils 缓存的原背景也要失效，否则下一轮刷色会把旧图/旧色放回来。
        root.setTag(R.id.tag_theme_orig_bg, null);
        if (bgPath == null) {
            bgPathCache = null;
            bgDrawableCache = null;
            root.setBackgroundColor(ThemeManager.spec(this).bg);
            return;
        }
        // 同一张图已经解过：直接挂回去。1.5.7 每次 onResume 都重新解码，大图会明显卡顿甚至 ANR。
        if (bgPath.equals(bgPathCache) && bgDrawableCache != null) {
            root.setBackground(bgDrawableCache);
            return;
        }
        // 首帧还没有缓存时同步解一次，保证开屏就有背景图（与升级前的观感一致）。
        if (bgPathCache == null) {
            android.graphics.drawable.Drawable first = decodeBg(bgPath);
            if (first != null) {
                bgPathCache = bgPath;
                bgDrawableCache = first;
                root.setBackground(first);
                return;
            }
        }
        // 换图/首次解码失败：先给主题底色，真正的解码放 IO 线程，回来再换。
        root.setBackgroundColor(ThemeManager.spec(this).bg);
        if (bgDecoding) return;
        bgDecoding = true;
        final String target = bgPath;
        AppExecutors.io().execute(() -> {
            final android.graphics.drawable.Drawable decoded = decodeBg(target);
            runOnUiThread(() -> {
                bgDecoding = false;
                if (!target.equals(AppPrefs.getBgPath(MainActivity.this))) return;
                bgPathCache = target;
                bgDrawableCache = decoded;
                View container = findViewById(R.id.container);
                if (container != null && decoded != null) container.setBackground(decoded);
            });
        });
    }

    /** 解码背景图；只在 IO 线程调用，失败返回 null。 */
    private android.graphics.drawable.Drawable decodeBg(String stored) {
        try {
            android.net.Uri bgUri = android.net.Uri.parse(stored);
            java.io.InputStream is;
            if ("file".equals(bgUri.getScheme())) {
                is = new java.io.FileInputStream(bgUri.getPath());
            } else {
                is = getContentResolver().openInputStream(bgUri);
            }
            if (is == null) return null;
            try {
                return android.graphics.drawable.Drawable.createFromStream(is, null);
            } finally {
                is.close();
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    /** 长按桌面图标「卸载软件」：萌一点，但绝不阻止用户卸载。 */
    public void showUninstallPrompt() {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) {
            int rid = getResources().getIdentifier("uninstall_" + i, "string", getPackageName());
            if (rid != 0) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(getString(rid));
            }
        }
        UiDialog.showConfirm(this, getString(R.string.uninstall_title), sb.toString(),
                getString(R.string.uninstall_go), getString(R.string.uninstall_keep),
                this::doUninstall, null);
    }

    private void doUninstall() {
        try {
            startActivity(new Intent(Intent.ACTION_DELETE,
                    android.net.Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            Diag.w("MainActivity.doUninstall", t);
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("package:" + getPackageName())));
            } catch (Throwable diagErr) {
                // 两条路都走不通时不能再无声：用户点“卸载”后什么都没发生是最糟的体验。
                Diag.w("MainActivity.doUninstall.view", diagErr);
                android.widget.Toast.makeText(this, getString(R.string.uninstall_failed),
                        android.widget.Toast.LENGTH_LONG).show();
            }
        }
    }

    private void maybeNightGreeting() {
        try {
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            if (hour >= 5 && hour < 23) return;
            String today = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                    .format(new java.util.Date());
            SharedPreferences p = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            if (today.equals(p.getString("night_greet_day", ""))) return;
            p.edit().putString("night_greet_day", today).apply();
            int idx = (int) (System.currentTimeMillis() % 15) + 1;
            int rid = getResources().getIdentifier("night_" + idx, "string", getPackageName());
            String text = rid == 0 ? getString(R.string.night_title) : getString(rid);
            UiDialog.showConfirm(this, getString(R.string.night_title), text,
                    getString(R.string.h_004), null, null, null);
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /** 恢复初始状态：清空本应用的全部数据后重启到首屏。 */
    public void wipeAndRestart() {
        try {
            // 1) 私有目录整包
            java.io.File dataDir = getFilesDir().getParentFile();
            String[] subs = {"shared_prefs", "databases", "files", "cache", "no_backup", "app_webview", "code_cache"};
            for (String name : subs) {
                deleteRecursive(new java.io.File(dataDir, name));
            }
            // 2) 数据库文件本身（有的还挂在 -journal/-wal 上）
            try {
                String[] dbs = databaseList();
                if (dbs != null) {
                    for (String db : dbs) deleteDatabase(db);
                }
            } catch (Throwable diagErr) {
                Diag.w("MainActivity", diagErr);
            }
            // 3) 外部私有目录
            try {
                deleteRecursive(getExternalFilesDir(null));
                deleteRecursive(getExternalCacheDir());
            } catch (Throwable diagErr) {
                Diag.w("MainActivity", diagErr);
            }
            // 4) 其它可能落盘的位置
            for (String name : new String[]{"onboarding_tmp", "secure_prefs", "privacy", "app_prefs",
                    "theme", "settings", "accounts", "balance_prefs", "env",
                    "debug_prefs", "android_theme", "balance_history", "crash_prefs",
                    "ds_onb_tmp", "ds_secure_prefs", "ds_privacy", "ds_app_prefs",
                    "ds_theme", "rxh_env_baseline", "balance_history", "ds_history"}) {
                try {
                    getSharedPreferences(name, MODE_PRIVATE).edit().clear().commit();
                } catch (Throwable diagErr) {
                    Diag.w("MainActivity", diagErr);
                }
                try {
                    deleteDatabase(name + ".db");
                } catch (Throwable diagErr) {
                    Diag.w("MainActivity", diagErr);
                }
            }
            // 5) 快捷方式
            try {
                android.content.pm.ShortcutManager sm = getSystemService(android.content.pm.ShortcutManager.class);
                if (sm != null) sm.removeAllDynamicShortcuts();
            } catch (Throwable diagErr) {
                Diag.w("MainActivity", diagErr);
            }
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
        try {
            Intent it = new Intent(this, MainActivity.class);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(it);
            finish();
            android.os.Process.killProcess(android.os.Process.myPid());
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    private void deleteRecursive(java.io.File f) {
        try {
            if (f == null || !f.exists()) return;
            if (f.isDirectory()) {
                java.io.File[] kids = f.listFiles();
                if (kids != null) {
                    for (java.io.File k : kids) deleteRecursive(k);
                }
            }
            f.delete();
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    public boolean isDebugEnabled() {
        return getSharedPreferences(PREFS_DEBUG, MODE_PRIVATE).getBoolean(KEY_DEBUG, false);
    }

    /** 关闭调试模式（调试页的「关闭调试」按钮调用）。 */
    public void setDebugEnabled(boolean enabled) {
        getSharedPreferences(PREFS_DEBUG, MODE_PRIVATE).edit().putBoolean(KEY_DEBUG, enabled).apply();
    }

    /** 登录/选择服务商成功后调用：加密保存 Key，记录服务商。 */
    public void onLoginSuccess(String apiKey, int providerId, boolean autoLogin) {
        currentApiKey = apiKey;
        currentProviderId = providerId;
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(KEY_AUTO_LOGIN, autoLogin);
        editor.putInt(KEY_PROVIDER, providerId);
        if (autoLogin) {
            // 存不进去必须当场说：否则下次启动读不到 Key，只会表现成“没配置”。
            if (!CryptoManager.save(this, getProviderKeyName(providerId), apiKey)) {
                android.widget.Toast.makeText(this, getString(R.string.key_save_failed),
                        android.widget.Toast.LENGTH_LONG).show();
            }
        } else {
            CryptoManager.remove(this, getProviderKeyName(providerId));
        }
        editor.apply();
        updateBottomNavVisibility();
        showBalanceFragment(apiKey, providerId, true);
    }

    public void onChangeKey() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit().remove(KEY_AUTO_LOGIN).apply();
        CryptoManager.remove(this, getProviderKeyName(currentProviderId));
        currentApiKey = null;
        // 退出登录：停止悬浮球、隐藏底部导航
        try {
            stopService(new Intent(this, FloatingWindowService.class));
            AppPrefs.setFloatWin(this, false);
        } catch (Exception diagErr) {
            Diag.w("MainActivity", diagErr);
        }
        updateBottomNavVisibility();
        showLoginFragment(true);
    }

    /** 设置主题模式：0=跟随系统 1=浅色 2=深色，设置后重建生效。 */
    public void setThemeMode(int mode) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putInt(KEY_THEME, mode).apply();
        recreate();
    }

    public int getThemeMode() {
        return getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getInt(KEY_THEME, 0);
    }

    public String getCurrentApiKey() {
        return currentApiKey;
    }

    public int getCurrentProviderId() {
        return currentProviderId;
    }

    /** SharedPreferences 里按服务商区分 Key 的存储名。 */
    public static String providerKeyName(int providerId) {
        return "provider_" + providerId + "_" + KEY_API_KEY;
    }

    public String getProviderKeyName(int providerId) {
        return providerKeyName(providerId);
    }

    /** 清除某服务商已保存的 Key（用于切换时避免残留）。 */
    public void clearProviderKey(int providerId) {
        CryptoManager.remove(this, getProviderKeyName(providerId));
    }

    public void animateCardEntrance(View view, int delay) {
        view.setAlpha(0f);
        view.setTranslationY(80f);
        view.setScaleX(0.9f);
        view.setScaleY(0.9f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(500)
                .setStartDelay(delay)
                .setInterpolator(android.view.animation.AnimationUtils.loadInterpolator(this, R.interpolator.anticipate_overshoot))
                .start();
    }

    public void animateNumberCount(TextView tv, double from, double to, String prefix, String suffix) {
        // 动画过程用 float（视觉平滑），结束帧写回 double 精确值，避免大余额精度失真
        ValueAnimator anim = ValueAnimator.ofFloat((float) from, (float) to);
        anim.setDuration(1000);
        anim.setInterpolator(android.view.animation.AnimationUtils.loadInterpolator(this, R.interpolator.fast_out_slow_in));
        anim.addUpdateListener(animation -> {
            float val = (float) animation.getAnimatedValue();
            tv.setText(String.format(java.util.Locale.US, "%s%.2f%s", prefix, val, suffix));
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                tv.setText(String.format(java.util.Locale.US, "%s%.2f%s", prefix, to, suffix));
            }
        });
        anim.start();
    }

    /**
     * 按服务商请求余额并解析为统一模型。
     * 网络细节统一走 {@link NetworkClient}（代理/超时/重试/TLS 恒校验）。
     * 成功回调 {@link OnBalanceFetchListener#onSuccess(int, ProviderConfig.BalanceResult)}。
     */
    /** 每次查询递增；回调前比对，避免快速切服务商时旧结果覆盖新页面。 */
    private final java.util.concurrent.atomic.AtomicInteger fetchSeq =
            new java.util.concurrent.atomic.AtomicInteger();

    public void fetchBalance(final String apiKey, final int providerId, final OnBalanceFetchListener listener) {
        final int seq = fetchSeq.incrementAndGet();
        AppExecutors.io().execute(() -> {
            try {
                ProviderConfig.BalanceResult result = NetworkClient.fetch(MainActivity.this, providerId, apiKey);
                mainHandler.post(() -> {
                    if (seq != fetchSeq.get()) return;
                    listener.onSuccess(providerId, result);
                });
            } catch (Exception e) {
                final String friendly = ErrorText.message(MainActivity.this, providerId, e);
                if (e instanceof NetworkClient.HttpException
                        && ((NetworkClient.HttpException) e).code == 401) {
                    final ProviderConfig.Provider provider = ProviderConfig.get(MainActivity.this, providerId);
                    mainHandler.post(() -> {
                        if (seq != fetchSeq.get()) return;
                        listener.onError(friendly);
                        Notifier.notifyBalance(MainActivity.this, getString(R.string.j_140),
                                provider.name + getString(R.string.j_141));
                    });
                } else if (e instanceof NetworkClient.ParseException) {
                    final ProviderConfig.Provider provider = ProviderConfig.get(MainActivity.this, providerId);
                    mainHandler.post(() -> {
                        if (seq != fetchSeq.get()) return;
                        listener.onError(friendly);
                        Notifier.notifyBalance(MainActivity.this, getString(R.string.j_142),
                                provider.name + getString(R.string.j_143));
                    });
                } else {
                    if (AppPrefs.isReqLog(MainActivity.this)) {
                        android.util.Log.d("APIBalance", "request failed: " + e.getClass().getSimpleName());
                    }
                    mainHandler.post(() -> {
                        if (seq != fetchSeq.get()) return;
                        listener.onError(friendly);
                    });
                }
            }
        });
    }

    public interface OnBalanceFetchListener {
        void onSuccess(int providerId, ProviderConfig.BalanceResult result);
        void onError(String errorMessage);
    }

    private void handleOpenGroup() {
        try {
            String g = getIntent() == null ? null : getIntent().getStringExtra("open_group");
            if (g != null && !g.isEmpty()) {
                getIntent().removeExtra("open_group");
                if ("home".equals(g)) showSettingsHome();
                else if ("donate".equals(g)) showDonateFragment();
                else showSettingsGroup(g);
            }
        } catch (Throwable diagErr) {
            Diag.w("MainActivity", diagErr);
        }
    }

    /** 主题相关设置签名：任何一项变化都重建，避免“切了主题只有部分页面变色”。 */
    private String themeSignature() {
        return getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getInt(KEY_THEME, 0) + "|"
                + ThemeManager.themeId(this) + "|"
                + ThemePrefs.getColorIndex(this) + "|"
                + AppPrefs.isExperimentalMd3(this) + "|"
                + AppPrefs.getCustomQuip(this) + "|"
                + fileStamp("custom_app_icon.png") + "|"
                + fileStamp("custom_bg.png") + "|"
                + (getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK);
    }

    /** 自定义图标/背景文件的指纹，换图后能让主界面感知并重建。 */
    private String fileStamp(String name) {
        java.io.File f = new java.io.File(getFilesDir(), name);
        return f.exists() ? f.length() + "-" + f.lastModified() : "0";
    }

    @Override
    public void onBackPressed() {
        android.app.FragmentManager fm = getFragmentManager();
        // 锁屏页绝不响应返回退出，否则未解锁也能把 App 关掉/重开绕过锁屏。
        android.app.Fragment current = fm.findFragmentById(R.id.container);
        if (current instanceof LockFragment) return;
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack();
            return;
        }
        if (currentTab != 0) {
            switchTab(0);
            return;
        }
        // 首页再滑一次才退出，避免侧滑手势误触直接回到桌面。
        if (!AppPrefs.isBackGuard(this)) {
            super.onBackPressed();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackAt < 2000L) {
            lastBackAt = 0;
            super.onBackPressed();
            return;
        }
        lastBackAt = now;
        android.widget.Toast.makeText(this, getString(R.string.back_guard_hint),
                android.widget.Toast.LENGTH_SHORT).show();
    }
}
