package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.model.SettingsCatalog;
import asia.rxh.apibalance.model.SettingsRoute;
import asia.rxh.apibalance.util.NavAnim;

/**
 * 主界面各二级页面的调度器。
 *
 * <p>只负责打开页面所需的返回栈与转场；锁屏状态由 {@link MainActivity} 统一判断，
 * 余额/趋势/设置三个主标签仍由 MainActivity.switchTab 负责。</p>
 */
final class MainPageRouter {

    private final MainActivity activity;

    MainPageRouter(MainActivity activity) {
        this.activity = activity;
    }

    private boolean requireUnlocked() {
        if (!activity.isUnlocked()) {
            activity.showLockFragment();
            return false;
        }
        return true;
    }

    private void replaceWithSlide(Fragment fragment) {
        activity.getFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.animator.slide_in_right, R.animator.slide_out_left)
                .replace(R.id.container, fragment)
                .addToBackStack(null)
                .commitAllowingStateLoss();
    }

    private void replaceWithEnter(Fragment fragment) {
        NavAnim.enter(activity.getFragmentManager()
                .beginTransaction()
                .replace(R.id.container, fragment)
                .addToBackStack(null))
                .commitAllowingStateLoss();
    }

    void showSettingsHome() {
        if (!requireUnlocked()) return;
        replaceWithSlide(new SettingsHomeFragment());
    }

    void showSettingsGroup(String group, String row) {
        if (!requireUnlocked()) return;
        String canonical = SettingsRoute.parse(group);
        if (canonical == null || SettingsCatalog.HOME.equals(canonical)) {
            showSettingsHome(); // 脏路由或 home 一律回设置首页，不能误开整页旧设置
            return;
        }
        SettingsFragment frag = row == null
                ? SettingsFragment.newInstance(canonical)
                : SettingsFragment.newInstance(canonical, row);
        replaceWithSlide(frag);
    }

    void showDependenciesFragment() {
        if (!requireUnlocked()) return;
        replaceWithSlide(new DependenciesFragment());
    }

    /** 贡献者页面（v1.5：骨架屏，数据后续接入）。 */
    void showContributorsFragment() {
        if (!requireUnlocked()) return;
        replaceWithEnter(new ContributorsFragment());
    }

    /** 实验性功能页面（v1.5：MD3 开关，开启前有风险协议）。 */
    void showExperimentalFragment() {
        if (!requireUnlocked()) return;
        replaceWithEnter(new ExperimentalFragment());
    }

    void showShareFragment() {
        if (!requireUnlocked()) return;
        replaceWithSlide(new ShareFragment());
    }

    void showAboutFragment() {
        if (!requireUnlocked()) return;
        replaceWithSlide(new AboutFragment());
    }

    /** 调试页保持原有入口行为，不额外加锁屏拦截。 */
    void showDebugFragment() {
        replaceWithSlide(new DebugFragment());
    }
}