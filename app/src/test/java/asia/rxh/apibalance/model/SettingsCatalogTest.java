package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 设置目录与路由解析：新旧两套界面共用同一份数据，不能出现重复项或脏路由。 */
public class SettingsCatalogTest {

    @Test
    public void groupsAndRowsAreUniqueAndConsistent() {
        Set<String> groups = new HashSet<String>();
        Set<String> keys = new HashSet<String>();
        Set<Integer> ids = new HashSet<Integer>();
        assertEquals(SettingsCatalog.GROUPS.length, SettingsCatalog.GROUP_TITLES.length);
        assertEquals(SettingsCatalog.GROUPS.length, SettingsCatalog.GROUP_SUBTITLES.length);
        assertEquals(SettingsCatalog.GROUPS.length, SettingsCatalog.GROUP_ICONS.length);
        for (String g : SettingsCatalog.GROUPS) {
            assertTrue("duplicate group " + g, groups.add(g));
            assertNotNull(SettingsCatalog.normalizeGroup(g));
            assertTrue(SettingsCatalog.rowsOf(g).length > 0);
        }
        for (String key : SettingsCatalog.ALL_ROWS) {
            SettingsCatalog.RowDef row = SettingsCatalog.rowByKey(key);
            assertNotNull("missing row " + key, row);
            assertTrue("duplicate key " + key, keys.add(key));
            assertTrue("duplicate id " + key, ids.add(row.id));
            assertTrue(row.groupIndex >= 0 && row.groupIndex < SettingsCatalog.GROUPS.length);
            assertEquals(key, row.key);
            assertNotNull(SettingsCatalog.rowById(row.id));
            assertEquals(row.key, SettingsCatalog.row(row.group(), key).key);
            assertTrue("missing label " + key, row.titleRes != 0);
        }
        assertEquals(keys.size(), SettingsCatalog.ALL_ROWS.length);
        assertEquals(keys.size(), SettingsCatalog.allRowIds().length);
    }

    @Test
    public void unknownGroupNoLongerFallsBackToWholePage() {
        assertEquals(0, SettingsCatalog.rowsOf("not-a-group").length);
        assertEquals(0, SettingsCatalog.rowIdsOf("not-a-group").length);
        assertEquals(0, SettingsCatalog.rowIdsOf(null).length);
        assertEquals(-1, SettingsCatalog.groupIndexOf("not-a-group"));
        assertNull(SettingsCatalog.normalizeGroup("general/x"));
    }

    @Test
    public void proRowsKeepExpectedOpenBehavior() {
        assertTrue(SettingsCatalog.isPro("btn_experimental"));
        assertTrue(SettingsCatalog.isPro("btn_proxy"));
        assertTrue(SettingsCatalog.isPro("btn_debug"));
        assertFalse(SettingsCatalog.isPro("btn_backup"));
        assertFalse(SettingsCatalog.isPro("btn_security_center"));
        assertFalse(SettingsCatalog.isPro("not-a-row"));
        assertFalse(SettingsCatalog.isProId(0));
    }

    @Test
    public void routeParserCanonicalizesAndRejectsJunk() {
        assertEquals("home", SettingsRoute.parse("home"));
        assertEquals("home", SettingsRoute.parse("  HOME "));
        assertTrue(SettingsRoute.isHome("Home"));
        assertEquals("appearance", SettingsRoute.parse(" Appearance "));
        assertEquals("advanced", SettingsRoute.parse("advanced"));
        assertNull(SettingsRoute.parse("nope"));
        assertNull(SettingsRoute.parse("home/general"));
        assertNull(SettingsRoute.parse(""));
        assertNull(SettingsRoute.parse(null));

        assertEquals("btn_backup", SettingsRoute.rowKey("advanced", " btn_backup "));
        assertEquals(SettingsRoute.rowId("advanced", "btn_backup"), SettingsCatalog.rowByKey("btn_backup").id);
        // 行存在但分类不对，不能当作合法路由
        assertNull(SettingsRoute.rowKey("advanced", "btn_theme"));
        assertNull(SettingsRoute.rowKey("general", "nope"));
        assertEquals(0, SettingsRoute.rowId("unknown", "btn_backup"));
    }
}
