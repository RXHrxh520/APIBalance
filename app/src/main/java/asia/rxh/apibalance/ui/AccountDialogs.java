package asia.rxh.apibalance.ui;

import android.app.Activity;
import android.widget.Toast;

import java.util.List;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.AccountManager;
import asia.rxh.apibalance.model.ProviderConfig;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 多账户弹窗：切换、改名、删除、新增。
 *
 * <p>账户数据本身在 {@link AccountManager}，这里只负责把「一堆账户」摆成能点的列表。
 * 原来埋在设置页一千四百行里，改一个按钮要顺着三层嵌套回调找半天。</p>
 */
public final class AccountDialogs {

    private AccountDialogs() {
    }

    /** 账户列表：当前账户带标记，末尾是「新增账户」。 */
    public static void manage(final MainActivity act, final int pid) {
        final List<AccountManager.Account> accounts = AccountManager.getAccounts(act, pid);
        final AccountManager.Account active = AccountManager.active(act, pid);

        String[] names = new String[accounts.size() + 1];
        for (int i = 0; i < accounts.size(); i++) {
            AccountManager.Account a = accounts.get(i);
            StringBuilder sb = new StringBuilder(a.name);
            if (active != null && active.id.equals(a.id)) {
                sb.append(" · ").append(act.getString(R.string.account_in_use));
            }
            if (a.keyMissing) {
                sb.append(" · ").append(act.getString(R.string.account_unavailable));
            }
            names[i] = sb.toString();
        }
        names[accounts.size()] = act.getString(R.string.account_add_new);
        if (accounts.isEmpty()) {
            // 没有账户时直接进新增，避免只弹一条「新增账户」的空列表。
            add(act, pid);
            return;
        }

        UiDialog.showPicker(act, act.getString(R.string.j_081, ProviderConfig.get(act, pid).name),
                names, -1, w -> {
                    if (w == accounts.size()) {
                        add(act, pid);
                        return;
                    }
                    final AccountManager.Account acc = accounts.get(w);
                    String[] ops = {act.getString(R.string.account_use),
                            act.getString(R.string.account_rename),
                            act.getString(R.string.custom_delete)};
                    UiDialog.showPickerWithDesc(act,
                            act.getString(R.string.j_085) + acc.name + act.getString(R.string.j_086),
                            act.getString(R.string.j_087), ops, -1, op -> {
                                if (op == 0) {
                                    use(act, pid, acc);
                                } else if (op == 1) {
                                    rename(act, pid, acc);
                                } else if (op == 2) {
                                    remove(act, pid, acc);
                                }
                            });
                });
    }

    private static void use(MainActivity act, int pid, AccountManager.Account acc) {
        if (acc.keyMissing) {
            toast(act, act.getString(R.string.account_activate_failed));
        } else if (AccountManager.activate(act, pid, acc.id)) {
            act.onLoginSuccess(acc.key, pid, true);
        } else {
            toast(act, act.getString(R.string.account_activate_failed));
        }
    }

    private static void rename(MainActivity act, int pid, AccountManager.Account acc) {
        UiDialog.showInput(act, act.getString(R.string.account_rename),
                act.getString(R.string.j_089), acc.name, newName -> {
                    if (newName == null || newName.trim().isEmpty()) {
                        toast(act, act.getString(R.string.j_090));
                        return;
                    }
                    if (AccountManager.rename(act, pid, acc.id, newName.trim())) {
                        toast(act, act.getString(R.string.j_091) + newName.trim());
                    } else {
                        toast(act, act.getString(R.string.account_rename_failed));
                    }
                });
    }

    private static void remove(MainActivity act, int pid, AccountManager.Account acc) {
        UiDialog.showConfirm(act, act.getString(R.string.j_093),
                act.getString(R.string.j_094) + acc.name + act.getString(R.string.j_095),
                act.getString(R.string.custom_delete), act.getString(R.string.j_016),
                () -> {
                    AccountManager.removeById(act, pid, acc.id);
                    toast(act, act.getString(R.string.account_deleted) + acc.name);
                }, null);
    }

    /** 新增账户：名字 + Key，保存后直接加密落到该服务商名下。 */
    public static void add(MainActivity act, final int pid) {
        UiDialog.showInput(act, act.getString(R.string.account_add_new),
                act.getString(R.string.j_100), "", name -> {
                    if (name == null || name.trim().isEmpty()) {
                        toast(act, act.getString(R.string.j_101));
                        return;
                    }
                    UiDialog.showInputWithDesc(act, act.getString(R.string.account_add_key),
                            act.getString(R.string.settings_update_key_desc),
                            KeyHints.forProvider(act, pid), "", key -> {
                                if (key == null || key.trim().isEmpty()) return;
                                if (AccountManager.saveAccount(act.getApplicationContext(), pid,
                                        name.trim(), key.trim())) {
                                    toast(act, act.getString(R.string.j_102) + name.trim());
                                } else {
                                    toast(act, act.getString(R.string.account_add_failed));
                                }
                            });
                });
    }

    private static void toast(Activity act, String msg) {
        Toast.makeText(act, msg, Toast.LENGTH_SHORT).show();
    }
}