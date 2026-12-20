package asia.rxh.apibalance.model;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.ui.BalanceFragment;
import asia.rxh.apibalance.util.MoneyFmt;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 服务商查询定义。 */
public final class ProviderConfig {

    public static final int PROVIDER_DEEPSEEK = 0;
    public static final int PROVIDER_KIMI = 1;
    public static final int PROVIDER_GLM = 2;
    public static final int PROVIDER_OPENAI = 3;
    public static final int PROVIDER_ANTHROPIC = 4;
    public static final int PROVIDER_CUSTOM = 5;
    public static final int PROVIDER_VOLCENGINE = 6;
    public static final int PROVIDER_KIMI_CODE = 7;
    public static final int PROVIDER_GLM_CODE = 8;
    public static final int PROVIDER_CODEX = 9;
    public static final int PROVIDER_MODELSCOPE = 10;
    public static final int PROVIDER_SILICONFLOW = 11;
    public static final int PROVIDER_OPENROUTER = 12;
    public static final int PROVIDER_STEPFUN = 13;
    public static final int PROVIDER_PPIO = 14;
    public static final int PROVIDER_NOVITA = 15;
    public static final int PROVIDER_MIMO = 16;
    public static final int PROVIDER_ZHIYUN = 17;
    public static final int PROVIDER_WULIANG = 18;
    public static final int PROVIDER_ZAI = 19;
    public static final int PROVIDER_AIHUBMIX = 20;
    public static final int PROVIDER_VERCEL = 21;
    public static final int PROVIDER_OLLAMA = 22;
    public static final int PROVIDER_KEDANG = 23;
    public static final int PROVIDER_GITEE_AI = 24;
    public static final int PROVIDER_302AI = 25;
    public static final int PROVIDER_KIE = 26;
    public static final int PROVIDER_SEGMIND = 27;
    public static final int PROVIDER_COMPSHARE = 28;
    public static final int PROVIDER_RECRAFT = 29;
    public static final int PROVIDER_STABILITY = 30;
    public static final int PROVIDER_AIMLAPI = 31;
    public static final int PROVIDER_WAVESPEED = 32;
    /** 自定义服务商 id：5 是历史沿用位，100 起是后加的动态位。 */
    public static boolean isCustomId(int id) {
        return id == PROVIDER_CUSTOM
                || (id >= CustomProviderStore.CUSTOM_ID_MIN && id <= CustomProviderStore.CUSTOM_ID_MAX);
    }

    /** 当前最大的内置服务商 ID，备份/恢复遍历用这个。 */
    public static final int PROVIDER_MAX = PROVIDER_WAVESPEED;

    public static final int AUTH_BEARER = 0;
    public static final int AUTH_X_API_KEY = 1;
    /** Authorization 直接放密钥，不加 Bearer。 */
    public static final int AUTH_RAW = 2;
    /** ChatGPT/Codex 的 Bearer Token，可选 accountId 用 | 分隔。 */
    public static final int AUTH_CODEX = 3;
    /** 火山引擎 AK|SK，请求使用 HMAC-SHA256 签名。 */
    public static final int AUTH_VOLC = 4;
    /** 智谱：新密钥整串直传，旧「id.secret」密钥现场签 JWT。 */
    public static final int AUTH_GLM = 5;
    /**
     * 网页登录态：密钥位填 Cookie（支持从浏览器整段粘贴，多行会被拼成一条），
     * 请求按浏览器的样子带 Cookie / Referer / Accept-Language。
     * 只对提供网页用量接口的站点有意义，ApiKey 类站点用它会 401。
     */
    public static final int AUTH_COOKIE = 6;

    public static final int TYPE_BALANCE = 0;
    public static final int TYPE_COST = 1;
    public static final int TYPE_UNSUPPORTED = 2;
    public static final int TYPE_QUOTA = 3;
    /** 魔粒/积分类余额：数值不是货币，单独一套展示。 */
    public static final int TYPE_CREDIT = 4;

    public static final String ANTHROPIC_VERSION = "2023-06-01";
    public static final String VOLC_BILLING_HOST = "billing.volcengineapi.com";
    public static final String VOLC_BILLING_URL =
            "https://billing.volcengineapi.com/?Action=QueryBalanceAcct&Version=2022-01-01";

    private static final Provider[] PROVIDERS = ProviderCatalog.builtin();

    private ProviderConfig() {
    }

    /**
     * 按服务商 ID 取配置。
     *
     * 注意：不能直接拿 providerId 当数组下标——PROVIDER_CUSTOM 不在这张表里，
     * 从 PROVIDER_VOLCENGINE(6) 开始下标就与 ID 错开一位。用下标会让火山方舟查到
     * Kimi Code 的地址、CODEX(9) 越界回落成 DeepSeek。改这里请保持按 id 遍历。
     */
    public static Provider get(int providerId) {
        if (providerId == PROVIDER_CUSTOM) {
            return new Provider(PROVIDER_CUSTOM, "自定义服务商", new String[]{},
                    null, AUTH_BEARER, "CNY", TYPE_BALANCE, null, "@custom");
        }
        for (Provider p : PROVIDERS) {
            if (p.id == providerId) return p;
        }
        // 未知 ID 返回显式未知服务商，避免拿 A 家 Key 请求 B 家接口。
        android.util.Log.w("APIBalance", "unknown providerId=" + providerId);
        return new Provider(providerId, "未知服务商", new String[]{}, null,
                AUTH_BEARER, "CNY", TYPE_BALANCE, null, "@unknown");
    }

    /** 备份/遍历用：内置服务商 + 已保存的自定义服务商。 */
    public static java.util.List<Integer> allIds(Context ctx) {
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        for (int i = 0; i <= PROVIDER_MAX; i++) ids.add(i);
        if (ctx != null) {
            for (CustomProviderStore.Item it : CustomProviderStore.list(ctx)) {
                if (it.id > PROVIDER_MAX) ids.add(it.id);
            }
        }
        return ids;
    }

    /** 全部真实服务商（不含自定义），按表内顺序；遍历请用这个，不要按下标猜 ID。 */
    public static Provider[] list() {
        return PROVIDERS.clone();
    }

    public static Provider get(Context ctx, int providerId) {
        if (isCustomId(providerId)) {
            Provider custom = CustomProviderStore.provider(ctx, providerId);
            if (custom != null) return custom.localized(ctx);
            // 配置被删掉时不要拿别家的地址凑数，返回占位让界面显示“未配置”。
            Provider fallback = get(providerId);
            String name = ctx.getString(providerId == PROVIDER_CUSTOM
                    ? R.string.provider_custom_name : R.string.provider_unknown_name);
            return withName(fallback, name).localized(ctx);
        }
        Provider p = get(providerId);
        if (p.balanceUrl == null) p = withName(p, ctx.getString(R.string.provider_unknown_name));
        return p.localized(ctx);
    }

    private static Provider withName(Provider p, String name) {
        return new Provider(p.id, name, p.keyPrefixes, p.balanceUrl, p.authType,
                p.defaultCurrency, p.type, p.balancePath, p.modeLabel);
    }

    /** 积分类服务商在悬浮窗/无历史记录时的单位文案；默认沿用魔搭的魔粒。 */
    public static int creditFloatLabelRes(int providerId) {
        return switch (providerId) {
            case PROVIDER_KEDANG -> R.string.float_mode_coin;
            case PROVIDER_KIE, PROVIDER_COMPSHARE -> R.string.float_mode_points;
            case PROVIDER_SEGMIND, PROVIDER_STABILITY -> R.string.float_mode_credits;
            case PROVIDER_RECRAFT -> R.string.float_mode_api_units;
            default -> R.string.float_mode_credit;
        };
    }

    /** 是否 One-API 两段式；多实例后必须按 id 判断，不能读全局那一份。 */
    public static boolean isOneApiCustom(Context ctx, int providerId) {
        return isCustomId(providerId) && CustomProviderStore.isOneApi(ctx, providerId);
    }

    /** 第一条自定义服务商，供“当前服务商”这类历史入口使用。 */
    public static Provider getCustom(Context ctx) {
        if (ctx == null) return get(PROVIDER_CUSTOM);
        Provider p = CustomProviderStore.provider(ctx, PROVIDER_CUSTOM);
        if (p != null) return p;
        Provider first = null;
        for (CustomProviderStore.Item it : CustomProviderStore.list(ctx)) {
            first = CustomProviderStore.provider(ctx, it.id);
            break;
        }
        return first != null ? first : get(PROVIDER_CUSTOM);
    }

    /** 界面上可选的服务商。OpenAI 需要组织 Admin Key，查询的是近 30 天成本而不是余额。 */
    public static int[] pickableIds() {
        return new int[]{PROVIDER_DEEPSEEK, PROVIDER_KIMI, PROVIDER_GLM, PROVIDER_OPENAI,
                PROVIDER_ANTHROPIC, PROVIDER_VOLCENGINE, PROVIDER_KIMI_CODE,
                PROVIDER_GLM_CODE, PROVIDER_CODEX, PROVIDER_MODELSCOPE,
                PROVIDER_SILICONFLOW, PROVIDER_OPENROUTER, PROVIDER_STEPFUN,
                PROVIDER_PPIO, PROVIDER_NOVITA, PROVIDER_MIMO, PROVIDER_ZHIYUN,
                PROVIDER_WULIANG, PROVIDER_ZAI, PROVIDER_AIHUBMIX,
                PROVIDER_VERCEL, PROVIDER_OLLAMA,
                PROVIDER_KEDANG, PROVIDER_GITEE_AI, PROVIDER_302AI,
                PROVIDER_KIE, PROVIDER_SEGMIND, PROVIDER_COMPSHARE,
                PROVIDER_RECRAFT, PROVIDER_STABILITY, PROVIDER_AIMLAPI,
                PROVIDER_WAVESPEED};
    }

    public static int count() {
        return PROVIDERS.length;
    }

    public static String[] names() {
        String[] n = new String[PROVIDERS.length];
        for (int i = 0; i < PROVIDERS.length; i++) n[i] = PROVIDERS[i].name;
        return n;
    }

    public static int count(Context ctx) {
        return (ctx != null && AppPrefs.hasCustomProvider(ctx)) ? PROVIDERS.length + 1 : PROVIDERS.length;
    }

    public static String[] names(Context ctx) {
        int n = count(ctx);
        String[] out = new String[n];
        for (int i = 0; i < PROVIDERS.length; i++) out[i] = PROVIDERS[i].name;
        if (n > PROVIDERS.length) out[PROVIDERS.length] = getCustom(ctx).name;
        return out;
    }

    public static String validateCustom(Context ctx, String name, String url, int auth,
                                        String path, String currency) {
        return validateCustom(ctx, name, url, auth, path, currency, AppPrefs.CUSTOM_MODE_SINGLE);
    }

    public static String validateCustom(Context ctx, String name, String url, int auth,
                                        String path, String currency, int mode) {
        if (name == null || name.trim().isEmpty()) return ctx.getString(R.string.g_003);
        if (name.trim().length() > 20) return ctx.getString(R.string.g_004);
        if (url == null || url.trim().isEmpty()) return ctx.getString(R.string.g_005);
        String u = url.trim();
        if (!u.startsWith("https://")) return ctx.getString(R.string.g_006);
        if (auth != AUTH_BEARER && auth != AUTH_X_API_KEY && auth != AUTH_COOKIE) {
            return ctx.getString(R.string.g_007);
        }
        if (mode != AppPrefs.CUSTOM_MODE_ONEAPI) {
            if (path == null || path.trim().isEmpty()) return ctx.getString(R.string.g_008);
            String p = path.trim();
            if (!p.matches("[A-Za-z0-9_\\[\\].]+")) return ctx.getString(R.string.g_009);
            if (p.startsWith(".") || p.startsWith("[")) return ctx.getString(R.string.g_010);
        }
        if (currency == null || currency.trim().isEmpty()) return ctx.getString(R.string.g_011);
        return null;
    }

    /**
     * 只拦截空值；Key 是否符合服务商要求，交给服务商接口判断。
     * 火山方舟是 AK|SK 两段式，缺少任一段无法完成签名，属于必要的结构校验。
     */
    public static boolean isValidKey(int providerId, String key) {
        if (key == null || key.trim().isEmpty()) return false;
        if (providerId == PROVIDER_VOLCENGINE) {
            String[] parts = key.trim().split("\\|", 2);
            return parts.length == 2 && !parts[0].trim().isEmpty() && !parts[1].trim().isEmpty();
        }
        return true;
    }

    public static final class Provider {
        public final int id;
        public final String name;
        /** 历史前缀元数据；本地校验不再依赖，Key 是否符合要求交给服务商返回。 */
        public final String[] keyPrefixes;
        public final String balanceUrl;
        public final int authType;
        public final String defaultCurrency;
        public final int type;
        public final String balancePath;
        public final String modeLabel;

        public Provider(int id, String name, String[] keyPrefixes, String balanceUrl,
                 int authType, String defaultCurrency, int type, String balancePath,
                 String modeLabel) {
            this.id = id;
            this.name = name;
            this.keyPrefixes = keyPrefixes;
            this.balanceUrl = balanceUrl;
            this.authType = authType;
            this.defaultCurrency = defaultCurrency;
            this.type = type;
            this.balancePath = balancePath;
            this.modeLabel = modeLabel;
        }

        /** 返回把模式标签换成当前语言的副本；名称保留品牌原文。 */
        public Provider localized(Context c) {
            String m = modeLabel;
            if ("@balance".equals(m)) m = c.getString(R.string.mode_balance);
            else if ("@cost30".equals(m)) m = c.getString(R.string.mode_cost_30d);
            else if ("@costmonth".equals(m)) m = c.getString(R.string.mode_cost_month);
            else if ("@quota".equals(m)) m = c.getString(R.string.mode_quota);
            else if ("@credit".equals(m)) m = c.getString(R.string.mode_credit);
            else if ("@coin".equals(m)) m = c.getString(R.string.mode_coin);
            else if ("@credits".equals(m)) m = c.getString(R.string.mode_credits);
            else if ("@points".equals(m)) m = c.getString(R.string.mode_points);
            else if ("@apiunits".equals(m)) m = c.getString(R.string.mode_api_units);
            else if ("@custom".equals(m)) m = c.getString(R.string.mode_custom);
            else if ("@oneapi".equals(m)) m = c.getString(R.string.mode_oneapi);
            else if ("@unknown".equals(m)) m = c.getString(R.string.mode_unknown);
            return new Provider(id, name, keyPrefixes, balanceUrl, authType,
                    defaultCurrency, type, balancePath, m);
        }

        public boolean isQuerySupported() {
            return type != TYPE_UNSUPPORTED && balanceUrl != null;
        }

        public boolean isCostMode() {
            return type == TYPE_COST;
        }

        public boolean isQuotaMode() {
            return type == TYPE_QUOTA;
        }

        public boolean isCreditMode() {
            return type == TYPE_CREDIT;
        }

        public BalanceResult parse(Context ctx, String json) throws Exception {
            return ProviderParsers.parse(this, ctx, json);
        }
    }

    /** 统一余额/成本/套餐模型。 */
    public static final class BalanceResult {
        public final String currency;
        public final double totalBalance;
        public final double grantedBalance;
        public final double toppedUpBalance;
        public final boolean quota;
        public final String mainLabel;
        public final String mainValue;
        public final String subLabel;
        public final String subValue;
        public final String footer;
        /** 主进度百分比；-1 表示接口没给可画的百分比。 */
        public final int mainPercent;
        /** 魔粒/积分余额，不按货币符号展示。 */
        public final boolean credit;
        /** 成本型服务商的每日分桶金额；其他类型为 null。 */
        public double[] dailyCosts;
        /** 明细卡标签；为 null 时用默认的「赠金余额/充值余额」，套餐额度这类不是赠金的服务商另给标签。 */
        public String grantedLabel;
        public String toppedLabel;
        /** 积分类服务商自己的单位说法；为空时沿用魔粒默认文案。 */
        public String creditTotalLabel;
        public String creditFrozenLabel;

        private BalanceResult(String currency, double total, double granted, double topped,
                              boolean quota, String mainLabel, String mainValue,
                              String subLabel, String subValue, String footer) {
            this(currency, total, granted, topped, quota, false, -1,
                    mainLabel, mainValue, subLabel, subValue, footer);
        }

        private BalanceResult(String currency, double total, double granted, double topped,
                              boolean quota, boolean credit, int mainPercent,
                              String mainLabel, String mainValue,
                              String subLabel, String subValue, String footer) {
            this.currency = currency;
            this.totalBalance = total;
            this.grantedBalance = granted;
            this.toppedUpBalance = topped;
            this.quota = quota;
            this.mainLabel = mainLabel;
            this.mainValue = mainValue;
            this.subLabel = subLabel;
            this.subValue = subValue;
            this.footer = footer;
            this.credit = credit;
            this.mainPercent = mainPercent;
        }

        public static BalanceResult balance(String currency, double total, double granted, double topped) {
            return new BalanceResult(currency, total, granted, topped, false,
                    null, null, null, null, null);
        }

        static BalanceResult quota(String mainLabel, String mainValue, String subLabel,
                                   String subValue, String footer) {
            return quota(mainLabel, mainValue, -1, subLabel, subValue, footer);
        }

        static BalanceResult quota(String mainLabel, String mainValue, int mainPercent,
                                   String subLabel, String subValue, String footer) {
            return new BalanceResult("QUOTA", 0, 0, 0, true, false, mainPercent,
                    mainLabel, mainValue, subLabel, subValue, footer);
        }

        static BalanceResult credit(String mainLabel, double available, double total, double frozen) {
            return new BalanceResult("CREDIT", available, total, frozen, false, true, -1,
                    mainLabel, null, null, null, null);
        }

        public BalanceResult withFooter(String footerText) {
            BalanceResult copy = new BalanceResult(currency, totalBalance, grantedBalance,
                    toppedUpBalance, quota, credit, mainPercent, mainLabel, mainValue,
                    subLabel, subValue, footerText);
            copy.grantedLabel = grantedLabel;
            copy.toppedLabel = toppedLabel;
            copy.creditTotalLabel = creditTotalLabel;
            copy.creditFrozenLabel = creditFrozenLabel;
            return copy;
        }

        /** 明细卡换标签；非赠金语义的服务商靠这个避免把套餐额度说成赠金。 */
        public BalanceResult withLabels(String granted, String topped) {
            this.grantedLabel = granted;
            this.toppedLabel = topped;
            return this;
        }

        /** 积分卡两栏的标签；可当AI 是金币，不沿用魔搭的「魔粒」。 */
        public BalanceResult withCreditLabels(String totalLabel, String frozenLabel) {
            this.creditTotalLabel = totalLabel;
            this.creditFrozenLabel = frozenLabel;
            return this;
        }

        public boolean isQuota() {
            return quota;
        }

        public boolean isCredit() {
            return credit;
        }
    }






    /** 重置时间既可能是字符串，也可能是数字时间戳；两者都按原文交给 resetText。 */

    /** 兼容旧响应：递归汇总 amount 字段。 */








    /**
     * 窗口重置用倒计时而不是绝对时间：用户关心的是「还能用多久」，不是某个日期。
     * 解析不出来就退回原样，绝不给错误的剩余时长。
     */

    /** 把接口给的重置时间解析成毫秒：支持秒级/毫秒级时间戳与 ISO 时间。解析失败返回 -1。 */




}
