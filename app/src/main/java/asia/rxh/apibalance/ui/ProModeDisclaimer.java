/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.os.Build;

import asia.rxh.apibalance.R;

/**
 * 专业模式免责声明：开启专业模式前，用户必须完整阅读并明确同意本声明。
 * 设置页开关、引导页开关共用同一份文案与同意流程；帮助按钮只查看，不改变开关状态。
 */
final class ProModeDisclaimer {

    private ProModeDisclaimer() {
    }

    static void showForEnable(final Activity act, final Runnable onAgree) {
        if (act == null || act.isFinishing()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && act.isDestroyed()) return;
        UiDialog.showConfirm(act,
                act.getString(R.string.pro_mode_disclaimer_title),
                act.getString(R.string.pro_mode_disclaimer),
                act.getString(R.string.pro_mode_disclaimer_agree),
                act.getString(R.string.pro_mode_disclaimer_cancel),
                () -> {
                    if (act.isFinishing()) return;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1
                            && act.isDestroyed()) return;
                    if (onAgree != null) onAgree.run();
                },
                null);
    }

    static void showInfo(final Activity act) {
        if (act == null || act.isFinishing()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && act.isDestroyed()) return;
        UiDialog.showInfo(act,
                act.getString(R.string.pro_mode_disclaimer_title),
                act.getString(R.string.pro_mode_disclaimer));
    }
}