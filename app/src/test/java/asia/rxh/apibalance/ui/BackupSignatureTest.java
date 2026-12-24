package asia.rxh.apibalance.ui;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThrows;

/** 备份签名必须继续使用 HMAC-SHA256，并且只认 v4 的新签名标记。 */
public class BackupSignatureTest {

    private static final String PWD = "RxH-v4-test";

    private static byte[] sampleZip() {
        byte[] zip = new byte[128];
        byte[] head = "PK-new-v4-data".getBytes(StandardCharsets.UTF_8);
        System.arraycopy(head, 0, zip, 0, head.length);
        return zip;
    }

    @Test
    public void signsAndVerifiesWithNewMarker() throws Throwable {
        byte[] zip = sampleZip();
        byte[] signed = BackupActivity.signZip(zip, PWD);
        assertArrayEquals(zip, BackupActivity.verifyAndStrip(signed, PWD));
        String tail = new String(signed, signed.length - 8, 8, StandardCharsets.UTF_8);
        org.junit.Assert.assertEquals("APIBAL02", tail);
    }

    @Test
    public void rejectsOldMarkerAndTampering() throws Throwable {
        byte[] zip = sampleZip();
        byte[] signed = BackupActivity.signZip(zip, PWD);

        byte[] oldMarker = new byte[zip.length + 40];
        System.arraycopy(zip, 0, oldMarker, 0, zip.length);
        System.arraycopy("APIBAL01".getBytes(StandardCharsets.UTF_8), 0, oldMarker, zip.length + 32, 8);
        assertThrows(SecurityException.class, () -> BackupActivity.verifyAndStrip(oldMarker, PWD));

        signed[0] ^= 0x01;
        assertThrows(SecurityException.class, () -> BackupActivity.verifyAndStrip(signed, PWD));
    }
}
