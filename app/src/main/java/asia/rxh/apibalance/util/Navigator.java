package asia.rxh.apibalance.util;

import asia.rxh.apibalance.ui.MainActivity;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.Fragment;
import android.app.FragmentManager;

/** 统一返回逻辑（v1.5）：先回上一级，栈空回主页，最后才退出。 */
public final class Navigator {

    private Navigator() {
    }

    /** Fragment 内的返回按钮统一走这里。 */
    public static void up(Fragment f) {
        if (f == null) return;
        Activity act = f.getActivity();
        if (act == null) return;
        FragmentManager fm = f.getFragmentManager();
        if (fm != null && fm.getBackStackEntryCount() > 0) {
            fm.popBackStack();
            return;
        }
        if (act instanceof MainActivity) {
            ((MainActivity) act).switchTab(0);
            return;
        }
        act.finish();
    }
}
