/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.util;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;

import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

import asia.rxh.apibalance.BuildConfig;

/**
 * 判断当前安装包是不是「正式签名」的发布版。
 * 目的只有一个：开发人员入口、调试入口这类东西不该出现在发给别人的正式包里。
 * 不写死证书指纹——那样每次换 keystore 都要改代码，改用证书主体判断 debug 证书。
 */
public final class BuildSignature {

    private BuildSignature() {
    }

    /** 正式签名：非 debug 构建，且签名证书不是 Android 调试证书。 */
    public static boolean isReleaseSigned(Context c) {
        if (c == null || BuildConfig.DEBUG) return false;
        Signature[] sigs = signingCertificates(c);
        if (sigs == null || sigs.length == 0) return false;
        // 多渠道/轮换签名可能有多张证书，任意一张是调试证书就按调试包处理
        for (Signature s : sigs) {
            if (isDebugCertificate(s)) return false;
        }
        return true;
    }

    private static Signature[] signingCertificates(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            String pkg = c.getPackageName();
            PackageInfo info;
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
                if (info.signingInfo == null) return null;
                return info.signingInfo.hasMultipleSigners()
                        ? info.signingInfo.getApkContentsSigners()
                        : info.signingInfo.getSigningCertificateHistory();
            }
            info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES);
            return info.signatures;
        } catch (Throwable diagErr) {
            Diag.w("BuildSignature", diagErr);
            return null;
        }
    }

    private static boolean isDebugCertificate(Signature sig) {
        try {
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            X509Certificate cert = (X509Certificate) cf.generateCertificate(
                    new java.io.ByteArrayInputStream(sig.toByteArray()));
            String dn = cert.getSubjectX500Principal().getName();
            // Android SDK 自动生成的调试证书固定是 CN=Android Debug, O=Android, C=US
            return dn != null && dn.contains("CN=Android Debug");
        } catch (Throwable diagErr) {
            Diag.w("BuildSignature", diagErr);
            return false;
        }
    }
}