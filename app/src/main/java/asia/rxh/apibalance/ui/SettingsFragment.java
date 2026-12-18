package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.data.TokenUsageStore;
import asia.rxh.apibalance.debug.ProQuiz;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.SettingsCatalog;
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
    static final int REQ_PICK_PROVIDER = 3201;
    static final int REQ_THEME = 3202;

    public static SettingsFragment newInstance(String group) {
        return newInstance(group, null);
    }

    public static SettingsFragment newInstance(String group, String row) {
        SettingsFragment f = new SettingsFragment();
        Bundle b = new Bundle();
        b.putString("group", group);
        if (row != null) b.putString("row", row);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            groupFilter = args.getString("group");
            scrollRow = args.getString("row");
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
                // 整套界面（含底栏文案图标）要重建才生效
                try {
                    Intent it = new Intent(getActivity(), MainActivity.class);
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(it);
                    getActivity().finish();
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

    /** 按大分类过滤：只显示本分类的行，同时尊重专业模式的开关状态。 */
    /** 分类详情页标题显示当前分类名，别再一律写“设置”。 */
    void applyGroupTitle(View root) {
        if (root == null || groupFilter == null) return;
        int rid = 0;
        for (int i = 0; i < SettingsCatalog.GROUPS.length; i++) {
            if (SettingsCatalog.GROUPS[i].equals(groupFilter)) {
                rid = SettingsCatalog.GROUP_TITLES[i];
                break;
            }
        }
        View title = root.findViewById(R.id.tv_settings_title);
        if (rid == 0 || !(title instanceof TextView)) return;
        ((TextView) title).setText(rid);
    }

    void applyGroupFilter(View root) {
        if (root == null) return;
        final boolean filtering = groupFilter != null;
        String[] keep = filtering ? SettingsCatalog.rowsOf(groupFilter) : null;
        java.util.Set<String> keepSet = keep == null
                ? java.util.Collections.<String>emptySet()
                : new java.util.HashSet<String>(java.util.Arrays.asList(keep));
        String pkg = getActivity() == null ? "asia.rxh.apibalance" : getActivity().getPackageName();
        java.util.Set<String> always = java.util.Collections.emptySet();
        for (String name : SettingsCatalog.ALL_ROWS) {
            int rid = getResources().getIdentifier(name, "id", pkg);
            if (rid == 0) continue;
            View v = root.findViewById(rid);
            if (v == null) continue;
            boolean visible = !filtering || keepSet.contains(name) || always.contains(name);
            // 调试/崩溃工具入口恢复常驻：不再依赖永不开启的 debug 开关
            v.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
        if (filtering) {
            for (int i = 1; i <= 7; i++) {
                int sid = getResources().getIdentifier("sec_hdr_" + i, "id", pkg);
                if (sid == 0) continue;
                View sv = root.findViewById(sid);
                if (sv != null) sv.setVisibility(View.GONE);
            }
            int fid = getResources().getIdentifier("tv_oss_footer", "id", pkg);
            if (fid != 0) {
                View fv = root.findViewById(fid);
                if (fv != null) fv.setVisibility(View.GONE);
            }
        }
        // 分类页图标恢复旧版的固定多色；只表达分类，不跟随主题强调色。
        final int[] PALETTE_CAT = {0xFF6750A4, 0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B,
                0xFFEF4444, 0xFF8B5CF6, 0xFFEC4899, 0xFF14B8A6,
                0xFFF97316, 0xFF6366F1};
        String[] tint = SettingsCatalog.rowsOf(groupFilter);
        if (tint != null) {
            for (int i = 0; i < tint.length; i++) {
                int rid2 = getResources().getIdentifier(tint[i], "id", pkg);
                if (rid2 == 0) continue;
                View row = root.findViewById(rid2);
                if (!(row instanceof android.view.ViewGroup)) continue;
                android.view.ViewGroup g = (android.view.ViewGroup) row;
                for (int k = 0; k < g.getChildCount(); k++) {
                    View ch = g.getChildAt(k);
                    if (ch instanceof android.widget.ImageView) {
                        ThemeUtils.tintIconFixed((android.widget.ImageView) ch,
                                PALETTE_CAT[i % PALETTE_CAT.length]);
                        break;
                    }
                }
            }
        }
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
        final int id = getResources().getIdentifier(scrollRow, "id", getActivity().getPackageName());
        if (id == 0) return;
        final View target = root.findViewById(id);
        if (target == null) return;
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
        // 主题中心返回时不一定会重建 Fragment：整页刷色后，再按分类重刷图标阶梯。
        applyGroupFilter(v);
        ThemeUtils.apply(v);
        android.widget.Switch sw = v.findViewById(R.id.sw_lock);
        // 弹窗被返回键/点外部取消时，开关可能停在“开”但偏好没落盘；以实际状态为准。
        if (sw != null && sw.isChecked() && !PrivacyPrefs.isLockEnabled(getActivity())) {
            sw.setChecked(false);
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
