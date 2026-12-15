package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.util.SettingsMotion;
import asia.rxh.apibalance.util.Diag;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.util.DevGate;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

public class AboutFragment extends Fragment {

    /** 版本号那一行：截图回归需要在它上面模拟连点。 */
    private TextView versionView;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_about, container, false);

        TextView tvVersion = view.findViewById(R.id.tv_version);
        tvVersion.setText(getString(R.string.version_with_name, BuildConfig.VERSION_NAME));
        // 版本号连点 7 次打开隐藏的调试入口：以前这条路是死的，调试面板只能靠带参数启动。
        versionView = tvVersion;
        tvVersion.setClickable(true);
        tvVersion.setOnClickListener(v -> onVersionTapped());

        View top = view.findViewById(R.id.about_top);
        if (top != null) WindowInsetsUtil.applyTopInset(top);
        View back = view.findViewById(R.id.about_back);
        if (back != null) {
            back.setOnClickListener(v -> {
                if (getFragmentManager() != null) getFragmentManager().popBackStack();
            });
        }

        // GitHub 标志按官方规范只做黑白切换，不跟随主题强调色。
        ThemeUtils.applyBrandIcon(
                (android.widget.ImageView) view.findViewById(R.id.about_github_icon),
                R.drawable.ic_github);

        TextView tvRepo = view.findViewById(R.id.tv_repo);
        tvRepo.setTextColor(ThemeUtils.accent(getActivity()));
        tvRepo.setClickable(true);
        tvRepo.setFocusable(true);
        tvRepo.setOnClickListener(v2 -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/RXHrxh520/APIBalance")));
            } catch (Exception e) {
                Diag.w("AboutFragment.repo", e);
                if (getActivity() != null) {
                    android.widget.Toast.makeText(getActivity(), getString(R.string.link_open_failed),
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });


        TextView tvAgreement = view.findViewById(R.id.tv_agreement);
        if (tvAgreement != null) {
            tvAgreement.setOnClickListener(v -> UiDialog.showInfo(getActivity(),
                    getString(R.string.about_policy_user), getString(R.string.agreement_user)));
        }
        TextView tvPrivacy = view.findViewById(R.id.tv_privacy);
        if (tvPrivacy != null) {
            tvPrivacy.setOnClickListener(v -> UiDialog.showInfo(getActivity(),
                    getString(R.string.about_policy_privacy), getString(R.string.agreement_privacy)));
        }

        TextView tvLicense = view.findViewById(R.id.tv_license);
        if (tvLicense != null) {
            tvLicense.setOnClickListener(v -> UiDialog.showInfo(getActivity(),
                    getString(R.string.dep_section_license),
                    readAsset("licenses/APIBalance-LICENSE.txt") + "\n\n" +
                            readAsset("licenses/THIRD_PARTY_NOTICES.txt") + "\n\n" +
                            readAsset("licenses/Apache-2.0.txt")));
        }

        // 内容入场动画：淡入 + 上滑
        SettingsMotion.enterPage(view);

        ThemeUtils.apply(view);
        ThemeSpec spec = ThemeUtils.spec(getActivity());
        if (top != null) top.setBackgroundColor(spec.bg);
        if (back instanceof android.widget.ImageView) {
            ((android.widget.ImageView) back).setColorFilter(spec.textSecondary);
        }
        TextView title = view.findViewById(R.id.about_title);
        if (title != null) title.setTextColor(spec.textPrimary);

        // 仅 debug 包：截图回归用它模拟连点，走的是同一个点击监听。
        if (BuildConfig.DEBUG && getActivity() != null && getActivity().getIntent() != null) {
            final int taps = getActivity().getIntent().getIntExtra("taps", 0);
            if (taps > 0) {
                view.post(() -> {
                    for (int i = 0; i < taps; i++) tvVersion.callOnClick();
                });
            }
        }
        return view;
    }

    /** 版本号连点：前几次静默，剩三次开始提示，开启后给一次确认。 */
    private void onVersionTapped() {
        if (getActivity() == null) return;
        int left = DevGate.onClickVersion(getActivity());
        if (left == 0) {
            Toast.makeText(getActivity(), R.string.dev_enabled, Toast.LENGTH_SHORT).show();
        } else if (left <= 3) {
            Toast.makeText(getActivity(), getString(R.string.dev_taps_left, left),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private String readAsset(String name) {
        try (java.io.InputStream in = getActivity().getAssets().open(name);
             java.io.BufferedReader reader = new java.io.BufferedReader(
                     new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }
}
