package asia.rxh.apibalance;

import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.BalanceHistoryStore;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.debug.DebugFixtures;
import asia.rxh.apibalance.model.CustomProviderStore;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.ThemeCatalog;
import asia.rxh.apibalance.ui.AboutFragment;
import asia.rxh.apibalance.ui.CostBarsView;
import asia.rxh.apibalance.ui.CustomProviderActivity;
import asia.rxh.apibalance.ui.DevPanelActivity;
import asia.rxh.apibalance.ui.DevelopersFragment;
import asia.rxh.apibalance.ui.MainActivity;
import asia.rxh.apibalance.ui.MineFragment;
import asia.rxh.apibalance.ui.OnboardingActivity;
import asia.rxh.apibalance.ui.ProviderCenterActivity;
import asia.rxh.apibalance.ui.SecurityCenterActivity;
import asia.rxh.apibalance.ui.SettingsFragment;
import asia.rxh.apibalance.ui.SettingsHomeFragment;
import asia.rxh.apibalance.ui.ThemeCenterActivity;
import asia.rxh.apibalance.ui.UiDialog;
import asia.rxh.apibalance.ui.view.TrendBarChartView;
import asia.rxh.apibalance.ui.view.TrendChartView;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.DevGate;
import asia.rxh.apibalance.util.MoneyFmt;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Arrays;

/**
 * 仅存在于 debug APK 的截图探针：用真实布局渲染余额、趋势和主题中心，
 * 由 CI 在 Android 12 模拟器上截图，供 README / 文档站使用。
 *
 * 截图使用本地构造的演示数据，不读取、不显示任何真实 API Key。
 */
@SuppressLint("SetTextI18n")
public class ScreenshotActivity extends Activity {

    public static final String EXTRA_SCREEN = "screen";
    private static final String SCREEN_BALANCE = "balance";
    private static final String SCREEN_TREND = "trend";
    private static final String SCREEN_THEME = "theme";
    private static final String SCREEN_MINE = "mine";
    private static final String SCREEN_SETTINGS = "settings";
    private static final String SCREEN_SETTINGS_DETAIL = "settings_detail";
    private static final String SCREEN_ONBOARDING = "onboarding";
    private static final String SCREEN_TIME_DIALOG = "time_dialog";
    private static final String SCREEN_SHARE_PALETTE = "share_palette";
    private static final String SCREEN_PROXY = "proxy";
    private static final String SCREEN_SECURITY = "security";
    private static final String SCREEN_DEV = "dev";
    private static final String SCREEN_PROVIDER = "provider";
    private static final String SCREEN_CUSTOM = "custom";
    private static final String SCREEN_ABOUT = "about";
    private static final String SCREEN_DEVELOPERS = "developers";
    private static final String EXTRA_THEME_ID = "theme_id";
    private static final String EXTRA_COLOR_INDEX = "color_index";
    private static final String EXTRA_CUSTOM_MODE = "custom_mode";

    @Override
    protected void attachBaseContext(Context base) {
        // 截图固定用中文，避免模拟器默认 en-US 出现半中半英的界面。
        AppPrefs.setLanguage(base, 1);
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String screen = getIntent() == null
                ? SCREEN_BALANCE : getIntent().getStringExtra(EXTRA_SCREEN);

        if (SCREEN_THEME.equals(screen)) {
            seedTheme();
            startActivity(new Intent(this, ThemeCenterActivity.class));
            finish();
            return;
        }
        if (SCREEN_ONBOARDING.equals(screen)) {
            seedTheme();
            AppPrefs.setOnboardingDone(this, false);
            AppPrefs.acceptLegal(this);
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }
        if (SCREEN_SETTINGS_DETAIL.equals(screen)) {
            // SettingsFragment 需要真正的 MainActivity 宿主（内部会强转），不能塞进截图 Activity。
            seedTheme();
            AppPrefs.setOnboardingDone(this, true);
            AppPrefs.acceptLegal(this);
            // 文档要拍的是新版设置，别落到旧版首页
            AppPrefs.setLegacyUi(this, false);
            // 截图时跳过“版本更新”和“开源声明”弹窗，避免遮住设置详情。
            getSharedPreferences("balance_prefs", MODE_PRIVATE).edit()
                    .putBoolean("oss_notice_shown", true).apply();
            getSharedPreferences("update_notice", MODE_PRIVATE).edit()
                    .putString("shown_version", BuildConfig.VERSION_NAME).apply();
            // 模拟器时钟常在半夜，跳过“夜深了”问候弹窗，否则会盖住设置详情。
            getSharedPreferences("balance_prefs", MODE_PRIVATE).edit()
                    .putString("night_greet_day", new java.text.SimpleDateFormat("yyyyMMdd",
                            java.util.Locale.US).format(new java.util.Date())).apply();
            String group = getIntent() == null ? null : getIntent().getStringExtra("open_group");
            if (group == null || group.isEmpty()) group = "appearance";
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra("open_group", group);
            startActivity(intent);
            finish();
            return;
        }
        if (SCREEN_PROVIDER.equals(screen) || SCREEN_CUSTOM.equals(screen)) {
            seedTheme();
            seedProviderDemo();
            if (getIntent() != null && getIntent().hasExtra("kimi_region")) {
                AppPrefs.setKimiRegion(this, getIntent().getIntExtra("kimi_region", 0));
            }
            if (SCREEN_PROVIDER.equals(screen)) {
                Intent intent = new Intent(this, ProviderCenterActivity.class);
                // 带 kimi_region 时把当前服务商设成 Kimi，否则区域组件按设计不会出现，截不到。
                int current = getIntent() != null && getIntent().hasExtra("kimi_region")
                        ? ProviderConfig.PROVIDER_KIMI : ProviderConfig.PROVIDER_DEEPSEEK;
                intent.putExtra(ProviderCenterActivity.EXTRA_CURRENT, current);
                startActivity(intent);
            } else {
                startActivity(new Intent(this, CustomProviderActivity.class));
            }
            finish();
            return;
        }
        if (!SCREEN_THEME.equals(screen) && getIntent() != null
                && (getIntent().hasExtra(EXTRA_THEME_ID)
                || getIntent().hasExtra(EXTRA_COLOR_INDEX)
                || getIntent().hasExtra("night_mode"))) {
            seedTheme();
        }
        if (SCREEN_SECURITY.equals(screen)) {
            seedTheme();
            startActivity(new Intent(this, SecurityCenterActivity.class));
            finish();
            return;
        }
        if (SCREEN_DEV.equals(screen)) {
            DevGate.tryEnable(this, getIntent());
            if (DevGate.isEnabled(this)) {
                startActivity(new Intent(this, DevPanelActivity.class));
            }
            finish();
            return;
        }

        setContentView(R.layout.activity_main);
        if (SCREEN_TREND.equals(screen)) {
            showTrend();
        } else if (SCREEN_MINE.equals(screen)) {
            showMine();
        } else if (SCREEN_SETTINGS.equals(screen)) {
            showSettings();
        } else if (SCREEN_ABOUT.equals(screen)) {
            showAbout();
        } else if (SCREEN_DEVELOPERS.equals(screen)) {
            showDevelopers();
        } else if (SCREEN_TIME_DIALOG.equals(screen)) {
            showBalance();
            showTimeDialog();
        } else if (SCREEN_SHARE_PALETTE.equals(screen)) {
            showBalance();
            showSharePalette();
        } else if (SCREEN_PROXY.equals(screen)) {
            showBalance();
            showProxyEditor();
        } else {
            showBalance();
        }
        ThemeUtils.apply(findViewById(android.R.id.content));
        styleWindow();
        if (SCREEN_MINE.equals(screen)) {
            // 主题应用或 Fragment 恢复可能重设占位图，布局完成后再补一次
            findViewById(android.R.id.content).post(this::fillDemoAvatar);
        }
    }

    /** 设置首页：带上 dev_key 启动时，右上角会多出隐藏的 Dev 入口。 */
    private void showSettings() {
        DevGate.tryEnable(this, getIntent());
        getFragmentManager().beginTransaction()
                .replace(R.id.container, new SettingsHomeFragment())
                .commitNow();
        highlight(2);
    }

    /**
     * 关于页：核对 GitHub 标志只走官方黑白，不跟着主题强调色变。
     *
     * 带 taps 参数时顺手在版本号上点若干次，用来验证"连点开启调试入口"这条链路，
     * 不依赖屏幕坐标，模拟器上更稳。
     */
    private void showAbout() {
        AboutFragment about = new AboutFragment();
        getFragmentManager().beginTransaction()
                .replace(R.id.container, about)
                .commitNow();
        int taps = getIntent() == null ? 0 : getIntent().getIntExtra("taps", 0);
        if (taps <= 0) return;
        // Fragment 内部的控件要从它自己的根视图找，Activity 那层不保证能命中。
        View root = about.getView();
        View version = root == null ? null : root.findViewById(R.id.tv_version);
        if (version == null) {
            asia.rxh.apibalance.util.Diag.w("ScreenshotActivity", "找不到版本号视图，连点跳过");
            return;
        }
        // 等这一帧真正附着后再点；callOnClick 直接走监听器，不依赖 clickable 状态。
        version.post(() -> {
            for (int i = 0; i < taps; i++) version.callOnClick();
        });
    }

    /** 开发者页：同一处 GitHub 标志在联系行里的表现。 */
    private void showDevelopers() {
        getFragmentManager().beginTransaction()
                .replace(R.id.container, new DevelopersFragment())
                .commitNow();
    }

    /** 24 小时选择器：选中 20:00，验证四列网格和自动滚动。 */
    private void showTimeDialog() {
        String[] hours = new String[24];
        for (int i = 0; i < 24; i++) hours[i] = i + ":00";
        UiDialog.showPickerWithDesc(this, getString(R.string.auto_dark_start),
                getString(R.string.auto_dark_desc), hours, 20, null);
    }

    /** 分享卡片配色：验证两列色块选择器。 */
    private void showSharePalette() {
        String[] items = {
                getString(R.string.share_style_default),
                getString(R.string.share_style_pink),
                getString(R.string.share_style_minimal),
                getString(R.string.share_style_theme),
                getString(R.string.share_style_orange),
                getString(R.string.share_style_green),
                getString(R.string.share_style_purple),
                getString(R.string.share_style_mono)};
        int[] swatches = {
                0xFF101828, 0xFFD81B60, 0xFFE5E7EB, ThemeUtils.accent(this),
                0xFFEA580C, 0xFF10B981, 0xFF8B5CF6, 0xFF374151};
        UiDialog.showPalettePicker(this, getString(R.string.share_style_title), null,
                items, swatches, 3, null);
    }

    /** 代理设置：验证 HTTP / HTTPS / SOCKS5 三类型与主机端口同行。 */
    private void showProxyEditor() {
        UiDialog.showProxyEditor(this, getString(R.string.j_039),
                getString(R.string.j_040), "127.0.0.1", 7890,
                "demo", "demo-pass", 2, null);
    }

    /** 个人主页用真实 MineFragment 渲染，只把昵称和头像换成演示用的。 */
    private void showMine() {
        AppPrefs.setNickname(this, "示例账户");
        View fish = findViewById(R.id.fish_slot);
        if (fish != null) fish.setVisibility(View.GONE);
        getFragmentManager().beginTransaction()
                .replace(R.id.container, new MineFragment())
                .commitNow();
        fillDemoAvatar();
        highlight(2);
    }

    private void fillDemoAvatar() {
        View fish = findViewById(R.id.fish_slot);
        if (fish != null) fish.setVisibility(View.GONE);
        ImageView avatar = findViewById(R.id.iv_mine_avatar);
        if (avatar == null) return;
        int size = dp(50);
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(
                size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bm);
        android.graphics.Paint paint = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setColor(ThemeUtils.accent(this));
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        paint.setColor(android.graphics.Color.WHITE);
        paint.setTextSize(size * 0.44f);
        paint.setTextAlign(android.graphics.Paint.Align.CENTER);
        android.graphics.Paint.FontMetrics fm = paint.getFontMetrics();
        canvas.drawText("示", size / 2f, size / 2f - (fm.ascent + fm.descent) / 2f, paint);
        avatar.setImageBitmap(bm);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
    }

    private void showBalance() {
        FrameLayout container = findViewById(R.id.container);
        View content = getLayoutInflater().inflate(R.layout.fragment_balance, container, false);
        container.addView(content);

        TextView provider = content.findViewById(R.id.tv_provider_title);
        TextView total = content.findViewById(R.id.tv_total_balance);
        TextView symbol = content.findViewById(R.id.tv_currency_symbol);
        TextView currency = content.findViewById(R.id.tv_currency);
        TextView granted = content.findViewById(R.id.tv_granted_balance);
        TextView topped = content.findViewById(R.id.tv_topped_up_balance);
        TextView peakName = content.findViewById(R.id.tv_peak_name);
        TextView peakQuip = content.findViewById(R.id.tv_peak_quip);
        TextView peakBadge = content.findViewById(R.id.tv_peak_badge);

        // 成本型服务商（OpenAI / Anthropic）只显示累计成本，赠金、充值、峰谷三张卡全部隐藏，
        // 这里按 BalanceFragment 的真实渲染规则摆位，不额外加工。
        String variant = getIntent() == null ? null : getIntent().getStringExtra("balance_variant");
        boolean costMode = "openai".equals(variant) || "anthropic".equals(variant);
        int fixturePid = fixtureProviderId(variant);
        if (fixturePid >= 0) {
            // 新增余额服务商走真实解析：夹具 JSON → Provider.parse() → 卡片，验证字段与标签，
            // 不是摆一套静态数字。
            ProviderConfig.Provider fp = ProviderConfig.get(this, fixturePid);
            ProviderConfig.BalanceResult r;
            try {
                r = fp.parse(this, DebugFixtures.jsonFor(fixturePid));
            } catch (Exception e) {
                // 解析失败就把错误原文摆在卡片上，截图里能直接看出来是哪一步没对上。
                r = null;
                total.setText(getString(R.string.err_provider_response));
                provider.setText(fp.name + " · " + String.valueOf(e.getMessage()));
            }
            if (r == null) {
                hideById(content, R.id.card_peak);
            } else {
                provider.setText(fp.name + " · " + fp.modeLabel);
                total.setText(MoneyFmt.format(r.totalBalance));
                symbol.setText(r.currency != null && r.currency.contains("CNY") ? "¥" : "$");
                granted.setText(MoneyFmt.format(r.grantedBalance));
                topped.setText(MoneyFmt.format(r.toppedUpBalance));
                TextView grantedLabel = content.findViewById(R.id.tv_granted_label);
                TextView toppedLabel = content.findViewById(R.id.tv_topped_label);
                if (grantedLabel != null) {
                    grantedLabel.setText(r.grantedLabel == null
                            ? getString(R.string.str_018) : r.grantedLabel);
                }
                if (toppedLabel != null) {
                    toppedLabel.setText(r.toppedLabel == null
                            ? getString(R.string.str_019) : r.toppedLabel);
                }
                currency.setText(r.currency + (r.footer == null || r.footer.isEmpty()
                        ? "" : " · " + r.footer));
                hideById(content, R.id.card_peak);
                // 与 BalanceFragment 一致：只报一个数的服务商不摆两张 0.00 卡。
                if (r.grantedBalance == 0 && r.toppedUpBalance == 0) {
                    hideById(content, R.id.card_granted, R.id.card_topped);
                }
            }
        } else if ("openai".equals(variant)) {
            provider.setText("OpenAI · " + getString(R.string.mode_cost_30d));
            total.setText("42.87");
            symbol.setText("$");
            currency.setText(getString(R.string.cost_window_30d) + " · USD");
            hideById(content, R.id.card_details, R.id.card_granted, R.id.card_topped, R.id.card_peak);
            bindCostBlock(content, MOCK_OPENAI_DAILY);
        } else if ("anthropic".equals(variant)) {
            provider.setText("Anthropic · " + getString(R.string.mode_cost_month));
            total.setText("18.35");
            symbol.setText("$");
            currency.setText(getString(R.string.cost_since_month) + " · USD");
            hideById(content, R.id.card_details, R.id.card_granted, R.id.card_topped, R.id.card_peak);
            bindCostBlock(content, MOCK_ANTHROPIC_DAILY);
        } else {
            provider.setText("DeepSeek · " + getString(R.string.mode_balance));
            total.setText("128.66");
            symbol.setText("¥");
            currency.setText("人民币 CNY · 刚刚更新");
            granted.setText("¥20.00");
            topped.setText("¥108.66");
            peakName.setText("低谷时段");
            peakQuip.setText("22:00–08:00 更划算，长任务可以放到低谷跑。");
            peakBadge.setText("低谷");
        }
        if (costMode) {
            TextView totalLabel = content.findViewById(R.id.tv_total_label);
            if (totalLabel != null) totalLabel.setText(getString(R.string.cost_total_label));
        }

        content.findViewById(R.id.layout_loading).setVisibility(View.GONE);
        content.findViewById(R.id.tv_balance_error).setVisibility(View.GONE);
        content.findViewById(R.id.tv_app_notice).setVisibility(View.GONE);
        highlight(0);
    }

    /** 余额服务商夹具：变体名对应 ProviderConfig 里的 ID，0 表示不是这类变体。 */
    private static int fixtureProviderId(String variant) {
        if (variant == null) return -1;
        switch (variant) {
            case "zai": return ProviderConfig.PROVIDER_ZAI;
            case "aihubmix": return ProviderConfig.PROVIDER_AIHUBMIX;
            case "vercel": return ProviderConfig.PROVIDER_VERCEL;
            case "ollama": return ProviderConfig.PROVIDER_OLLAMA;
            default: return -1;
        }
    }

    /** 占位数据，只为看清成本页的形态，不代表真实用量。 */
    private static final double[] MOCK_OPENAI_DAILY = {
            1.18, 0.92, 2.35, 3.07, 1.64, 0.88, 0.00, 1.43, 2.81, 4.16,
            1.09, 0.74, 0.95, 1.82, 2.53, 1.31, 0.66, 0.00, 1.27, 2.04,
            3.42, 1.55, 0.81, 1.13, 1.96, 2.72, 1.38, 0.92, 1.61, 2.18};

    private static final double[] MOCK_ANTHROPIC_DAILY = {
            1.32, 0.87, 2.11, 1.65, 0.94, 1.28, 2.43,
            1.72, 0.88, 1.51, 1.94, 1.12, 0.76, 1.02};

    private void bindCostBlock(View content, double[] daily) {
        View block = content.findViewById(R.id.block_cost);
        if (block == null || daily == null || daily.length == 0) return;
        block.setVisibility(View.VISIBLE);
        CostBarsView bars = content.findViewById(R.id.cost_bars);
        if (bars != null) bars.setData(daily);
        TextView summary = content.findViewById(R.id.tv_cost_summary);
        if (summary != null) {
            double sum = 0;
            double peak = 0;
            for (double value : daily) {
                sum += value;
                if (value > peak) peak = value;
            }
            summary.setText(getString(R.string.cost_daily_summary, daily.length,
                    String.format(java.util.Locale.US, "%.2f", sum / daily.length),
                    String.format(java.util.Locale.US, "%.2f", peak)));
        }
    }

    private static void hideById(View root, int... ids) {
        if (root == null || ids == null) return;
        for (int id : ids) {
            View v = root.findViewById(id);
            if (v != null) v.setVisibility(View.GONE);
        }
    }

    private void showTrend() {
        FrameLayout container = findViewById(R.id.container);
        View content = getLayoutInflater().inflate(R.layout.fragment_history, container, false);
        container.addView(content);

        TextView stats = content.findViewById(R.id.tv_stats);
        stats.setVisibility(View.VISIBLE);
        stats.setText("近 3 个月 · 10 条记录 · 余额下降 31.0%");

        TrendChartView chart = content.findViewById(R.id.trend_chart);
        TrendBarChartView bar = content.findViewById(R.id.month_bar_chart);
        bar.setVisibility(View.VISIBLE);
        String variant = getIntent() == null ? null : getIntent().getStringExtra("trend_variant");
        if ("mixed".equals(variant)) {
            // 混合：0、负数、正数都有，专门看零线和柱子方向
            chart.setValues(Arrays.asList(
                    0.0, -12.5, 8.2, 0.0, 24.6, -3.4, 15.1, 0.0, 6.7, -0.8));
            bar.setData(Arrays.asList(0.0, -12.5, 24.6, -3.4),
                    Arrays.asList("26-09", "26-10", "26-11", "26-12"));
            stats.setText("混合数据 · 含 0 与负数");
        } else if ("flat".equals(variant)) {
            // 数值长期不变：折线最容易在这里贴底
            chart.setValues(Arrays.asList(5.0, 5.0, 5.0, 5.0, 5.0, 5.0));
            bar.setData(Arrays.asList(120.0, 120.0, 120.0),
                    Arrays.asList("26-09", "26-10", "26-11"));
            stats.setText("数值不变 · 6 条记录");
        } else if ("zero".equals(variant)) {
            chart.setValues(Arrays.asList(0.0, 0.0, 0.0, 0.0));
            bar.setData(Arrays.asList(0.0, 0.0, 0.0),
                    Arrays.asList("26-09", "26-10", "26-11"));
            stats.setText("全部为 0 · 4 条记录");
        } else {
            chart.setValues(Arrays.asList(
                    186.42, 178.30, 168.42, 156.18, 149.90,
                    141.20, 138.60, 132.44, 130.12, 128.66));
            bar.setData(Arrays.asList(168.4, 149.9, 128.7),
                    Arrays.asList("26-09", "26-10", "26-11"));
        }
        content.findViewById(R.id.tv_trend_empty).setVisibility(View.GONE);

        TextView providerFilter = content.findViewById(R.id.btn_filter_provider);
        providerFilter.setText(R.string.j_151);
        TextView timeFilter = content.findViewById(R.id.btn_filter_time);
        timeFilter.setText(R.string.j_153);

        LinearLayout history = content.findViewById(R.id.history_container);
        addHistoryRow(history, "DeepSeek · 11-27 08:26", "总额 128.66 CNY    赠金 20.00    充值 108.66");
        addHistoryRow(history, "DeepSeek · 11-24 18:10", "总额 130.12 CNY    赠金 20.00    充值 110.12");
        addHistoryRow(history, "DeepSeek · 11-19 09:42", "总额 132.44 CNY    赠金 20.00    充值 112.44");
        highlight(1);
    }

    private void addHistoryRow(LinearLayout parent, String title, String detail) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        row.setBackgroundResource(R.drawable.bg_card_balance);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);

        TextView first = new TextView(this);
        first.setText(title);
        first.setTextSize(12);
        first.setTypeface(null, android.graphics.Typeface.BOLD);
        first.setTextColor(ThemeUtils.accent(this));
        row.addView(first);

        TextView second = new TextView(this);
        second.setText(detail);
        second.setTextSize(13);
        second.setPadding(0, dp(4), 0, 0);
        second.setTextColor(ThemeUtils.textPrimary(this));
        row.addView(second);

        parent.addView(row);
    }

    /** 只在 debug 截图包里写演示密钥和一条快照，让服务商中心的“已配置/上次查询”有内容可看。 */
    private void seedProviderDemo() {
        CryptoManager.save(this, MainActivity.providerKeyName(ProviderConfig.PROVIDER_DEEPSEEK), "sk-demo-deepseek");
        CryptoManager.save(this, MainActivity.providerKeyName(ProviderConfig.PROVIDER_KIMI), "sk-demo-kimi");
        CryptoManager.save(this, MainActivity.providerKeyName(ProviderConfig.PROVIDER_GLM), "sk-demo-glm");
        CryptoManager.save(this, MainActivity.providerKeyName(ProviderConfig.PROVIDER_MODELSCOPE), "ms-demo-modelscope");
        int customMode = getIntent() != null && getIntent().getIntExtra(EXTRA_CUSTOM_MODE, 0) == 1
                ? AppPrefs.CUSTOM_MODE_ONEAPI : AppPrefs.CUSTOM_MODE_SINGLE;
        // 每次截图都从空列表开始，避免多次运行把条数一路堆到上限。
        for (CustomProviderStore.Item old : CustomProviderStore.list(this)) {
            CustomProviderStore.remove(this, old.id);
        }
        // 两条自定义服务商：验证列表能同时存在多条，而不是后一条顶掉前一条。
        CustomProviderStore.Item relay = new CustomProviderStore.Item();
        relay.name = "公司中转";
        relay.url = "https://relay.example.com/v1/dashboard/billing/subscription";
        relay.auth = ProviderConfig.AUTH_BEARER;
        relay.currency = "CNY";
        relay.path = "data.total_available";
        relay.mode = customMode;
        CustomProviderStore.add(this, relay);
        CustomProviderStore.Item team = new CustomProviderStore.Item();
        team.name = "团队网关";
        team.url = "https://team.example.com/api/user/self";
        team.auth = ProviderConfig.AUTH_BEARER;
        team.currency = "USD";
        team.path = "";
        team.mode = AppPrefs.CUSTOM_MODE_ONEAPI;
        CustomProviderStore.add(this, team);
        CryptoManager.save(this, MainActivity.providerKeyName(ProviderConfig.PROVIDER_CUSTOM), "sk-demo-relay");
        BalanceHistoryStore.add(this, ProviderConfig.PROVIDER_DEEPSEEK,
                ProviderConfig.BalanceResult.balance("CNY", 128.66, 20.00, 108.66));
    }

    private void seedTheme() {
        int id = getIntent() == null ? ThemeCatalog.T_MATERIAL_YOU
                : getIntent().getIntExtra(EXTRA_THEME_ID, ThemeCatalog.T_MATERIAL_YOU);
        if (id == ThemeCatalog.T_PINK) AppPrefs.setPink(this, true);
        if (id == ThemeCatalog.T_HORROR) AppPrefs.setHorror(this, true);
        ThemeManager.setTheme(this, id);
        if (getIntent() != null && getIntent().hasExtra(EXTRA_COLOR_INDEX)) {
            ThemePrefs.setColorIndex(this, getIntent().getIntExtra(EXTRA_COLOR_INDEX, -1));
        } else {
            ThemePrefs.setColorIndex(this, -1); // 默认跟随主题强调色
        }
        if (getIntent() != null && getIntent().hasExtra("night_mode")) {
            ThemeManager.setNightMode(this, getIntent().getIntExtra("night_mode", 0));
        }
    }

    private void highlight(int tab) {
        LinearLayout nav = findViewById(R.id.bottom_nav);
        if (nav != null) {
            nav.setBackgroundColor(ThemeUtils.sectionBg(this));
            nav.setTag(R.id.tag_theme_skip, Boolean.TRUE);
        }
        TextView[] texts = new TextView[]{
                findViewById(R.id.nav_balance_text),
                findViewById(R.id.nav_trend_text),
                findViewById(R.id.nav_settings_text)
        };
        ImageView[] icons = new ImageView[]{
                findViewById(R.id.nav_balance_icon),
                findViewById(R.id.nav_trend_icon),
                findViewById(R.id.nav_settings_icon)
        };
        int accent = ThemeUtils.navActive(this);
        int secondary = ThemeUtils.navInactive(this);
        for (int i = 0; i < texts.length; i++) {
            boolean active = i == tab;
            if (texts[i] != null) {
                texts[i].setTextColor(active ? accent : secondary);
                texts[i].setTypeface(null, active
                        ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            }
            if (icons[i] != null) icons[i].setColorFilter(active ? accent : secondary);
        }
    }

    private void styleWindow() {
        Window w = getWindow();
        w.setStatusBarColor(ThemeUtils.accent(this));
        w.setNavigationBarColor(ThemeUtils.cardBg(this));
        // 状态栏是品牌紫，强制用白色图标；导航栏是浅色，保持深色图标
        int flags = w.getDecorView().getSystemUiVisibility();
        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(flags);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
