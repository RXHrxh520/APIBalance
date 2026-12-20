package asia.rxh.apibalance.model;

import android.content.Context;
import android.content.SharedPreferences;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.Diag;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/**
 * 自定义服务商仓库。
 *
 * 早期只支持一个自定义服务商，配置直接摊在 AppPrefs 的六个键上，加第二个就把第一个覆盖掉。
 * 这里改成列表：每条有自己的 id，Key 仍然存在 CryptoManager 的 provider_&lt;id&gt;_api_key，
 * 所以余额查询、备份、账户等既有链路不用改。
 *
 * id 规则：第一个沿用 {@link ProviderConfig#PROVIDER_CUSTOM}(5)，这样升级用户的旧 Key
 * 不用搬家；后续新增从 {@link #CUSTOM_ID_MIN} 起顺延，避免与内置服务商撞车。
 */
public final class CustomProviderStore {

    /** 动态自定义服务商的 id 区间，备份导入也按这个区间放行。 */
    public static final int CUSTOM_ID_MIN = 100;
    public static final int CUSTOM_ID_MAX = 199;
    public static final int MAX_COUNT = 20;

    private static final String PREFS = "custom_providers";
    private static final String KEY_LIST = "items";

    private CustomProviderStore() {
    }

    /** 一条自定义服务商配置。 */
    public static final class Item {
        public int id;
        public String name = "";
        public String url = "";
        public int auth = ProviderConfig.AUTH_BEARER;
        public String currency = "CNY";
        public String path = "";
        public int mode = AppPrefs.CUSTOM_MODE_SINGLE;

        public boolean isValid() {
            return name != null && !name.trim().isEmpty()
                    && url != null && url.trim().toLowerCase(Locale.ROOT).startsWith("http");
        }

        public boolean isOneApi() {
            return mode == AppPrefs.CUSTOM_MODE_ONEAPI;
        }
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** 全部自定义服务商；首次调用时把旧的单条配置搬进列表。 */
    public static List<Item> list(Context c) {
        List<Item> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp(c).getString(KEY_LIST, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                out.add(fromJson(arr.getJSONObject(i)));
            }
        } catch (Exception e) {
            Diag.w("CustomProviderStore.list", e);
        }
        if (out.isEmpty()) {
            Item legacy = legacyItem(c);
            if (legacy != null) {
                out.add(legacy);
                persist(c, out);
            }
        }
        return out;
    }

    public static boolean has(Context c) {
        return !list(c).isEmpty();
    }

    public static int count(Context c) {
        return list(c).size();
    }

    public static Item get(Context c, int id) {
        for (Item it : list(c)) {
            if (it.id == id) return it;
        }
        return null;
    }

    public static Item first(Context c) {
        List<Item> all = list(c);
        return all.isEmpty() ? null : all.get(0);
    }

    /** 新增一条，返回分配到的 id；已满或校验失败返回 -1。 */
    public static int add(Context c, Item item) {
        if (item == null || !item.isValid()) return -1;
        List<Item> all = list(c);
        if (all.size() >= MAX_COUNT) return -1;
        int id = nextFreeId(all);
        if (id < 0) return -1;
        item.id = id;
        all.add(item);
        persist(c, all);
        return id;
    }

    /** 按 id 更新；id 不存在返回 false。 */
    public static boolean update(Context c, Item item) {
        if (item == null || !item.isValid()) return false;
        List<Item> all = list(c);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id == item.id) {
                all.set(i, item);
                persist(c, all);
                return true;
            }
        }
        return false;
    }

    /** 删除一条，并清掉它自己的 Key。 */
    public static boolean remove(Context c, int id) {
        List<Item> all = list(c);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id == id) {
                all.remove(i);
                persist(c, all);
                CryptoManager.remove(c, keyName(id));
                return true;
            }
        }
        return false;
    }

    public static String keyName(int id) {
        return "provider_" + id + "_api_key";
    }

    /** 转成查询用的 Provider；不存在时返回 null。 */
    public static ProviderConfig.Provider provider(Context c, int id) {
        Item it = get(c, id);
        if (it == null) return null;
        String currency = it.currency == null || it.currency.trim().isEmpty()
                ? "CNY" : it.currency.trim().toUpperCase(Locale.ROOT);
        return new ProviderConfig.Provider(it.id, it.name.trim(), new String[]{},
                it.url.trim(), it.auth, currency, ProviderConfig.TYPE_BALANCE,
                it.path == null ? "" : it.path.trim(),
                it.isOneApi() ? "@oneapi" : "@custom");
    }

    /** 备份用：把一条配置序列化成字符串。 */
    public static String encode(Item item) {
        try {
            return toJson(item).toString();
        } catch (Exception e) {
            Diag.w("CustomProviderStore.encode", e);
            return "";
        }
    }

    /** 恢复单条（带 ctx 版本，内部用）。 */
    public static boolean restore(Context c, Item item) {
        if (c == null || item == null || !item.isValid()) return false;
        if (!ProviderConfig.isCustomId(item.id)) return false;
        List<Item> all = list(c);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id == item.id) {
                all.set(i, item);
                persist(c, all);
                return true;
            }
        }
        if (all.size() >= MAX_COUNT) return false;
        all.add(item);
        persist(c, all);
        return true;
    }

    /** 解析备份里的单条字符串。 */
    public static Item decode(String json) {
        try {
            return fromJson(new JSONObject(json));
        } catch (Exception e) {
            Diag.w("CustomProviderStore.decode", e);
            return null;
        }
    }

    public static boolean isOneApi(Context c, int id) {
        Item it = get(c, id);
        return it != null && it.isOneApi();
    }

    // ---------- 内部 ----------

    private static int nextFreeId(List<Item> all) {
        if (!contains(all, ProviderConfig.PROVIDER_CUSTOM)) return ProviderConfig.PROVIDER_CUSTOM;
        for (int id = CUSTOM_ID_MIN; id <= CUSTOM_ID_MAX; id++) {
            if (!contains(all, id)) return id;
        }
        return -1;
    }

    private static boolean contains(List<Item> all, int id) {
        for (Item it : all) {
            if (it.id == id) return true;
        }
        return false;
    }

    /** 旧版单条配置 → 一条列表数据（id 固定 5，Key 原地不动）。 */
    private static Item legacyItem(Context c) {
        try {
            if (!AppPrefs.hasCustomProvider(c)) return null;
            Item it = new Item();
            it.id = ProviderConfig.PROVIDER_CUSTOM;
            it.name = AppPrefs.getCustomProviderName(c).trim();
            it.url = AppPrefs.getCustomProviderUrl(c).trim();
            it.auth = AppPrefs.getCustomProviderAuth(c);
            it.currency = AppPrefs.getCustomProviderCurrency(c);
            it.path = AppPrefs.getCustomProviderPath(c);
            it.mode = AppPrefs.getCustomProviderMode(c);
            return it.isValid() ? it : null;
        } catch (Exception e) {
            Diag.w("CustomProviderStore.legacy", e);
            return null;
        }
    }

    private static void persist(Context c, List<Item> all) {
        JSONArray arr = new JSONArray();
        for (Item it : all) {
            try {
                arr.put(toJson(it));
            } catch (Exception e) {
                Diag.w("CustomProviderStore.persist", e);
            }
        }
        boolean ok = sp(c).edit().putString(KEY_LIST, arr.toString()).commit();
        if (!ok) Diag.w("CustomProviderStore.persist", "写入自定义服务商列表失败");
    }

    private static JSONObject toJson(Item it) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", it.id);
        o.put("name", it.name);
        o.put("url", it.url);
        o.put("auth", it.auth);
        o.put("currency", it.currency);
        o.put("path", it.path == null ? "" : it.path);
        o.put("mode", it.mode);
        return o;
    }

    private static Item fromJson(JSONObject o) {
        Item it = new Item();
        it.id = o.optInt("id", ProviderConfig.PROVIDER_CUSTOM);
        it.name = o.optString("name", "");
        it.url = o.optString("url", "");
        it.auth = o.optInt("auth", ProviderConfig.AUTH_BEARER);
        it.currency = o.optString("currency", "CNY");
        it.path = o.optString("path", "");
        it.mode = o.optInt("mode", AppPrefs.CUSTOM_MODE_SINGLE);
        return it;
    }
}