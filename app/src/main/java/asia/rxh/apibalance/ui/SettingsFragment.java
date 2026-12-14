package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.data.TokenUsageStore;
import asia.rxh.apibalance.debug.ProQuiz;
import asia.rxh.apibalance.model.AccountManager;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.SettingsCatalog;
import asia.rxh.apibalance.net.FxRateFetcher;
import asia.rxh.apibalance.net.NetworkDns;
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
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

public class SettingsFragment extends Fragment {

    /** 大分类标识。数据统一放在 SettingsCatalog，避免和设置首页各维护一份。 */
    public static final String[] GROUPS = SettingsCatalog.GROUPS;

    private String groupFilter;
    private String scrollRow;
    private boolean proEnabled;
    private static final int REQ_PICK_PROVIDER = 3201;
    private static final int REQ_THEME = 3202;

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
    private void bindExtraRows(View view) {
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
    private void applyGroupFilter(View root) {
        if (root == null) return;
        if (groupFilter == null) return;
        String[] keep = SettingsCatalog.rowsOf(groupFilter);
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
            boolean visible = keepSet.contains(name) || always.contains(name);
            if ("btn_debug".equals(name)) {
                android.app.Activity a = getActivity();
                visible = visible && a instanceof MainActivity && ((MainActivity) a).isDebugEnabled();
            }
            v.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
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

        ImageView btnBack = view.findViewById(R.id.btn_back);
        View btnChangeKey = view.findViewById(R.id.btn_change_key);
        View btnSwitchProvider = view.findViewById(R.id.btn_switch_provider);
        View btnAccounts = view.findViewById(R.id.btn_accounts);
        View btnTheme = view.findViewById(R.id.btn_theme);
        if (btnTheme != null) {
            btnTheme.setOnClickListener(v -> startActivityForResult(
                    new android.content.Intent(getActivity(), ThemeCenterActivity.class), REQ_THEME));
        }
        View btnTimeout = view.findViewById(R.id.btn_timeout);
        View btnRetry = view.findViewById(R.id.btn_retry);
        TextView tvRetryDesc = view.findViewById(R.id.tv_retry_desc);
        View btnCurrency = view.findViewById(R.id.btn_currency);
        View btnClearData = view.findViewById(R.id.btn_clear_data);
        View btnTokenEst = view.findViewById(R.id.btn_token_est);
        View btnAdvancedNet = view.findViewById(R.id.btn_advanced_net);
        View btnFontSize = view.findViewById(R.id.btn_font_size);
        View btnExperimental = view.findViewById(R.id.btn_experimental);
        if (btnExperimental != null) {
            btnExperimental.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.showExperimentalFragment();
            });
        }
        TextView tvFontSize = view.findViewById(R.id.tv_font_size);
        View btnProxy = view.findViewById(R.id.btn_proxy);
        Switch swProxy = view.findViewById(R.id.sw_proxy);
        TextView tvProxyDesc = view.findViewById(R.id.tv_proxy_desc);
        View btnNetwork = view.findViewById(R.id.btn_network);
        TextView tvNetworkDesc = view.findViewById(R.id.tv_network_desc);
        TextView tvTimeoutDesc = view.findViewById(R.id.tv_timeout_desc);
        TextView tvCurrencyDesc = view.findViewById(R.id.tv_currency_desc);
        Switch swLock = view.findViewById(R.id.sw_lock);
        Switch swLockLimit = view.findViewById(R.id.sw_lock_limit);
        View rowLockLimit = view.findViewById(R.id.row_lock_limit);
        Switch swHideBalance = view.findViewById(R.id.sw_hide_balance);
        Switch swNoScreenshot = view.findViewById(R.id.sw_no_screenshot);
        Switch swNoNotify = view.findViewById(R.id.sw_no_notify);
        Switch swFloat = view.findViewById(R.id.sw_float);
        View rowFloat = view.findViewById(R.id.row_float);
        Switch swAlert = view.findViewById(R.id.sw_alert);
        Switch swAutoRefresh = view.findViewById(R.id.sw_auto_refresh);
        Switch swQuiet = view.findViewById(R.id.sw_quiet);
        Switch swSticky = view.findViewById(R.id.sw_sticky);
        TextView tvQuietDesc = view.findViewById(R.id.tv_quiet_desc);
        View rowQuiet = view.findViewById(R.id.row_quiet);
        View rowSticky = view.findViewById(R.id.row_sticky);
        TextView tvAlertDesc = view.findViewById(R.id.tv_alert_desc);
        View rowAlert = view.findViewById(R.id.row_alert);
        View rowAutoRefresh = view.findViewById(R.id.row_auto_refresh);
        View rowLock = view.findViewById(R.id.row_lock);
        View rowHideBalance = view.findViewById(R.id.row_hide_balance);
        View rowNoScreenshot = view.findViewById(R.id.row_no_screenshot);
        View rowNoNotify = view.findViewById(R.id.row_no_notify);
        TextView tvThemeMode = view.findViewById(R.id.tv_theme_mode);
        View btnLang = view.findViewById(R.id.btn_lang);
        TextView tvLangDesc = view.findViewById(R.id.tv_lang_desc);
        View btnOnboarding = view.findViewById(R.id.btn_onboarding);
        View rowProMode = view.findViewById(R.id.row_pro_mode);
        Switch swProMode = view.findViewById(R.id.sw_pro_mode);
        View btnProHelp = view.findViewById(R.id.btn_pro_help);
        View btnPermissionCenter = view.findViewById(R.id.btn_permission_center);
        View rowAutoDark = view.findViewById(R.id.row_auto_dark);
        Switch swAutoDark = view.findViewById(R.id.sw_auto_dark);
        TextView tvAutoDarkDesc = view.findViewById(R.id.tv_auto_dark_desc);
        View rowAutoLock = view.findViewById(R.id.row_auto_lock);
        TextView tvAutoLockDesc = view.findViewById(R.id.tv_auto_lock_desc);
        View btnAbout = view.findViewById(R.id.btn_about);
        View btnDeps = view.findViewById(R.id.btn_deps);
        View btnUpdate = view.findViewById(R.id.btn_update);
        View btnDebug = view.findViewById(R.id.btn_debug);
        TextView tvCurrentProvider = view.findViewById(R.id.tv_current_provider);

        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            if (btnDebug != null) {
                btnDebug.setVisibility(activity.isDebugEnabled() ? View.VISIBLE : View.GONE);
            }
            if (tvCurrentProvider != null) {
                tvCurrentProvider.setText(getString(R.string.current_provider, ProviderConfig.get(activity.getCurrentProviderId()).name));
            }
            if (tvTimeoutDesc != null) {
                tvTimeoutDesc.setText(timeoutSummary());
            }
            if (tvCurrencyDesc != null) {
                int cm = AppPrefs.getDisplayCurrency(getActivity());
                tvCurrencyDesc.setText(cm == 1 ? "CNY" : cm == 2 ? "USD" : getString(R.string.j_005));
            }
        }

        btnBack.setOnClickListener(v -> {
            // 先回上一级；已经是最外层才回余额页
            if (getActivity() != null && getFragmentManager().getBackStackEntryCount() > 0) {
                getFragmentManager().popBackStack();
                return;
            }
            MainActivity act = (MainActivity) getActivity();
            if (act != null) act.switchTab(0);
        });

        if (swAlert != null) {
            swAlert.setChecked(AppPrefs.isAlertEnabled(getActivity()));
            swAlert.setOnCheckedChangeListener((b, isChecked) -> AppPrefs.setAlertEnabled(getActivity(), isChecked));
            if (rowAlert != null) {
                rowAlert.setOnClickListener(v -> {
                    MainActivity act = (MainActivity) getActivity();
                    if (act == null) return;
                    final String[] opts = {"5", "10", "20", "50", "100"};
                    int sel = 1;
                    double cur = AppPrefs.getAlertThreshold(act);
                    for (int i = 0; i < opts.length; i++) {
                        if ((int) cur == Integer.parseInt(opts[i])) { sel = i; break; }
                    }
                    UiDialog.showPickerWithDesc(act, getString(R.string.j_006),
                            getString(R.string.j_007), opts, sel, w -> {
                        AppPrefs.setAlertThreshold(act, Integer.parseInt(opts[w]));
                        if (tvAlertDesc != null) tvAlertDesc.setText(getString(R.string.j_008) + opts[w]);
                    });
                });
            }
        }
        if (swAutoRefresh != null) {
            swAutoRefresh.setChecked(AppPrefs.isAutoRefresh(getActivity()));
            if (rowAutoRefresh != null) {
                rowAutoRefresh.setOnClickListener(v -> AdvancedNetworkPanel.show(getActivity(), () -> {
                    if (swAutoRefresh != null && getActivity() != null) {
                        swAutoRefresh.setChecked(AppPrefs.isAutoRefresh(getActivity()));
                    }
                }));
            }
            swAutoRefresh.setOnCheckedChangeListener((b, isChecked) -> {
                if (isChecked && AppPrefs.getRefreshIntervalSec(getActivity()) < 60) {
                    AppPrefs.setRefreshIntervalSec(getActivity(), 3600);
                }
                AppPrefs.setAutoRefresh(getActivity(), isChecked);
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.scheduleAutoRefresh(isChecked);
            });
        }

        if (swQuiet != null) {
            swQuiet.setChecked(AppPrefs.isQuietEnabled(getActivity()));
            if (tvQuietDesc != null) {
                tvQuietDesc.setText(quietSummary(getActivity()));
            }
            swQuiet.setOnCheckedChangeListener((b, isChecked) -> AppPrefs.setQuietEnabled(getActivity(), isChecked));
            if (rowQuiet != null) {
                rowQuiet.setOnClickListener(v -> {
                    MainActivity act = (MainActivity) getActivity();
                    if (act == null) return;
                    // 开始时间 00:00–23:00；结束时间 01:00–24:00。多出的 24:00 是完整的全天结束点，0:00–24:00 才真的覆盖 24 小时。
                    String[] startHours = new String[24];
                    String[] endHours = new String[24];
                    for (int i = 0; i < 24; i++) {
                        startHours[i] = hourLabel(i);
                        endHours[i] = hourLabel(i + 1);
                    }
                    int endSel = Math.max(0, Math.min(23, AppPrefs.getQuietEnd(act) - 1));
                    UiDialog.showPickerWithDesc(act, getString(R.string.j_010),
                            getString(R.string.j_011), startHours, AppPrefs.getQuietStart(act), start -> {
                        AppPrefs.setQuietStart(act, start);
                        UiDialog.showPickerWithDesc(act, getString(R.string.j_012),
                                getString(R.string.j_011), endHours, endSel, end -> {
                            AppPrefs.setQuietEnd(act, end + 1);
                            if (tvQuietDesc != null) {
                                tvQuietDesc.setText(quietSummary(act));
                            }
                        });
                    });
                });
            }
        }
        if (swSticky != null) {
            swSticky.setChecked(AppPrefs.isStickyNotify(getActivity()));
            if (rowSticky != null) rowSticky.setOnClickListener(v -> swSticky.setChecked(!swSticky.isChecked()));
            swSticky.setOnCheckedChangeListener((b, isChecked) -> {
                AppPrefs.setStickyNotify(getActivity(), isChecked);
                MainActivity act = (MainActivity) getActivity();
                if (act != null) {
                    if (isChecked) act.showStickyNotify();
                    else Notifier.cancelSticky(act);
                }
            });
        }

        if (swFloat != null) {
            swFloat.setChecked(AppPrefs.isFloatWin(getActivity()));
            if (rowFloat != null) rowFloat.setOnClickListener(v -> swFloat.setChecked(!swFloat.isChecked()));
            swFloat.setOnCheckedChangeListener((b, isChecked) -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                if (isChecked) {
                    if (android.os.Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(act)) {
                        UiDialog.showConfirm(act, getString(R.string.j_013),
                                getString(R.string.j_014),
                                getString(R.string.j_015), getString(R.string.j_016),
                                () -> openOverlaySettings(act), () -> swFloat.setChecked(false));
                    } else {
                        act.startService(new Intent(act, FloatingWindowService.class));
                    }
                } else {
                    act.stopService(new Intent(act, FloatingWindowService.class));
                }
                AppPrefs.setFloatWin(act, isChecked);
            });
        }

        if (swLockLimit != null) {
            swLockLimit.setChecked(AppPrefs.isLockLimitEnabled(getActivity()));
            swLockLimit.setOnCheckedChangeListener((b, isChecked) ->
                    AppPrefs.setLockLimitEnabled(getActivity(), isChecked));
            if (rowLockLimit != null) {
                rowLockLimit.setOnClickListener(v -> swLockLimit.setChecked(!swLockLimit.isChecked()));
            }
        }
        if (swLock != null) {
            swLock.setChecked(PrivacyPrefs.isLockEnabled(getActivity()));
            swLock.setOnCheckedChangeListener((b, isChecked) -> {
                if (isChecked) {
                    // 系统锁屏模式不需要再设一套 App 密码，直接启用，避免“设完密码又卡在验证页”。
                    if (PrivacyPrefs.getLockMethod(getActivity()) == 1) {
                        PrivacyPrefs.setLockEnabled(getActivity(), true);
                        MainActivity a2 = (MainActivity) getActivity();
                        if (a2 != null) {
                            a2.applyPrivacyFlags();
                            a2.showLockFragment();
                        }
                        return;
                    }
                    // 打开开关立刻生效：没设过密码的先引导设置，然后马上弹锁界面，不必等重启
                    if (!PrivacyPrefs.hasPassword(getActivity())) {
                        UiDialog.showPasswordWithDesc(getActivity(), getString(R.string.j_lock_set_title),
                                null, getString(R.string.j_lock_set_hint), "", pw -> {
                                    if (pw == null || pw.length() < 4) {
                                        swLock.setChecked(false);
                                        return;
                                    }
                                    final android.app.Activity act = getActivity();
                                    if (act == null) return;
                                    // 600k 次 PBKDF2 放后台，避免设置密码时整页卡住。
                                    new Thread(() -> {
                                        PrivacyPrefs.setPassword(act, pw);
                                        act.runOnUiThread(() -> {
                                            if (getActivity() == null) return;
                                            if (!PrivacyPrefs.hasPassword(getActivity())) {
                                                swLock.setChecked(false);
                                                android.widget.Toast.makeText(getActivity(),
                                                        getString(R.string.lock_set_failed),
                                                        android.widget.Toast.LENGTH_SHORT).show();
                                                return;
                                            }
                                            PrivacyPrefs.setLockEnabled(getActivity(), true);
                                            MainActivity a2 = (MainActivity) getActivity();
                                            if (a2 != null) {
                                                a2.applyPrivacyFlags();
                                                a2.showLockFragment();
                                            }
                                        });
                                    }, "settings-lock-set").start();
                                });
                    } else {
                        PrivacyPrefs.setLockEnabled(getActivity(), true);
                        MainActivity a2 = (MainActivity) getActivity();
                        if (a2 != null) {
                            a2.applyPrivacyFlags();
                            a2.showLockFragment();
                        }
                    }
                } else {
                    PrivacyPrefs.setLockEnabled(getActivity(), false);
                    MainActivity a2 = (MainActivity) getActivity();
                    if (a2 != null) a2.applyPrivacyFlags();
                }
            });
        }
        if (swHideBalance != null) {
            swHideBalance.setChecked(PrivacyPrefs.isHideBalance(getActivity()));
            swHideBalance.setOnCheckedChangeListener((b, isChecked) -> PrivacyPrefs.setHideBalance(getActivity(), isChecked));
        }
        if (swNoScreenshot != null) {
            swNoScreenshot.setChecked(AppPrefs.noScreenshot(getActivity()));
            swNoScreenshot.setOnCheckedChangeListener((b, isChecked) -> {
                AppPrefs.setNoScreenshot(getActivity(), isChecked);
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.applyPrivacyFlags();
            });
        }
        if (swNoNotify != null) {
            swNoNotify.setChecked(AppPrefs.noNotify(getActivity()));
            swNoNotify.setOnCheckedChangeListener((b, isChecked) -> AppPrefs.setNoNotify(getActivity(), isChecked));
        }

        if (btnLang != null && tvLangDesc != null) {
            int lang0 = AppPrefs.getLanguage(getActivity());
            tvLangDesc.setText(lang0 == 1 ? getString(R.string.j_017) : lang0 == 2 ? "English"
                    : lang0 == 3 ? getString(R.string.lang_trad) : lang0 == 4 ? getString(R.string.lang_meow)
                    : lang0 == 5 ? getString(R.string.lang_eo) : getString(R.string.str_026));
            btnLang.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                String[] opts = {getString(R.string.j_018), getString(R.string.j_017), "English",
                        getString(R.string.lang_trad), getString(R.string.lang_meow), getString(R.string.lang_eo)};
                int sel = AppPrefs.getLanguage(act);
                UiDialog.showPickerWithDesc(act, getString(R.string.j_019),
                        getString(R.string.j_020), opts, sel == 0 ? 0 : sel, w -> {
                    AppPrefs.setLanguage(act, w);
                    act.recreate();
                });
            });
        }

        if (btnOnboarding != null) {
            btnOnboarding.setOnClickListener(v -> {
                AppPrefs.setOnboardingDone(getActivity(), false);
                android.content.Intent oi = new android.content.Intent(getActivity(), OnboardingActivity.class);
                oi.putExtra("from_start", true);
                oi.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(oi);
            });
        }

        // 专业模式：关闭后只保留账户与基础个性化，隐藏高级项
        if (rowProMode != null && swProMode != null) {
            final View[] proViews = { btnAdvancedNet, btnProxy, btnNetwork, btnDebug, btnDeps,
                    btnTokenEst, rowNoScreenshot, rowNoNotify, rowAutoDark, rowAutoLock };
            final View rootView = view;
            final java.util.function.Consumer<Boolean> applyPro = on -> {
                proEnabled = on;
                for (View pv : proViews) {
                    if (pv == null) continue;
                    if (on) {
                        pv.setVisibility(View.VISIBLE);
                        pv.setAlpha(0f);
                        pv.animate().alpha(1f).setStartDelay(40L * java.util.Arrays.asList(proViews).indexOf(pv))
                                .setDuration(240).start();
                    } else {
                        pv.animate().alpha(0f).setDuration(150)
                                .withEndAction(() -> pv.setVisibility(View.GONE)).start();
                    }
                }
                if (groupFilter != null) applyGroupFilter(rootView);
            };
            boolean proOn = AppPrefs.isProMode(getActivity());
            swProMode.setChecked(proOn);
            applyPro.accept(proOn);
            rowProMode.setOnClickListener(v -> swProMode.setChecked(!swProMode.isChecked()));
            swProMode.setOnCheckedChangeListener((b, isChecked) -> {
                if (isChecked && !AppPrefs.isProMode(getActivity())) {
                    // 开启专业模式前先答 5 道 API 安全小测验
                    swProMode.setChecked(false);
                    ProQuiz.start(getActivity(), () -> {
                        AppPrefs.setProMode(getActivity(), true);
                        swProMode.setChecked(true);
                        applyPro.accept(true);
                    });
                    return;
                }
                AppPrefs.setProMode(getActivity(), isChecked);
                applyPro.accept(isChecked);
            });
            if (btnProHelp != null) {
                btnProHelp.setOnClickListener(v -> UiDialog.showConfirm(getActivity(),
                        getString(R.string.pro_mode_title), getString(R.string.pro_mode_help),
                        getString(R.string.j_016), null, null, null));
            }
        }

        if (btnPermissionCenter != null) {
        View btnSecurity = view.findViewById(R.id.btn_security_center);
        if (btnSecurity != null) {
            btnSecurity.setOnClickListener(v -> {
                if (getActivity() == null) return;
                startActivity(new android.content.Intent(getActivity(), SecurityCenterActivity.class));
            });
        }

        View btnBackup = view.findViewById(R.id.btn_backup);
        if (btnBackup != null) {
            btnBackup.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(getActivity(), BackupActivity.class));
                } catch (Throwable diagErr) {
                    Diag.w("SettingsFragment", diagErr);
                }
            });
        }

        btnPermissionCenter.setOnClickListener(v -> {
                final android.content.Context ctx = getActivity();
                if (ctx == null) return;
                boolean notifOk = true;
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    notifOk = ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                            == android.content.pm.PackageManager.PERMISSION_GRANTED;
                }
                boolean overlayOk = android.provider.Settings.canDrawOverlays(ctx);
                boolean installOk = true;
                if (android.os.Build.VERSION.SDK_INT >= 26) {
                    installOk = ctx.getPackageManager().canRequestPackageInstalls();
                }
                StringBuilder sb = new StringBuilder();
                sb.append(getString(R.string.h_065)).append(' ')
                        .append(notifOk ? getString(R.string.h_031) : getString(R.string.h_063)).append("\n");
                sb.append(getString(R.string.h_066)).append(' ')
                        .append(overlayOk ? getString(R.string.h_031) : getString(R.string.h_063)).append("\n\n");
                sb.append(getString(R.string.h_067));

                final java.util.List<String> labels = new java.util.ArrayList<String>();
                final java.util.List<Integer> kinds = new java.util.ArrayList<Integer>();
                if (!notifOk) { labels.add(getString(R.string.perm_notif)); kinds.add(0); }
                if (!overlayOk) { labels.add(getString(R.string.perm_overlay)); kinds.add(1); }
                if (!installOk) { labels.add(getString(R.string.perm_install)); kinds.add(3); }
                if (labels.isEmpty()) {
                    UiDialog.showInfo(ctx, getString(R.string.perm_center_title), sb.toString());
                    return;
                }
                // 权限状态用正文排版；未授予项列为操作，不预选。
                UiDialog.showPickerWithDesc(ctx, getString(R.string.perm_center_title),
                        sb.toString(), labels.toArray(new String[0]), -1, pos -> {
                            if (pos < 0 || pos >= kinds.size()) return;
                            try {
                                switch (kinds.get(pos)) {
                                    case 0:
                                        requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 6100);
                                        break;
                                    case 1:
                                        startActivity(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                android.net.Uri.parse("package:" + ctx.getPackageName())));
                                        break;
                                    case 2:
                                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                                            startActivity(new android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                    android.net.Uri.parse("package:" + ctx.getPackageName())));
                                        }
                                        break;
                                    case 3:
                                        if (android.os.Build.VERSION.SDK_INT >= 26) {
                                            startActivity(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                    android.net.Uri.parse("package:" + ctx.getPackageName())));
                                        }
                                        break;
                                }
                            } catch (Throwable diagErr) {
                                Diag.w("SettingsFragment", diagErr);
                            }
                        });
            });
        }

        if (rowAutoDark != null && swAutoDark != null) {
            swAutoDark.setChecked(AppPrefs.isAutoDark(getActivity()));
            if (tvAutoDarkDesc != null) {
                tvAutoDarkDesc.setText(getString(R.string.auto_dark_desc));
            }
            swAutoDark.setOnCheckedChangeListener((b, isChecked) -> AppPrefs.setAutoDark(getActivity(), isChecked));
            rowAutoDark.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                String[] hours = new String[24];
                for (int i = 0; i < 24; i++) hours[i] = i + ":00";
                UiDialog.showPickerWithDesc(act, getString(R.string.auto_dark_start),
                        getString(R.string.auto_dark_desc), hours, AppPrefs.getAutoDarkStart(act), s -> {
                    AppPrefs.setAutoDarkStart(act, s);
                    UiDialog.showPickerWithDesc(act, getString(R.string.auto_dark_end),
                            getString(R.string.auto_dark_desc), hours, AppPrefs.getAutoDarkEnd(act), e -> {
                        AppPrefs.setAutoDarkEnd(act, e);
                    });
                });
            });
        }

        if (rowAutoLock != null && tvAutoLockDesc != null) {
            int cur = AppPrefs.getAutoLockMinutes(getActivity());
            tvAutoLockDesc.setText(cur == 0 ? getString(R.string.auto_lock_off)
                    : cur + getString(R.string.auto_lock_min));
            rowAutoLock.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                String[] opts = {getString(R.string.auto_lock_off), "1" + getString(R.string.auto_lock_min),
                        "5" + getString(R.string.auto_lock_min), "15" + getString(R.string.auto_lock_min)};
                int sel = cur == 1 ? 1 : cur == 5 ? 2 : cur == 15 ? 3 : 0;
                UiDialog.showPickerWithDesc(act, getString(R.string.auto_lock),
                        getString(R.string.auto_lock_desc), opts, sel, w -> {
                    int min = w == 1 ? 1 : w == 2 ? 5 : w == 3 ? 15 : 0;
                    AppPrefs.setAutoLockMinutes(act, min);
                    tvAutoLockDesc.setText(min == 0 ? getString(R.string.auto_lock_off)
                            : min + getString(R.string.auto_lock_min));
                });
            });
        }

        // 主题中心：明暗模式 → 风格 → 强调色 三步合一
        if (btnTheme != null && tvThemeMode != null) {
            final MainActivity act0 = (MainActivity) getActivity();
            if (act0 != null) {
                int tm0 = act0.getThemeMode();
                int style0 = ThemePrefs.getStyle(act0);
                int col0 = ThemePrefs.getColorIndex(act0);
                String[] stn = ThemePrefs.styleNames(act0);
                String[] cln = ThemePrefs.colorNames(act0);
                String colorLabel = (col0 >= 0 && col0 < cln.length)
                        ? cln[col0] : getString(R.string.tc_color_default);
                tvThemeMode.setText(stn[style0 % stn.length]
                        + " · " + colorLabel
                        + " · " + (tm0 == 2 ? getString(R.string.j_021) : tm0 == 1 ? getString(R.string.j_022) : getString(R.string.str_026)));
            }
            if (false) btnTheme.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                String[] modes = {getString(R.string.j_018), getString(R.string.j_022), getString(R.string.j_021)};
                UiDialog.showPickerWithDesc(act, getString(R.string.j_023),
                        getString(R.string.j_024), modes, act.getThemeMode(), w1 -> {
                    UiDialog.showPickerWithDesc(act, getString(R.string.j_025),
                            getString(R.string.j_026),
                            ThemePrefs.styleNames(act), ThemePrefs.getStyle(act), w2 -> {
                        UiDialog.showPickerWithDesc(act, getString(R.string.j_027),
                                getString(R.string.j_028),
                                ThemePrefs.colorNames(act), ThemePrefs.getColorIndex(act), w3 -> {
                            ThemePrefs.setStyle(act, w2);
                            ThemePrefs.setColorIndex(act, w3);
                            act.setThemeMode(w1); // 最后统一应用并重建界面
                        });
                    });
                });
            });
        }

        if (btnTimeout != null) {
            btnTimeout.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                final int cur = AppPrefs.getTimeoutSec(act);
                String[] timeouts = {getString(R.string.j_029), getString(R.string.j_030), getString(R.string.j_031), getString(R.string.j_032)};
                int sel = cur == 10 ? 0 : cur == 30 ? 2 : cur == 60 ? 3 : 1;
                UiDialog.showPickerWithDesc(act, getString(R.string.j_033),
                        getString(R.string.j_034), timeouts, sel, w -> {
                    int sec = w == 0 ? 10 : w == 2 ? 30 : w == 3 ? 60 : 15;
                    AppPrefs.setTimeoutSec(act, sec);
                    if (tvTimeoutDesc != null) tvTimeoutDesc.setText(timeoutSummary());
                });
            });
        }
        if (btnRetry != null) {
            if (tvRetryDesc != null) tvRetryDesc.setText(retrySummary());
            btnRetry.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                String[] retries = {"0", "1", "2", "3", "5"};
                int curRetry = AppPrefs.getRetryCount(act);
                int retrySel = 0;
                for (int i = 0; i < retries.length; i++) {
                    if (Integer.parseInt(retries[i]) == curRetry) retrySel = i;
                }
                UiDialog.showPickerWithDesc(act, getString(R.string.retry_title),
                        getString(R.string.retry_desc), retries, retrySel, r -> {
                            AppPrefs.setRetryCount(act, Integer.parseInt(retries[r]));
                            if (tvRetryDesc != null) tvRetryDesc.setText(retrySummary());
                            if (tvTimeoutDesc != null) tvTimeoutDesc.setText(timeoutSummary());
                        });
            });
        }

        if (btnCurrency != null) {
            btnCurrency.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                String[] modes = {getString(R.string.j_005), "CNY", "USD", getString(R.string.rate_custom), getString(R.string.rate_refresh)};
                UiDialog.showPickerWithDesc(act, getString(R.string.j_035),
                        getString(R.string.rate_desc), modes, AppPrefs.getDisplayCurrency(act), w -> {
                    if (w == 3) {
                        // 自定义汇率：用户填写「汇率 JSON 地址」，App 拉取该地址并解析 {"usd_cny": 7.2}
                        UiDialog.showInputWithDesc(act, getString(R.string.rate_title),
                                getString(R.string.rate_url_desc), getString(R.string.rate_url_hint), AppPrefs.getRateUrl(act), url -> {
                            if (url == null || url.trim().isEmpty()) {
                                AppPrefs.setRateUrl(act, null);
                                android.widget.Toast.makeText(act, getString(R.string.rate_cleared), android.widget.Toast.LENGTH_SHORT).show();
                                return;
                            }
                            AppPrefs.setRateUrl(act, url.trim());
                            android.widget.Toast.makeText(act, getString(R.string.rate_fetching), android.widget.Toast.LENGTH_SHORT).show();
                            AppExecutors.io().execute(() -> {
                                final double rate = FxRateFetcher.fetch(act);
                                act.runOnUiThread(() -> {
                                    if (rate > 0) {
                                        android.widget.Toast.makeText(act,
                                                getString(R.string.rate_saved) + rate, android.widget.Toast.LENGTH_SHORT).show();
                                    } else {
                                        android.widget.Toast.makeText(act,
                                                getString(R.string.rate_invalid), android.widget.Toast.LENGTH_SHORT).show();
                                    }
                                });
                            });
                        });
                        return;
                    }
                    if (w == 4) {
                        if (AppPrefs.getRateUrl(act) == null) {
                            android.widget.Toast.makeText(act, getString(R.string.rate_no_url), android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        android.widget.Toast.makeText(act, getString(R.string.rate_fetching), android.widget.Toast.LENGTH_SHORT).show();
                        AppExecutors.io().execute(() -> {
                            final double rate = FxRateFetcher.fetch(act);
                            act.runOnUiThread(() -> {
                                if (rate > 0) {
                                    android.widget.Toast.makeText(act,
                                            getString(R.string.rate_saved) + rate, android.widget.Toast.LENGTH_SHORT).show();
                                } else {
                                    android.widget.Toast.makeText(act,
                                            getString(R.string.rate_invalid), android.widget.Toast.LENGTH_SHORT).show();
                                }
                            });
                        });
                        return;
                    }
                    AppPrefs.setDisplayCurrency(act, w);
                    if (tvCurrencyDesc != null)
                        tvCurrencyDesc.setText(w == 1 ? "CNY" : w == 2 ? "USD" : getString(R.string.j_005));
                });
            });
        }

        if (btnProxy != null && swProxy != null) {
            swProxy.setChecked(AppPrefs.isProxyEnabled(getActivity()));
            if (tvProxyDesc != null) tvProxyDesc.setText(proxySummary());
            swProxy.setOnCheckedChangeListener((b, isChecked) -> {
                AppPrefs.setProxyEnabled(getActivity(), isChecked);
                if (tvProxyDesc != null) tvProxyDesc.setText(proxySummary());
            });
            btnProxy.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                UiDialog.showProxyEditor(act, getString(R.string.j_039),
                        getString(R.string.j_040),
                        AppPrefs.getProxyHost(act), AppPrefs.getProxyPort(act),
                        AppPrefs.getProxyUser(act), AppPrefs.getProxyPass(act),
                        AppPrefs.getProxyType(act), (host, port, user, pass, type) -> {
                            AppPrefs.setProxyHost(act, host);
                            AppPrefs.setProxyPort(act, port);
                            AppPrefs.setProxyUser(act, user);
                            AppPrefs.setProxyPass(act, pass);
                            AppPrefs.setProxyType(act, type);
                            if (tvProxyDesc != null) tvProxyDesc.setText(proxySummary());
                        });
            });
        }

        if (btnFontSize != null && tvFontSize != null) {
            tvFontSize.setText(AppPrefs.getFontSize(getActivity()) == 0 ? getString(R.string.j_044)
                    : AppPrefs.getFontSize(getActivity()) == 2 ? getString(R.string.j_045) : getString(R.string.j_046));
            btnFontSize.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                String[] opts = {getString(R.string.j_044), getString(R.string.j_046), getString(R.string.j_045)};
                UiDialog.showPicker(act, getString(R.string.j_047), opts, AppPrefs.getFontSize(act), w -> {
                    AppPrefs.setFontSize(act, w);
                    act.recreate();
                });
            });
        }

        if (btnAdvancedNet != null) {
            btnAdvancedNet.setOnClickListener(v -> AdvancedNetworkPanel.show(getActivity()));
        }

        if (btnNetwork != null) {
            if (tvNetworkDesc != null) tvNetworkDesc.setText(networkSummary());
            btnNetwork.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                NetworkSettingsPanel.show(act, () -> {
                    if (tvNetworkDesc != null && getActivity() != null) {
                        tvNetworkDesc.setText(networkSummary());
                    }
                });
            });
        }

        if (btnTokenEst != null) {
            btnTokenEst.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                UiDialog.showInputWithDesc(act, getString(R.string.j_068),
                        getString(R.string.j_069), getString(R.string.j_070), "", input -> {
                    int tokens = TokenEstimator.estimate(input);
                    TokenUsageStore.add(act, tokens); // 记录用量（按天累计）
                    UiDialog.showInfo(act, getString(R.string.j_071),
                            getString(R.string.token_result, input.length(), tokens,
                                    TokenUsageStore.today(act)));
                });
            });
        }

        if (btnClearData != null) {
            btnClearData.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                UiDialog.showConfirm(act, getString(R.string.j_076),
                        getString(R.string.j_077),
                        getString(R.string.j_078), getString(R.string.j_016),
                        () -> act.wipeAndRestart(), null);
            });
        }

        if (btnUpdate != null) {
            btnUpdate.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) UpdateChecker.check(act, true);
            });
        }

        bindMuteRow(view, R.id.btn_mute_update, R.id.tv_mute_update_desc, true);
        bindMuteRow(view, R.id.btn_mute_notice, R.id.tv_mute_notice_desc, false);

        if (btnDeps != null) {
            btnDeps.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.showDependenciesFragment();
            });
        }

        btnAbout.setOnClickListener(v -> {
            MainActivity act = (MainActivity) getActivity();
            if (act != null) act.showAboutFragment();
        });

        btnChangeKey.setOnClickListener(v -> {
            MainActivity act = (MainActivity) getActivity();
            if (act == null) return;
            String[] opts = {getString(R.string.settings_update_key_inline),
                    getString(R.string.settings_back_to_login)};
            UiDialog.showPickerWithDesc(act, getString(R.string.settings_change_key_title),
                    getString(R.string.settings_change_key_desc), opts, -1, w -> {
                        if (w == 1) {
                            act.onChangeKey();
                            return;
                        }
                        String current = CryptoManager.read(act, MainActivity.providerKeyName(act.getCurrentProviderId()));
                        UiDialog.showInputWithDesc(act, getString(R.string.settings_update_key_inline),
                                getString(R.string.settings_update_key_desc), keyHintFor(act.getCurrentProviderId()),
                                current == null ? "" : current, key -> {
                                    if (key == null || key.trim().isEmpty()) return;
                                    if (!ProviderConfig.isValidKey(act.getCurrentProviderId(), key.trim())) {
                                        android.widget.Toast.makeText(act, getString(R.string.err_bad_key),
                                                android.widget.Toast.LENGTH_SHORT).show();
                                        return;
                                    }
                                    boolean saved = CryptoManager.save(act,
                                            MainActivity.providerKeyName(act.getCurrentProviderId()), key.trim());
                                    if (!saved) {
                                        android.widget.Toast.makeText(act, getString(R.string.key_save_failed),
                                                android.widget.Toast.LENGTH_LONG).show();
                                        return;
                                    }
                                    act.updateCurrentKey(key.trim());
                                    android.widget.Toast.makeText(act, getString(R.string.settings_key_updated),
                                            android.widget.Toast.LENGTH_SHORT).show();
                                });
                    });
        });

        // 账户管理：一条列表看全，谁在用有标记，改名不再“删了重建”。
        if (btnAccounts != null) {
            btnAccounts.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) showAccountManager(act, act.getCurrentProviderId());
            });
        }

        if (btnSwitchProvider != null) {
            btnSwitchProvider.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                Intent it = new Intent(act, ProviderCenterActivity.class);
                it.putExtra(ProviderCenterActivity.EXTRA_CURRENT, act.getCurrentProviderId());
                startActivityForResult(it, REQ_PICK_PROVIDER);
            });
        }

        btnDebug.setOnClickListener(v -> {
            MainActivity act = (MainActivity) getActivity();
            if (act != null) act.showDebugFragment();
        });

        bindExtraRows(view);
        bindStaggerRow(view);
        bindBackGuardRow(view);
        applyGroupFilter(view);
        scrollToRequestedRow(view);
        SettingsMotion.enter(view, groupFilter);
        ThemeUtils.apply(view);
        // 分类图标已经按分类做了深浅阶梯，不能再被“所有 ImageView 统一刷成强调色”覆盖。
        if (btnBack != null) {
            btnBack.setColorFilter(ThemeUtils.textPrimary(getActivity()));
        }
        return view;
    }

    private void bindStaggerRow(View view) {
        Switch sw = view.findViewById(R.id.sw_cat_animation);
        View row = view.findViewById(R.id.row_cat_animation);
        if (sw == null) return;
        sw.setChecked(AppPrefs.isSettingsStagger(getActivity()));
        sw.setOnCheckedChangeListener((b, on) -> AppPrefs.setSettingsStagger(getActivity(), on));
        if (row != null) row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
    }

    private void bindBackGuardRow(View view) {
        Switch sw = view.findViewById(R.id.sw_back_guard);
        View row = view.findViewById(R.id.row_back_guard);
        if (sw == null) return;
        sw.setChecked(AppPrefs.isBackGuard(getActivity()));
        sw.setOnCheckedChangeListener((b, on) -> AppPrefs.setBackGuard(getActivity(), on));
        if (row != null) row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
    }

    private void scrollToRequestedRow(View root) {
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

    private String keyHintFor(int pid) {
        switch (pid) {
            case ProviderConfig.PROVIDER_VOLCENGINE: return getString(R.string.key_hint_volc);
            case ProviderConfig.PROVIDER_CODEX: return getString(R.string.key_hint_codex);
            case ProviderConfig.PROVIDER_KIMI_CODE: return getString(R.string.key_hint_kimi_code);
            case ProviderConfig.PROVIDER_GLM_CODE: return getString(R.string.key_hint_glm_code);
            case ProviderConfig.PROVIDER_MODELSCOPE: return getString(R.string.key_hint_modelscope);
            case ProviderConfig.PROVIDER_SILICONFLOW: return getString(R.string.key_hint_siliconflow);
            case ProviderConfig.PROVIDER_OPENROUTER: return getString(R.string.key_hint_openrouter);
            case ProviderConfig.PROVIDER_STEPFUN: return getString(R.string.key_hint_stepfun);
            case ProviderConfig.PROVIDER_PPIO: return getString(R.string.key_hint_ppio);
            case ProviderConfig.PROVIDER_NOVITA: return getString(R.string.key_hint_novita);
            case ProviderConfig.PROVIDER_MIMO: return getString(R.string.key_hint_mimo);
            case ProviderConfig.PROVIDER_ZHIYUN: return getString(R.string.key_hint_zhiyun);
            case ProviderConfig.PROVIDER_WULIANG: return getString(R.string.key_hint_wuliang);
            case ProviderConfig.PROVIDER_ZAI: return getString(R.string.key_hint_zai);
            case ProviderConfig.PROVIDER_AIHUBMIX: return getString(R.string.key_hint_aihubmix);
            case ProviderConfig.PROVIDER_VERCEL: return getString(R.string.key_hint_vercel);
            case ProviderConfig.PROVIDER_OLLAMA: return getString(R.string.key_hint_ollama);
            default: return getString(R.string.key_hint_default);
        }
    }

    /** 自定义背景选图结果：复制到应用私有目录后应用（B2 修复）。 */
    @Override
    public void onResume() {
        super.onResume();
        View v = getView();
        if (v == null || getActivity() == null) return;
        // 主题中心返回时不一定会重建 Fragment：整页刷色后，再按分类重刷图标阶梯。
        ThemeUtils.apply(v);
        applyGroupFilter(v);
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
    private void openOverlaySettings(MainActivity act) {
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

    private String timeoutSummary() {
        android.content.Context c = getActivity();
        if (c == null) return "";
        return getString(R.string.timeout_summary, AppPrefs.getTimeoutSec(c));
    }

    private String retrySummary() {
        android.content.Context c = getActivity();
        if (c == null) return "";
        return getString(R.string.retry_summary, AppPrefs.getRetryCount(c));
    }

    /** 静音时段摘要：补齐前导零，并明确显示所选结束时间。 */
    private String quietSummary(android.content.Context c) {
        if (c == null) return "";
        return getString(R.string.quiet_summary,
                hourLabel(AppPrefs.getQuietStart(c)), hourLabel(AppPrefs.getQuietEnd(c)));
    }

    private static String hourLabel(int hour) {
        return String.format(java.util.Locale.US, "%02d:00", Math.max(0, Math.min(24, hour)));
    }

    private String proxySummary() {
        android.content.Context c = getActivity();
        if (c == null) return "";
        String state = AppPrefs.isProxyEnabled(c) ? getString(R.string.j_037) : getString(R.string.j_038);
        String type = AppPrefs.getProxyType(c) == 1 ? "SOCKS5" : "HTTP";
        return state + " · " + type + " " + AppPrefs.getProxyHost(c)
                + ":" + AppPrefs.getProxyPort(c);
    }

    private String networkSummary() {
        android.content.Context c = getActivity();
        if (c == null) return "";
        String dns = getString(R.string.net_dns_system);
        if (AppPrefs.getDnsMode(c) == NetworkDns.DNS_DOH) {
            String host = NetworkDns.dohSummary(c);
            dns = "system".equals(host) ? getString(R.string.net_dns_unconfigured)
                    : "DoH · " + host;
        }
        return dns + " · " + NetworkSettingsPanel.ipLabel(c, AppPrefs.getIpMode(c));
    }
    /** 屏蔽行：显示剩余天数，点击可关闭 15 天、自定义截止日期或立即恢复。 */
    private void bindMuteRow(View root, int rowId, int descId, final boolean forUpdate) {
        final View row = root.findViewById(rowId);
        final TextView desc = root.findViewById(descId);
        if (row == null) return;
        refreshMuteState(desc, forUpdate);
        row.setOnClickListener(v -> {
            final android.content.Context act = getActivity();
            if (act == null) return;
            final String title = getString(forUpdate
                    ? R.string.mute_update_title : R.string.mute_notice_title);
            final String[] opts = {getString(R.string.mute_opt_15d),
                    getString(R.string.mute_opt_custom), getString(R.string.mute_opt_restore),
                    getString(R.string.dlg_cancel)};
            UiDialog.showActions(act, title, null, opts, index -> {
                if (index == 0) {
                    setMuteUntil(act, forUpdate,
                            System.currentTimeMillis() + 15L * 24L * 3600L * 1000L);
                    refreshMuteState(desc, forUpdate);
                } else if (index == 1) {
                    showMuteDatePicker(act, desc, forUpdate);
                } else if (index == 2) {
                    setMuteUntil(act, forUpdate, 0L);
                    refreshMuteState(desc, forUpdate);
                }
            });
        });
    }

    private void setMuteUntil(android.content.Context act, boolean forUpdate, long until) {
        if (forUpdate) {
            AppPrefs.setMuteUpdateUntil(act, until);
        } else {
            AppPrefs.setMuteNoticeUntil(act, until);
        }
        if (until > System.currentTimeMillis()) {
            String day = new java.text.SimpleDateFormat("yyyy-MM-dd",
                    java.util.Locale.getDefault()).format(new java.util.Date(until));
            android.widget.Toast.makeText(act, getString(R.string.mute_toast_until, day),
                    android.widget.Toast.LENGTH_SHORT).show();
        } else {
            android.widget.Toast.makeText(act, getString(R.string.mute_toast_restored),
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshMuteState(TextView desc, boolean forUpdate) {
        if (desc == null || getActivity() == null) return;
        long until = forUpdate ? AppPrefs.getMuteUpdateUntil(getActivity())
                : AppPrefs.getMuteNoticeUntil(getActivity());
        long left = until - System.currentTimeMillis();
        if (left > 0) {
            // 不足一天也按一天算，避免显示“还剩 0 天”却仍然屏蔽
            int days = (int) Math.ceil(left / (24.0 * 3600.0 * 1000.0));
            desc.setText(getString(R.string.mute_state_days, days));
        } else {
            desc.setText(getString(forUpdate
                    ? R.string.mute_update_desc : R.string.mute_notice_desc));
        }
    }

    /** 系统日期选择器：最早只能选今天，选完当天 23:59:59 解除。 */
    private void showMuteDatePicker(android.content.Context ctx, final TextView desc,
                                    final boolean forUpdate) {
        java.util.Calendar init = java.util.Calendar.getInstance();
        init.add(java.util.Calendar.DAY_OF_MONTH, 15);
        final android.app.DatePickerDialog dlg = new android.app.DatePickerDialog(ctx,
                (picker, year, month, dayOfMonth) -> {
                    java.util.Calendar pick = java.util.Calendar.getInstance();
                    pick.set(year, month, dayOfMonth, 23, 59, 59);
                    pick.set(java.util.Calendar.MILLISECOND, 0);
                    if (pick.getTimeInMillis() <= System.currentTimeMillis()) {
                        android.widget.Toast.makeText(ctx, getString(R.string.mute_date_past),
                                android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    setMuteUntil(ctx, forUpdate, pick.getTimeInMillis());
                    refreshMuteState(desc, forUpdate);
                },
                init.get(java.util.Calendar.YEAR), init.get(java.util.Calendar.MONTH),
                init.get(java.util.Calendar.DAY_OF_MONTH));
        dlg.setTitle(getString(R.string.mute_pick_date));
        dlg.getDatePicker().setMinDate(System.currentTimeMillis());
        dlg.show();
    }

    /** 账户列表：当前账户带标记，末尾是“新增账户”。 */
    private void showAccountManager(final MainActivity act, final int pid) {
        final java.util.List<AccountManager.Account> accounts =
                AccountManager.getAccounts(act, pid);
        final AccountManager.Account active = AccountManager.active(act, pid);

        String[] names = new String[accounts.size() + 1];
        for (int i = 0; i < accounts.size(); i++) {
            AccountManager.Account a = accounts.get(i);
            StringBuilder sb = new StringBuilder(a.name);
            if (active != null && active.id.equals(a.id)) sb.append(" · ").append(getString(R.string.account_in_use));
            if (a.keyMissing) sb.append(" · ").append(getString(R.string.account_unavailable));
            names[i] = sb.toString();
        }
        names[accounts.size()] = getString(R.string.account_add_new);
        if (accounts.isEmpty() && names.length == 1) {
            // 没有账户时直接进新增，避免只弹一条“新增账户”的空列表。
            showAddAccount(act, pid);
            return;
        }

        UiDialog.showPicker(act, getString(R.string.j_081, ProviderConfig.get(pid).name),
                names, -1, w -> {
                    if (w == accounts.size()) {
                        showAddAccount(act, pid);
                        return;
                    }
                    final AccountManager.Account acc = accounts.get(w);
                    String[] ops = {getString(R.string.account_use),
                            getString(R.string.account_rename), getString(R.string.custom_delete)};
                    UiDialog.showPickerWithDesc(act,
                            getString(R.string.j_085) + acc.name + getString(R.string.j_086),
                            getString(R.string.j_087), ops, -1, op -> {
                                if (op == 0) {
                                    if (acc.keyMissing) {
                                        toastAct(act, getString(R.string.account_activate_failed));
                                    } else if (AccountManager.activate(act, pid, acc.id)) {
                                        act.onLoginSuccess(acc.key, pid, true);
                                    } else {
                                        toastAct(act, getString(R.string.account_activate_failed));
                                    }
                                } else if (op == 1) {
                                    UiDialog.showInput(act, getString(R.string.account_rename),
                                            getString(R.string.j_089), acc.name, newName -> {
                                                if (newName == null || newName.trim().isEmpty()) {
                                                    toastAct(act, getString(R.string.j_090));
                                                    return;
                                                }
                                                if (AccountManager.rename(act, pid, acc.id, newName.trim())) {
                                                    toastAct(act, getString(R.string.j_091) + newName.trim());
                                                } else {
                                                    toastAct(act, getString(R.string.account_rename_failed));
                                                }
                                            });
                                } else if (op == 2) {
                                    UiDialog.showConfirm(act, getString(R.string.j_093),
                                            getString(R.string.j_094) + acc.name + getString(R.string.j_095),
                                            getString(R.string.custom_delete), getString(R.string.j_016),
                                            () -> {
                                                AccountManager.removeById(act, pid, acc.id);
                                                toastAct(act, getString(R.string.account_deleted) + acc.name);
                                            }, null);
                                }
                            });
                });
    }

    /** 新增账户：名字 + Key，保存后直接加密落到该服务商名下。 */
    private void showAddAccount(final MainActivity act, final int pid) {
        UiDialog.showInput(act, act.getString(R.string.account_add_new),
                act.getString(R.string.j_100), "", name -> {
                    if (name == null || name.trim().isEmpty()) {
                        toastAct(act, act.getString(R.string.j_101));
                        return;
                    }
                    UiDialog.showInputWithDesc(act, act.getString(R.string.account_add_key),
                            act.getString(R.string.settings_update_key_desc),
                            keyHintFor(pid), "", key -> {
                                if (key == null || key.trim().isEmpty()) return;
                                if (AccountManager.saveAccount(act.getApplicationContext(), pid,
                                        name.trim(), key.trim())) {
                                    toastAct(act, act.getString(R.string.j_102) + name.trim());
                                } else {
                                    toastAct(act, act.getString(R.string.account_add_failed));
                                }
                            });
                });
    }

    private void toastAct(android.app.Activity act, String msg) {
        android.widget.Toast.makeText(act, msg, android.widget.Toast.LENGTH_SHORT).show();
    }

}
