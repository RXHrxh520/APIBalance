package asia.rxh.apibalance.util;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.model.ProviderConfig;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import java.util.Calendar;
import java.util.TimeZone;

/**
 * 峰谷价趣味卡片（仅 DeepSeek 服务商展示）。
 *
 * 梁文峰 / 梁文谷是 DeepSeek 专属的谐音梗：峰时 = 梁文峰，空闲时段 = 梁文谷。
 * 其它服务商没有这套峰谷定价，因此 {@link #isApplicable(int)} 只对 DeepSeek 返回 true。
 *
 * 2026 年 8 月起 DeepSeek 现行峰谷规则（北京时间）：
 * - 高峰时段：周一至周五（不含法定节假日）09:00-12:00、14:00-18:00
 * - 空闲时段：其余时间，含周末与法定节假日全天；空闲价 = 高峰价一半
 */
public final class PeakOffpeak {

    private PeakOffpeak() {
    }

    /** 峰谷卡片只适用于 DeepSeek。 */
    public static boolean isApplicable(int providerId) {
        return providerId == ProviderConfig.PROVIDER_DEEPSEEK;
    }

    /** 当前是否处于 DeepSeek 高峰计费时段（按北京时间判断）。 */
    public static boolean isPeak() {
        return isPeak(Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai")));
    }

    /** 可注入时间，供单元测试固定到具体时刻。 */
    static boolean isPeak(Calendar c) {
        int month = c.get(Calendar.MONTH) + 1;
        int dayOfMonth = c.get(Calendar.DAY_OF_MONTH);
        int day = c.get(Calendar.DAY_OF_WEEK);

        boolean weekend = day == Calendar.SATURDAY || day == Calendar.SUNDAY;
        if (weekend) return false; // 周末全天空闲

        if (isPublicHoliday(month, dayOfMonth)) return false; // 法定节假日全天空闲

        int minutes = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        boolean morning = minutes >= 540 && minutes < 720;   // 09:00-12:00
        boolean afternoon = minutes >= 840 && minutes < 1080; // 14:00-18:00
        return morning || afternoon;
    }

    /**
     * 公历固定的法定节假日近似判断（全天视为空闲时段）。
     *
     * 注意：春节 / 清明 / 端午 / 中秋等农历节日日期逐年漂移，未联网或未内置历表时
     * 无法精确计算，这里只覆盖日期固定的公历节假日。已知误判：农历节日当天、
     * 以及调休上班的周末（会被当成空闲时段）。要修必须内置逐年放假安排表，
     * 不要用"猜"的日期，否则错误会比现在更具体、更难解释。
     */
    private static boolean isPublicHoliday(int month, int dayOfMonth) {
        if (month == 1 && dayOfMonth == 1) return true;          // 元旦
        if (month == 5 && dayOfMonth >= 1 && dayOfMonth <= 5) return true; // 劳动节
        if (month == 10 && dayOfMonth >= 1 && dayOfMonth <= 7) return true; // 国庆
        return false;
    }

    public static String name(android.content.Context c) {
        return isPeak() ? c.getString(R.string.g_015) : c.getString(R.string.g_016);
    }

    public static String iconText(android.content.Context c) {
        return isPeak() ? c.getString(R.string.g_017) : c.getString(R.string.g_018);
    }

    /** 当前时段可用的内置俏皮话；主题中心不应把峰时文案选到谷时卡片上。 */
    public static String[] quipsForCurrentPeriod(android.content.Context c) {
        return isPeak() ? peakQuips(c) : offPeakQuips(c);
    }

    /** 全部内置俏皮话（保留给需要展示完整列表的入口）。 */
    public static String[] allQuips(android.content.Context c) {
        String[] peak = peakQuips(c);
        String[] off = offPeakQuips(c);
        String[] out = new String[peak.length + off.length];
        System.arraycopy(peak, 0, out, 0, peak.length);
        System.arraycopy(off, 0, out, peak.length, off.length);
        return out;
    }

    /**
     * 卡片实际展示的文案：自定义文案优先，但如果它正好是“另一个时段”的内置文案，
     * 就不能继续显示，否则会出现“谷时卡片写着高峰”的矛盾。
     */
    public static String displayQuip(android.content.Context c) {
        String custom = AppPrefs.getCustomQuip(c);
        if (custom != null && !custom.trim().isEmpty()
                && !isQuipForOppositePeriod(c, custom.trim())) {
            return custom;
        }
        return quip(c);
    }

    private static boolean isQuipForOppositePeriod(android.content.Context c, String q) {
        String[] opposite = isPeak() ? offPeakQuips(c) : peakQuips(c);
        for (String item : opposite) {
            if (item.equals(q)) return true;
        }
        return false;
    }

    private static String[] peakQuips(android.content.Context c) {
        return new String[]{
                c.getString(R.string.g_019), c.getString(R.string.g_020),
                c.getString(R.string.g_021), c.getString(R.string.g_022),
                c.getString(R.string.g_023), c.getString(R.string.g_024),
                c.getString(R.string.g_043), c.getString(R.string.g_044),
                c.getString(R.string.g_045), c.getString(R.string.g_046),
                c.getString(R.string.g_047), c.getString(R.string.g_048)};
    }

    private static String[] offPeakQuips(android.content.Context c) {
        return new String[]{
                c.getString(R.string.g_025), c.getString(R.string.g_026),
                c.getString(R.string.g_027), c.getString(R.string.g_028),
                c.getString(R.string.g_029), c.getString(R.string.g_030),
                c.getString(R.string.g_049), c.getString(R.string.g_050),
                c.getString(R.string.g_051), c.getString(R.string.g_052),
                c.getString(R.string.g_053), c.getString(R.string.g_054)};
    }

    public static String quip(android.content.Context c) {
        String[] q = quipsForCurrentPeriod(c);
        return q[(int) (System.currentTimeMillis() / 1000 % q.length)];
    }
}
