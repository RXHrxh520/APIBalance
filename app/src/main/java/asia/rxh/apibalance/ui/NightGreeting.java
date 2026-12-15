package asia.rxh.apibalance.ui;

import android.app.Activity;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 深夜问候：一天最多一次，白天不打扰。
 * 原来塞在 MainActivity.onCreate 后面，跟导航、主题混在一起看不出来。
 */
public final class NightGreeting {

    private static final String PREFS_NAME = "balance_prefs";
    private static final String KEY_DAY = "night_greet_day";
    private static final int COUNT = 15;

    private NightGreeting() {
    }

    public static void showIfDue(Activity a) {
        try {
            int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            if (hour >= 5 && hour < 23) return;
            String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
            android.content.SharedPreferences p =
                    a.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE);
            if (today.equals(p.getString(KEY_DAY, ""))) return;
            p.edit().putString(KEY_DAY, today).apply();
            int idx = (int) (System.currentTimeMillis() % COUNT) + 1;
            int rid = a.getResources().getIdentifier("night_" + idx, "string", a.getPackageName());
            String text = rid == 0 ? a.getString(R.string.night_title) : a.getString(rid);
            UiDialog.showConfirm(a, a.getString(R.string.night_title), text,
                    a.getString(R.string.h_004), null, null, null);
        } catch (Throwable t) {
            Diag.w("NightGreeting", t);
        }
    }
}