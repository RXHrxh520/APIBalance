package asia.rxh.apibalance.debug;

import asia.rxh.apibalance.BuildConfig;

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
import java.nio.file.Path;

/** Debug 构建专用：把当前 Activity 的 View 树画成 PNG，便于无窗口模拟器核对 UI。 */
public final class DebugScreenshot {

    private DebugScreenshot() {
    }

    public static void capture(Activity activity, View view, String name) {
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
            if (safe.length() > 80) safe = safe.substring(0, 80);
            // 用 Path 归一化后确认仍落在 debug_screenshots 目录内，
            // 避免 Intent 传入的字符串被当成可控路径。
            Path base = dir.toPath().toRealPath();
            Path outPath = base.resolve(safe + ".png").normalize();
            if (!outPath.startsWith(base)) {
                Log.w("APIBalance", "debug screenshot: invalid name");
                return;
            }
            File out = outPath.toFile();
            try (FileOutputStream fos = new FileOutputStream(out)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }
            Log.i("APIBalance", "debug screenshot: " + out.getAbsolutePath());
        } catch (Throwable t) {
            Log.w("APIBalance", "debug screenshot failed", t);
        }
    }
}
