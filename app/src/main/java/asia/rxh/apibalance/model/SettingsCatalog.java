package asia.rxh.apibalance.model;

import asia.rxh.apibalance.R;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import java.util.HashMap;
import java.util.Map;

/**
 * 设置目录的唯一数据源：新版（分类首页 + 分类详情）和旧版（整页长列表）共用。
 *
 * <p>每个功能行只在这里声明一次：所属分类、行 ID、标题资源、是否专业模式项。
 * 之前的 ALL_ROWS / GROUP_MAP / PRO_IDS 三份手写列表以及运行时 getIdentifier 查找都已合并到这里，
 * 添加或移动设置项时不需要在旧版和新版各改一遍。</p>
 */
public final class SettingsCatalog {

    /** 新版设置首页的哨兵路由，与旧版整页区分。 */
    public static final String HOME = "home";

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

    public static final class RowDef {
        public final String key;
        public final int id;
        public final int groupIndex;
        public final int titleRes;
        public final boolean pro;

        RowDef(String key, int id, int groupIndex, int titleRes, boolean pro) {
            this.key = key;
            this.id = id;
            this.groupIndex = groupIndex;
            this.titleRes = titleRes;
            this.pro = pro;
        }

        public String group() {
            return GROUPS[groupIndex];
        }
    }

    private static final RowDef[] ROWS;
    public static final String[] ALL_ROWS;
    private static final int[][] GROUP_ROWS;
    private static final Map<String, RowDef> BY_KEY = new HashMap<String, RowDef>();
    private static final Map<Integer, RowDef> BY_ID = new HashMap<Integer, RowDef>();
    private static final Map<String, Integer> GROUP_INDEX = new HashMap<String, Integer>();

    static {
        for (int i = 0; i < GROUPS.length; i++) GROUP_INDEX.put(GROUPS[i], i);

        RowDef[] rows = {
                // general
                row("btn_lang", R.id.btn_lang, 0, R.string.str_025, false),
                row("btn_font_size", R.id.btn_font_size, 0, R.string.str_031, false),
                row("btn_currency", R.id.btn_currency, 0, R.string.str_033, false),
                row("row_back_guard", R.id.row_back_guard, 0, R.string.back_guard_title, false),
                row("btn_onboarding", R.id.btn_onboarding, 0, R.string.onboarding_title, false),
                // appearance
                row("btn_theme", R.id.btn_theme, 1, R.string.str_023, false),
                row("btn_legacy_toggle", R.id.btn_legacy_toggle, 1, R.string.legacy_on, false),
                row("row_auto_dark", R.id.row_auto_dark, 1, R.string.auto_dark, true),
                row("row_cat_animation", R.id.row_cat_animation, 1, R.string.settings_stagger_title, false),
                // network
                row("btn_proxy", R.id.btn_proxy, 2, R.string.str_067, true),
                row("btn_network", R.id.btn_network, 2, R.string.net_settings_title, true),
                row("btn_advanced_net", R.id.btn_advanced_net, 2, R.string.str_069, true),
                row("btn_timeout", R.id.btn_timeout, 2, R.string.str_065, false),
                row("btn_retry", R.id.btn_retry, 2, R.string.retry_title, false),
                // account
                row("btn_accounts", R.id.btn_accounts, 3, R.string.str_036, false),
                row("btn_change_key", R.id.btn_change_key, 3, R.string.str_038, false),
                row("btn_switch_provider", R.id.btn_switch_provider, 3, R.string.str_040, false),
                row("btn_token_est", R.id.btn_token_est, 3, R.string.str_042, true),
                // notify
                row("row_auto_refresh", R.id.row_auto_refresh, 4, R.string.str_047, false),
                row("row_alert", R.id.row_alert, 4, R.string.str_045, false),
                row("row_sticky", R.id.row_sticky, 4, R.string.str_051, false),
                row("row_quiet", R.id.row_quiet, 4, R.string.str_049, false),
                row("row_float", R.id.row_float, 4, R.string.str_054, false),
                row("btn_float_style", R.id.btn_float_style, 4, R.string.float_style_title, false),
                // privacy
                row("row_lock", R.id.row_lock, 5, R.string.str_056, false),
                row("row_lock_limit", R.id.row_lock_limit, 5, R.string.lock_limit_title, false),
                row("row_auto_lock", R.id.row_auto_lock, 5, R.string.auto_lock, true),
                row("row_hide_balance", R.id.row_hide_balance, 5, R.string.str_058, false),
                row("row_no_screenshot", R.id.row_no_screenshot, 5, R.string.str_060, true),
                row("row_no_notify", R.id.row_no_notify, 5, R.string.str_062, true),
                row("btn_lock_delay", R.id.btn_lock_delay, 5, R.string.lock_delay_row_title, false),
                row("btn_lock_method", R.id.btn_lock_method, 5, R.string.lock_method_title, false),
                row("btn_f2a", R.id.btn_f2a, 5, R.string.f2a_row_title, false),
                row("btn_permission_center", R.id.btn_permission_center, 5, R.string.perm_center_title, false),
                row("btn_security_center", R.id.btn_security_center, 5, R.string.sec_center_title, false),
                // advanced
                row("row_pro_mode", R.id.row_pro_mode, 6, R.string.pro_mode_title, false),
                row("btn_experimental", R.id.btn_experimental, 6, R.string.exp_title, true),
                row("btn_backup", R.id.btn_backup, 6, R.string.backup_row_title, false),
                row("btn_clear_data", R.id.btn_clear_data, 6, R.string.str_075, false),
                row("btn_debug", R.id.btn_debug, 6, R.string.str_077, true),
                // about
                row("btn_about", R.id.btn_about, 7, R.string.str_071, false),
                row("btn_update", R.id.btn_update, 7, R.string.str_072, false),
                row("btn_mute_update", R.id.btn_mute_update, 7, R.string.mute_update_title, false),
                row("btn_mute_notice", R.id.btn_mute_notice, 7, R.string.mute_notice_title, false),
                row("btn_deps", R.id.btn_deps, 7, R.string.settings_deps_title, true)
        };
        ROWS = rows;
        ALL_ROWS = new String[rows.length];
        for (int i = 0; i < rows.length; i++) {
            RowDef r = rows[i];
            if (BY_KEY.put(r.key, r) != null) {
                throw new IllegalStateException("duplicate settings row key: " + r.key);
            }
            if (BY_ID.put(r.id, r) != null) {
                throw new IllegalStateException("duplicate settings row id: " + r.key);
            }
            ALL_ROWS[i] = r.key;
        }

        GROUP_ROWS = new int[GROUPS.length][];
        for (int g = 0; g < GROUPS.length; g++) {
            int count = 0;
            for (int i = 0; i < rows.length; i++) if (rows[i].groupIndex == g) count++;
            int[] ids = new int[count];
            int pos = 0;
            for (int i = 0; i < rows.length; i++) {
                if (rows[i].groupIndex == g) ids[pos++] = rows[i].id;
            }
            GROUP_ROWS[g] = ids;
        }
    }

    private static RowDef row(String key, int id, int groupIndex, int titleRes, boolean pro) {
        return new RowDef(key, id, groupIndex, titleRes, pro);
    }

    private SettingsCatalog() {
    }

    /** 分类是否存在（忽略首尾空白和大小写）。 */
    public static String normalizeGroup(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT);
        return GROUP_INDEX.containsKey(s) ? s : null;
    }

    /** 分类下标；未知返回 -1。 */
    public static int groupIndexOf(String group) {
        String g = normalizeGroup(group);
        if (g == null) return -1;
        Integer i = GROUP_INDEX.get(g);
        return i == null ? -1 : i.intValue();
    }

    /** 分类下标 → 稳定字符串 key。 */
    public static String groupKey(int index) {
        return index >= 0 && index < GROUPS.length ? GROUPS[index] : null;
    }

    /** 某个分类下的行 ID，按目录声明顺序；未知分类返回空数组，不再回落成整页。 */
    public static int[] rowIdsOf(String group) {
        int idx = groupIndexOf(group);
        if (idx < 0) return new int[0];
        int[] src = GROUP_ROWS[idx];
        int[] copy = new int[src.length];
        System.arraycopy(src, 0, copy, 0, src.length);
        return copy;
    }

    /** 某个分类下的行 key（搜索/测试使用）；未知分类返回空数组。 */
    public static String[] rowsOf(String group) {
        int idx = groupIndexOf(group);
        if (idx < 0) return new String[0];
        int[] ids = GROUP_ROWS[idx];
        String[] out = new String[ids.length];
        for (int i = 0; i < ids.length; i++) out[i] = BY_ID.get(ids[i]).key;
        return out;
    }

    public static int[] allRowIds() {
        int[] ids = new int[ROWS.length];
        for (int i = 0; i < ROWS.length; i++) ids[i] = ROWS[i].id;
        return ids;
    }

    public static RowDef rowById(int id) {
        return BY_ID.get(id);
    }

    public static RowDef rowByKey(String key) {
        if (key == null) return null;
        return BY_KEY.get(key.trim().toLowerCase(java.util.Locale.ROOT));
    }

    public static RowDef row(String group, String key) {
        String g = normalizeGroup(group);
        RowDef r = rowByKey(key);
        return r != null && g != null && g.equals(r.group()) ? r : null;
    }

    /** 兼容旧调用：按行名判断是否专业模式项；未知行返回 false。 */
    public static boolean isPro(String key) {
        RowDef r = rowByKey(key);
        return r != null && r.pro;
    }

    public static boolean isProId(int id) {
        RowDef r = BY_ID.get(id);
        return r != null && r.pro;
    }

    /** 旧版长列表的六个分段标题；新增布局分段时只需在这里补 ID。 */
    public static int[] sectionHeaderIds() {
        return new int[]{R.id.sec_hdr_1, R.id.sec_hdr_2, R.id.sec_hdr_3,
                R.id.sec_hdr_4, R.id.sec_hdr_5, R.id.sec_hdr_6};
    }
}
