package asia.rxh.apibalance.util;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;

import java.util.ArrayList;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.ui.MainActivity;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 桌面长按图标出现的快捷方式。
 * 主界面只负责在合适的时候喊一声，具体挂哪些项、图标用什么，集中在这里。
 */
public final class Shortcuts {

    public static final String ID_UNINSTALL = "uninstall_app";
    public static final String ID_QUICK_QUERY = "quick_query";

    private Shortcuts() {
    }

    public static void register(Activity a) {
        if (Build.VERSION.SDK_INT < 25) return; // 桌面快捷方式 API 25 才有
        try {
            ShortcutManager sm = a.getSystemService(ShortcutManager.class);
            if (sm == null) return;
            int max = sm.getMaxShortcutCountPerActivity();
            if (max <= 0) return;
            ShortcutInfo quick = new ShortcutInfo.Builder(a, ID_QUICK_QUERY)
                    .setShortLabel(a.getString(R.string.h_051))
                    .setLongLabel(a.getString(R.string.h_052))
                    .setIcon(Icon.createWithResource(a, R.drawable.ic_wallet))
                    .setIntent(new Intent(a, MainActivity.class)
                            .setAction(MainActivity.ACTION_QUICK_QUERY))
                    .build();
            ShortcutInfo uninstall = new ShortcutInfo.Builder(a, ID_UNINSTALL)
                    .setShortLabel(a.getString(R.string.uninstall_title))
                    .setLongLabel(a.getString(R.string.uninstall_title))
                    .setIcon(Icon.createWithResource(a, R.drawable.ic_warn))
                    .setIntent(new Intent(a, MainActivity.class)
                            .setAction(MainActivity.ACTION_UNINSTALL))
                    .build();
            ArrayList<ShortcutInfo> list = new ArrayList<>();
            // 先放「一键查余额」：部分桌面把快捷方式上限误报为 1，顺序靠前的不能丢。
            list.add(quick);
            if (max > 1) list.add(uninstall);
            sm.setDynamicShortcuts(list);
        } catch (Exception e) {
            Diag.w("Shortcuts.register", e);
        }
    }

    /** 恢复初始状态时要连动态快捷方式一起清掉，否则旧图标还挂在桌面上。 */
    public static void removeAll(Context c) {
        if (Build.VERSION.SDK_INT < 25) return;
        try {
            ShortcutManager sm = c.getSystemService(ShortcutManager.class);
            if (sm != null) sm.removeAllDynamicShortcuts();
        } catch (Throwable t) {
            Diag.w("Shortcuts.removeAll", t);
        }
    }
}