package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** API Key 安全存储：Android Keystore 生成 AES 密钥，对内容做 AES/GCM 加密后再落盘。 */
public final class CryptoManager {

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    // 别名是 1.0 时代留下的字符串，只是 Keystore 里的一个 key 名字。
    // 不能改名：改名后旧密钥解不出来，用户已保存的 API Key 会全部失效（表现为"要重新填 Key"）。
    // 文件名已从 ds_* 迁到 secure_prefs，别名保持不动即可。
    private static final String KEY_ALIAS = "rxh_ds_apikey";
    private static final String PREFS = "secure_prefs";
    private static final String KEY_CIPHER = "enc_apikey";
    private static final String KEY_IV = "enc_apikey_iv";

    private static final int GCM_TAG_BITS = 128;

    private CryptoManager() {
    }

    public static boolean save(Context ctx, String providerKey, String value) {
        try {
            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] enc = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] iv = cipher.getIV();

            // 用 commit() 同步落盘，避免 apply() 异步窗口导致保存后立刻读取失败
            return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(providerKey + "_" + KEY_CIPHER, Base64.encodeToString(enc, Base64.NO_WRAP))
                .putString(providerKey + "_" + KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .commit();
        } catch (Exception e) {
            // 保存失败必须留痕：调用方会提示用户，日志负责说清是哪一步挂的。
            Diag.w("CryptoManager.save " + providerKey, e);
            return false;
        }
    }

    public static String read(Context ctx, String providerKey) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String encB64 = sp.getString(providerKey + "_" + KEY_CIPHER, null);
            String ivB64 = sp.getString(providerKey + "_" + KEY_IV, null);
            if (encB64 == null || ivB64 == null) return null;

            byte[] enc = Base64.decode(encB64, Base64.NO_WRAP);
            byte[] iv = Base64.decode(ivB64, Base64.NO_WRAP);

            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(enc), StandardCharsets.UTF_8);
        } catch (Exception e) {
            // 解密失败不等于“没保存过”：hasStored() 仍为 true，调用方据此提示密钥库失效。
            Diag.w("CryptoManager.read " + providerKey, e);
            return null;
        }
    }

    /** 是否存在密文（用于区分“从未保存”和“密钥库失效”）。 */
    public static boolean hasStored(Context ctx, String providerKey) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.contains(providerKey + "_" + KEY_CIPHER)
                && sp.contains(providerKey + "_" + KEY_IV);
    }

    /** 清除某个服务商保存的密钥。 */
    public static void remove(Context ctx, String providerKey) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(providerKey + "_" + KEY_CIPHER)
            .remove(providerKey + "_" + KEY_IV)
            .commit();
    }

    /** 清空全部加密数据，并删除 Keystore 密钥（下次保存时自动重建）。 */
    public static void clearAll(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit();
        try {
            KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
            ks.load(null);
            if (ks.containsAlias(KEY_ALIAS)) {
                ks.deleteEntry(KEY_ALIAS);
            }
        } catch (Exception e) {
            Diag.w("CryptoManager.clearAll", e);
        }
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
        ks.load(null);
        KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        // 首次：生成 AES-256 密钥（API 26+ 支持）
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        kg.init(new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }
}
