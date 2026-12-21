package asia.rxh.apibalance.net;

import asia.rxh.apibalance.net.UpdateChecker;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 更新检查的版本比较：必须按数字段比较，不能按字符串。 */
public class UpdateCheckerVersionTest {

    @Test
    public void newerPatchWins() {
        assertTrue(UpdateChecker.compareVersions("v1.5.9", "v1.5.5") > 0);
        assertTrue(UpdateChecker.compareVersions("v1.5.5", "v1.5.9") < 0);
    }

    @Test
    public void numericNotLexicographic() {
        assertTrue(UpdateChecker.compareVersions("v1.5.10", "v1.5.9") > 0);
        assertTrue(UpdateChecker.compareVersions("v1.10.0", "v1.9.9") > 0);
    }

    @Test
    public void longerVersionWithZeroSegmentIsEqual() {
        assertEquals(0, UpdateChecker.compareVersions("v1.5.5", "v1.5.5.0"));
    }

    @Test
    public void prefixIsIgnored() {
        assertEquals(0, UpdateChecker.compareVersions("release-1.5.5", "v1.5.5"));
    }

    @Test
    public void nullIsNeutral() {
        assertEquals(0, UpdateChecker.compareVersions(null, "v1.5.5"));
        assertEquals(0, UpdateChecker.compareVersions("v1.5.5", null));
    }
}
