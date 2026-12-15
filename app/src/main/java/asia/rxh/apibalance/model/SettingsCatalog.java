package asia.rxh.apibalance.model;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.ui.SettingsFragment;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** 设置目录（v1.5 从 SettingsFragment 里抽出来的纯数据类）。 */
public final class SettingsCatalog {

    /** 大分类标识。顺序即设置首页从上到下的展示顺序。 */
    public static final String[] GROUPS = {
            "general", "appearance", "network", "account", "notify", "privacy", "advanced", "about"};

    public static final int[] GROUP_TITLES = {
            R.string.cat_general, R.string.cat_appearance, R.string.cat_network,
            R.string.cat_account, R.string.cat_notify, R.string.cat_privacy,
            R.string.cat_advanced, R.string.cat_about};

    /** 分类副标题，说明该分类里到底有什么。 */
    public static final int[] GROUP_SUBTITLES = {
            R.string.cat_general_sub, R.string.cat_appearance_sub, R.string.cat_network_sub,
            R.string.cat_account_sub, R.string.cat_notify_sub, R.string.cat_privacy_sub,
            R.string.cat_advanced_sub, R.string.cat_about_sub};

    /** 分类图标：每个分类一个独立图标，避免重复。 */
    public static final int[] GROUP_ICONS = {
            R.drawable.ic_n_tune, R.drawable.ic_n_palette, R.drawable.ic_n_globe,
            R.drawable.ic_accounts, R.drawable.ic_n_bell, R.drawable.ic_n_shield,
            R.drawable.ic_n_build, R.drawable.ic_n_info};

    public static final String[] ALL_ROWS = {
            "btn_permission_center", "btn_theme", "btn_lang", "btn_onboarding",
            "btn_font_size", "row_auto_dark",
            "btn_currency", "btn_accounts", "btn_change_key", "btn_switch_provider", "btn_token_est",
            "row_alert", "row_auto_refresh", "row_quiet", "row_sticky", "row_float", "btn_float_style",
            "row_lock", "row_lock_limit", "row_auto_lock", "row_hide_balance", "row_no_screenshot", "row_no_notify",
            "btn_timeout", "btn_retry", "btn_proxy", "btn_network", "btn_advanced_net", "btn_update", "btn_deps",
            "btn_about", "btn_clear_data", "btn_debug", "row_pro_mode",
            "btn_mute_update", "btn_mute_notice",
            "btn_lock_delay", "btn_lock_method", "btn_f2a", "btn_legacy_toggle",
            "btn_security_center", "btn_backup", "btn_experimental",
            "row_cat_animation", "row_back_guard"};

    private static final Map<String, String[]> GROUP_MAP = new HashMap<String, String[]>();
    private static final Set<String> PRO_IDS = new HashSet<String>();

    static {
        // 通用：语言、字体、货币、返回确认、重新引导
        GROUP_MAP.put("general", new String[]{"btn_lang", "btn_font_size", "btn_currency",
                "row_back_guard", "btn_onboarding"});
        // 外观：主题中心、新旧界面切换、自动深色、列表动画
        GROUP_MAP.put("appearance", new String[]{"btn_theme", "btn_legacy_toggle",
                "row_auto_dark", "row_cat_animation"});
        // 网络：代理、DNS、高级网络、超时与重试（超时重试原本错放在通用里）
        GROUP_MAP.put("network", new String[]{"btn_proxy", "btn_network", "btn_advanced_net",
                "btn_timeout", "btn_retry"});
        // 账户：多账号、换密钥、切服务商、Token 估算
        GROUP_MAP.put("account", new String[]{"btn_accounts", "btn_change_key",
                "btn_switch_provider", "btn_token_est"});
        // 通知：自动刷新、余额提醒、静音时段、常驻通知、悬浮球
        GROUP_MAP.put("notify", new String[]{"row_auto_refresh", "row_alert", "row_sticky",
                "row_quiet", "row_float", "btn_float_style"});
        // 隐私与安全：锁、隐藏余额、截屏与通知隐藏、权限与安全体检
        GROUP_MAP.put("privacy", new String[]{"row_lock", "row_lock_limit", "row_auto_lock",
                "row_hide_balance", "row_no_screenshot", "row_no_notify",
                "btn_lock_delay", "btn_lock_method", "btn_f2a",
                "btn_permission_center", "btn_security_center"});
        // 进阶：专业模式、实验性功能、备份、清除数据、调试
        GROUP_MAP.put("advanced", new String[]{"row_pro_mode", "btn_experimental",
                "btn_backup", "btn_clear_data", "btn_debug"});
        // 关于：版本、更新、静音项、依赖声明
        GROUP_MAP.put("about", new String[]{"btn_about", "btn_update", "btn_mute_update",
                "btn_mute_notice", "btn_deps"});

        PRO_IDS.add("btn_advanced_net");
        PRO_IDS.add("btn_proxy");
        PRO_IDS.add("btn_network");
        PRO_IDS.add("btn_debug");
        PRO_IDS.add("btn_deps");
        PRO_IDS.add("btn_token_est");
        PRO_IDS.add("row_no_screenshot");
        PRO_IDS.add("row_no_notify");
        PRO_IDS.add("row_auto_dark");
        PRO_IDS.add("row_auto_lock");
        PRO_IDS.add("btn_experimental");
    }

    private SettingsCatalog() {
    }

    public static String[] rowsOf(String group) {
        String[] rows = GROUP_MAP.get(group);
        return rows == null ? ALL_ROWS : rows;
    }

    public static boolean isPro(String id) {
        return PRO_IDS.contains(id);
    }
}
