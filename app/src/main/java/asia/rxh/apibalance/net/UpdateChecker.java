package asia.rxh.apibalance.net;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.GhCache;
import asia.rxh.apibalance.service.UpdateFileProvider;
import asia.rxh.apibalance.ui.UiDialog;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.EnvChecker;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;

/** 检查 Release 并下载安装包：GitHub 优先，Gitee 作为国内兜底，两边取版本更高的那个。 */
public final class UpdateChecker {

    private static final String REPO_API = "https://api.github.com/repos/RXHrxh520/APIBalance/releases/latest";
    /** Gitee 是镜像发布地，GitHub 访问不通时用它兜底。 */
    private static final String GITEE_API = "https://gitee.com/api/v5/repos/RXHrxh520/APIBalance/releases/latest";
    private static final String REPO_URL = "https://github.com/RXHrxh520/APIBalance";
    /** 国内加速镜像；只做传输，下载后仍然强制校验签名。 */
    private static final String MIRROR_PRIMARY = "https://gh-proxy.com/";
    private static final long MAX_APK_BYTES = 200L * 1024 * 1024;

    private UpdateChecker() {
    }

    public static void check(final Context ctx, final boolean manual) {
        if (!BuildConfig.ENABLE_SELF_UPDATE) {
            if (manual && ctx != null) {
                android.widget.Toast.makeText(ctx.getApplicationContext(),
                        R.string.update_store_managed, android.widget.Toast.LENGTH_SHORT).show();
            }
            return;
        }
        // 用户主动点“检查更新”时不受屏蔽影响，自动检查才跳过
        if (!manual && asia.rxh.apibalance.data.AppPrefs.isUpdateMuted(ctx)) return;
        AppExecutors.io().execute(() -> {
            int resultCode = 0;
            String version = null;
            String apkUrl = null;
            boolean anyParsed = false;
            String[] sources = new String[]{REPO_API, GITEE_API};
            for (String api : sources) {
                try {
                    // 与公告共用 GhCache：自动检查按天缓存，用户手动点“检查更新”时强制刷新
                    String json = manual ? GhCache.refresh(ctx, api) : GhCache.get(ctx, api);
                    JSONObject obj = new JSONObject(json);
                    if (obj.optBoolean("prerelease", false)) continue;
                    String v = obj.optString("tag_name", null);
                    if (v == null || v.isEmpty()) continue;
                    anyParsed = true;
                    String u = findApkAsset(obj);
                    // 两个源都拿到就取版本更高的；版本相同优先 GitHub（下载可走镜像）
                    if (version == null || compareVersions(v, version) > 0) {
                        version = v;
                        apkUrl = u;
                    } else if (compareVersions(v, version) == 0
                            && (apkUrl == null || apkUrl.isEmpty()) && u != null && !u.isEmpty()) {
                        apkUrl = u;
                    }
                } catch (Exception sourceErr) {
                    // 单个源失败不影响另一个源，但要能看出是哪个源挂了。
                    Diag.w("UpdateChecker.source", sourceErr);
                    continue;
                }
            }
            resultCode = version != null ? 2 : (anyParsed ? 1 : 0);

            final int rc = resultCode;
            final String fv = version;
            final String fu = apkUrl;
            final String current = "v" + BuildConfig.VERSION_NAME;
            if (!(ctx instanceof android.app.Activity)) return;
            android.app.Activity act = (android.app.Activity) ctx;
            act.runOnUiThread(() -> {
                if (rc == 2) {
                    boolean isNew = fv != null && compareVersions(fv, current) > 0;
                    if (isNew) {
                        if (fu == null || fu.isEmpty()) {
                            UiDialog.showConfirm(act, act.getString(R.string.j_125),
                                    act.getString(R.string.j_127),
                                    act.getString(R.string.j_128), act.getString(R.string.j_016),
                                    () -> openRepo(act), null);
                            return;
                        }
                        UiDialog.showConfirm(act, act.getString(R.string.j_120),
                                act.getString(R.string.j_121) + fv + act.getString(R.string.j_122) + current
                                        + "\n\n" + act.getString(R.string.update_install_hint),
                                act.getString(R.string.update_download_install), act.getString(R.string.j_124),
                                () -> downloadAndInstall(act, fu), null);
                    } else if (manual) {
                        // 已经是最新版本，只需要一个「知道了」；不要多出一个取消键。
                        UiDialog.showInfo(act, act.getString(R.string.j_125),
                                act.getString(R.string.j_126) + current + ")");
                    }
                } else if (manual) {
                    if (rc == 1) {
                        UiDialog.showConfirm(act, act.getString(R.string.j_125),
                                act.getString(R.string.j_127),
                                act.getString(R.string.j_128), act.getString(R.string.j_016),
                                () -> openRepo(act), null);
                    } else {
                        UiDialog.showConfirm(act, act.getString(R.string.j_125),
                                act.getString(R.string.j_129),
                                act.getString(R.string.j_130), act.getString(R.string.j_016),
                                () -> check(ctx, true), null);
                    }
                }
            });
        });
    }

    /** 在 release 的 assets 里找 apk；GitHub 与 Gitee 的字段名一致。 */
    private static String findApkAsset(JSONObject obj) {
        JSONArray assets = obj.optJSONArray("assets");
        if (assets == null) return null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject a = assets.optJSONObject(i);
            if (a == null) continue;
            String name = a.optString("name", "");
            if (name.endsWith(".apk")) {
                String url = a.optString("browser_download_url", null);
                if (url != null && !url.isEmpty()) return url;
            }
        }
        return null;
    }

    private static void downloadAndInstall(final android.app.Activity act, final String url) {
        // Android 8+ 安装 APK 需要「未知来源」授权；没开就先引导，别等下载完才失败
        if (android.os.Build.VERSION.SDK_INT >= 26
                && !act.getPackageManager().canRequestPackageInstalls()) {
            android.widget.Toast.makeText(act, act.getString(R.string.update_need_install_perm),
                    android.widget.Toast.LENGTH_LONG).show();
            try {
                android.content.Intent i = new android.content.Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        android.net.Uri.parse("package:" + act.getPackageName()));
                act.startActivity(i);
            } catch (Throwable diagErr) {
                Diag.w("UpdateChecker", diagErr);
            }
            return;
        }
        if (url == null || !isAllowedHost(url)) {
            android.widget.Toast.makeText(act, act.getString(R.string.update_bad_url),
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        // 国内直连 GitHub 经常很慢，GitHub 的包优先走镜像；Gitee 的包本来就快，直连
        final String downloadUrl = url.startsWith("https://github.com/")
                ? MIRROR_PRIMARY + url : url;
        final float density = act.getResources().getDisplayMetrics().density;
        final android.app.Dialog dlg = new android.app.Dialog(act);
        android.widget.LinearLayout col = new android.widget.LinearLayout(act);
        col.setOrientation(android.widget.LinearLayout.VERTICAL);
        col.setPadding((int) (22 * density), (int) (20 * density),
                (int) (22 * density), (int) (18 * density));
        col.setBackgroundColor(ThemeUtils.cardBg(act));

        android.widget.TextView title = new android.widget.TextView(act);
        title.setText(act.getString(R.string.update_downloading));
        title.setTextColor(ThemeUtils.textPrimary(act));
        title.setTextSize(16);
        col.addView(title);

        final android.widget.ProgressBar bar = new android.widget.ProgressBar(
                act, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        final int dialogW = UiDialog.dialogWidth(act);
        col.setMinimumWidth(dialogW);
        int barW = Math.max((int) (220 * density), dialogW - (int) (44 * density));
        bar.setMinimumWidth(barW);
        android.widget.LinearLayout.LayoutParams blp = new android.widget.LinearLayout.LayoutParams(
                barW, (int) (7 * density));
        blp.topMargin = (int) (16 * density);
        col.addView(bar, blp);

        final android.widget.TextView tvPct = new android.widget.TextView(act);
        tvPct.setText("0%");
        tvPct.setTextColor(ThemeUtils.textSecondary(act));
        tvPct.setTextSize(12);
        android.widget.LinearLayout.LayoutParams tlp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = (int) (8 * density);
        col.addView(tvPct, tlp);

        WindowInsetsUtil.applyBottomInset(col);
        col.setBackgroundColor(0x00000000);
        dlg.setContentView(col, new android.view.ViewGroup.LayoutParams(
                dialogW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        dlg.setCancelable(true);
        // 下载框独立于 UiDialog，需显式设置窗口宽度。
        try {
            android.view.Window w = dlg.getWindow();
            if (w != null) {
                android.graphics.drawable.GradientDrawable bg =
                        new android.graphics.drawable.GradientDrawable();
                bg.setColor(ThemeUtils.cardBg(act));
                bg.setCornerRadius(18 * density);
                w.setBackgroundDrawable(bg);
                w.setGravity(android.view.Gravity.CENTER);
                w.setLayout(UiDialog.dialogWidth(act),
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        } catch (Throwable diagErr) {
            Diag.w("UpdateChecker", diagErr);
        }
        try {
            dlg.show();
        } catch (Throwable diagErr) {
            Diag.w("UpdateChecker", diagErr);
        }
        // show() 之后部分 ROM 会按 content 重新收紧窗口，这里再锁一次宽度。
        try {
            android.view.Window w = dlg.getWindow();
            if (w != null) {
                w.setGravity(android.view.Gravity.CENTER);
                w.setLayout(dialogW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            bar.requestLayout();
        } catch (Throwable diagErr) {
            Diag.w("UpdateChecker", diagErr);
        }

        AppExecutors.io().execute(() -> {
            File apk = new File(act.getCacheDir(), "update.apk");
            try {
                // 统一走 NetworkClient：自定义 DNS / 代理 / IP 协议偏好对更新下载同样生效。
                okhttp3.Request request = new okhttp3.Request.Builder()
                        .url(downloadUrl)
                        .header("User-Agent", "APIBalance/" + BuildConfig.VERSION_NAME)
                        .build();
                try (okhttp3.Response response = NetworkClient.http(act)
                        .newCall(request).execute()) {
                    if (!response.isSuccessful()) {
                        throw new java.io.IOException("HTTP " + response.code());
                    }
                    // 跟随重定向后再次校验域名，避免镜像 302 到非白名单主机。
                    if (!isAllowedHost(response.request().url().toString())) {
                        throw new java.io.IOException("redirect host not allowed");
                    }
                    long total = response.body() == null ? -1 : response.body().contentLength();
                    if (total > MAX_APK_BYTES) throw new java.io.IOException("apk too large");
                    if (response.body() == null) throw new java.io.IOException("empty body");
                    try (InputStream in = response.body().byteStream();
                         FileOutputStream os = new FileOutputStream(apk)) {
                        byte[] buf = new byte[8192];
                        long done = 0;
                        int lastPct = -1;
                        int n;
                        while ((n = in.read(buf)) != -1) {
                            done += n;
                            if (done > MAX_APK_BYTES) throw new java.io.IOException("apk too large");
                            os.write(buf, 0, n);
                            if (total > 0) {
                                final int pct = (int) (done * 100 / total);
                                if (pct != lastPct) {
                                    lastPct = pct;
                                    act.runOnUiThread(() -> {
                                        bar.setProgress(pct);
                                        tvPct.setText(pct + "%");
                                    });
                                }
                            }
                        }
                    }
                }
                if (!verifySignature(apk, act.getApplicationContext())) {
                    apk.delete();
                    act.runOnUiThread(() -> {
                        try { dlg.dismiss(); } catch (Throwable diagErr) { Diag.w("UpdateChecker", diagErr); }
                        android.widget.Toast.makeText(act, act.getString(R.string.update_sig_mismatch),
                                android.widget.Toast.LENGTH_LONG).show();
                    });
                    return;
                }
                act.runOnUiThread(() -> {
                    try { dlg.dismiss(); } catch (Throwable diagErr) { Diag.w("UpdateChecker", diagErr); }
                    try {
                        Intent install = new Intent(Intent.ACTION_VIEW);
                        install.setDataAndType(UpdateFileProvider.uriFor(apk),
                                "application/vnd.android.package-archive");
                        install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                                | Intent.FLAG_ACTIVITY_NEW_TASK);
                        act.startActivity(install);
                    } catch (Exception e) {
                        android.widget.Toast.makeText(act,
                                act.getString(R.string.update_manual_install),
                                android.widget.Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Throwable t) {
                apk.delete();
                act.runOnUiThread(() -> {
                    try { dlg.dismiss(); } catch (Throwable diagErr) { Diag.w("UpdateChecker", diagErr); }
                    android.widget.Toast.makeText(act, act.getString(R.string.update_fail),
                            android.widget.Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    /** 只允许 GitHub / Gitee 相关域名，防止 API 被篡改后把 APK 指向任意主机。 */
    static boolean isAllowedHost(String url) {
        try {
            return isAllowedHostName(Uri.parse(url).getHost());
        } catch (Throwable t) {
            return false;
        }
    }

    /** 域名白名单本体，单独抽出来方便单测（不依赖 Android 的 Uri）。 */
    static boolean isAllowedHostName(String host) {
        if (host == null) return false;
        host = host.toLowerCase(java.util.Locale.US);
        return host.equals("github.com")
                || host.equals("objects.githubusercontent.com")
                || host.endsWith(".githubusercontent.com")
                || host.equals("gh-proxy.com")
                || host.equals("ghfast.top")
                // Gitee 的下载会先 302 到 attach_files，再到 foruda.gitee.com 取文件
                || host.equals("gitee.com")
                || host.endsWith(".gitee.com");
    }

    /** 校验下载包的签名证书 SHA-256 与官方指纹一致。 */
    private static boolean verifySignature(File apk, Context ctx) {
        try {
            if (apk == null || !apk.isFile() || ctx == null) return false;
            PackageManager pm = ctx.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES
                    : PackageManager.GET_SIGNATURES;
            PackageInfo pi = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            if (pi == null) return false;
            Signature[] sigs;
            if (Build.VERSION.SDK_INT >= 28) {
                SigningInfo info = pi.signingInfo;
                sigs = info == null ? null : info.getApkContentsSigners();
            } else {
                sigs = pi.signatures;
            }
            if (sigs == null || sigs.length == 0) return false;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            // 多签名 / 证书轮换时，只要有一个签名对上官方指纹就算通过
            for (Signature sig : sigs) {
                byte[] d = md.digest(sig.toByteArray());
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < d.length; i++) {
                    if (i > 0) sb.append(':');
                    sb.append(String.format(java.util.Locale.US, "%02X", d[i]));
                }
                if (sb.toString().equalsIgnoreCase(EnvChecker.OFFICIAL_CERT_SHA256)) return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    static int compareVersions(String a, String b) {
        if (a == null || b == null) return 0;
        // 预发布后缀（1.5.9-beta.2）不能参与段比较，否则会被算成 1.5.9.2 而"更新"到测试版。
        String va = stripPreRelease(a).replaceAll("[^0-9.]", "");
        String vb = stripPreRelease(b).replaceAll("[^0-9.]", "");
        String[] pa = va.split("\\.");
        String[] pb = vb.split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            long na = parseSeg(i < pa.length ? pa[i] : "");
            long nb = parseSeg(i < pb.length ? pb[i] : "");
            if (na != nb) return na > nb ? 1 : -1;
        }
        return 0;
    }

    /** 砍掉版本号里的预发布/构建后缀；"release-1.5.5" 这种前缀不动，只有数字后的 - + 才算后缀。 */
    private static String stripPreRelease(String v) {
        int firstDigit = -1;
        for (int i = 0; i < v.length(); i++) {
            if (Character.isDigit(v.charAt(i))) {
                firstDigit = i;
                break;
            }
        }
        if (firstDigit < 0) return v;
        for (int i = firstDigit; i < v.length(); i++) {
            char ch = v.charAt(i);
            if (ch == '-' || ch == '+') return v.substring(0, i);
        }
        return v;
    }

    private static long parseSeg(String s) {
        if (s == null || s.isEmpty()) return 0;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void openRepo(android.app.Activity act) {
        try {
            act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)));
        } catch (Exception diagErr) {
            Diag.w("UpdateChecker", diagErr);
        }
    }
}

