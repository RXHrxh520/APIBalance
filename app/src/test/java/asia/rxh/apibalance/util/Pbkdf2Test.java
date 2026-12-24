package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 旧系统 PBKDF2 回退实现必须与系统原生 PBKDF2-HMAC-SHA256 输出一致。 */
public class Pbkdf2Test {

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }

    @Test
    public void matchesRfc6070StyleSha256Vector() throws Exception {
        byte[] dk = Pbkdf2.deriveSha256Java("password".toCharArray(),
                "salt".getBytes("UTF-8"), 2, 32);
        assertEquals("ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43",
                hex(dk));
    }

    @Test
    public void fallbackMatchesNativeImplementation() throws Exception {
        char[] pw = "APIBalance校验口令".toCharArray();
        byte[] salt = new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};
        byte[] nativeDk = Pbkdf2.deriveSha256(pw, salt, 2000, 256);
        byte[] fallbackDk = Pbkdf2.deriveSha256Java(pw, salt, 2000, 32);
        assertArrayEquals(nativeDk, fallbackDk);
    }
}