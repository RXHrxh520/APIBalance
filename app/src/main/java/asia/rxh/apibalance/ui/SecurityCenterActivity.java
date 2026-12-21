package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.util.EnvChecker;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 独立的安全中心：先扫一遍，再逐条列出结果，每条都写清楚实测到什么、为什么重要。 */
public class SecurityCenterActivity extends Activity {

    private LinearLayout list;
    private LinearLayout chart;
    private TextView legend;
    private ProgressBar bar;
    private TextView status;
    /** 每次扫描的代号：重复点刷新时，旧扫描的延迟任务必须失效，否则会往新列表里继续追加。 */
    private int scanToken;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    protected void onCreate(Bundle savedInstanceState) {
        setTheme(ThemeManager.themeRes(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_security_center);
        ThemeUtils.applySystemBars(this);
        View root = findViewById(R.id.sc_root);
        // 统一页面骨架：标准 56dp 顶栏 + 自适应限宽 + 顶部安全区；右侧「再查一遍」是同一套文字操作。
        PageScaffold.install(this, root, getString(R.string.sec_center_title),
                v -> finish(), getString(R.string.sec_rescan), R.id.sc_rescan, v -> scan());

        list = findViewById(R.id.sc_list);
        chart = findViewById(R.id.sc_chart);
        legend = findViewById(R.id.sc_legend);
        bar = findViewById(R.id.sc_bar);
        status = findViewById(R.id.sc_status);
        ThemeUtils.apply(root);
        scan();
    }

    private void scan() {
        if (list == null) return;
        final int token = ++scanToken;
        list.removeAllViews();
        if (status != null) status.setText(getString(R.string.sec_scanning));
        if (chart != null) chart.setVisibility(View.GONE);
        if (legend != null) legend.setVisibility(View.GONE);
        if (bar != null) {
            bar.animate().cancel();
            bar.setVisibility(View.VISIBLE);
            bar.setAlpha(1f);
            bar.setProgress(0);
        }
        final List<String[]> rows;
        try {
            rows = EnvChecker.scanAll(this);
        } catch (Throwable t) {
            if (status != null) status.setText(getString(R.string.sec_scan_failed));
            if (bar != null) bar.setVisibility(View.GONE);
            return;
        }
        // 扫描进度条走一遍，再逐条淡入；每个回调先验证代次，旧扫描不再写列表。
        final int total = Math.max(rows.size(), 1);
        for (int i = 0; i < total; i++) {
            final int n = i;
            list.postDelayed(() -> {
                if (token != scanToken) return;
                if (bar != null) bar.setProgress((int) ((n + 1) * 100f / total));
                if (n < rows.size()) addRow(rows.get(n), n * 40);
                if (n == total - 1) {
                    if (bar != null) {
                        bar.animate().alpha(0f).setDuration(220)
                                .withEndAction(() -> bar.setVisibility(View.GONE)).start();
                    }
                    int ok = 0, info = 0, warn = 0, unk = 0;
                    for (String[] p : rows) {
                        String st = p.length > 1 ? p[1] : "unknown";
                        if ("ok".equals(st)) ok++;
                        else if ("info".equals(st)) info++;
                        else if ("warn".equals(st)) warn++;
                        else unk++;
                    }
                    if (status != null) status.setText(getString(R.string.sec_done));
                    renderChart(ok, info, warn, unk);
                }
            }, 60L * i);
        }
    }

    private void addRow(String[] row, int delay) {
        String label = row.length > 0 ? row[0] : "";
        String state = row.length > 1 ? row[1] : "unknown";
        String found = row.length > 2 ? row[2] : "";
        String why = row.length > 3 ? row[3] : "";

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.TOP);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setBackgroundResource(R.drawable.bg_card_balance);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.setLayoutParams(lp);

        // 统一彩色图标底座 + 标准实心状态徽标，不再用细圆环描边配单色 tint
        View badge = UiKit.iconBadge(this, EnvChecker.iconOf(state), EnvChecker.colorOf(state));
        card.setGravity(Gravity.TOP);
        card.addView(badge, new LinearLayout.LayoutParams(dp(36), dp(36)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, 0, 0);
        card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t1 = new TextView(this);
        t1.setTextColor(ThemeUtils.textPrimary(this));
        t1.setTextSize(15);
        t1.setTypeface(null, android.graphics.Typeface.BOLD);
        t1.setLineSpacing(dp(1), 1.1f);
        t1.setText(label + " · " + EnvChecker.stateText(this, state));
        col.addView(t1);

        if (found != null && !found.isEmpty()) {
            TextView t2 = new TextView(this);
            t2.setText(getString(R.string.sec_found) + found);
            t2.setTextColor(EnvChecker.colorOf(state));
            t2.setTextSize(12.5f);
            t2.setLineSpacing(dp(2), 1.15f);
            t2.setPadding(0, dp(4), 0, 0);
            col.addView(t2);
        }
        if (why != null && !why.isEmpty()) {
            TextView t3 = new TextView(this);
            t3.setText(getString(R.string.sec_why) + why);
            t3.setTextColor(ThemeUtils.textSecondary(this));
            t3.setTextSize(12f);
            t3.setPadding(0, dp(5), 0, 0);
            t3.setLineSpacing(dp(2), 1.18f);
            col.addView(t3);
        }

        // 动态创建的卡片在根布局 apply 之后才加入，必须单独走一次主题绘制，否则深色主题下还是白卡
        ThemeUtils.apply(card);
        card.setAlpha(0f);
        card.setTranslationY(dp(14));
        list.addView(card);
        card.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(240).start();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /**
     * 分布条：一眼看出「几项没问题、几项要处理」。
     * 用四段等高的色块按数量分比重，图例给数字；全 0 时整条隐藏，不画空条。
     */
    private void renderChart(int ok, int info, int warn, int unk) {
        if (chart == null || legend == null) return;
        int total = ok + info + warn + unk;
        chart.removeAllViews();
        if (total <= 0) {
            chart.setVisibility(View.GONE);
            legend.setVisibility(View.GONE);
            return;
        }
        int[] colors = {0xFF2E7D32, 0xFF1976D2, 0xFFE9A227, 0xFF8A8A8A};
        int[] counts = {ok, info, warn, unk};
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] <= 0) continue;
            View seg = new View(this);
            seg.setBackgroundColor(colors[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, counts[i]);
            chart.addView(seg, lp);
        }
        chart.setVisibility(View.VISIBLE);
        legend.setText(getString(R.string.sec_chart_legend, ok, info, warn, unk));
        legend.setVisibility(View.VISIBLE);
    }
}