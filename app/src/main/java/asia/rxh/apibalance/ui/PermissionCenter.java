/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;

/**
 * 权限中心 + 安全中心 / 数据备份入口（从 SettingsFragment 里拆出来的）。
 * 权限状态只读判断，缺哪项就把哪项列成可点的动作，不预选、不替用户点。
 */
public final class PermissionCenter {

    private PermissionCenter() {
    }

    public static void bind(final Activity act, final View view) {
        if (act == null || view == null) return;

        View btnSecurity = view.findViewById(R.id.btn_security_center);
        if (btnSecurity != null) {
            btnSecurity.setOnClickListener(v -> {
                try {
                    act.startActivity(new Intent(act, SecurityCenterActivity.class));
                } catch (Throwable diagErr) {
                    Diag.w("PermissionCenter", diagErr);
                }
            });
        }

        View btnBackup = view.findViewById(R.id.btn_backup);
        if (btnBackup != null) {
            btnBackup.setOnClickListener(v -> {
                try {
                    act.startActivity(new Intent(act, BackupActivity.class));
                } catch (Throwable diagErr) {
                    Diag.w("PermissionCenter", diagErr);
                }
            });
        }

        View btnPermissionCenter = view.findViewById(R.id.btn_permission_center);
        if (btnPermissionCenter != null) {
            btnPermissionCenter.setOnClickListener(v -> show(act));
        }
    }

    private static void show(final Activity act) {
        final Context ctx = act;
        boolean notifOk = true;
        if (Build.VERSION.SDK_INT >= 33) {
            notifOk = ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        boolean overlayOk = Settings.canDrawOverlays(ctx);
        boolean installOk = true;
        if (BuildConfig.ENABLE_SELF_UPDATE && Build.VERSION.SDK_INT >= 26) {
            installOk = ctx.getPackageManager().canRequestPackageInstalls();
        }

        StringBuilder sb = new StringBuilder();
        sb.append(act.getString(R.string.h_065)).append(' ')
                .append(notifOk ? act.getString(R.string.h_031) : act.getString(R.string.h_063)).append("\n");
        sb.append(act.getString(R.string.h_066)).append(' ')
                .append(overlayOk ? act.getString(R.string.h_031) : act.getString(R.string.h_063)).append("\n\n");
        sb.append(act.getString(R.string.h_067));

        final List<String> labels = new ArrayList<String>();
        final List<Integer> kinds = new ArrayList<Integer>();
        if (!notifOk) {
            labels.add(act.getString(R.string.perm_notif));
            kinds.add(0);
        }
        if (!overlayOk) {
            labels.add(act.getString(R.string.perm_overlay));
            kinds.add(1);
        }
        if (!installOk) {
            labels.add(act.getString(R.string.perm_install));
            kinds.add(3);
        }
        if (labels.isEmpty()) {
            UiDialog.showInfo(ctx, act.getString(R.string.perm_center_title), sb.toString());
            return;
        }
        // 权限状态用正文排版；未授予项列为操作，不预选。
        UiDialog.showPickerWithDesc(ctx, act.getString(R.string.perm_center_title),
                sb.toString(), labels.toArray(new String[0]), -1, pos -> {
                    if (pos < 0 || pos >= kinds.size()) return;
                    try {
                        switch (kinds.get(pos)) {
                            case 0:
                                if (Build.VERSION.SDK_INT >= 33) {
                                    act.requestPermissions(
                                            new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 6100);
                                }
                                break;
                            case 1:
                                act.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:" + ctx.getPackageName())));
                                break;
                            case 2:
                                if (Build.VERSION.SDK_INT >= 31) {
                                    act.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                            Uri.parse("package:" + ctx.getPackageName())));
                                }
                                break;
                            case 3:
                                if (Build.VERSION.SDK_INT >= 26) {
                                    act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                            Uri.parse("package:" + ctx.getPackageName())));
                                }
                                break;
                        }
                    } catch (Throwable diagErr) {
                        Diag.w("PermissionCenter", diagErr);
                    }
                });
    }
}