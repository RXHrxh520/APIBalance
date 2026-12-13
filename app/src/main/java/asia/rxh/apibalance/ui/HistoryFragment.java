package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.BalanceHistoryStore;
import asia.rxh.apibalance.data.Exporter;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.ui/view.TrendBarChartView;
import asia.rxh.apibalance.ui/view.TrendChartView;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryFragment extends Fragment {

    private static final int FILTER_ALL_PROVIDER = -1;
    private static final int FILTER_ALL_TIME = 0;
    private static final int FILTER_7D = 1;
    private static final int FILTER_30D = 2;
    private static final int FILTER_90D = 3;

    private static final int MAX_MONTHS = 6;

    private int filterProvider = FILTER_ALL_PROVIDER;
    private int filterTime = FILTER_ALL_TIME;

    private TextView btnFilterProvider;
    private TextView btnFilterTime;
    private TextView tvStats;
    private TrendChartView chart;
    private TrendBarChartView barChart;
    private TextView tvEmpty;
    private LinearLayout historyContainer;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_history, container, false);

        ImageView btnBack = view.findViewById(R.id.btn_back);
        TextView btnClear = view.findViewById(R.id.btn_clear);
        chart = view.findViewById(R.id.trend_chart);
        barChart = view.findViewById(R.id.month_bar_chart);
        tvEmpty = view.findViewById(R.id.tv_trend_empty);
        historyContainer = view.findViewById(R.id.history_container);
        btnFilterProvider = view.findViewById(R.id.btn_filter_provider);
        btnFilterTime = view.findViewById(R.id.btn_filter_time);
        tvStats = view.findViewById(R.id.tv_stats);

        btnBack.setOnClickListener(v -> {
            if (getActivity() != null && getFragmentManager().getBackStackEntryCount() > 0) {
                getFragmentManager().popBackStack();
                return;
            }
            MainActivity act = (MainActivity) getActivity();
            if (act != null) act.switchTab(0);
        });

        View btnDedupe = view.findViewById(R.id.btn_dedupe);
        if (btnDedupe != null) {
            btnDedupe.setOnClickListener(v -> {
                int n = BalanceHistoryStore.dedupe(getActivity());
                android.widget.Toast.makeText(getActivity(),
                        getString(R.string.hist_dedupe_done) + " " + n,
                        android.widget.Toast.LENGTH_SHORT).show();
                refresh();
                styleHeader(getView());
            });
        }

        btnClear.setOnClickListener(v -> UiDialog.showConfirm(
                getActivity(),
                getString(R.string.hist_clear_title),
                getString(R.string.hist_clear_msg),
                getString(R.string.history_clear),
                getString(R.string.dlg_cancel),
                () -> {
                    BalanceHistoryStore.clear(getActivity().getApplicationContext());
                    refresh();
                    styleHeader(getView());
                    Toast.makeText(getActivity(), getString(R.string.j_150), Toast.LENGTH_SHORT).show();
                }, null));

        TextView btnExport = view.findViewById(R.id.btn_export);
        if (btnExport != null) {
            btnExport.setOnClickListener(v -> exportHistory());
        }

        btnFilterProvider.setOnClickListener(v -> {
            ProviderConfig.Provider[] all = ProviderConfig.list();
            String[] options = new String[all.length + 1];
            options[0] = getString(R.string.j_151);
            for (int i = 0; i < all.length; i++) {
                options[i + 1] = all[i].name;
            }
            int sel = filterProvider + 1;
            UiDialog.showPicker(getActivity(), getString(R.string.j_152), options, sel, w -> {
                filterProvider = w - 1;
                refresh();
            });
        });

        btnFilterTime.setOnClickListener(v -> {
            String[] options = {getString(R.string.j_153), getString(R.string.j_154), getString(R.string.j_155), getString(R.string.j_156)};
            UiDialog.showPicker(getActivity(), getString(R.string.j_157), options, filterTime, w -> {
                filterTime = w;
                refresh();
            });
        });

        refresh();

        view.setAlpha(0f);
        view.setTranslationY(24f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(420)
                .setInterpolator(android.view.animation.AnimationUtils.loadInterpolator(getActivity(), android.R.interpolator.decelerate_cubic))
                .start();

        ThemeUtils.apply(view);
        styleHeader(view);
        return view;
    }

    private void exportHistory() {
        MainActivity act = (MainActivity) getActivity();
        if (act == null) return;
        List<BalanceHistoryStore.HistoryItem> all = BalanceHistoryStore.getAll(act);
        if (all.isEmpty()) {
            Toast.makeText(act, getString(R.string.h_046), Toast.LENGTH_SHORT).show();
            return;
        }
        String[] formats = {"CSV", "JSON"};
        UiDialog.showPicker(act, getString(R.string.h_047), formats, -1, w -> {
            StringBuilder sb = new StringBuilder();
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
            if (w == 0) {
                sb.append(getString(R.string.x_001));
                for (BalanceHistoryStore.HistoryItem it : all) {
                    sb.append(sdf.format(new java.util.Date(it.ts))).append(',')
                      .append(csvEscape(ProviderConfig.get(it.providerId).name)).append(',')
                      .append(csvEscape(it.currency)).append(',')
                      .append(fmtExport(it.total)).append(',')
                      .append(fmtExport(it.granted)).append(',')
                      .append(fmtExport(it.topped)).append('\n');
                }
            } else {
                sb.append("{\"history\":[");
                for (int i = 0; i < all.size(); i++) {
                    BalanceHistoryStore.HistoryItem it = all.get(i);
                    if (i > 0) sb.append(',');
                    sb.append("{\"ts\":").append(it.ts)
                      .append(",\"provider\":").append(it.providerId)
                      .append(",\"currency\":\"").append(jsonEscape(it.currency))
                      .append("\",\"total\":").append(fmtExport(it.total))
                      .append(",\"granted\":").append(fmtExport(it.granted))
                      .append(",\"topped\":").append(fmtExport(it.topped)).append('}');
                }
                sb.append("]}");
            }
            // 导出到下载目录，并返回保存位置。
            String name = "APIBalance_history_" + System.currentTimeMillis()
                    + (w == 0 ? ".csv" : ".json");
            String mime = w == 0 ? "text/csv" : "application/json";
            String where = null;
            try {
                where = Exporter.saveText(act, sb.toString(), name, mime);
            } catch (Throwable t) {
                where = null;
            }
            Toast.makeText(act, where == null
                            ? getString(R.string.export_failed)
                            : getString(R.string.export_saved) + "\n" + where,
                    Toast.LENGTH_LONG).show();
        });
    }

    /** 导出固定两位小数，避免 38.88 被写成 38.879999999999995 这类浮点噪声。 */
    private static String fmtExport(double v) {
        if (Math.abs(v) < 0.005) v = 0;
        return String.format(Locale.US, "%.2f", v);
    }

    private static String csvEscape(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private static String jsonEscape(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default: b.append(c);
            }
        }
        return b.toString();
    }

    /** 图表统一成一种计价单位；单服务商筛选时保留自动币种，避免 USD 账户被强行显示成 CNY。 */
    private double toDisplayTotal(BalanceHistoryStore.HistoryItem it) {
        return toDisplayTotal(it, filterProvider == FILTER_ALL_PROVIDER);
    }

    private double toDisplayTotal(BalanceHistoryStore.HistoryItem it, boolean unify) {
        int mode = AppPrefs.getDisplayCurrency(getActivity());
        double rate = AppPrefs.getUsdCnyRate(getActivity());
        double v = it.total;
        if ("USD".equals(it.currency)) {
            // 自动币种 + 单服务商：保留 USD；汇总全部服务商时必须换算成同一单位。
            if (mode == 1 || (mode == 0 && unify)) v *= rate;
        } else if ("CNY".equals(it.currency) && mode == 2) {
            v /= rate;
        }
        return v;
    }

    private boolean isMoneyRecord(BalanceHistoryStore.HistoryItem it) {
        return "CNY".equals(it.currency) || "USD".equals(it.currency);
    }

    private void refresh() {
        try {
            List<BalanceHistoryStore.HistoryItem> all =
                    BalanceHistoryStore.getAll(getActivity().getApplicationContext());
            List<BalanceHistoryStore.HistoryItem> items = new ArrayList<>();
            long now = System.currentTimeMillis();
            long limit = 0;
            if (filterTime == FILTER_7D) limit = 7L * 24 * 3600 * 1000;
            else if (filterTime == FILTER_30D) limit = 30L * 24 * 3600 * 1000;
            else if (filterTime == FILTER_90D) limit = 90L * 24 * 3600 * 1000;

            for (BalanceHistoryStore.HistoryItem it : all) {
                if (filterProvider != FILTER_ALL_PROVIDER && it.providerId != filterProvider) continue;
                if (limit > 0 && now - it.ts > limit) continue;
                items.add(it);
            }
            // 备份导入或旧数据不保证顺序；趋势、月度分组和“最近 N 个月”都依赖时间升序。
            Collections.sort(items, new Comparator<BalanceHistoryStore.HistoryItem>() {
                @Override
                public int compare(BalanceHistoryStore.HistoryItem a,
                                   BalanceHistoryStore.HistoryItem b) {
                    return Long.compare(a.ts, b.ts);
                }
            });
            // 全部服务商按天聚合：每个服务商取当天最后一条，换算后求和。
            List<Point> points = new ArrayList<>();
            if (filterProvider == FILTER_ALL_PROVIDER) {
                java.util.LinkedHashMap<String, java.util.LinkedHashMap<Integer, BalanceHistoryStore.HistoryItem>> byDay =
                        new java.util.LinkedHashMap<>();
                SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                for (BalanceHistoryStore.HistoryItem it : items) {
                    if (!isMoneyRecord(it)) continue;
                    String day = dayFmt.format(new Date(it.ts));
                    java.util.LinkedHashMap<Integer, BalanceHistoryStore.HistoryItem> dayMap = byDay.get(day);
                    if (dayMap == null) {
                        dayMap = new java.util.LinkedHashMap<>();
                        byDay.put(day, dayMap);
                    }
                    // items 已按时间升序，同一天同一服务商后写入的会覆盖前一条。
                    dayMap.put(it.providerId, it);
                }
                // 当天无记录的服务商沿用上一次余额。
                java.util.LinkedHashMap<Integer, BalanceHistoryStore.HistoryItem> latest =
                        new java.util.LinkedHashMap<>();
                for (java.util.Map.Entry<String, java.util.LinkedHashMap<Integer, BalanceHistoryStore.HistoryItem>> e : byDay.entrySet()) {
                    latest.putAll(e.getValue());
                    double sum = 0;
                    long lastTs = 0;
                    for (BalanceHistoryStore.HistoryItem it : latest.values()) {
                        sum += toDisplayTotal(it, true);
                        lastTs = Math.max(lastTs, it.ts);
                    }
                    points.add(new Point(lastTs, sum));
                }
            } else {
                for (BalanceHistoryStore.HistoryItem it : items) {
                    if (isMoneyRecord(it)) points.add(new Point(it.ts, toDisplayTotal(it, false)));
                }
            }

            btnFilterProvider.setText(filterProvider == FILTER_ALL_PROVIDER ? getString(R.string.j_151)
                    : ProviderConfig.get(filterProvider).name);
            btnFilterTime.setText(filterTime == FILTER_ALL_TIME ? getString(R.string.j_153)
                    : filterTime == FILTER_7D ? getString(R.string.j_154) : filterTime == FILTER_30D ? getString(R.string.j_155) : getString(R.string.j_156));

            List<Double> totals = new ArrayList<>();
            for (Point p : points) totals.add(p.value);
            if (totals.size() >= 2) {
                chart.applyTheme();
                chart.setValues(totals);
                chart.setVisibility(View.VISIBLE);
                tvEmpty.setVisibility(View.GONE);
            } else {
                chart.setVisibility(View.GONE);
                if (items.isEmpty()) tvEmpty.setText(R.string.str_083);
                else if (points.isEmpty()) tvEmpty.setText(R.string.trend_money_only);
                else tvEmpty.setText(R.string.trend_need_two);
                tvEmpty.setVisibility(View.VISIBLE);
            }

            // 月度柱状图：每个月的最后一个点代表月末余额；全部服务商时该点已经是当日汇总。
            java.util.LinkedHashMap<String, Double> byMonth = new java.util.LinkedHashMap<>();
            SimpleDateFormat monthFmt = new SimpleDateFormat("yyyy-MM", Locale.getDefault());
            for (Point p : points) {
                byMonth.put(monthFmt.format(new Date(p.ts)), p.value);
            }
            while (byMonth.size() > MAX_MONTHS) {
                String first = byMonth.keySet().iterator().next();
                byMonth.remove(first);
            }
            if (barChart != null) {
                if (byMonth.size() >= 2) {
                    List<Double> monthlyValues = new ArrayList<>(byMonth.values());
                    List<String> monthLabels = new ArrayList<>(byMonth.keySet());
                    barChart.applyTheme();
                    barChart.setData(monthlyValues, monthLabels);
                    barChart.setVisibility(View.VISIBLE);
                } else {
                    barChart.setVisibility(View.GONE);
                }
            }

            if (!points.isEmpty()) {
                double latest = points.get(points.size() - 1).value;
                String latestMonth = byMonth.isEmpty() ? "" : new ArrayList<>(byMonth.keySet()).get(byMonth.size() - 1);
                tvStats.setText(getString(R.string.trend_stats_fmt, points.size(), latestMonth,
                        String.format(Locale.getDefault(), "%.2f", latest)));
                tvStats.setVisibility(View.VISIBLE);
            } else {
                tvStats.setVisibility(View.GONE);
            }

            historyContainer.removeAllViews();
            SimpleDateFormat sdf = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
            boolean dark = ThemeUtils.isDarkTheme(getActivity());
            for (int i = items.size() - 1; i >= 0; i--) {
                BalanceHistoryStore.HistoryItem it = items.get(i);
                LinearLayout row = new LinearLayout(getActivity());
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(16), dp(12), dp(16), dp(12));
                android.graphics.drawable.GradientDrawable card = new android.graphics.drawable.GradientDrawable();
                card.setColor(ThemeUtils.cardBg(getActivity()));
                card.setCornerRadius(dp(18));
                row.setBackground(card);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(8);
                row.setLayoutParams(lp);

                TextView tvProvider = new TextView(getActivity());
                tvProvider.setText(ProviderConfig.get(it.providerId).name + "  ·  " + sdf.format(new Date(it.ts)));
                tvProvider.setTextColor(ThemeUtils.accent(getActivity()));
                tvProvider.setTextSize(12);
                tvProvider.setTypeface(null, android.graphics.Typeface.BOLD);
                row.addView(tvProvider);

                TextView tvBalance = new TextView(getActivity());
                tvBalance.setText(String.format(Locale.getDefault(),
                        getString(R.string.j_158),
                        it.total, it.currency, it.granted, it.topped));
                tvBalance.setTextColor(ThemeUtils.textPrimary(getActivity()));
                tvBalance.setTextSize(14);
                tvBalance.setPadding(0, dp(4), 0, 0);
                row.addView(tvBalance);

                historyContainer.addView(row);
            }
        } catch (Exception e) {
            tvEmpty.setText(getString(R.string.j_159) + (e.getMessage() == null ? "" : e.getMessage()));
            tvEmpty.setVisibility(View.VISIBLE);
        }
    }

    /** 趋势图上的一个点：ts 用于按月分组，value 已换算到当前展示币种。 */
    private static class Point {
        final long ts;
        final double value;

        Point(long ts, double value) {
            this.ts = ts;
            this.value = value;
        }
    }

    /** 趋势页顶部的筛选按钮不要被主题刷色器反复改色；这里按当前主题一次性重设。 */
    private void styleHeader(View view) {
        if (view == null || getActivity() == null) return;
        int accent = ThemeUtils.accent(getActivity());
        int onAccent = ThemeUtils.spec(getActivity()).onAccent;
        java.util.List<TextView> primary = new java.util.ArrayList<>();
        java.util.List<TextView> secondary = new java.util.ArrayList<>();
        TextView p = view.findViewById(R.id.btn_filter_provider);
        TextView t = view.findViewById(R.id.btn_filter_time);
        if (p != null) primary.add(p);
        if (t != null) secondary.add(t);
        for (TextView v : primary) {
            v.setTextColor(onAccent);
            v.setBackground(round(accent, 12));
            v.setForeground(ripple(onAccent));
        }
        for (TextView v : secondary) {
            v.setTextColor(ThemeUtils.textPrimary(getActivity()));
            v.setBackground(round(ThemeUtils.inputBg(getActivity()), 12));
            v.setForeground(ripple(accent));
        }
        int[] accentIds = {R.id.btn_clear, R.id.btn_dedupe, R.id.btn_export};
        for (int id : accentIds) {
            TextView v = view.findViewById(id);
            if (v != null) {
                v.setTextColor(accent);
                v.setBackground(round(ThemeUtils.sectionBg(getActivity()), 12));
                v.setForeground(ripple(accent));
            }
        }
        if (tvStats != null) {
            tvStats.setTextColor(ThemeUtils.textSecondary(getActivity()));
            tvStats.setBackground(round(ThemeUtils.sectionBg(getActivity()), 14));
        }
    }

    /** 用主题强调色生成水波纹，避免系统默认波纹在深色主题下闪出诡异的紫色块。 */
    private Drawable ripple(int color) {
        return new RippleDrawable(ColorStateList.valueOf(ThemeSpec.withAlpha(color, 0x2E)),
                null, null);
    }

    private android.graphics.drawable.GradientDrawable round(int color, int radiusDp) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
