package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.FragmentManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 仅存在于 debug APK 的截图探针：用真实布局渲染余额、趋势和主题中心，
 * 由 CI 在 Android 12 模拟器上截图，供 README / 文档站使用。
 *
 * 截图使用本地构造的演示数据，不读取、不显示任何真实 API Key。
 */
public class ScreenshotActivity extends Activity {

    public static final String EXTRA_SCREEN = "screen";
    private static final String SCREEN_BALANCE = "balance";
    private static final String SCREEN_TREND = "trend";
    private static final String SCREEN_THEME = "theme";
    private static final String PREFS_HISTORY = "balance_history";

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

        setContentView(R.layout.activity_main);
        if (SCREEN_TREND.equals(screen)) {
            seedHistory();
            showTrend();
        } else {
            showBalance();
        }
        ThemeUtils.apply(findViewById(android.R.id.content));
        styleWindow();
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

        provider.setText("DeepSeek · " + getString(R.string.mode_balance));
        total.setText("128.66");
        symbol.setText("¥");
        currency.setText("人民币 CNY · 刚刚更新");
        granted.setText("¥20.00");
        topped.setText("¥108.66");
        peakName.setText("低谷时段");
        peakQuip.setText("22:00–08:00 更划算，长任务可以放到低谷跑。");
        peakBadge.setText("低谷");

        content.findViewById(R.id.layout_loading).setVisibility(View.GONE);
        content.findViewById(R.id.tv_balance_error).setVisibility(View.GONE);
        content.findViewById(R.id.tv_app_notice).setVisibility(View.GONE);
        highlight(0);
    }

    private void showTrend() {
        FragmentManager fm = getFragmentManager();
        HistoryFragment fragment = new HistoryFragment();
        fm.beginTransaction().replace(R.id.container, fragment).commit();
        fm.executePendingTransactions();
        View fragmentView = fragment.getView();
        TextView stats = fragmentView == null ? null : fragmentView.findViewById(R.id.tv_stats);
        if (stats != null) {
            stats.setText("近 3 个月 · 10 条记录 · 余额下降 31.0%");
        }
        highlight(1);
    }

    /** 构造 3 个月、10 个点的本地演示历史，不依赖网络或真实密钥。 */
    private void seedHistory() {
        try {
            int[] daysAgo = {86, 74, 61, 47, 35, 24, 15, 10, 5, 2};
            double[] totals = {186.42, 178.30, 168.42, 156.18, 149.90,
                    141.20, 138.60, 132.44, 130.12, 128.66};
            long now = System.currentTimeMillis();
            JSONArray arr = new JSONArray();
            for (int i = 0; i < daysAgo.length; i++) {
                JSONObject item = new JSONObject();
                item.put("ts", now - daysAgo[i] * 24L * 3600L * 1000L);
                item.put("provider", ProviderConfig.PROVIDER_DEEPSEEK);
                item.put("currency", "CNY");
                item.put("total", totals[i]);
                item.put("granted", 20.0);
                item.put("topped", totals[i] - 20.0);
                arr.put(item);
            }
            SharedPreferences sp = getSharedPreferences(PREFS_HISTORY, MODE_PRIVATE);
            sp.edit().putString("history", arr.toString()).commit();
        } catch (Exception ignored) {
        }
    }

    private void seedTheme() {
        ThemePrefs.setStyle(this, ThemePrefs.STYLE_DEFAULT);
        ThemePrefs.setColorIndex(this, 2); // 蓝色强调色，主题中心一屏能看出配色能力
    }

    private void highlight(int tab) {
        LinearLayout nav = findViewById(R.id.bottom_nav);
        if (nav != null) nav.setBackgroundColor(ThemeUtils.sectionBg(this));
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
        int accent = ThemeUtils.accent(this);
        int secondary = ThemeUtils.textSecondary(this);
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
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
}
