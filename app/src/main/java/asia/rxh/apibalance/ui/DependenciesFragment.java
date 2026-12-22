package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.util.NavAnim;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/** 第三方依赖统计页：如实列出本项目使用的所有技术栈/依赖/许可。 */
public class DependenciesFragment extends Fragment {

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dependencies, container, false);

        ImageViewBtnBack(view);

        StringBuilder sb = new StringBuilder();
        sb.append(getString(R.string.f_001));
        sb.append("• v" + BuildConfig.VERSION_NAME + " (code " + BuildConfig.VERSION_CODE + ")\n\n");
        // ===== 构建工具链（全部来自 Gradle 注入的 BuildConfig）=====
        sb.append(getString(R.string.dep_section_build)).append("\n");
        sb.append("• JDK ").append(BuildConfig.BUILD_JDK).append(" (")
                .append(BuildConfig.BUILD_JDK_VENDOR).append(", ")
                .append(BuildConfig.BUILD_JDK_ARCH).append(")\n");
        sb.append("• Gradle ").append(BuildConfig.BUILD_GRADLE).append("\n");
        sb.append("• Android Gradle Plugin ").append(BuildConfig.BUILD_AGP).append("\n");
        sb.append("• Android SDK build-tools ").append(BuildConfig.BUILD_TOOLS)
                .append(" (aapt2 / d8 / zipalign)\n");
        sb.append(getString(R.string.dep_build_r8));

        // ===== 运行时依赖 =====
        sb.append(getString(R.string.dep_section_runtime)).append("\n");
        sb.append(getString(R.string.dep_runtime_okhttp, BuildConfig.OKHTTP_VERSION));
        sb.append(getString(R.string.dep_runtime_gson, BuildConfig.GSON_VERSION));
        sb.append(getString(R.string.dep_runtime_selfmade));

        // ===== 平台能力 =====
        sb.append(getString(R.string.dep_section_platform)).append("\n");
        sb.append("• Android API ").append(BuildConfig.COMPILE_SDK)
                .append(" (minSdk ").append(BuildConfig.MIN_SDK)
                .append(" / targetSdk ").append(BuildConfig.TARGET_SDK)
                .append(" / compileSdk ").append(BuildConfig.COMPILE_SDK).append(")\n");
        sb.append(getString(R.string.dep_platform_keystore));
        sb.append(getString(R.string.dep_platform_biometric));
        sb.append(getString(R.string.dep_platform_alarm));
        sb.append("• MediaStore / ShortcutManager / WindowManager / NotificationManager\n\n");

        // ===== 服务商接口（直接读取内置 ProviderCatalog，新增服务商无需改文案）=====
        sb.append(getString(R.string.dep_section_service)).append("\n");
        Context ctx = getActivity();
        for (ProviderConfig.Provider p : ProviderConfig.list()) {
            if (p.balanceUrl == null || p.balanceUrl.isEmpty()) continue;
            sb.append("• ").append(p.name).append("  GET ").append(p.balanceUrl)
                    .append(" (").append(authLabel(p.authType));
            if (ctx != null) sb.append(", ").append(p.localized(ctx).modeLabel);
            sb.append(")\n");
        }
        sb.append(getString(R.string.dep_svc_custom)).append("\n");

        // ===== 许可与合规 =====
        sb.append(getString(R.string.dep_section_license)).append("\n");
        sb.append(getString(R.string.dep_license_bsd));
        sb.append("• ").append(getString(R.string.dep_note_no_tracking)).append("\n");
        sb.append(getString(R.string.dep_license_fx));
        TextView tv = view.findViewById(R.id.tv_deps);
        tv.setText(sb.toString());

        NavAnim.animateIn(view);
        ThemeUtils.apply(view);
        return view;
    }

    /** 鉴权方式直接从 ProviderConfig 常量生成，避免服务商清单文案与代码脱节。 */
    private static String authLabel(int authType) {
        switch (authType) {
            case ProviderConfig.AUTH_BEARER:
                return "Bearer";
            case ProviderConfig.AUTH_X_API_KEY:
                return "X-API-Key";
            case ProviderConfig.AUTH_RAW:
                return "Raw Authorization";
            case ProviderConfig.AUTH_CODEX:
                return "Bearer + Account-Id";
            case ProviderConfig.AUTH_VOLC:
                return "AK|SK HMAC-SHA256";
            case ProviderConfig.AUTH_GLM:
                return "GLM key / id.secret JWT";
            case ProviderConfig.AUTH_COOKIE:
                return "Cookie";
            default:
                return "Auth " + authType;
        }
    }

    private void ImageViewBtnBack(final View view) {
        view.findViewById(R.id.btn_back).setOnClickListener(v -> {
            if (getActivity() != null && getFragmentManager().getBackStackEntryCount() > 0) {
                getFragmentManager().popBackStack();
            } else {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.switchTab(0);
            }
        });
    }
}
