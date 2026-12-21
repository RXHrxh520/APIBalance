package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.util.NavAnim;
import asia.rxh.apibalance.util.Navigator;
import asia.rxh.apibalance.util.PressFeedback;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** 实验性功能开关：默认关闭，开启前统一弹出风险确认。 */
public class ExperimentalFragment extends Fragment {

    private boolean suppress;
    private View navRow;
    private TextView navValue;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_experimental, container, false);
        PageScaffold.install(getActivity(), view, getString(R.string.exp_title),
                v -> Navigator.up(this));

        LinearLayout rows = view.findViewById(R.id.exp_rows);
        if (rows != null) {
            addSwitchRow(rows, R.id.sw_md3, R.drawable.ic_n_palette, UiKit.PALETTE[0],
                    getString(R.string.exp_md3_title), getString(R.string.exp_md3_desc),
                    AppPrefs.isExperimentalMd3(getActivity()),
                    v -> AppPrefs.setExperimentalMd3(getActivity(), v));

            addSwitchRow(rows, R.id.sw_emergency, R.drawable.ic_shield, UiKit.PALETTE[3],
                    getString(R.string.exp_emergency_title), getString(R.string.exp_emergency_desc),
                    AppPrefs.isEmergencyBackup(getActivity()),
                    v -> AppPrefs.setEmergencyBackup(getActivity(), v));

            addSwitchRow(rows, R.id.sw_responsive, R.drawable.ic_n_tune, UiKit.PALETTE[1],
                    getString(R.string.exp_responsive_title), getString(R.string.exp_responsive_desc),
                    AppPrefs.isResponsiveSettings(getActivity()),
                    v -> AppPrefs.setResponsiveSettings(getActivity(), v));

            navValue = new TextView(getActivity());
            navValue.setId(R.id.tv_nav_position);
            navValue.setTextColor(ThemeUtils.accent(getActivity()));
            navValue.setTextSize(14f);
            navValue.setTypeface(null, Typeface.BOLD);
            navValue.setGravity(Gravity.CENTER_VERTICAL);

            UiKit.Row nav = UiKit.row(getActivity(), R.drawable.ic_switch_ui, UiKit.PALETTE[5],
                    getString(R.string.exp_nav_position_title), null, navValue, false);
            nav.view.setId(R.id.row_nav_position);
            navRow = nav.view;
            rows.addView(nav.view, UiKit.cardLp(getActivity(), 10));
            UiKit.clickable(nav.view, v -> {
                int pos = (AppPrefs.getSettingsNavPosition(getActivity()) + 1) % 4;
                AppPrefs.setSettingsNavPosition(getActivity(), pos);
                updateNavRow();
                // 只改偏好不会重排布局，必须立刻通知 Activity 应用新位置
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).applyNavBarPosition();
                }
            });
        }

        // 必须赋值后再刷新，修复首次进入本页时第四行当前值为空的旧问题
        updateNavRow();
        NavAnim.animateIn(view);
        ThemeUtils.apply(view);
        return view;
    }

    private void addSwitchRow(LinearLayout rows, int id, int iconRes, int color,
                              String title, String desc, boolean initial, BoolSetter setter) {
        Switch sw = new Switch(getActivity());
        sw.setId(id);
        UiKit.Row row = UiKit.row(getActivity(), iconRes, color, title, desc, sw, false);
        rows.addView(row.view, UiKit.cardLp(getActivity(), 10));
        // 整行可点：点卡片任意位置等同点开关，同时带统一按压缩放反馈
        row.view.setClickable(true);
        row.view.setFocusable(true);
        row.view.setOnClickListener(v -> sw.performClick());
        PressFeedback.attach(row.view);
        bindSwitch(sw, initial, setter);
    }

    private void bindSwitch(Switch sw, boolean initial, BoolSetter setter) {
        if (sw == null) return;
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((button, checked) -> {
            if (suppress) return;
            if (!checked) {
                setter.set(false);
                if (button.getId() == R.id.sw_responsive) {
                    updateNavRow();
                    // 关闭后重建界面，立即退回原来的单列设置页
                    if (getActivity() != null) getActivity().recreate();
                }
                return;
            }
            // 开启前先回弹，用户确认风险后再真正写入。
            suppress = true;
            button.setChecked(false);
            suppress = false;
            UiDialog.showConfirm(getActivity(),
                    getString(R.string.exp_risk_title),
                    getString(R.string.exp_risk_body),
                    getString(R.string.exp_risk_ok),
                    getString(R.string.h_004),
                    () -> {
                        setter.set(true);
                        suppress = true;
                        button.setChecked(true);
                        suppress = false;
                        if (button.getId() == R.id.sw_md3) {
                            ThemeUtils.apply(getView());
                        }
                        if (button.getId() == R.id.sw_responsive) {
                            updateNavRow();
                            // 打开后重建界面，平板/折叠屏立刻切到侧边或顶部导航
                            if (getActivity() != null) getActivity().recreate();
                        }
                    },
                    null);
        });
    }

    private void updateNavRow() {
        if (navRow != null) {
            navRow.setVisibility(AppPrefs.isResponsiveSettings(getActivity()) ? View.VISIBLE : View.GONE);
        }
        if (navValue != null) {
            int pos = AppPrefs.getSettingsNavPosition(getActivity());
            navValue.setText(pos == 1 ? getString(R.string.exp_nav_top)
                    : pos == 2 ? getString(R.string.exp_nav_left)
                    : pos == 3 ? getString(R.string.exp_nav_right)
                    : getString(R.string.exp_nav_bottom));
        }
    }

    private interface BoolSetter {
        void set(boolean value);
    }
}
