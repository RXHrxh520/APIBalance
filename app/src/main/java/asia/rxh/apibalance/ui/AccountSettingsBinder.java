package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Intent;
import android.view.View;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.util.CryptoManager;

/** 设置页的账户、服务商切换与调试入口绑定。 */
final class AccountSettingsBinder {

    private AccountSettingsBinder() {
    }

    static void bindChangeKey(SettingsFragment host, View view) {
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

    static void bindAccounts(SettingsFragment host, View view) {
        View btnAccounts = view.findViewById(R.id.btn_accounts);
        if (btnAccounts != null) {
            btnAccounts.setOnClickListener(v -> {
                MainActivity act = (MainActivity) host.getActivity();
                if (act != null) AccountDialogs.manage(act, act.getCurrentProviderId());
            });
        }
    }

    static void bindSwitchProvider(SettingsFragment host, View view) {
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

    static void bindDebug(SettingsFragment host, View view) {
        View btnDebug = view.findViewById(R.id.btn_debug);
        btnDebug.setOnClickListener(v -> {
            MainActivity act = (MainActivity) host.getActivity();
            if (act != null) act.showDebugFragment();
        });
    }

}
