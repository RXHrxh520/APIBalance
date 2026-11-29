package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** 备份签名：同一口令稳定、不同口令不同、改动正文必须被拒。 */
public class BackupSignTest {

    @Test
    public void signKeyIsStableAndPasswordBound() throws Throwable {
        byte[] a = BackupActivity.signKey("correct horse");
        byte[] b = BackupActivity.signKey("correct horse");
        byte[] c = BackupActivity.signKey("wrong horse");
        assertEquals(32, a.length);
        assertArrayEquals(a, b);
        assertFalse(Arrays.equals(a, c));
    }

    @Test
    public void signedZipRoundTrips() throws Throwable {
        byte[] body = "APIBalance backup payload".getBytes(StandardCharsets.UTF_8);
        byte[] signed = BackupActivity.signZip(body, "pw");
        assertArrayEquals(body, BackupActivity.verifyAndStrip(signed, "pw"));
    }

    @Test(expected = SecurityException.class)
    public void tamperedBodyIsRejected() throws Throwable {
        byte[] body = new byte[128];
        Arrays.fill(body, (byte) 'A');
        byte[] signed = BackupActivity.signZip(body, "pw");
        signed[0] ^= 1;
        BackupActivity.verifyAndStrip(signed, "pw");
    }

    @Test(expected = SecurityException.class)
    public void wrongPasswordIsRejected() throws Throwable {
        byte[] body = new byte[128];
        byte[] signed = BackupActivity.signZip(body, "pw");
        BackupActivity.verifyAndStrip(signed, "other");
    }
}
