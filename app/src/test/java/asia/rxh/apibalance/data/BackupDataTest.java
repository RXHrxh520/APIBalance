package asia.rxh.apibalance.data;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/** 新版单文件备份格式：严格结构校验、白名单与旧格式彻底拒绝。 */
public class BackupDataTest {

    private static String doc(String... lines) {
        StringBuilder sb = new StringBuilder(BackupData.HEADER).append('\n');
        for (String l : lines) sb.append(l).append('\n');
        return sb.toString();
    }

    @Test
    public void allowsOnlyWhitelistedDisplayPrefs() {
        assertTrue(BackupData.isAllowedPref("settings", "nickname", 's'));
        assertTrue(BackupData.isAllowedPref("settings", "language", 'i'));
        assertTrue(BackupData.isAllowedPref("theme", "style_index", 'i'));
        assertTrue(BackupData.isAllowedPref("theme", "color_index", 'i'));
        assertFalse(BackupData.isAllowedPref("settings", "lock_enabled", 'i'));
        assertFalse(BackupData.isAllowedPref("settings", "proxy_enabled", 'i'));
        assertFalse(BackupData.isAllowedPref("other", "nickname", 's'));
        assertFalse(BackupData.isAllowedPref("settings", "nickname", 'i'));
    }

    @Test
    public void acceptsStrictNewFormat() throws Exception {
        String text = doc(
                "C\t100\tQQ==",
                "P\t0\tQQ==",
                "P\t100\tQg==",
                "A\t0\tQQ==\tQg==",
                "D\tbalance_history\thistory\tW10=",
                "S\tsettings\tnickname\ts\tQQ==");
        assertEquals(6, BackupData.parse(text).size());
        assertEquals(0, BackupData.parse(doc()).size());
    }

    @Test
    public void rejectsOldHeaderAndOldKeysFormat() {
        assertThrows(IOException.class, () -> BackupData.parse("# APIBalance extras v1\nS\tsettings\tnickname\ts\tQQ==\n"));
        assertThrows(IOException.class, () -> BackupData.parse(doc("0\tQQ==")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("P\t0\tQQ==\textra")));
    }

    @Test
    public void rejectsUnknownOrBehaviorPrefs() {
        assertThrows(IOException.class, () -> BackupData.parse(doc("S\tsettings\tlock_enabled\ti\tMQ==")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("S\tsettings\tnickname\ti\tMQ==")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("D\tsettings\tlock_enabled\tW10=")));
    }

    @Test
    public void rejectsDuplicatesAndDanglingCustomKeys() {
        assertThrows(IOException.class, () -> BackupData.parse(doc("P\t0\tQQ==", "P\t0\tQg==")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("S\tsettings\tnickname\ts\tQQ==", "S\tsettings\tnickname\ts\tQg==")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("C\t100\tQQ==", "C\t100\tQg==")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("P\t100\tQQ==")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("A\t100\tQQ==\tQg==")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("P\t33\tQQ==")));
    }

    @Test
    public void rejectsMalformedBase64OrEmptyKey() {
        assertThrows(IOException.class, () -> BackupData.parse(doc("P\t0\t@@@=")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("P\t0\t")));
        assertThrows(IOException.class, () -> BackupData.parse(doc("A\t0\t\tQQ==")));
        assertThrows(IOException.class, () -> BackupData.parse(BackupData.HEADER + "\nunknown\n"));
    }
}
