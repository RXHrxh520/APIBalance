package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 设置路由解析：Intent 深链、进程重建恢复和设置搜索都先经过这里。
 * 只接受 canonical 的 home 或已知分类/已知行，未知值返回 null，避免脏路由把整页设置误当成详情页。
 */
public final class SettingsRoute {

    private SettingsRoute() {
    }

    /** 解析 "home" 或分类 key；忽略空白/大小写，未知返回 null。 */
    public static String parse(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.isEmpty()) return null;
        if (SettingsCatalog.HOME.equals(s)) return SettingsCatalog.HOME;
        return SettingsCatalog.normalizeGroup(s);
    }

    public static boolean isHome(String raw) {
        return SettingsCatalog.HOME.equals(parse(raw));
    }

    /** 只接受该分类下真实存在的行；不合法返回 null。 */
    public static String rowKey(String group, String row) {
        SettingsCatalog.RowDef def = SettingsCatalog.row(group, row);
        return def == null ? null : def.key;
    }

    /** 解析行对应的 View ID；路由不合法返回 0。 */
    public static int rowId(String group, String row) {
        SettingsCatalog.RowDef def = SettingsCatalog.row(group, row);
        return def == null ? 0 : def.id;
    }
}
