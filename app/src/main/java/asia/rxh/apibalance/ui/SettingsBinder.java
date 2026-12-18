package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.data.TokenUsageStore;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.FxRateFetcher;
import asia.rxh.apibalance.net.UpdateChecker;
import asia.rxh.apibalance.service.FloatingWindowService;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.Notifier;
import asia.rxh.apibalance.util.SettingsMotion;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.TokenEstimator;

import android.content.Intent;
import android.view.View;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

/** 设置页各分区控件的绑定逻辑，避免全部堆在 SettingsFragment.onCreateView 中。 */
final class SettingsBinder {

    private final SettingsFragment host;

    private SettingsBinder(SettingsFragment host) {
        this.host = host;
    }

    static void bind(SettingsFragment host, View view) {
        SettingsBinder binder = new SettingsBinder(host);
        binder.bindHeader(view);
        binder.bindAlertAndRefresh(view);
        binder.bindQuietAndSticky(view);
        binder.bindFloatAndLockPrivacy(view);
        binder.bindLanguageAndOnboarding(view);
        binder.bindProAndAutoRows(view);
        binder.bindThemeSummary(view);
        binder.bindTimeoutAndRetry(view);
        binder.bindCurrency(view);
        binder.bindProxy(view);
        binder.bindFontSize(view);
        binder.bindAdvancedNetwork(view);
        binder.bindNetwork(view);
        binder.bindTokenTool(view);
        binder.bindClearData(view);
        binder.bindUpdate(view);
        binder.bindMuteRows(view);
        binder.bindDepsAndAbout(view);
        binder.bindChangeKey(view);
        binder.bindAccounts(view);
        binder.bindSwitchProvider(view);
        binder.bindDebug(view);
        binder.finishBindings(view);
    }

    private void bindHeader(View view) {
        ImageView btnBack = view.findViewById(R.id.btn_back);
        View btnChangeKey = view.findViewById(R.id.btn_change_key);
        View btnSwitchProvider = view.findViewById(R.id.btn_switch_provider);
        View btnAccounts = view.findViewById(R.id.btn_accounts);
        View btnTheme = view.findViewById(R.id.btn_theme);
        if (btnTheme != null) {
            btnTheme.setOnClickListener(v -> host.startActivityForResult(
                    new android.content.Intent(host.getActivity(), ThemeCenterActivity.class), SettingsFragment.REQ_THEME));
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
                MainActivity act = (MainActivity) host.getActivity();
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
        View btnFloatStyle = view.findViewById(R.id.btn_float_style);
        if (btnFloatStyle != null) {
            btnFloatStyle.setOnClickListener(v -> {
                MainActivity a = (MainActivity) host.getActivity();
                if (a != null) FloatStyleDialog.show(a);
            });
        }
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

        MainActivity activity = (MainActivity) host.getActivity();
        if (activity != null) {
            if (btnDebug != null) {
                btnDebug.setVisibility(View.VISIBLE);
            }
            if (tvCurrentProvider != null) {
                tvCurrentProvider.setText(host.getString(R.string.current_provider, ProviderConfig.get(activity.getCurrentProviderId()).name));
            }
            if (tvTimeoutDesc != null) {
                tvTimeoutDesc.setText(SettingsSummaries.timeout(host.requireCtx()));
            }
            if (tvCurrencyDesc != null) {
                int cm = AppPrefs.getDisplayCurrency(host.getActivity());
                tvCurrencyDesc.setText(cm == 1 ? "CNY" : cm == 2 ? "USD" : host.getString(R.string.j_005));
            }
        }

        btnBack.setOnClickListener(v -> {
            // 先回上一级；已经是最外层才回余额页
            if (host.getActivity() != null && host.getFragmentManager().getBackStackEntryCount() > 0) {
                host.getFragmentManager().popBackStack();
                return;
            }
            MainActivity act = (MainActivity) host.getActivity();
            if (act != null) act.switchTab(0);
        });
    }

    private void bindAlertAndRefresh(View view) {
        Switch swAlert = view.findViewById(R.id.sw_alert);
        Switch swAutoRefresh = view.findViewById(R.id.sw_auto_refresh);
        TextView tvAlertDesc = view.findViewById(R.id.tv_alert_desc);
        View rowAlert = view.findViewById(R.id.row_alert);
        View rowAutoRefresh = view.findViewById(R.id.row_auto_refresh);
        if (swAlert != null) {
            swAlert.setChecked(AppPrefs.isAlertEnabled(host.getActivity()));
            swAlert.setOnCheckedChangeListener((b, isChecked) -> AppPrefs.setAlertEnabled(host.getActivity(), isChecked));
            if (rowAlert != null) {
                rowAlert.setOnClickListener(v -> {
                    MainActivity act = (MainActivity) host.getActivity();
                    if (act == null) return;
                    final String[] opts = {"5", "10", "20", "50", "100"};
                    int sel = 1;
                    double cur = AppPrefs.getAlertThreshold(act);
                    for (int i = 0; i < opts.length; i++) {
                        if ((int) cur == Integer.parseInt(opts[i])) { sel = i; break; }
                    }
                    UiDialog.showPickerWithDesc(act, host.getString(R.string.j_006),
                            host.getString(R.string.j_007), opts, sel, w -> {
                        AppPrefs.setAlertThreshold(act, Integer.parseInt(opts[w]));
                        if (tvAlertDesc != null) tvAlertDesc.setText(host.getString(R.string.j_008) + opts[w]);
                    });
                });
            }
        }
        if (swAutoRefresh != null) {
            swAutoRefresh.setChecked(AppPrefs.isAutoRefresh(host.getActivity()));
            if (rowAutoRefresh != null) {
                rowAutoRefresh.setOnClickListener(v -> AdvancedNetworkPanel.show(host.getActivity(), () -> {
                    if (swAutoRefresh != null && host.getActivity() != null) {
                        swAutoRefresh.setChecked(AppPrefs.isAutoRefresh(host.getActivity()));
                    }
                }));
            }
            swAutoRefresh.setOnCheckedChangeListener((b, isChecked) -> {
                if (isChecked && AppPrefs.getRefreshIntervalSec(host.getActivity()) < 60) {
                    AppPrefs.setRefreshIntervalSec(host.getActivity(), 3600);
                }
                AppPrefs.setAutoRefresh(host.getActivity(), isChecked);
                MainActivity act = (MainActivity) host.getActivity();
                if (act != null) act.scheduleAutoRefresh(isChecked);
            });
        }
    }

    private void bindQuietAndSticky(View view) {
        Switch swQuiet = view.findViewById(R.id.sw_quiet);
        Switch swSticky = view.findViewById(R.id.sw_sticky);
        TextView tvQuietDesc = view.findViewById(R.id.tv_quiet_desc);
        View rowQuiet = view.findViewById(R.id.row_quiet);
        View rowSticky = view.findViewById(R.id.row_sticky);
        if (swQuiet != null) {
            swQuiet.setChecked(AppPrefs.isQuietEnabled(host.getActivity()));
            if (tvQuietDesc != null) {
                tvQuietDesc.setText(SettingsSummaries.quiet(host.requireCtx()));
            }
            swQuiet.setOnCheckedChangeListener((b, isChecked) -> AppPrefs.setQuietEnabled(host.getActivity(), isChecked));
            if (rowQuiet != null) {
                rowQuiet.setOnClickListener(v -> {
                    MainActivity act = (MainActivity) host.getActivity();
                    if (act == null) return;
                    // 开始时间 00:00–23:00；结束时间 01:00–24:00。多出的 24:00 是完整的全天结束点，0:00–24:00 才真的覆盖 24 小时。
                    String[] startHours = new String[24];
                    String[] endHours = new String[24];
                    for (int i = 0; i < 24; i++) {
                        startHours[i] = SettingsSummaries.hourLabel(i);
                        endHours[i] = SettingsSummaries.hourLabel(i + 1);
                    }
                    int endSel = Math.max(0, Math.min(23, AppPrefs.getQuietEnd(act) - 1));
                    UiDialog.showPickerWithDesc(act, host.getString(R.string.j_010),
                            host.getString(R.string.j_011), startHours, AppPrefs.getQuietStart(act), start -> {
                        AppPrefs.setQuietStart(act, start);
                        UiDialog.showPickerWithDesc(act, host.getString(R.string.j_012),
                                host.getString(R.string.j_011), endHours, endSel, end -> {
                            AppPrefs.setQuietEnd(act, end + 1);
                            if (tvQuietDesc != null) {
                                tvQuietDesc.setText(SettingsSummaries.quiet(act));
                            }
                        });
                    });
                });
            }
        }
        if (swSticky != null) {
            swSticky.setChecked(AppPrefs.isStickyNotify(host.getActivity()));
            if (rowSticky != null) rowSticky.setOnClickListener(v -> swSticky.setChecked(!swSticky.isChecked()));
            swSticky.setOnCheckedChangeListener((b, isChecked) -> {
                AppPrefs.setStickyNotify(host.getActivity(), isChecked);
                MainActivity act = (MainActivity) host.getActivity();
                if (act != null) {
                    if (isChecked) act.showStickyNotify();
                    else Notifier.cancelSticky(act);
                }
            });
        }
    }

    private void bindFloatAndLockPrivacy(View view) {
        Switch swLock = view.findViewById(R.id.sw_lock);
        Switch swLockLimit = view.findViewById(R.id.sw_lock_limit);
        View rowLockLimit = view.findViewById(R.id.row_lock_limit);
        Switch swHideBalance = view.findViewById(R.id.sw_hide_balance);
        Switch swNoScreenshot = view.findViewById(R.id.sw_no_screenshot);
        Switch swNoNotify = view.findViewById(R.id.sw_no_notify);
        Switch swFloat = view.findViewById(R.id.sw_float);
        View rowFloat = view.findViewById(R.id.row_float);
        if (swFloat != null) {
            swFloat.setChecked(AppPrefs.isFloatWin(host.getActivity()));
            if (rowFloat != null) rowFloat.setOnClickListener(v -> swFloat.setChecked(!swFloat.isChecked()));
            swFloat.setOnCheckedChangeListener((b, isChecked) -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                if (isChecked) {
                    if (android.os.Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(act)) {
                        UiDialog.showConfirm(act, host.getString(R.string.j_013),
                                host.getString(R.string.j_014),
                                host.getString(R.string.j_015), host.getString(R.string.j_016),
                                () -> host.openOverlaySettings(act), () -> swFloat.setChecked(false));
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
            swLockLimit.setChecked(AppPrefs.isLockLimitEnabled(host.getActivity()));
            swLockLimit.setOnCheckedChangeListener((b, isChecked) ->
                    AppPrefs.setLockLimitEnabled(host.getActivity(), isChecked));
            if (rowLockLimit != null) {
                rowLockLimit.setOnClickListener(v -> swLockLimit.setChecked(!swLockLimit.isChecked()));
            }
        }
        if (swLock != null) {
            swLock.setChecked(PrivacyPrefs.isLockEnabled(host.getActivity()));
            swLock.setOnCheckedChangeListener((b, isChecked) -> {
                if (isChecked) {
                    // 系统锁屏模式不需要再设一套 App 密码，直接启用，避免“设完密码又卡在验证页”。
                    if (PrivacyPrefs.getLockMethod(host.getActivity()) == 1) {
                        PrivacyPrefs.setLockEnabled(host.getActivity(), true);
                        MainActivity a2 = (MainActivity) host.getActivity();
                        if (a2 != null) {
                            a2.applyPrivacyFlags();
                            a2.showLockFragment();
                        }
                        return;
                    }
                    // 打开开关立刻生效：没设过密码的先引导设置，然后马上弹锁界面，不必等重启
                    if (!PrivacyPrefs.hasPassword(host.getActivity())) {
                        UiDialog.showPasswordWithDesc(host.getActivity(), host.getString(R.string.j_lock_set_title),
                                null, host.getString(R.string.j_lock_set_hint), "", pw -> {
                                    if (pw == null || pw.length() < 4) {
                                        swLock.setChecked(false);
                                        return;
                                    }
                                    final android.app.Activity act = host.getActivity();
                                    if (act == null) return;
                                    // 600k 次 PBKDF2 放后台，避免设置密码时整页卡住。
                                    new Thread(() -> {
                                        PrivacyPrefs.setPassword(act, pw);
                                        act.runOnUiThread(() -> {
                                            if (host.getActivity() == null) return;
                                            if (!PrivacyPrefs.hasPassword(host.getActivity())) {
                                                swLock.setChecked(false);
                                                android.widget.Toast.makeText(host.getActivity(),
                                                        host.getString(R.string.lock_set_failed),
                                                        android.widget.Toast.LENGTH_SHORT).show();
                                                return;
                                            }
                                            PrivacyPrefs.setLockEnabled(host.getActivity(), true);
                                            MainActivity a2 = (MainActivity) host.getActivity();
                                            if (a2 != null) {
                                                a2.applyPrivacyFlags();
                                                a2.showLockFragment();
                                            }
                                        });
                                    }, "settings-lock-set").start();
                                });
                    } else {
                        PrivacyPrefs.setLockEnabled(host.getActivity(), true);
                        MainActivity a2 = (MainActivity) host.getActivity();
                        if (a2 != null) {
                            a2.applyPrivacyFlags();
                            a2.showLockFragment();
                        }
                    }
                } else {
                    PrivacyPrefs.setLockEnabled(host.getActivity(), false);
                    MainActivity a2 = (MainActivity) host.getActivity();
                    if (a2 != null) a2.applyPrivacyFlags();
                }
            });
        }
        if (swHideBalance != null) {
            swHideBalance.setChecked(PrivacyPrefs.isHideBalance(host.getActivity()));
            swHideBalance.setOnCheckedChangeListener((b, isChecked) -> PrivacyPrefs.setHideBalance(host.getActivity(), isChecked));
        }
        if (swNoScreenshot != null) {
            swNoScreenshot.setChecked(AppPrefs.noScreenshot(host.getActivity()));
            swNoScreenshot.setOnCheckedChangeListener((b, isChecked) -> {
                AppPrefs.setNoScreenshot(host.getActivity(), isChecked);
                MainActivity act = (MainActivity) host.getActivity();
                if (act != null) act.applyPrivacyFlags();
            });
        }
        if (swNoNotify != null) {
            swNoNotify.setChecked(AppPrefs.noNotify(host.getActivity()));
            swNoNotify.setOnCheckedChangeListener((b, isChecked) -> AppPrefs.setNoNotify(host.getActivity(), isChecked));
        }
    }

    private void bindLanguageAndOnboarding(View view) {
        View btnLang = view.findViewById(R.id.btn_lang);
        TextView tvLangDesc = view.findViewById(R.id.tv_lang_desc);
        View btnOnboarding = view.findViewById(R.id.btn_onboarding);
        if (btnLang != null && tvLangDesc != null) {
            int lang0 = AppPrefs.getLanguage(host.getActivity());
            tvLangDesc.setText(lang0 == 1 ? host.getString(R.string.j_017) : lang0 == 2 ? "English"
                    : lang0 == 3 ? host.getString(R.string.lang_trad) : lang0 == 4 ? host.getString(R.string.lang_meow)
                    : lang0 == 5 ? host.getString(R.string.lang_eo) : host.getString(R.string.str_026));
            btnLang.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                String[] opts = {host.getString(R.string.j_018), host.getString(R.string.j_017), "English",
                        host.getString(R.string.lang_trad), host.getString(R.string.lang_meow), host.getString(R.string.lang_eo)};
                int sel = AppPrefs.getLanguage(act);
                UiDialog.showPickerWithDesc(act, host.getString(R.string.j_019),
                        host.getString(R.string.j_020), opts, sel == 0 ? 0 : sel, w -> {
                    AppPrefs.setLanguage(act, w);
                    act.recreate();
                });
            });
        }

        if (btnOnboarding != null) {
            btnOnboarding.setOnClickListener(v -> {
                AppPrefs.setOnboardingDone(host.getActivity(), false);
                android.content.Intent oi = new android.content.Intent(host.getActivity(), OnboardingActivity.class);
                oi.putExtra("from_start", true);
                oi.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                host.startActivity(oi);
            });
        }
    }

    private void bindProAndAutoRows(View view) {
        View rowAutoDark = view.findViewById(R.id.row_auto_dark);
        Switch swAutoDark = view.findViewById(R.id.sw_auto_dark);
        TextView tvAutoDarkDesc = view.findViewById(R.id.tv_auto_dark_desc);
        View rowAutoLock = view.findViewById(R.id.row_auto_lock);
        TextView tvAutoLockDesc = view.findViewById(R.id.tv_auto_lock_desc);
        // 专业模式：开关逻辑与高级项显隐都在 SettingsProMode 里，这里只负责挂上
        SettingsProMode.bind(host, view);
        // 权限中心、安全中心、备份：三块顺手一起挪进 PermissionCenter
        PermissionCenter.bind(host.getActivity(), view);
        if (rowAutoDark != null && swAutoDark != null) {
            swAutoDark.setChecked(AppPrefs.isAutoDark(host.getActivity()));
            if (tvAutoDarkDesc != null) {
                tvAutoDarkDesc.setText(host.getString(R.string.auto_dark_desc));
            }
            swAutoDark.setOnCheckedChangeListener((b, isChecked) -> AppPrefs.setAutoDark(host.getActivity(), isChecked));
            rowAutoDark.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                String[] hours = new String[24];
                for (int i = 0; i < 24; i++) hours[i] = i + ":00";
                UiDialog.showPickerWithDesc(act, host.getString(R.string.auto_dark_start),
                        host.getString(R.string.auto_dark_desc), hours, AppPrefs.getAutoDarkStart(act), s -> {
                    AppPrefs.setAutoDarkStart(act, s);
                    UiDialog.showPickerWithDesc(act, host.getString(R.string.auto_dark_end),
                            host.getString(R.string.auto_dark_desc), hours, AppPrefs.getAutoDarkEnd(act), e -> {
                        AppPrefs.setAutoDarkEnd(act, e);
                    });
                });
            });
        }

        if (rowAutoLock != null && tvAutoLockDesc != null) {
            int cur = AppPrefs.getAutoLockMinutes(host.getActivity());
            tvAutoLockDesc.setText(cur == 0 ? host.getString(R.string.auto_lock_off)
                    : cur + host.getString(R.string.auto_lock_min));
            rowAutoLock.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                String[] opts = {host.getString(R.string.auto_lock_off), "1" + host.getString(R.string.auto_lock_min),
                        "5" + host.getString(R.string.auto_lock_min), "15" + host.getString(R.string.auto_lock_min)};
                int sel = cur == 1 ? 1 : cur == 5 ? 2 : cur == 15 ? 3 : 0;
                UiDialog.showPickerWithDesc(act, host.getString(R.string.auto_lock),
                        host.getString(R.string.auto_lock_desc), opts, sel, w -> {
                    int min = w == 1 ? 1 : w == 2 ? 5 : w == 3 ? 15 : 0;
                    AppPrefs.setAutoLockMinutes(act, min);
                    tvAutoLockDesc.setText(min == 0 ? host.getString(R.string.auto_lock_off)
                            : min + host.getString(R.string.auto_lock_min));
                });
            });
        }
    }

    private void bindThemeSummary(View view) {
        View btnTheme = view.findViewById(R.id.btn_theme);
        TextView tvThemeMode = view.findViewById(R.id.tv_theme_mode);
        // 主题中心：明暗模式 → 风格 → 强调色 三步合一
        if (btnTheme != null && tvThemeMode != null) {
            final MainActivity act0 = (MainActivity) host.getActivity();
            if (act0 != null) {
                int tm0 = act0.getThemeMode();
                int style0 = ThemePrefs.getStyle(act0);
                int col0 = ThemePrefs.getColorIndex(act0);
                String[] stn = ThemePrefs.styleNames(act0);
                String[] cln = ThemePrefs.colorNames(act0);
                String colorLabel = (col0 >= 0 && col0 < cln.length)
                        ? cln[col0] : host.getString(R.string.tc_color_default);
                tvThemeMode.setText(stn[style0 % stn.length]
                        + " · " + colorLabel
                        + " · " + (tm0 == 2 ? host.getString(R.string.j_021) : tm0 == 1 ? host.getString(R.string.j_022) : host.getString(R.string.str_026)));
            }
        }
    }

    private void bindTimeoutAndRetry(View view) {
        View btnTimeout = view.findViewById(R.id.btn_timeout);
        View btnRetry = view.findViewById(R.id.btn_retry);
        TextView tvRetryDesc = view.findViewById(R.id.tv_retry_desc);
        TextView tvTimeoutDesc = view.findViewById(R.id.tv_timeout_desc);
        if (btnTimeout != null) {
            btnTimeout.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                final int cur = AppPrefs.getTimeoutSec(act);
                String[] timeouts = {host.getString(R.string.j_029), host.getString(R.string.j_030), host.getString(R.string.j_031), host.getString(R.string.j_032)};
                int sel = cur == 10 ? 0 : cur == 30 ? 2 : cur == 60 ? 3 : 1;
                UiDialog.showPickerWithDesc(act, host.getString(R.string.j_033),
                        host.getString(R.string.j_034), timeouts, sel, w -> {
                    int sec = w == 0 ? 10 : w == 2 ? 30 : w == 3 ? 60 : 15;
                    AppPrefs.setTimeoutSec(act, sec);
                    if (tvTimeoutDesc != null) tvTimeoutDesc.setText(SettingsSummaries.timeout(host.requireCtx()));
                });
            });
        }
        if (btnRetry != null) {
            if (tvRetryDesc != null) tvRetryDesc.setText(SettingsSummaries.retry(host.requireCtx()));
            btnRetry.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                String[] retries = {"0", "1", "2", "3", "5"};
                int curRetry = AppPrefs.getRetryCount(act);
                int retrySel = 0;
                for (int i = 0; i < retries.length; i++) {
                    if (Integer.parseInt(retries[i]) == curRetry) retrySel = i;
                }
                UiDialog.showPickerWithDesc(act, host.getString(R.string.retry_title),
                        host.getString(R.string.retry_desc), retries, retrySel, r -> {
                            AppPrefs.setRetryCount(act, Integer.parseInt(retries[r]));
                            if (tvRetryDesc != null) tvRetryDesc.setText(SettingsSummaries.retry(host.requireCtx()));
                            if (tvTimeoutDesc != null) tvTimeoutDesc.setText(SettingsSummaries.timeout(host.requireCtx()));
                        });
            });
        }
    }

    private void bindCurrency(View view) {
        View btnCurrency = view.findViewById(R.id.btn_currency);
        TextView tvCurrencyDesc = view.findViewById(R.id.tv_currency_desc);
        if (btnCurrency != null) {
            btnCurrency.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                String[] modes = {host.getString(R.string.j_005), "CNY", "USD", host.getString(R.string.rate_custom), host.getString(R.string.rate_refresh)};
                UiDialog.showPickerWithDesc(act, host.getString(R.string.j_035),
                        host.getString(R.string.rate_desc), modes, AppPrefs.getDisplayCurrency(act), w -> {
                    if (w == 3) {
                        // 自定义汇率：用户填写「汇率 JSON 地址」，App 拉取该地址并解析 {"usd_cny": 7.2}
                        UiDialog.showInputWithDesc(act, host.getString(R.string.rate_title),
                                host.getString(R.string.rate_url_desc), host.getString(R.string.rate_url_hint), AppPrefs.getRateUrl(act), url -> {
                            if (url == null || url.trim().isEmpty()) {
                                AppPrefs.setRateUrl(act, null);
                                android.widget.Toast.makeText(act, host.getString(R.string.rate_cleared), android.widget.Toast.LENGTH_SHORT).show();
                                return;
                            }
                            AppPrefs.setRateUrl(act, url.trim());
                            android.widget.Toast.makeText(act, host.getString(R.string.rate_fetching), android.widget.Toast.LENGTH_SHORT).show();
                            AppExecutors.io().execute(() -> {
                                final double rate = FxRateFetcher.fetch(act);
                                act.runOnUiThread(() -> {
                                    if (rate > 0) {
                                        android.widget.Toast.makeText(act,
                                                host.getString(R.string.rate_saved) + rate, android.widget.Toast.LENGTH_SHORT).show();
                                    } else {
                                        android.widget.Toast.makeText(act,
                                                host.getString(R.string.rate_invalid), android.widget.Toast.LENGTH_SHORT).show();
                                    }
                                });
                            });
                        });
                        return;
                    }
                    if (w == 4) {
                        if (AppPrefs.getRateUrl(act) == null) {
                            android.widget.Toast.makeText(act, host.getString(R.string.rate_no_url), android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        android.widget.Toast.makeText(act, host.getString(R.string.rate_fetching), android.widget.Toast.LENGTH_SHORT).show();
                        AppExecutors.io().execute(() -> {
                            final double rate = FxRateFetcher.fetch(act);
                            act.runOnUiThread(() -> {
                                if (rate > 0) {
                                    android.widget.Toast.makeText(act,
                                            host.getString(R.string.rate_saved) + rate, android.widget.Toast.LENGTH_SHORT).show();
                                } else {
                                    android.widget.Toast.makeText(act,
                                            host.getString(R.string.rate_invalid), android.widget.Toast.LENGTH_SHORT).show();
                                }
                            });
                        });
                        return;
                    }
                    AppPrefs.setDisplayCurrency(act, w);
                    if (tvCurrencyDesc != null)
                        tvCurrencyDesc.setText(w == 1 ? "CNY" : w == 2 ? "USD" : host.getString(R.string.j_005));
                });
            });
        }
    }

    private void bindProxy(View view) {
        View btnProxy = view.findViewById(R.id.btn_proxy);
        Switch swProxy = view.findViewById(R.id.sw_proxy);
        TextView tvProxyDesc = view.findViewById(R.id.tv_proxy_desc);
        if (btnProxy != null && swProxy != null) {
            swProxy.setChecked(AppPrefs.isProxyEnabled(host.getActivity()));
            if (tvProxyDesc != null) tvProxyDesc.setText(SettingsSummaries.proxy(SettingsBinder.this.host.requireCtx()));
            swProxy.setOnCheckedChangeListener((b, isChecked) -> {
                AppPrefs.setProxyEnabled(host.getActivity(), isChecked);
                if (tvProxyDesc != null) tvProxyDesc.setText(SettingsSummaries.proxy(SettingsBinder.this.host.requireCtx()));
            });
            btnProxy.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                UiDialog.showProxyEditor(act, host.getString(R.string.j_039),
                        host.getString(R.string.j_040),
                        AppPrefs.getProxyHost(act), AppPrefs.getProxyPort(act),
                        AppPrefs.getProxyUser(act), AppPrefs.getProxyPass(act),
                        AppPrefs.getProxyType(act), (proxyHost, port, user, pass, type) -> {
                            AppPrefs.setProxyHost(act, proxyHost);
                            AppPrefs.setProxyPort(act, port);
                            AppPrefs.setProxyUser(act, user);
                            AppPrefs.setProxyPass(act, pass);
                            AppPrefs.setProxyType(act, type);
                            if (tvProxyDesc != null) tvProxyDesc.setText(SettingsSummaries.proxy(SettingsBinder.this.host.requireCtx()));
                        });
            });
        }
    }

    private void bindFontSize(View view) {
        View btnFontSize = view.findViewById(R.id.btn_font_size);
        TextView tvFontSize = view.findViewById(R.id.tv_font_size);
        if (btnFontSize != null && tvFontSize != null) {
            tvFontSize.setText(AppPrefs.getFontSize(host.getActivity()) == 0 ? host.getString(R.string.j_044)
                    : AppPrefs.getFontSize(host.getActivity()) == 2 ? host.getString(R.string.j_045) : host.getString(R.string.j_046));
            btnFontSize.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                String[] opts = {host.getString(R.string.j_044), host.getString(R.string.j_046), host.getString(R.string.j_045)};
                UiDialog.showPicker(act, host.getString(R.string.j_047), opts, AppPrefs.getFontSize(act), w -> {
                    AppPrefs.setFontSize(act, w);
                    act.recreate();
                });
            });
        }
    }

    private void bindAdvancedNetwork(View view) {
        View btnAdvancedNet = view.findViewById(R.id.btn_advanced_net);
        if (btnAdvancedNet != null) {
            btnAdvancedNet.setOnClickListener(v -> AdvancedNetworkPanel.show(host.getActivity()));
        }
    }

    private void bindNetwork(View view) {
        View btnNetwork = view.findViewById(R.id.btn_network);
        TextView tvNetworkDesc = view.findViewById(R.id.tv_network_desc);
        if (btnNetwork != null) {
            if (tvNetworkDesc != null) tvNetworkDesc.setText(SettingsSummaries.network(host.requireCtx()));
            btnNetwork.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                NetworkSettingsPanel.show(act, () -> {
                    if (tvNetworkDesc != null && host.getActivity() != null) {
                        tvNetworkDesc.setText(SettingsSummaries.network(host.requireCtx()));
                    }
                });
            });
        }
    }

    private void bindTokenTool(View view) {
        View btnTokenEst = view.findViewById(R.id.btn_token_est);
        if (btnTokenEst != null) {
            btnTokenEst.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                UiDialog.showInputWithDesc(act, host.getString(R.string.j_068),
                        host.getString(R.string.j_069), host.getString(R.string.j_070), "", input -> {
                    int tokens = TokenEstimator.estimate(input);
                    TokenUsageStore.add(act, tokens); // 记录用量（按天累计）
                    UiDialog.showInfo(act, host.getString(R.string.j_071),
                            host.getString(R.string.token_result, input.length(), tokens,
                                    TokenUsageStore.today(act)));
                });
            });
        }
    }

    private void bindClearData(View view) {
        View btnClearData = view.findViewById(R.id.btn_clear_data);
        if (btnClearData != null) {
            btnClearData.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                UiDialog.showConfirm(act, host.getString(R.string.j_076),
                        host.getString(R.string.j_077),
                        host.getString(R.string.j_078), host.getString(R.string.j_016),
                        () -> act.wipeAndRestart(), null);
            });
        }
    }

    private void bindUpdate(View view) {
        View btnUpdate = view.findViewById(R.id.btn_update);
        if (btnUpdate != null) {
            btnUpdate.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act != null) UpdateChecker.check(act, true);
            });
        }
    }

    private void bindMuteRows(View view) {
        MuteRows.bind(host.requireCtx(), view, R.id.btn_mute_update, R.id.tv_mute_update_desc, true);
        MuteRows.bind(host.requireCtx(), view, R.id.btn_mute_notice, R.id.tv_mute_notice_desc, false);
    }

    private void bindDepsAndAbout(View view) {
        View btnAbout = view.findViewById(R.id.btn_about);
        View btnDeps = view.findViewById(R.id.btn_deps);
        if (btnDeps != null) {
            btnDeps.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act != null) act.showDependenciesFragment();
            });
        }

        btnAbout.setOnClickListener(v -> {
            MainActivity act = (MainActivity) host.getActivity();
            if (act != null) act.showAboutFragment();
        });
    }

    private void bindChangeKey(View view) {
        View btnChangeKey = view.findViewById(R.id.btn_change_key);
        btnChangeKey.setOnClickListener(v -> {
            MainActivity act = (MainActivity) host.getActivity();
            if (act == null) return;
            String[] opts = {host.getString(R.string.settings_update_key_inline),
                    host.getString(R.string.settings_back_to_login)};
            UiDialog.showPickerWithDesc(act, host.getString(R.string.settings_change_key_title),
                    host.getString(R.string.settings_change_key_desc), opts, -1, w -> {
                        if (w == 1) {
                            act.onChangeKey();
                            return;
                        }
                        String current = CryptoManager.read(act, MainActivity.providerKeyName(act.getCurrentProviderId()));
                        UiDialog.showInputWithDesc(act, host.getString(R.string.settings_update_key_inline),
                                host.getString(R.string.settings_update_key_desc), KeyHints.forProvider(host.requireCtx(), act.getCurrentProviderId()),
                                current == null ? "" : current, key -> {
                                    if (key == null || key.trim().isEmpty()) return;
                                    if (!ProviderConfig.isValidKey(act.getCurrentProviderId(), key.trim())) {
                                        android.widget.Toast.makeText(act, host.getString(R.string.err_bad_key),
                                                android.widget.Toast.LENGTH_SHORT).show();
                                        return;
                                    }
                                    boolean saved = CryptoManager.save(act,
                                            MainActivity.providerKeyName(act.getCurrentProviderId()), key.trim());
                                    if (!saved) {
                                        android.widget.Toast.makeText(act, host.getString(R.string.key_save_failed),
                                                android.widget.Toast.LENGTH_LONG).show();
                                        return;
                                    }
                                    act.updateCurrentKey(key.trim());
                                    android.widget.Toast.makeText(act, host.getString(R.string.settings_key_updated),
                                            android.widget.Toast.LENGTH_SHORT).show();
                                });
                    });
        });
    }

    private void bindAccounts(View view) {
        View btnAccounts = view.findViewById(R.id.btn_accounts);
        if (btnAccounts != null) {
            btnAccounts.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act != null) AccountDialogs.manage(act, act.getCurrentProviderId());
            });
        }
    }

    private void bindSwitchProvider(View view) {
        View btnSwitchProvider = view.findViewById(R.id.btn_switch_provider);
        if (btnSwitchProvider != null) {
            btnSwitchProvider.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act == null) return;
                Intent it = new Intent(act, ProviderCenterActivity.class);
                it.putExtra(ProviderCenterActivity.EXTRA_CURRENT, act.getCurrentProviderId());
                host.startActivityForResult(it, SettingsFragment.REQ_PICK_PROVIDER);
            });
        }
    }

    private void bindDebug(View view) {
        View btnDebug = view.findViewById(R.id.btn_debug);
        btnDebug.setOnClickListener(v -> {
            MainActivity act = (MainActivity) host.getActivity();
            if (act != null) act.showDebugFragment();
        });
    }

    private void finishBindings(View view) {
        host.bindExtraRows(view);
        host.bindStaggerRow(view);
        host.bindBackGuardRow(view);
        host.applyGroupFilter(view);
        host.applyGroupTitle(view);
        host.scrollToRequestedRow(view);
        // 老版设置是一整页长列表，找得到才算能用：给个就地筛选的搜索框
        SettingsSearchBar.attach(host.getActivity(), view, view.findViewById(R.id.settings_body));

        SettingsMotion.enter(view, host.groupFilter);
        ThemeUtils.apply(view);
        // 分类图标已经按分类做了深浅阶梯，不能再被“所有 ImageView 统一刷成强调色”覆盖。
        ImageView btnBack = view.findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setColorFilter(ThemeUtils.textPrimary(host.getActivity()));
        }
    }
}
