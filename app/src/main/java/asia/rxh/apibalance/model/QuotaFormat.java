package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import asia.rxh.apibalance.R;
import com.google.gson.JsonObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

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
            if (isAllDigits(s)) {
                long ms = Long.parseLong(s);
                if (ms < 100000000000L) ms *= 1000L;
                return ms;
            }
            return parseIsoMillis(s);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private static boolean isAllDigits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /**
     * 不依赖 java.time（API 26+）也不依赖 SimpleDateFormat 的 X 模式（老系统 ICU 不认）：
     * 把时区统一成 RFC822 的 Z（+0800 / +0000）再解析，兼容 Android 6/7/8 及更新系统。
     */
    private static long parseIsoMillis(String raw) throws java.text.ParseException {
        // 外部接口传来的时间串长度有上限，先限长再手工解析，避免正则回溯（ReDoS）。
        if (raw == null || raw.length() > 64) {
            throw new java.text.ParseException("bad iso time", 0);
        }
        String s = raw.trim().replace('t', 'T');
        // 1) 时区后缀统一成 RFC822 的 +hhmm / -hhmm
        if (s.endsWith("Z") || s.endsWith("z")) {
            s = s.substring(0, s.length() - 1) + "+0000";
        } else {
            int sign = findTimezoneSign(s);
            if (sign > 0) {
                String tail = s.substring(sign);
                // +08:00 -> +0800；其他长度不合法，交给 SimpleDateFormat 报错
                if (tail.length() == 6 && tail.charAt(3) == ':') {
                    s = s.substring(0, sign) + tail.charAt(0) + tail.substring(1, 3) + tail.substring(4);
                }
            }
        }
        // 2) 小数秒超过 3 位时截到 3 位（秒与小数点的位置按手工扫描，不用正则）
        int tPos = s.indexOf('T');
        int dot = tPos >= 0 ? s.indexOf('.', tPos + 1) : -1;
        int tzSign = findTimezoneSign(s);
        if (dot > 0 && (tzSign < 0 || dot < tzSign)) {
            int fracEnd = dot + 1;
            while (fracEnd < s.length() && isDigit(s.charAt(fracEnd))) fracEnd++;
            if (fracEnd > dot + 1) {
                String frac = s.substring(dot + 1, fracEnd);
                frac = frac.length() >= 3 ? frac.substring(0, 3) : (frac + "000").substring(0, 3);
                s = s.substring(0, dot + 1) + frac + s.substring(fracEnd);
            }
        }
        // 只使用 API 1 就支持的 Z（RFC822），绝不在低版本上触发 Unknown pattern character 'X'
        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                "yyyy-MM-dd'T'HH:mm:ssZ",
                "yyyy-MM-dd'T'HH:mm:ss.SSS",
                "yyyy-MM-dd'T'HH:mm:ss"
        };
        for (String p : patterns) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(p, Locale.US);
                f.setLenient(false);
                f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                java.text.ParsePosition pos = new java.text.ParsePosition(0);
                Date parsed = f.parse(s, pos);
                // 必须整串消耗完，不能吞掉半截时区/垃圾后缀当成合法时间。
                if (parsed != null && pos.getIndex() == s.length()) return parsed.getTime();
            } catch (Throwable ignored) {
            }
        }
        throw new java.text.ParseException("bad iso time: " + raw, 0);
    }

    /** 从时间部分末尾往前找时区 +/- 号，不把日期里的 - 误认为时区。 */
    private static int findTimezoneSign(String s) {
        if (s == null) return -1;
        for (int i = s.length() - 1; i >= 0; i--) {
            char c = s.charAt(i);
            if (c == '+' || c == '-') {
                // 只有出现在 T 之后、且后面至少还有 4 位数字的才可能是时区
                int tPos = s.indexOf('T');
                if (tPos >= 0 && i > tPos && s.length() - i >= 5) return i;
                return -1;
            }
            if (c == 'T') return -1;
        }
        return -1;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    public static String resetText(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String s = raw.trim();
        try {
            long ms;
            if (isAllDigits(s)) {
                ms = Long.parseLong(s);
                if (ms < 100000000000L) ms *= 1000;
            } else {
                ms = parseIsoMillis(s);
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
