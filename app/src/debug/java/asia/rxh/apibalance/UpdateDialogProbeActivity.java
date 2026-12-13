package asia.rxh.apibalance;

import asia.rxh.apibalance.ui.UiDialog;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.os.Bundle;
import android.widget.FrameLayout;

/**
 * 仅存在于 debug APK 的弹窗探针：Android 12 模拟器上直接展示更新弹窗，
 * 由 CI 用 uiautomator 测量实际窗口宽度并截图。release 包不会包含它。
 */
public class UpdateDialogProbeActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(new FrameLayout(this));
        UiDialog.showConfirm(
                this,
                "发现新版本",
                "发现新版本 v9.9.9，当前版本 v" + BuildConfig.VERSION_NAME + "\n\n"
                        + "建议连接 Wi-Fi 下载；安装前请确认系统允许安装未知来源应用。",
                "下载并安装",
                "以后再说",
                null,
                null);
    }
}
