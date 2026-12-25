package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.data.TokenUsageStore;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.SettingsCatalog;
import asia.rxh.apibalance.model.SettingsRoute;
import asia.rxh.apibalance.net.FxRateFetcher;
import asia.rxh.apibalance.net.UpdateChecker;
import asia.rxh.apibalance.service.FloatingWindowService;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.Notifier;
import asia.rxh.apibalance.util.SettingsMotion;
import asia.rxh.apibalance.util.SystemAuth;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.TokenEstimator;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

public class SettingsFragment extends Fragment {

    /** 大分类标识。数据统一放在 SettingsCatalog，避免和设置首页各维护一份。 */
    public static final String[] GROUPS = SettingsCatalog.GROUPS;

    String groupFilter;
    private String scrollRow;
    private boolean pendingFloatGrant;
    private SettingsVisibility visibility;
    static final int REQ_PICK_PROVIDER = 3201;
    static final int REQ_THEME = 3202;

    public static SettingsFragment newInstance(String group) {
        return newInstance(group, null);
    }

    public static SettingsFragment newInstance(String group, String row) {
        SettingsFragment f = new SettingsFragment();
        String canonicalGroup = SettingsRoute.parse(group);
        if (SettingsCatalog.HOME.equals(canonicalGroup)) canonicalGroup = null;
        if (canonicalGroup == null) return f; // 调用方应先经 SettingsRoute 校验，脏路由不会走到这里
        Bundle b = new Bundle();
        b.putString("group", canonicalGroup);
        String canonicalRow = SettingsRoute.rowKey(canonicalGroup, row);
        if (canonicalRow != null) b.putString("row", canonicalRow);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            groupFilter = SettingsCatalog.normalizeGroup(args.getString("group"));
            scrollRow = SettingsRoute.rowKey(groupFilter, args.getString("row"));
        }
    }


    /** 绑定新增的隐私 / 外观行：锁定时间、验证方式、F2a、旧版开关。 */
    void bindExtraRows(View view) {
        View btnDelay = view.findViewById(R.id.btn_lock_delay);
        final TextView tvDelay = view.findViewById(R.id.tv_lock_delay_desc);
        if (btnDelay != null) {
            showDelay(tvDelay);
            btnDelay.setOnClickListener(v -> {
                final int[] mins = {0, 1, 5, 15, 30, 60};
                String[] opts = new String[mins.length];
                for (int i = 0; i < mins.length; i++) {
                    opts[i] = mins[i] == 0 ? getString(R.string.mins_always) : (mins[i] + " " + getString(R.string.mins_unit));
                }
                int cur = PrivacyPrefs.getLockDelay(getActivity());
                int sel = 0;
                for (int i = 0; i < mins.length; i++) if (mins[i] == cur) sel = i;
                UiDialog.showPicker(getActivity(), getString(R.string.lock_delay_title), opts, sel, which -> {
                    PrivacyPrefs.setLockDelay(getActivity(), mins[which]);
                    showDelay(tvDelay);
                });
            });
        }
        View btnMethod = view.findViewById(R.id.btn_lock_method);
        final TextView tvMethod = view.findViewById(R.id.tv_lock_method_desc);
        if (btnMethod != null) {
            showMethod(tvMethod);
            btnMethod.setOnClickListener(v -> {
                String[] opts = {getString(R.string.lock_method_app),
                        getString(R.string.lock_method_system)};
                int cur = PrivacyPrefs.getLockMethod(getActivity()) == 1 ? 1 : 0;
                UiDialog.showPickerWithDesc(getActivity(), getString(R.string.lock_method_title),
                        getString(R.string.lock_method_desc), opts, cur, which -> {
                            if (which == 1 && !SystemAuth.isDeviceSecure(getActivity())) {
                                android.widget.Toast.makeText(getActivity(),
                                        getString(R.string.lock_method_no_system),
                                        android.widget.Toast.LENGTH_LONG).show();
                                return;
                            }
                            PrivacyPrefs.setLockMethod(getActivity(), which);
                            if (which == 1) {
                                // 系统验证不需要再让用户记一套 App 密码；保留旧密码作为兜底。
                                PrivacyPrefs.setLockEnabled(getActivity(), true);
                            }
                            showMethod(tvMethod);
                        });
            });
        }
        View btnF2a = view.findViewById(R.id.btn_f2a);
        final TextView tvF2a = view.findViewById(R.id.tv_f2a_desc);
        if (btnF2a != null) {
            showF2a(tvF2a);
            btnF2a.setOnClickListener(v -> {
                final Runnable doSet = () -> UiDialog.showInputWithDesc(getActivity(),
                        getString(R.string.f2a_set_title), getString(R.string.f2a_set_hint),
                        getString(R.string.f2a_set_hint), "", code -> {
                            PrivacyPrefs.setF2a(getActivity(), code == null ? "" : code.trim());
                            showF2a(tvF2a);
                        });
                // 恢复代码等于一把备用钥匙，改它之前先过一遍锁屏密码
                if (PrivacyPrefs.hasPassword(getActivity())) {
                    UiDialog.showInputWithDesc(getActivity(),
                            getString(R.string.verify_pwd_title),
                            getString(R.string.verify_pwd_desc),
                            getString(R.string.f2a_row_hint), "", pw -> {
                                if (PrivacyPrefs.checkPassword(getActivity(), pw)) {
                                    doSet.run();
                                } else {
                                    android.widget.Toast.makeText(getActivity(),
                                            getString(R.string.verify_pwd_wrong),
                                            android.widget.Toast.LENGTH_SHORT).show();
                                }
                            });
                } else {
                    doSet.run();
                }
            });
        }
        View btnLegacy = view.findViewById(R.id.btn_legacy_toggle);
        final TextView tvLegacy = view.findViewById(R.id.tv_legacy_desc);
        if (btnLegacy != null) {
            showLegacy(btnLegacy, tvLegacy);
            btnLegacy.setOnClickListener(v -> {
                boolean toNew = AppPrefs.isLegacyUi(getActivity());
                AppPrefs.setLegacyUi(getActivity(), !toNew);
                android.widget.Toast.makeText(getActivity(),
                        getString(toNew ? R.string.legacy_switched_new : R.string.legacy_switched_old),
                        android.widget.Toast.LENGTH_SHORT).show();
                // 整套界面（含底栏文案图标）重建后生效；由 MainActivity 清理旧返回栈并
                // 直接落到目标模式的设置页，避免旧页面残留需要手动返回一次。
                try {
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).switchUiModeAndRecreate();
                    } else if (getActivity() != null) {
                        getActivity().recreate();
                    }
                } catch (Throwable diagErr) {
                    Diag.w("SettingsFragment", diagErr);
                }
            });
        }
    }

    private void showDelay(TextView tv) {
        if (tv == null) return;
        int m = PrivacyPrefs.getLockDelay(getActivity());
        tv.setText(m == 0 ? getString(R.string.mins_always) : (m + " " + getString(R.string.mins_unit)));
    }

    private void showMethod(TextView tv) {
        if (tv == null) return;
        tv.setText(PrivacyPrefs.getLockMethod(getActivity()) == 1
                ? getString(R.string.lock_method_system) : getString(R.string.lock_method_app));
    }

    private void showF2a(TextView tv) {
        if (tv == null) return;
        tv.setText(PrivacyPrefs.hasF2a(getActivity())
                ? getString(R.string.f2a_row_set) : getString(R.string.f2a_row_unset));
    }

    /** 旧版开关：这一行在旧版页面显示「返回新版」，在新版页面显示「返回旧版」。 */
    private void showLegacy(View row, TextView tv) {
        if (tv != null) tv.setText(getString(R.string.legacy_desc));
        try {
            View parent = (View) row;
            android.view.ViewGroup g = (android.view.ViewGroup) parent;
            for (int i = 0; i < g.getChildCount(); i++) {
                View child = g.getChildAt(i);
                if (child instanceof android.view.ViewGroup) {
                    android.view.ViewGroup inner = (android.view.ViewGroup) child;
                    for (int k = 0; k < inner.getChildCount(); k++) {
                        View t = inner.getChildAt(k);
                        if (t instanceof TextView && t.getId() != R.id.tv_legacy_desc) {
                            ((TextView) t).setText(AppPrefs.isLegacyUi(getActivity())
                                    ? getString(R.string.legacy_to_new) : getString(R.string.legacy_to_old));
                            return;
                        }
                    }
                }
            }
        } catch (Throwable diagErr) {
            Diag.w("SettingsFragment", diagErr);
        }
    }

    /** 分类详情页标题显示当前分类名，别再一律写“设置”。 */
    void applyGroupTitle(View root) {
        if (root == null || groupFilter == null) return;
        int idx = SettingsCatalog.groupIndexOf(groupFilter);
        View title = root.findViewById(R.id.tv_settings_title);
        if (idx < 0 || !(title instanceof TextView)) return;
        ((TextView) title).setText(SettingsCatalog.GROUP_TITLES[idx]);
    }

    /** 安装统一显隐控制器：分类、专业模式、搜索三者的状态只在这里合并。 */
    void installVisibility(View root) {
        if (root == null || getActivity() == null) return;
        visibility = SettingsVisibility.create(getActivity(), root, groupFilter);
        visibility.apply();
        tintGroupIcons(root);
    }

    SettingsVisibility visibility() {
        return visibility;
    }

    /** 专业模式切换或页面恢复后重新计算显隐，不直接改行 View 的状态。 */
    void refreshVisibility(View root) {
        if (visibility != null) visibility.apply();
    }

    /** 分类页图标使用固定多色阶梯，只表达分类，不跟随主题强调色。 */
    private void tintGroupIcons(View root) {
        if (root == null || groupFilter == null || getActivity() == null) return;
        final int[] palette = {0xFF6750A4, 0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B,
                0xFFEF4444, 0xFF8B5CF6, 0xFFEC4899, 0xFF14B8A6,
                0xFFF97316, 0xFF6366F1};
        int[] rowIds = SettingsCatalog.rowIdsOf(groupFilter);
        for (int i = 0; i < rowIds.length; i++) {
            View row = root.findViewById(rowIds[i]);
            if (!(row instanceof android.view.ViewGroup)) continue;
            android.view.ViewGroup g = (android.view.ViewGroup) row;
            for (int k = 0; k < g.getChildCount(); k++) {
                View ch = g.getChildAt(k);
                if (ch instanceof android.widget.ImageView) {
                    ThemeUtils.tintIconFixed((android.widget.ImageView) ch,
                            palette[i % palette.length]);
                    break;
                }
            }
        }
    }

    @Override
    public void onDestroyView() {
        visibility = null;
        super.onDestroyView();
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);
        SettingsBinder.bind(this, view);
        return view;
    }

    /** 视图回调里到处要 Context，空值判断集中一处；真正调用都发生在 onViewCreated 之后。 */
    android.content.Context requireCtx() {
        android.content.Context c = getActivity();
        return c != null ? c : getContext();
    }

    void bindStaggerRow(View view) {
        Switch sw = view.findViewById(R.id.sw_cat_animation);
        View row = view.findViewById(R.id.row_cat_animation);
        if (sw == null) return;
        sw.setChecked(AppPrefs.isSettingsStagger(getActivity()));
        sw.setOnCheckedChangeListener((b, on) -> AppPrefs.setSettingsStagger(getActivity(), on));
        if (row != null) row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
    }

    void bindBackGuardRow(View view) {
        Switch sw = view.findViewById(R.id.sw_back_guard);
        View row = view.findViewById(R.id.row_back_guard);
        if (sw == null) return;
        sw.setChecked(AppPrefs.isBackGuard(getActivity()));
        sw.setOnCheckedChangeListener((b, on) -> AppPrefs.setBackGuard(getActivity(), on));
        if (row != null) row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
    }

    void scrollToRequestedRow(View root) {
        if (scrollRow == null || scrollRow.isEmpty() || getActivity() == null) return;
        final int id = SettingsRoute.rowId(groupFilter, scrollRow);
        if (id == 0) return;
        final View target = root.findViewById(id);
        if (target == null || target.getVisibility() != View.VISIBLE) return;
        target.post(() -> target.requestFocus());
        View parent = (View) target.getParent();
        if (parent != null) parent.post(() -> {
            try {
                target.requestRectangleOnScreen(new android.graphics.Rect(0, 0, target.getWidth(),
                        target.getHeight()), true);
            } catch (Throwable diagErr) {
                Diag.w("SettingsFragment", diagErr);
            }
        });
    }


    /** 自定义背景选图结果：复制到应用私有目录后应用（B2 修复）。 */
    @Override
    public void onResume() {
        super.onResume();
        View v = getView();
        if (v == null || getActivity() == null) return;
        // 主题中心返回时不一定会重建 Fragment：整页刷色后，再重算一次可见性。
        refreshVisibility(v);
        ThemeUtils.apply(v);
        android.widget.Switch sw = v.findViewById(R.id.sw_lock);
        // 弹窗被返回键/点外部取消时，开关可能停在“开”但偏好没落盘；以实际状态为准。
        if (sw != null && sw.isChecked() && !PrivacyPrefs.isLockEnabled(getActivity())) {
            sw.setChecked(false);
        }
        android.widget.Switch swFloat = v.findViewById(R.id.sw_float);
        if (swFloat != null) {
            boolean canOverlay = FloatingWindowService.hasOverlayPermission(getActivity());
            boolean saved = AppPrefs.isFloatWin(getActivity());
            boolean want = (pendingFloatGrant && canOverlay) || (saved && canOverlay);
            if (pendingFloatGrant) pendingFloatGrant = false;
            if (saved && !canOverlay) {
                AppPrefs.setFloatWin(getActivity(), false);
                try { getActivity().stopService(new Intent(getActivity(), FloatingWindowService.class)); }
                catch (Throwable diagErr) { Diag.w("SettingsFragment", diagErr); }
                want = false;
            }
            if (swFloat.isChecked() != want) swFloat.setChecked(want);
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_PROVIDER && resultCode == android.app.Activity.RESULT_OK
                && data != null) {
            MainActivity act = (MainActivity) getActivity();
            if (act != null) act.onProviderPicked(
                    data.getIntExtra(ProviderCenterActivity.EXTRA_PICK, act.getCurrentProviderId()));
            return;
        }
        if (requestCode == REQ_THEME) {
            if (resultCode == android.app.Activity.RESULT_OK) {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.recreate();
            }
            return;
        }
    }

    /** 强制重启应用，使新图标/头像立即生效。 */
    void openOverlaySettings(MainActivity act) {
        pendingFloatGrant = true;
        android.net.Uri pkg = android.net.Uri.parse("package:" + act.getPackageName());
        try {
            act.startActivity(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg));
            return;
        } catch (Throwable diagErr) {
            Diag.w("SettingsFragment", diagErr);
        }
        try {
            act.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg));
            return;
        } catch (Throwable diagErr) {
            Diag.w("SettingsFragment", diagErr);
        }
        UiDialog.showConfirm(act, getString(R.string.perm_manual_title), getString(R.string.perm_manual_hint),
                getString(R.string.j_016), null, null, null);
    }



    /** 静音时段摘要：补齐前导零，并明确显示所选结束时间。 */



    /** 屏蔽行：显示剩余天数，点击可关闭 15 天、自定义截止日期或立即恢复。 */



    /** 系统日期选择器：最早只能选今天，选完当天 23:59:59 解除。 */

    /** 账户列表：当前账户带标记，末尾是“新增账户”。 */

    /** 新增账户：名字 + Key，保存后直接加密落到该服务商名下。 */


}
