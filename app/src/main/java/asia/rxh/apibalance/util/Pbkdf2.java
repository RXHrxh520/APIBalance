package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;

import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * PBKDF2-HMAC-SHA256 跨版本实现。
 *
 * <p>Android 8.0（API 26）之前的部分旧系统没有内置
 * {@code SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")}，直接调用会让锁屏密码与
 * 备份在 Android 6/7 上不可用。这里优先使用系统原生实现，只有旧系统不支持算法时才用
 * HMAC-SHA256 按 RFC 8018 标准实现同一套 PBKDF2，迭代次数、盐、输出位数保持一致，
 * 不降低加密强度，生成结果与原生实现逐字节相同。</p>
 */
public final class Pbkdf2 {

    private static final String HMAC = "HmacSHA256";
    private static final int HMAC_BYTES = 32;
    private static final int BLOCK_SIZE = 32; // SHA-256 输出固定 32 字节

    private Pbkdf2() {
    }

    /** 优先原生实现，旧系统缺算法时回退到标准 HMAC-SHA256 实现。 */
    public static byte[] deriveSha256(char[] password, byte[] salt, int iterations, int keyLengthBits)
            throws GeneralSecurityException {
        if (password == null || salt == null) {
            throw new IllegalArgumentException("password/salt required");
        }
        if (iterations <= 0 || keyLengthBits <= 0 || keyLengthBits % 8 != 0) {
            throw new IllegalArgumentException("invalid PBKDF2 parameters");
        }
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyLengthBits);
            try {
                return factory.generateSecret(spec).getEncoded();
            } finally {
                spec.clearPassword();
            }
        } catch (java.security.NoSuchAlgorithmException e) {
            return deriveSha256Java(password, salt, iterations, keyLengthBits / 8);
        }
    }

    /**
     * 标准 PBKDF2-HMAC-SHA256（RFC 8018 5.2）。只用于旧系统缺少原生算法的场景，
     * 每次循环复用同一个 HMAC 实例，避免 60 万次重复 init 带来的额外开销。
     */
    static byte[] deriveSha256Java(char[] password, byte[] salt, int iterations, int keyLengthBytes)
            throws GeneralSecurityException {
        if (keyLengthBytes <= 0) throw new IllegalArgumentException("invalid key length");
        byte[] passwordBytes = new String(password).getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[keyLengthBytes];
        Mac mac;
        try {
            mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(passwordBytes, HMAC));
        } finally {
            Arrays.fill(passwordBytes, (byte) 0);
        }
        byte[] counter = new byte[4];
        int offset = 0;
        int blockIndex = 1;
        while (offset < keyLengthBytes) {
            counter[0] = (byte) (blockIndex >>> 24);
            counter[1] = (byte) (blockIndex >>> 16);
            counter[2] = (byte) (blockIndex >>> 8);
            counter[3] = (byte) blockIndex;
            mac.update(salt);
            mac.update(counter);
            byte[] u = mac.doFinal();
            byte[] t = new byte[BLOCK_SIZE];
            System.arraycopy(u, 0, t, 0, BLOCK_SIZE);
            for (int i = 1; i < iterations; i++) {
                u = mac.doFinal(u);
                for (int j = 0; j < BLOCK_SIZE; j++) t[j] ^= u[j];
            }
            int take = Math.min(HMAC_BYTES, keyLengthBytes - offset);
            System.arraycopy(t, 0, out, offset, take);
            offset += take;
            blockIndex++;
        }
        return out;
    }
}