package asia.rxh.apibalance.model;

import android.content.Context;
import android.content.SharedPreferences;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.Diag;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 多账户：同一服务商下保存多个命名 Key。
 *
 * 以前的实现拿「名称」当主键（Key 存成 account_&lt;pid&gt;_&lt;名称&gt;），改个名要先删再建，
 * 删成功建失败就把账户弄丢了；名称里带空格、斜杠也会让键变得难认。现在每条账户有稳定的
 * 自增 id，Key 挂在 id 上，改名只动元数据，删除也只按 id 删，不会再出现「改名丢 Key」。
 *
 * 兼容旧数据：读列表时发现没有 id 的旧记录，会就地补 id 并把旧 Key 搬到新键名下；
 * 搬不动（密钥库读不出）就原样保留，等下次再试，绝不因为迁移把用户 Key 删掉。
 */
public final class AccountManager {

    private static final String PREFS = "accounts";
    private static final String KEY_DATA = "accounts";
    private static final String KEY_SEQ = "seq";
    public static final int MAX_ACCOUNTS = 20;

    private AccountManager() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static class Account {
        /** 稳定 id，Key 的存储键靠它，改名不变。 */
        public String id;
        public String name;
        public String key;
        /** 有记录但解不出明文（换机、密钥库重置），界面要标出来而不是当空账户。 */
        public boolean keyMissing;
    }

    /** 某服务商的账户列表。 */
    public static List<Account> getAccounts(Context c, int providerId) {
        List<Account> list = new ArrayList<>();
        JSONArray arr = load(c);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || o.optInt("provider", -1) != providerId) continue;
            Account a = new Account();
            a.id = o.optString("id", "");
            a.name = o.optString("name", c.getString(R.string.x_003));
            a.key = CryptoManager.read(c, keyId(providerId, a.id));
            a.keyMissing = a.key == null;
            if (a.key == null) a.key = "";
            list.add(a);
        }
        return list;
    }

    public static Account find(Context c, int providerId, String id) {
        for (Account a : getAccounts(c, providerId)) {
            if (a.id.equals(id)) return a;
        }
        return null;
    }

    /** 添加或按名称覆盖账户，Key 加密存储。成功返回 true。 */
    public static boolean saveAccount(Context c, int providerId, String name, String key) {
        if (name == null || name.trim().isEmpty()) return false;
        if (key == null || key.trim().isEmpty()) return false;
        name = name.trim();

        JSONArray arr = load(c);
        JSONObject hit = null;
        int sameProviderCount = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || o.optInt("provider", -1) != providerId) continue;
            sameProviderCount++;
            if (hit == null && name.equals(o.optString("name"))) hit = o;
        }
        if (hit == null && sameProviderCount >= MAX_ACCOUNTS) {
            Diag.w("AccountManager.save", "账户数已达上限 provider=" + providerId);
            return false;
        }

        String id = hit == null ? nextId(c) : hit.optString("id", "");
        if (id.isEmpty()) id = nextId(c);
        if (!CryptoManager.save(c, keyId(providerId, id), key)) return false;

        try {
            if (hit == null) {
                JSONObject n = new JSONObject();
                n.put("id", id);
                n.put("provider", providerId);
                n.put("name", name);
                arr.put(n);
            } else {
                hit.put("id", id);
                hit.put("name", name);
            }
        } catch (Exception e) {
            Diag.w("AccountManager.save", e);
            return false;
        }
        return persist(c, arr);
    }

    /** 改名：只动元数据，不碰 Key。 */
    public static boolean rename(Context c, int providerId, String id, String newName) {
        if (newName == null || newName.trim().isEmpty()) return false;
        String name = newName.trim();
        JSONArray arr = load(c);
        JSONObject target = null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || o.optInt("provider", -1) != providerId) continue;
            if (id.equals(o.optString("id"))) target = o;
            else if (name.equals(o.optString("name"))) return false; // 重名
        }
        if (target == null) return false;
        try {
            target.put("name", name);
        } catch (Exception e) {
            Diag.w("AccountManager.rename", e);
            return false;
        }
        return persist(c, arr);
    }

    public static boolean removeById(Context c, int providerId, String id) {
        if (id == null || id.isEmpty()) return false;
        JSONArray arr = load(c);
        JSONArray kept = new JSONArray();
        boolean removed = false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (o.optInt("provider", -1) == providerId && id.equals(o.optString("id"))) {
                removed = true;
                continue;
            }
            kept.put(o);
        }
        if (!removed) return false;
        CryptoManager.remove(c, keyId(providerId, id));
        persist(c, kept);
        return true;
    }

    /** 兼容旧调用：按名称删除。 */
    public static void removeAccount(Context c, int providerId, String name) {
        if (name == null) return;
        for (Account a : getAccounts(c, providerId)) {
            if (name.equals(a.name)) {
                removeById(c, providerId, a.id);
                return;
            }
        }
    }

    public static void clearAll(Context c) {
        JSONArray arr = load(c);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            CryptoManager.remove(c, keyId(o.optInt("provider", -1), o.optString("id", "")));
        }
        sp(c).edit().remove(KEY_DATA).remove(KEY_SEQ).apply();
    }

    /** 当前正在使用的账户（Key 与主 Key 相同的那条），没有则返回 null。 */
    public static Account active(Context c, int providerId) {
        String current = CryptoManager.read(c, "provider_" + providerId + "_api_key");
        if (current == null || current.isEmpty()) return null;
        for (Account a : getAccounts(c, providerId)) {
            if (current.equals(a.key)) return a;
        }
        return null;
    }

    /** 把账户设为当前：写主 Key，供余额页 / 小组件 / 自动刷新统一读取。 */
    public static boolean activate(Context c, int providerId, String id) {
        Account a = find(c, providerId, id);
        if (a == null || a.key == null || a.key.isEmpty()) return false;
        return CryptoManager.save(c, "provider_" + providerId + "_api_key", a.key);
    }

    // ---------- 内部 ----------

    private static String keyId(int providerId, String id) {
        return "account_" + providerId + "_" + id;
    }

    private static String nextId(Context c) {
        int seq = sp(c).getInt(KEY_SEQ, 0) + 1;
        sp(c).edit().putInt(KEY_SEQ, seq).commit();
        return "a" + seq;
    }

    /** 读列表并顺手迁移旧格式（没有 id 的记录）。 */
    private static JSONArray load(Context c) {
        JSONArray arr = readRaw(c);
        boolean migrated = false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (o.optString("id", "").isEmpty()) {
                if (migrateLegacy(c, o)) migrated = true;
            }
        }
        if (migrated) persist(c, arr);
        return arr;
    }

    private static JSONArray readRaw(Context c) {
        try {
            return new JSONArray(sp(c).getString(KEY_DATA, "[]"));
        } catch (Exception e) {
            Diag.w("AccountManager.read", e);
            return new JSONArray();
        }
    }

    /**
     * 旧记录（只有 provider/name）补一个 id，并把旧键名下的 Key 搬过来。
     * 搬不动就保持原样返回 false，下次再试——宁可暂不迁移，也不能把 Key 弄丢。
     */
    private static boolean migrateLegacy(Context c, JSONObject o) {
        try {
            int pid = o.optInt("provider", -1);
            String name = o.optString("name", "");
            if (pid < 0 || name.isEmpty()) return false;
            String oldKeyId = "account_" + pid + "_" + name;
            String oldKey = CryptoManager.read(c, oldKeyId);
            if (oldKey == null) {
                // 老键不存在或密钥库读不出：有密文就先不动，等下次；没有密文说明是空壳记录。
                if (CryptoManager.hasStored(c, oldKeyId)) return false;
                o.put("id", nextId(c));
                return true;
            }
            String id = nextId(c);
            if (!CryptoManager.save(c, keyId(pid, id), oldKey)) return false;
            o.put("id", id);
            CryptoManager.remove(c, oldKeyId);
            return true;
        } catch (Exception e) {
            Diag.w("AccountManager.migrate", e);
            return false;
        }
    }

    private static boolean persist(Context c, JSONArray arr) {
        boolean ok = sp(c).edit().putString(KEY_DATA, arr.toString()).commit();
        if (!ok) Diag.w("AccountManager.persist", "写入账户列表失败");
        return ok;
    }
}