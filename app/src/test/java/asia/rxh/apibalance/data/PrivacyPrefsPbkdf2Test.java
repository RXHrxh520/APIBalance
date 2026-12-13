package asia.rxh.apibalance.data;

import asia.rxh.apibalance.data.PrivacyPrefs;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;

/** 锁屏口令 KDF：同一输入必须稳定，salt / 迭代次数变化必须改变结果。 */
public class PrivacyPrefsPbkdf2Test {

    private static final byte[] SALT = new byte[]{1, 2, 3, 4, 5, 6, 7, 8};

    @Test
    public void deterministicForSameInput() {
        String a = PrivacyPrefs.pbkdf2(SALT, "1234", 1000);
        String b = PrivacyPrefs.pbkdf2(SALT, "1234", 1000);
        assertNotNull(a);
        assertEquals(64, a.length());
        assertEquals(a, b);
    }

    @Test
    public void saltChangesResult() {
        String a = PrivacyPrefs.pbkdf2(SALT, "1234", 1000);
        String b = PrivacyPrefs.pbkdf2(new byte[]{9, 9, 9, 9}, "1234", 1000);
        assertNotEquals(a, b);
    }

    @Test
    public void iterationsChangeResult() {
        String a = PrivacyPrefs.pbkdf2(SALT, "1234", 1000);
        String b = PrivacyPrefs.pbkdf2(SALT, "1234", 2000);
        assertNotEquals(a, b);
    }
}
