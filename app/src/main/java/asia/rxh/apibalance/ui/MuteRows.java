package asia.rxh.apibalance.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 「暂时不看更新」「暂时不看公告」这两行的全部交互：15 天、自定义日期、立即恢复。
 * 逻辑一样只是作用到不同的偏好键，抽出来后设置页只剩一行调用。
 */
public final class MuteRows {

    private MuteRows() {
    }

    public static void bind(Context c, View root, int rowId, int descId, boolean forUpdate) {
        final View row = root.findViewById(rowId);
        final TextView desc = root.findViewById(descId);
        if (row == null) return;
        refresh(c, desc, forUpdate);
        row.setOnClickListener(v -> {
            final String title = c.getString(forUpdate
                    ? R.string.mute_update_title : R.string.mute_notice_title);
            final String[] opts = {c.getString(R.string.mute_opt_15d),
                    c.getString(R.string.mute_opt_custom), c.getString(R.string.mute_opt_restore),
                    c.getString(R.string.dlg_cancel)};
            UiDialog.showActions(c, title, null, opts, index -> {
                if (index == 0) {
                    setUntil(c, forUpdate, System.currentTimeMillis() + 15L * 24L * 3600L * 1000L);
                    refresh(c, desc, forUpdate);
                } else if (index == 1) {
                    pickDate(c, desc, forUpdate);
                } else if (index == 2) {
                    setUntil(c, forUpdate, 0L);
                    refresh(c, desc, forUpdate);
                }
            });
        });
    }

    private static void setUntil(Context c, boolean forUpdate, long until) {
        if (forUpdate) {
            AppPrefs.setMuteUpdateUntil(c, until);
        } else {
            AppPrefs.setMuteNoticeUntil(c, until);
        }
        if (until > System.currentTimeMillis()) {
            String day = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    .format(new Date(until));
            Toast.makeText(c, c.getString(R.string.mute_toast_until, day),
                    Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(c, c.getString(R.string.mute_toast_restored),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private static void refresh(Context c, TextView desc, boolean forUpdate) {
        if (desc == null) return;
        long until = forUpdate ? AppPrefs.getMuteUpdateUntil(c) : AppPrefs.getMuteNoticeUntil(c);
        long left = until - System.currentTimeMillis();
        if (left > 0) {
            // 不足一天也按一天算，避免显示「还剩 0 天」却仍然屏蔽
            int days = (int) Math.ceil(left / (24.0 * 3600.0 * 1000.0));
            desc.setText(c.getString(R.string.mute_state_days, days));
        } else {
            desc.setText(c.getString(forUpdate
                    ? R.string.mute_update_desc : R.string.mute_notice_desc));
        }
    }

    /** 系统日期选择器：最早只能选今天，选完当天 23:59:59 解除。 */
    private static void pickDate(Context c, final TextView desc, final boolean forUpdate) {
        Calendar init = Calendar.getInstance();
        init.add(Calendar.DAY_OF_MONTH, 15);
        DatePickerDialog dlg = new DatePickerDialog(c, (picker, year, month, dayOfMonth) -> {
            Calendar pick = Calendar.getInstance();
            pick.set(year, month, dayOfMonth, 23, 59, 59);
            pick.set(Calendar.MILLISECOND, 0);
            if (pick.getTimeInMillis() <= System.currentTimeMillis()) {
                Toast.makeText(c, c.getString(R.string.mute_date_past), Toast.LENGTH_SHORT).show();
                return;
            }
            setUntil(c, forUpdate, pick.getTimeInMillis());
            refresh(c, desc, forUpdate);
        }, init.get(Calendar.YEAR), init.get(Calendar.MONTH), init.get(Calendar.DAY_OF_MONTH));
        dlg.setTitle(c.getString(R.string.mute_pick_date));
        dlg.getDatePicker().setMinDate(System.currentTimeMillis());
        dlg.show();
        TvFocus.installDialog(dlg);
    }
}