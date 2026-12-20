package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.View;

import java.io.FileInputStream;
import java.io.InputStream;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.ImageStore;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.ThemeManager;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 主界面背景图：解码一次、缓存住，换图时异步重解。
 * 从 MainActivity 里搬出来，是因为它不该同时管导航、主题和位图解码。
 */
public final class BgSurface {

    private final Activity host;
    private String pathCache;
    private Drawable drawableCache;
    private boolean decoding;

    public BgSurface(Activity host) {
        this.host = host;
    }

    /** 应用自定义背景图；没配图就退回主题底色。 */
    public void apply() {
        View root = host.findViewById(R.id.container);
        if (root == null) return;
        String bgPath = AppPrefs.getBgPath(host);
        // 背景换了，ThemeUtils 缓存的原背景也要失效，否则下一轮刷色会把旧图/旧色放回来。
        root.setTag(R.id.tag_theme_orig_bg, null);
        if (bgPath == null || bgPath.trim().isEmpty()) {
            pathCache = null;
            drawableCache = null;
            root.setBackgroundColor(ThemeManager.spec(host).bg);
            return;
        }
        // 同一张图已经解过：直接挂回去，避免每次 onResume 重解码大图。
        if (bgPath.equals(pathCache) && drawableCache != null) {
            root.setBackground(drawableCache);
            return;
        }
        // 首帧还没有缓存时同步解一次，保证开屏就有背景图。
        if (pathCache == null) {
            Drawable first = decode(bgPath);
            if (first != null) {
                pathCache = bgPath;
                drawableCache = first;
                root.setBackground(first);
                return;
            }
        }
        // 换图/首次解码失败：先给主题底色，真正的解码放 IO 线程，回来再换。
        root.setBackgroundColor(ThemeManager.spec(host).bg);
        if (decoding) return;
        decoding = true;
        final String target = bgPath;
        AppExecutors.io().execute(() -> {
            final Drawable decoded = decode(target);
            host.runOnUiThread(() -> {
                decoding = false;
                if (!target.equals(AppPrefs.getBgPath(host))) return;
                pathCache = target;
                drawableCache = decoded;
                View container = host.findViewById(R.id.container);
                if (container != null && decoded != null) container.setBackground(decoded);
            });
        });
    }

    /** 解码背景图；失败返回 null，但不再无声：路径坏了要能在诊断日志里看到。 */
    private Drawable decode(String stored) {
        try {
            String localPath = ImageStore.localPathOf(stored);
            InputStream is = localPath != null
                    ? new FileInputStream(localPath)
                    : host.getContentResolver().openInputStream(Uri.parse(stored));
            if (is == null) return null;
            try {
                return Drawable.createFromStream(is, null);
            } finally {
                is.close();
            }
        } catch (Exception e) {
            Diag.w("BgSurface.decode", e);
            return null;
        }
    }
}