package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.test.InstrumentationTestCase;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Android 12 仪器测试：更新弹窗必须是一个正常宽度的卡片，而不是一条窄缝。
 *
 * 说明：这里直接走 UiDialog.showConfirm（与 UpdateChecker 弹更新框同一入口），
 * 不依赖 GitHub 网络，避免把网络波动算成 UI 失败。
 */
@SuppressWarnings("deprecation")
public class UpdateDialogLayoutTest extends InstrumentationTestCase {

    public void testUpdateDialogIsNotNarrowStrip() throws Exception {
        Intent intent = new Intent(getInstrumentation().getTargetContext(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Activity activity = getInstrumentation().startActivitySync(intent);
        getInstrumentation().waitForIdleSync();

        final Dialog[] holder = new Dialog[1];
        getInstrumentation().runOnMainSync(() -> {
            UiDialog.showConfirm(
                    activity,
                    "发现新版本",
                    "发现新版本 v9.9.9，当前版本 v1.5.5\n\n"
                            + "建议连接 Wi-Fi 下载；安装前请确认系统允许安装未知来源应用。",
                    "下载并安装",
                    "以后再说",
                    null,
                    null);
            holder[0] = UiDialog.activeDialogForTest();
        });
        getInstrumentation().waitForIdleSync();

        Dialog dialog = holder[0];
        assertNotNull("更新弹窗没有创建", dialog);
        assertTrue("更新弹窗没有显示", dialog.isShowing());

        // 等一帧布局完成后再量宽高
        View decor = dialog.getWindow().getDecorView();
        for (int i = 0; i < 40 && (decor.getWidth() == 0 || decor.getHeight() == 0); i++) {
            Thread.sleep(50);
            getInstrumentation().waitForIdleSync();
        }

        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        int shortSide = Math.min(dm.widthPixels, dm.heightPixels);
        int width = decor.getWidth();
        int height = decor.getHeight();

        // 正常宽度 = 屏幕短边 92%，但限制在 300–520dp。
        int shortDp = (int) (shortSide / dm.density);
        int expectedDp = Math.min(520, (int) (shortDp * 0.92f));
        int expectedPx = (int) (expectedDp * dm.density + 0.5f);

        assertTrue("弹窗宽度异常：实际 " + width + "px，预期约 " + expectedPx
                        + "px（屏幕短边 " + shortSide + "px）",
                Math.abs(width - expectedPx) <= shortSide * 0.05f);
        assertTrue("弹窗高度异常：" + height + "px",
                height >= (int) (160 * dm.density));

        TextView title = dialog.findViewById(R.id.dialog_title);
        TextView positive = dialog.findViewById(R.id.dialog_positive);
        assertNotNull(title);
        assertNotNull(positive);
        assertEquals(View.VISIBLE, title.getVisibility());
        assertEquals(View.VISIBLE, positive.getVisibility());
        assertEquals("发现新版本", title.getText().toString());

        saveScreenshot();

        dialog.dismiss();
        activity.finish();
    }

    private void saveScreenshot() throws Exception {
        Bitmap bitmap = getInstrumentation().getUiAutomation().takeScreenshot();
        assertNotNull("截图失败", bitmap);
        File dir = getInstrumentation().getTargetContext().getExternalFilesDir(null);
        assertNotNull("外部文件目录不可用", dir);
        File out = new File(dir, "update-dialog.png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        assertTrue("截图文件为空", out.length() > 0);
        // 让 CI 日志直接看到路径，便于 adb pull
        System.out.println("UPDATE_DIALOG_SCREENSHOT=" + out.getAbsolutePath());
        System.out.println("UPDATE_DIALOG_SIZE=" + bitmap.getWidth() + "x" + bitmap.getHeight());
    }
}
