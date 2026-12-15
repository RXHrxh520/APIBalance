package asia.rxh.apibalance.model;

import android.content.Context;

import com.google.gson.JsonObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import asia.rxh.apibalance.R;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 配额类服务商的窗口文案：剩余百分比、重置倒计时、会员等级尾巴。
 *
 * <p>三家（Kimi Code、GLM Coding、Codex）字段形状不同，但输出必须是同一套话术，
 * 否则同一个人换了服务商看到的是两种排版。集中在这里对齐。</p>
 */
public final class QuotaFormat {

    private QuotaFormat() {
    }

    public static int quotaPercent(JsonObject o, boolean usedPercent) {
        if (o == null) return -1;
        double limit = JsonRead.num(o, "limit");
        double remaining = JsonRead.num(o, "remaining");
        if (limit > 0) return (int) Math.round(Math.max(0, Math.min(100, (remaining / limit) * 100)));
        if (o.has("percentage")) {
            double pct = JsonRead.num(o, "percentage");
            return (int) Math.round(Math.max(0, Math.min(100, usedPercent ? 100 - pct : pct)));
        }
        return -1;
    }

    public static int quotaPercentGlm(JsonObject o) {
        if (o == null || !o.has("percentage")) return -1;
        double used = JsonRead.num(o, "percentage");
        return (int) Math.round(Math.max(0, Math.min(100, 100 - used)));
    }

    public static int quotaPercentCodex(JsonObject o) {
        if (o == null || !o.has("used_percent")) return -1;
        double used = JsonRead.num(o, "used_percent");
        return (int) Math.round(Math.max(0, Math.min(100, 100 - used)));
    }

    public static String quotaText(JsonObject o, boolean usedPercent) {
        if (o == null) return "—";
        double limit = JsonRead.num(o, "limit");
        double remaining = JsonRead.num(o, "remaining");
        if (limit > 0) {
            double pct = Math.max(0, Math.min(100, (remaining / limit) * 100));
            return Math.round(pct) + "%";
        }
        double pct = JsonRead.num(o, "percentage");
        if (pct > 0 || o.has("percentage")) {
            return Math.round(Math.max(0, Math.min(100, usedPercent ? 100 - pct : pct))) + "%";
        }
        return "—";
    }

    public static String quotaTextGlm(JsonObject o) {
        if (o == null || !o.has("percentage")) return "—";
        double used = JsonRead.num(o, "percentage");
        double remaining = Math.max(0, Math.min(100, 100 - used));
        return Math.round(remaining) + "%";
    }

    public static String quotaTextCodex(JsonObject o) {
        if (o == null || !o.has("used_percent")) return "—";
        double used = JsonRead.num(o, "used_percent");
        return Math.round(Math.max(0, Math.min(100, 100 - used))) + "%";
    }

    public static String codexWindowLabel(Context ctx, JsonObject o) {
        if (o == null) return ctx.getString(R.string.quota_window_left);
        long secs = (long) JsonRead.num(o, "limit_window_seconds");
        if (secs == 18000) return ctx.getString(R.string.quota_5h_left);
        if (secs == 604800) return ctx.getString(R.string.quota_7d_left);
        if (secs == 2592000) return ctx.getString(R.string.quota_30d_left);
        long hours = secs / 3600;
        if (hours >= 24) return ctx.getString(R.string.quota_days_left_fmt, (int) (hours / 24));
        return ctx.getString(R.string.quota_hours_left_fmt, (int) Math.max(1, hours));
    }

    public static String resetCountdown(Context ctx, String raw) {
        long at = parseMillis(raw);
        if (at <= 0) return resetText(raw);
        long diff = at - System.currentTimeMillis();
        if (diff <= 0) return ctx.getString(R.string.dur_min, 0);
        long min = diff / 60000L;
        if (min < 60) return ctx.getString(R.string.dur_min, Math.max(min, 1L));
        long hours = min / 60L;
        long restMin = min % 60L;
        if (hours < 24) {
            return restMin == 0 ? ctx.getString(R.string.dur_hour, hours)
                    : ctx.getString(R.string.dur_hour_min, hours, restMin);
        }
        long days = hours / 24L;
        long restHour = hours % 24L;
        return restHour == 0 ? ctx.getString(R.string.dur_day, days)
                : ctx.getString(R.string.dur_day_hour, days, restHour);
    }

    public static long parseMillis(String raw) {
        if (raw == null || raw.trim().isEmpty()) return -1;
        String s = raw.trim();
        try {
            if (s.matches("\\d+")) {
                long ms = Long.parseLong(s);
                if (ms < 100000000000L) ms *= 1000L;
                return ms;
            }
            return java.time.OffsetDateTime.parse(s.replace("Z", "+00:00"))
                    .toInstant().toEpochMilli();
        } catch (Throwable ignored) {
            return -1;
        }
    }

    public static String resetText(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String s = raw.trim();
        try {
            long ms;
            if (s.matches("\\d+")) {
                ms = Long.parseLong(s);
                if (ms < 100000000000L) ms *= 1000;
            } else {
                String normalized = s.replace("Z", "+00:00");
                ms = java.time.OffsetDateTime.parse(normalized).toInstant().toEpochMilli();
            }
            SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
            return f.format(new Date(ms));
        } catch (Throwable ignored) {
            return s;
        }
    }

    public static String joinFooter(Context ctx, String a, String b, String membership) {
        StringBuilder sb = new StringBuilder();
        if (a != null && !a.isEmpty()) {
            sb.append(ctx.getString(R.string.quota_5h_reset)).append(" ").append(a);
        }
        if (b != null && !b.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(ctx.getString(R.string.quota_weekly_reset)).append(" ").append(b);
        }
        if (membership != null && !membership.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(membership);
        }
        return sb.toString();
    }
}
