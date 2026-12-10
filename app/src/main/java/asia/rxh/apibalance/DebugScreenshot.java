package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.util.Log;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;

/** Debug 构建专用：把当前 Activity 的 View 树画成 PNG，便于无窗口模拟器核对 UI。 */
final class DebugScreenshot {

    private DebugScreenshot() {
    }

    static void capture(Activity activity, View view, String name) {
        if (!BuildConfig.DEBUG || activity == null || view == null) return;
        try {
            if (view.getWidth() <= 0 || view.getHeight() <= 0) {
                Log.w("APIBalance", "debug screenshot: view not laid out");
                return;
            }
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(),
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            view.draw(canvas);

            File dir = new File(activity.getExternalFilesDir(null), "debug_screenshots");
            if (!dir.exists() && !dir.mkdirs()) {
                Log.w("APIBalance", "debug screenshot: mkdir failed");
                return;
            }
            String safe = name == null || name.trim().isEmpty()
                    ? "screen" : name.replaceAll("[^A-Za-z0-9._-]", "_");
            File out = new File(dir, safe + ".png");
            // 即使文件名被清洗过，也再确认最终路径确实是 debug_screenshots 的直接子文件，
            // 避免 CodeQL 把 Intent 传入的字符串当成可控路径。
            if (!dir.getCanonicalFile().equals(out.getCanonicalFile().getParentFile())) {
                Log.w("APIBalance", "debug screenshot: invalid name");
                return;
            }
            try (FileOutputStream fos = new FileOutputStream(out)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }
            Log.i("APIBalance", "debug screenshot: " + out.getAbsolutePath());
        } catch (Throwable t) {
            Log.w("APIBalance", "debug screenshot failed", t);
        }
    }
}
