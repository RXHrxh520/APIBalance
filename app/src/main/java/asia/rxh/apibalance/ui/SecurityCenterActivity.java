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
        Adaptive.applyRootContentWidth(this, 840);
        ThemeUtils.apply(findViewById(android.R.id.content));

        View top = findViewById(R.id.sc_top);
        WindowInsetsUtil.applyTopInset(top);
        View back = findViewById(R.id.sc_back);
        if (back != null) back.setOnClickListener(v -> finish());
        View rescan = findViewById(R.id.sc_rescan);
        if (rescan != null) rescan.setOnClickListener(v -> scan());

        list = findViewById(R.id.sc_list);
        chart = findViewById(R.id.sc_chart);
        legend = findViewById(R.id.sc_legend);
        bar = findViewById(R.id.sc_bar);
        status = findViewById(R.id.sc_status);
        scan();
    }

    private void scan() {
        if (list == null) return;
        final int token = ++scanToken;
        list.removeAllViews();
        if (status != null) status.setText(getString(R.string.sec_scanning));
        if (bar != null) {
            bar.setProgress(0);
            bar.animate().alpha(1f).setDuration(150).start();
        }
        final List<String[]> rows;
        try {
            rows = EnvChecker.scanAll(this);
        } catch (Throwable t) {
            if (status != null) status.setText(getString(R.string.sec_scan_failed));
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
                    if (bar != null) bar.animate().alpha(0f).setDuration(300).start();
                    int ok = 0, info = 0, warn = 0, unk = 0;
                    for (String[] p : rows) {
                        String st = p.length > 1 ? p[1] : "unknown";
                        if ("ok".equals(st)) ok++;
                        else if ("info".equals(st)) info++;
                        else if ("warn".equals(st)) warn++;
                        else unk++;
                    }
                    if (status != null) {
                        status.setText(getString(R.string.sec_done) + "  "
                                + getString(R.string.sec_sum, ok, info, warn, unk));
                    }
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
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackgroundResource(R.drawable.bg_card_balance);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.setLayoutParams(lp);

        ImageView mk = new ImageView(this);
        mk.setImageResource(EnvChecker.iconOf(state));
        mk.setColorFilter(EnvChecker.colorOf(state));
        mk.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams mkLp = new LinearLayout.LayoutParams(dp(20), dp(20));
        mkLp.topMargin = dp(2);
        card.addView(mk, mkLp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(8), 0, 0, 0);
        card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t1 = new TextView(this);
        t1.setTextColor(ThemeUtils.textPrimary(this));
        t1.setTextSize(15);
        t1.setTypeface(null, android.graphics.Typeface.BOLD);
        t1.setText(label + " · " + EnvChecker.stateText(this, state));
        col.addView(t1);

        if (found != null && !found.isEmpty()) {
            TextView t2 = new TextView(this);
            t2.setText(getString(R.string.sec_found) + found);
            t2.setTextColor(EnvChecker.colorOf(state));
            t2.setTextSize(12);
            t2.setPadding(0, dp(3), 0, 0);
            col.addView(t2);
        }
        if (why != null && !why.isEmpty()) {
            TextView t3 = new TextView(this);
            t3.setText(getString(R.string.sec_why) + why);
            t3.setTextColor(ThemeUtils.textSecondary(this));
            t3.setTextSize(11);
            t3.setPadding(0, dp(4), 0, 0);
            t3.setLineSpacing(dp(2), 1f);
            col.addView(t3);
        }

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