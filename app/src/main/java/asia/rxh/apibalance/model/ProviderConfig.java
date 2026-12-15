package asia.rxh.apibalance.model;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    /** 自定义服务商 id：5 是历史沿用位，100 起是后加的动态位。 */
    public static boolean isCustomId(int id) {
        return id == PROVIDER_CUSTOM
                || (id >= CustomProviderStore.CUSTOM_ID_MIN && id <= CustomProviderStore.CUSTOM_ID_MAX);
    }

    /** 当前最大的内置服务商 ID，备份/恢复遍历用这个。 */
    public static final int PROVIDER_MAX = PROVIDER_OLLAMA;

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

    private static final Provider[] PROVIDERS = {
        new Provider(PROVIDER_DEEPSEEK, "DeepSeek", new String[]{"sk-"},
                "https://api.deepseek.com/user/balance", AUTH_BEARER, "CNY", TYPE_BALANCE,
                null, "@balance"),
        new Provider(PROVIDER_KIMI, "Kimi", new String[]{"sk-"},
                "https://api.moonshot.cn/v1/users/me/balance", AUTH_BEARER, "CNY", TYPE_BALANCE,
                null, "@balance"),
        new Provider(PROVIDER_GLM, "智谱GLM", new String[]{},
                "https://open.bigmodel.cn/api/biz/account/query-customer-account-report",
                AUTH_GLM, "CNY", TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_OPENAI, "OpenAI", new String[]{"sk-"},
                "https://api.openai.com/v1/organization/costs", AUTH_BEARER, "USD", TYPE_COST,
                null, "@cost30"),
        new Provider(PROVIDER_ANTHROPIC, "Anthropic", new String[]{"sk-ant-"},
                "https://api.anthropic.com/v1/organizations/cost_report", AUTH_X_API_KEY, "USD",
                TYPE_COST, null, "@costmonth"),
        new Provider(PROVIDER_VOLCENGINE, "火山方舟", new String[]{},
                VOLC_BILLING_URL, AUTH_VOLC, "CNY", TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_KIMI_CODE, "Kimi Code", new String[]{},
                "https://api.kimi.com/coding/v1/usages", AUTH_BEARER, "QUOTA", TYPE_QUOTA,
                null, "@quota"),
        new Provider(PROVIDER_GLM_CODE, "GLM Coding", new String[]{},
                "https://open.bigmodel.cn/api/monitor/usage/quota/limit", AUTH_GLM, "QUOTA",
                TYPE_QUOTA, null, "@quota"),
        new Provider(PROVIDER_CODEX, "Codex", new String[]{},
                "https://chatgpt.com/backend-api/wham/usage", AUTH_CODEX, "QUOTA", TYPE_QUOTA,
                null, "@quota"),
        new Provider(PROVIDER_MODELSCOPE, "魔搭 ModelScope", new String[]{"ms-"},
                "https://modelscope.cn/openapi/v1/magicubes/balance", AUTH_BEARER, "魔粒",
                TYPE_CREDIT, null, "@credit"),
        new Provider(PROVIDER_SILICONFLOW, "硅基流动", new String[]{"sk-"},
                "https://api.siliconflow.cn/v1/user/info", AUTH_BEARER, "CNY",
                TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_OPENROUTER, "OpenRouter", new String[]{"sk-or-"},
                "https://openrouter.ai/api/v1/credits", AUTH_BEARER, "USD",
                TYPE_BALANCE, null, "@credits"),
        new Provider(PROVIDER_STEPFUN, "阶跃星辰", new String[]{"sk-"},
                "https://api.stepfun.com/v1/accounts", AUTH_BEARER, "CNY",
                TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_PPIO, "PPIO 派欧云", new String[]{},
                "https://api.ppio.com/openapi/v1/billing/balance/detail", AUTH_BEARER, "CNY",
                TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_NOVITA, "Novita AI", new String[]{},
                "https://api.novita.ai/openapi/v1/billing/balance/detail", AUTH_BEARER, "USD",
                TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_MIMO, "小米 MiMo", new String[]{"sk-"},
                "https://api.xiaomimimo.com/v1/platform/balance", AUTH_BEARER, "CNY",
                TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_ZHIYUN, "智云河南", new String[]{"sk-"},
                "https://ai.ha.189.cn/api/v1/account/balance", AUTH_BEARER, "CNY",
                TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_WULIANG, "无量AI", new String[]{},
                "https://open.dieyuyun.com/v1/balance", AUTH_BEARER, "CNY",
                TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_ZAI, "Z.ai", new String[]{},
                "https://api.z.ai/api/biz/account/query-customer-account-report",
                AUTH_GLM, "USD", TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_AIHUBMIX, "AiHubMix", new String[]{"sk-"},
                "https://aihubmix.com/dashboard/billing/remain", AUTH_BEARER, "USD",
                TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_VERCEL, "Vercel AI Gateway", new String[]{},
                "https://ai-gateway.vercel.sh/v1/credits", AUTH_BEARER, "USD",
                TYPE_BALANCE, null, "@balance"),
        new Provider(PROVIDER_OLLAMA, "Ollama Cloud", new String[]{},
                "https://ollama.com/api/balance", AUTH_BEARER, "USD",
                TYPE_BALANCE, null, "@balance"),
    };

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
            // 配置被删掉时不要拿别家的地址凑数，返回占位让界面显示“未配置”。
            return (custom == null ? get(providerId) : custom).localized(ctx);
        }
        return get(providerId).localized(ctx);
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
                PROVIDER_VERCEL, PROVIDER_OLLAMA};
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
            else if ("@credits".equals(m)) m = c.getString(R.string.mode_credits);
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
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (balancePath != null && !balancePath.isEmpty()) {
                double total = valueAtPath(root, balancePath);
                return BalanceResult.balance(defaultCurrency, total, 0, 0);
            }
            switch (id) {
                case PROVIDER_DEEPSEEK: return parseDeepSeek(ctx, root);
                case PROVIDER_KIMI: return parseKimi(ctx, root);
                case PROVIDER_GLM: return parseGlm(ctx, root);
                case PROVIDER_ANTHROPIC: return parseAnthropicCost(ctx, root);
                case PROVIDER_OPENAI: return parseOpenAiCost(ctx, root);
                case PROVIDER_VOLCENGINE: return parseVolcengine(ctx, root);
                case PROVIDER_KIMI_CODE: return parseKimiCode(ctx, root);
                case PROVIDER_GLM_CODE: return parseGlmCode(ctx, root);
                case PROVIDER_CODEX: return parseCodex(ctx, root);
                case PROVIDER_MODELSCOPE: return parseModelScope(ctx, root);
                case PROVIDER_SILICONFLOW: return parseSiliconFlow(ctx, root);
                case PROVIDER_OPENROUTER: return parseOpenRouter(ctx, root);
                case PROVIDER_STEPFUN: return parseStepFun(ctx, root);
                case PROVIDER_PPIO: return parsePpio(ctx, root);
                case PROVIDER_NOVITA: return parseNovita(ctx, root);
                case PROVIDER_MIMO: return parseMimo(ctx, root);
                case PROVIDER_ZHIYUN: return parseZhiyun(ctx, root);
                case PROVIDER_WULIANG: return parseWuliang(ctx, root);
                case PROVIDER_ZAI: return parseGlm(ctx, root);
                case PROVIDER_AIHUBMIX: return parseAiHubMix(ctx, root);
                case PROVIDER_VERCEL: return parseVercel(ctx, root);
                case PROVIDER_OLLAMA: return parseOllama(ctx, root);
                default:
                    throw new IllegalStateException(ctx.getString(R.string.g_012));
            }
        }

        private BalanceResult parseModelScope(Context ctx, JsonObject root) throws Exception {
            if (root.has("success") && root.get("success").isJsonPrimitive()
                    && !root.get("success").getAsBoolean()) {
                throw new IllegalStateException(str(root, "message", ctx.getString(R.string.err_provider_response)));
            }
            JsonObject data = root.has("data") && root.get("data").isJsonObject()
                    ? root.getAsJsonObject("data") : root;
            if (!data.has("available_balance") && !data.has("total_balance")) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            double available = num(data, "available_balance");
            double total = num(data, "total_balance");
            double frozen = num(data, "frozen_amount");
            return BalanceResult.credit(ctx.getString(R.string.credit_available),
                    available, total, frozen);
        }

        private BalanceResult parseSiliconFlow(Context ctx, JsonObject root) throws Exception {
            int code = (int) num(root, "code");
            if (code != 0 && code != 20000) {
                throw new IllegalStateException(str(root, "message", ctx.getString(R.string.err_provider_response)));
            }
            JsonObject data = object(root, "data");
            if (data == null) throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            double total = num(data, "totalBalance");
            double gift = num(data, "balance");
            double cash = num(data, "chargeBalance");
            if (total == 0 && gift == 0 && cash == 0 && !data.has("totalBalance")) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            // 国际站（api.siliconflow.com）按美元计价，币种跟着 provider 走。
            return BalanceResult.balance(defaultCurrency, total, gift, cash);
        }

        /** OpenRouter credits：total_credits - total_usage；管理 Key 才能读账户总额。 */
        private BalanceResult parseOpenRouter(Context ctx, JsonObject root) throws Exception {
            JsonObject data = object(root, "data");
            if (data == null) throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            if (data.has("total_credits")) {
                double total = num(data, "total_credits");
                double used = num(data, "total_usage");
                // total_credits 是历史购买/充值总额，total_usage 是已用；没有赠金字段。
                return BalanceResult.balance("USD", total - used, 0, total);
            }
            // 普通 Key 的 /api/v1/key：limit / limit_remaining / usage；limit 可能为 null（无上限）
            double used = num(data, "usage");
            double remaining = num(data, "limit_remaining");
            double limit = data.has("limit") && !data.get("limit").isJsonNull()
                    ? num(data, "limit") : remaining + used;
            // limit 是 Key 的额度上限，不是赠金；放到“充值/额度”栏，避免标签错位。
            return BalanceResult.balance("USD", remaining, 0, limit);
        }

        private BalanceResult parseStepFun(Context ctx, JsonObject root) throws Exception {
            if (!root.has("balance") && !root.has("total_cash_balance")) {
                throw new IllegalStateException(str(root, "message", ctx.getString(R.string.err_provider_response)));
            }
            double total = num(root, "balance");
            double cashTotal = num(root, "total_cash_balance");
            double voucherTotal = num(root, "total_voucher_balance");
            // total_cash_balance / total_voucher_balance 是累计充值/累计赠送，不是当前余额，不能当赠金/充值卡片。
            BalanceResult r = BalanceResult.balance("CNY", total, 0, 0);
            return r.withFooter(ctx.getString(R.string.stepfun_history_fmt,
                    String.format(Locale.US, "%.2f", cashTotal),
                    String.format(Locale.US, "%.2f", voucherTotal)));
        }

        /** PPIO/Novita 的金额单位是 1/10000 元/美元。 */
        private BalanceResult parsePpio(Context ctx, JsonObject root) throws Exception {
            return parseTenThousand(root, "CNY", ctx);
        }

        private BalanceResult parseNovita(Context ctx, JsonObject root) throws Exception {
            return parseTenThousand(root, "USD", ctx);
        }

        /** 小米 MiMo：balance_infos[0] 的 total_available 含现金、赠金和可用授信。 */
        private BalanceResult parseMimo(Context ctx, JsonObject root) throws Exception {
            JsonElement infosEl = root.get("balance_infos");
            if (infosEl == null || !infosEl.isJsonArray() || infosEl.getAsJsonArray().size() == 0) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            JsonObject info = infosEl.getAsJsonArray().get(0).getAsJsonObject();
            String currency = normalizeCurrency(str(info, "currency", "CNY"));
            if (currency.isEmpty()) currency = "CNY";
            double cash = num(info, "cash_balance");
            double gift = num(info, "gift_balance");
            double credit = num(info, "credit_available");
            double frozen = num(info, "frozen_balance");
            double total = info.has("total_available")
                    ? num(info, "total_available") : cash + gift + credit;
            // 官方口径：total_available 已加回冻结部分，真实可用要减掉冻结金额。
            if (frozen > 0) total = total - frozen;
            BalanceResult result = BalanceResult.balance(currency, total, gift, cash);
            StringBuilder footer = new StringBuilder();
            if (credit > 0) {
                footer.append(ctx.getString(R.string.mimo_credit_fmt,
                        String.format(Locale.US, "%.2f", credit)));
            }
            if (frozen > 0) {
                if (footer.length() > 0) footer.append(" · ");
                footer.append(ctx.getString(R.string.mimo_frozen_fmt,
                        String.format(Locale.US, "%.2f", frozen)));
            }
            return footer.length() == 0 ? result : result.withFooter(footer.toString());
        }

        /** 智云河南：data.balance 是账户余额，data.frozenBalance 是冻结金额。 */
        private BalanceResult parseZhiyun(Context ctx, JsonObject root) throws Exception {
            // code 可能是数字 0，也可能是字符串 "0"/"000000"；直接 getAsInt 会抛 NumberFormatException。
            if (root.has("code") && root.get("code").isJsonPrimitive()) {
                String code = root.get("code").getAsString().trim();
                if (!code.isEmpty() && !"0".equals(code) && !"200".equals(code)) {
                    throw new IllegalStateException(str(root, "message",
                            ctx.getString(R.string.err_provider_response)));
                }
            }
            JsonObject data = object(root, "data");
            if (data == null || !data.has("balance")) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            String currency = normalizeCurrency(str(data, "currency", "CNY"));
            if (currency.isEmpty()) currency = "CNY";
            double balance = num(data, "balance");
            double frozen = num(data, "frozenBalance");
            BalanceResult result = BalanceResult.balance(currency, balance, 0, balance);
            if (frozen > 0) {
                return result.withFooter(ctx.getString(R.string.zhiyun_frozen_fmt,
                        String.format(Locale.US, "%.2f", frozen)));
            }
            return result;
        }

        /** 无量AI：balance 是人民币可用总额，包含充值与赠金。 */
        private BalanceResult parseWuliang(Context ctx, JsonObject root) throws Exception {
            if (!root.has("balance") || root.get("balance").isJsonNull()) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            String currency = normalizeCurrency(str(root, "currency", "CNY"));
            if (currency.isEmpty()) currency = "CNY";
            double balance = num(root, "balance");
            return BalanceResult.balance(currency, balance, 0, balance);
        }

        /**
         * AiHubMix：total_usage 名字是「已用」，实际是**这个 Key 上还剩的美元**，不能当消耗。
         * 该 Key 没有单独额度时接口回 -1，此时它只报 Key 的剩余，不报账户余额。
         */
        private BalanceResult parseAiHubMix(Context ctx, JsonObject root) throws Exception {
            JsonObject data = object(root, "data");
            JsonObject scope = data != null && data.has("total_usage") ? data : root;
            if (!scope.has("total_usage")) {
                throw new IllegalStateException(str(root, "message",
                        ctx.getString(R.string.err_provider_response)));
            }
            double remain = num(scope, "total_usage");
            if (remain < 0) throw new IllegalStateException(ctx.getString(R.string.aihubmix_no_key_limit));
            return BalanceResult.balance(defaultCurrency, remain, 0, 0);
        }

        /** Vercel AI Gateway：balance 是团队剩余美元，total_used 是累计消耗，两个都是十进制字符串。 */
        private BalanceResult parseVercel(Context ctx, JsonObject root) throws Exception {
            if (!root.has("balance") || root.get("balance").isJsonNull()) {
                throw new IllegalStateException(str(root, "error",
                        ctx.getString(R.string.err_provider_response)));
            }
            double balance = num(root, "balance");
            double used = num(root, "total_used");
            return BalanceResult.balance(defaultCurrency, balance, 0, 0)
                    .withFooter(ctx.getString(R.string.vercel_used_fmt, MoneyFmt.format(used)));
        }

        /**
         * Ollama Cloud：included 是本期套餐额度，purchased 是额外买的积分，两笔都能花。
         * 套餐额度与充值不是同一笔钱，所以总额相加、两块分开列，标签也跟着换，不套「赠金/充值」。
         */
        private BalanceResult parseOllama(Context ctx, JsonObject root) throws Exception {
            JsonObject included = object(root, "included");
            JsonObject purchased = object(root, "purchased");
            if (included == null && purchased == null) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            boolean hasPlan = included != null
                    && (included.has("balance_usd") || included.has("allowance_usd"));
            double planLeft = hasPlan ? dbl(included, "balance_usd", 0) : 0;
            double allowance = hasPlan ? dbl(included, "allowance_usd", 0) : 0;
            double credits = purchased == null ? 0 : dbl(purchased, "balance_usd", 0);
            if (!hasPlan && credits <= 0) {
                // 早期套餐只上报会话/每周的剩余百分比，没有美元余额可算。
                throw new IllegalStateException(ctx.getString(R.string.ollama_window_only));
            }
            BalanceResult result = BalanceResult.balance(defaultCurrency,
                    Math.max(0, planLeft) + Math.max(0, credits),
                    Math.max(0, planLeft), Math.max(0, credits))
                    .withLabels(ctx.getString(R.string.ollama_plan_left),
                            ctx.getString(R.string.ollama_credits));
            StringBuilder footer = new StringBuilder();
            if (hasPlan && allowance > 0) {
                footer.append(ctx.getString(R.string.ollama_allowance_fmt,
                        MoneyFmt.format(allowance)));
                JsonObject period = object(included, "period");
                String until = period == null ? "" : resetText(rawText(period, "until"));
                if (!until.isEmpty()) {
                    footer.append(" · ").append(ctx.getString(R.string.ollama_reset_fmt, until));
                }
            }
            String legacy = ollamaLegacyText(ctx, included);
            if (!legacy.isEmpty()) {
                if (footer.length() > 0) footer.append(" · ");
                footer.append(legacy);
            }
            return footer.length() == 0 ? result : result.withFooter(footer.toString());
        }

        /** 早期套餐的会话/每周剩余百分比，只作为附加说明，不画进度条。 */
        private String ollamaLegacyText(Context ctx, JsonObject included) {
            if (included == null) return "";
            JsonObject session = object(included, "session");
            JsonObject weekly = object(included, "weekly");
            StringBuilder sb = new StringBuilder();
            if (session != null && session.has("remaining_percent")) {
                sb.append(Math.round(Math.max(0, Math.min(100, num(session, "remaining_percent")))))
                        .append("%");
            }
            if (weekly != null && weekly.has("remaining_percent")) {
                if (sb.length() > 0) sb.append(" / ");
                sb.append(Math.round(Math.max(0, Math.min(100, num(weekly, "remaining_percent")))))
                        .append("%");
            }
            return sb.length() == 0 ? ""
                    : sb.append(" ").append(ctx.getString(R.string.ollama_session_weekly)).toString();
        }

        private BalanceResult parseTenThousand(JsonObject root, String currency, Context ctx) throws Exception {
            if (!root.has("availableBalance") && !root.has("cashBalance")) {
                throw new IllegalStateException(str(root, "message", ctx.getString(R.string.err_provider_response)));
            }
            double available = num(root, "availableBalance") / 10000.0;
            double cash = num(root, "cashBalance") / 10000.0;
            double credit = num(root, "creditLimit") / 10000.0;
            double pending = num(root, "pendingCharges") / 10000.0;
            double outstanding = num(root, "outstandingInvoices") / 10000.0;
            // cashBalance 是现金/充值余额，creditLimit 是信用额度；不能把信用额度当成“充值”。
            BalanceResult r = BalanceResult.balance(currency, available, 0, cash);
            StringBuilder footer = new StringBuilder();
            if (credit > 0) {
                footer.append(ctx.getString(R.string.billing_credit_fmt,
                        String.format(Locale.US, "%.2f", credit)));
            }
            if (pending + outstanding > 0) {
                if (footer.length() > 0) footer.append(" · ");
                footer.append(ctx.getString(R.string.billing_pending_fmt,
                        String.format(Locale.US, "%.2f", pending + outstanding)));
            }
            // 币种由 BalanceFragment 统一放在行首；footer 只放授信/待结等附加说明，
            // 否则会出现“CNY · CNY · 授信……”的重复币种。
            return footer.length() == 0 ? r : r.withFooter(footer.toString());
        }

        private BalanceResult parseDeepSeek(Context ctx, JsonObject root) throws Exception {
            JsonElement infosEl = root.get("balance_infos");
            if (infosEl == null || !infosEl.isJsonArray() || infosEl.getAsJsonArray().size() == 0) {
                throw new IllegalStateException(ctx.getString(R.string.g_013));
            }
            // 可能同时返回 CNY / USD 两条，取绝对值最大的一条，避免把 0.00 当成真实余额
            JsonObject best = null;
            double bestAbs = -1;
            for (JsonElement el : infosEl.getAsJsonArray()) {
                if (el == null || !el.isJsonObject()) continue;
                JsonObject candidate = el.getAsJsonObject();
                double abs = Math.abs(num(candidate, "total_balance"));
                if (abs > bestAbs) {
                    bestAbs = abs;
                    best = candidate;
                }
            }
            if (best == null) best = infosEl.getAsJsonArray().get(0).getAsJsonObject();
            String currency = normalizeCurrency(str(best, "currency", defaultCurrency));
            double total = num(best, "total_balance");
            double granted = num(best, "granted_balance");
            double topped = num(best, "topped_up_balance");
            // 欠费时接口有时把 total 抹成 0，真实差额留在 topped / granted 上
            if (total == 0.0 && !MoneyFmt.isNegativeZero(total)) {
                double alt = granted + topped;
                if (alt < 0 || MoneyFmt.isNegativeZero(alt)) total = alt;
            }
            return BalanceResult.balance(currency, total, granted, topped);
        }

        private BalanceResult parseKimi(Context ctx, JsonObject root) throws Exception {
            JsonElement dataEl = root.get("data");
            if (dataEl == null || !dataEl.isJsonObject()) {
                throw new IllegalStateException(ctx.getString(R.string.g_014));
            }
            JsonObject data = dataEl.getAsJsonObject();
            double available = dbl(data, "available_balance", 0);
            double voucher = dbl(data, "voucher_balance", 0);
            double cash = dbl(data, "cash_balance", 0);
            // 国际站（api.moonshot.ai）按美元计价，币种跟着区域开关走。
            String currency = id == PROVIDER_KIMI && AppPrefs.getKimiRegion(ctx) == 1
                    ? "USD" : defaultCurrency;
            return BalanceResult.balance(currency, available, voucher, cash);
        }

        private BalanceResult parseGlm(Context ctx, JsonObject root) throws Exception {
            // 平台把拒绝写在 HTTP 200 里：success=false + msg，必须先看信封再取 data。
            if (root.has("success") && root.get("success").isJsonPrimitive()
                    && root.get("success").getAsJsonPrimitive().isBoolean()
                    && !root.get("success").getAsBoolean()) {
                throw new IllegalStateException(str(root, "msg",
                        ctx.getString(R.string.err_provider_response)));
            }
            JsonElement dataEl = root.get("data");
            if (dataEl == null || !dataEl.isJsonObject()) {
                throw new IllegalStateException(ctx.getString(R.string.g_014));
            }
            JsonObject data = dataEl.getAsJsonObject();
            double available = dbl(data, "availableBalance", dbl(data, "balance", 0));
            double grant = dbl(data, "giveAmount", 0);
            double recharge = dbl(data, "rechargeAmount", 0);
            // 直接用 available - grant 推导充值额；rechargeAmount 字段在赠金混算时会把赠金算进充值，只有接口没给 available 时才退回使用它。
            double topped = available > 0 ? Math.max(0, available - grant) : Math.max(0, recharge);
            return BalanceResult.balance(defaultCurrency, available, grant, topped);
        }

        /** Anthropic Cost Report 的 amount 单位是美分。 */
        private BalanceResult parseAnthropicCost(Context ctx, JsonObject root) throws Exception {
            double cents = 0;
            List<Double> daily = new ArrayList<>();
            JsonElement data = root.get("data");
            if (data != null && data.isJsonArray()) {
                for (JsonElement bucket : data.getAsJsonArray()) {
                    if (!bucket.isJsonObject()) continue;
                    JsonElement results = bucket.getAsJsonObject().get("results");
                    if (results == null || !results.isJsonArray()) continue;
                    double bucketCents = 0;
                    for (JsonElement row : results.getAsJsonArray()) {
                        if (!row.isJsonObject()) continue;
                        JsonElement amount = row.getAsJsonObject().get("amount");
                        bucketCents += primitiveNumber(amount, 0);
                    }
                    daily.add(bucketCents / 100.0);
                    cents += bucketCents;
                }
            } else {
                cents = sumAmounts(root);
            }
            BalanceResult result = BalanceResult.balance("USD", cents / 100.0, 0, 0);
            result.dailyCosts = toArray(daily);
            return result;
        }

        /** OpenAI Organization Costs：amount.value 单位是美元。 */
        private BalanceResult parseOpenAiCost(Context ctx, JsonObject root) throws Exception {
            double total = 0;
            List<Double> daily = new ArrayList<>();
            JsonElement data = root.get("data");
            if (data != null && data.isJsonArray()) {
                for (JsonElement bucket : data.getAsJsonArray()) {
                    if (!bucket.isJsonObject()) continue;
                    JsonElement results = bucket.getAsJsonObject().get("results");
                    if (results == null || !results.isJsonArray()) continue;
                    double bucketUsd = 0;
                    for (JsonElement row : results.getAsJsonArray()) {
                        if (!row.isJsonObject()) continue;
                        JsonElement amount = row.getAsJsonObject().get("amount");
                        if (amount != null && amount.isJsonObject()) {
                            bucketUsd += primitiveNumber(amount.getAsJsonObject().get("value"), 0);
                        }
                    }
                    daily.add(bucketUsd);
                    total += bucketUsd;
                }
            }
            BalanceResult result = BalanceResult.balance("USD", total, 0, 0);
            result.dailyCosts = toArray(daily);
            return result;
        }

        private static double[] toArray(List<Double> values) {
            if (values == null || values.isEmpty()) return null;
            double[] out = new double[values.size()];
            for (int i = 0; i < out.length; i++) out[i] = values.get(i);
            return out;
        }

        /** 火山引擎 QueryBalanceAcct 的 Result 字段。 */
        private BalanceResult parseVolcengine(Context ctx, JsonObject root) throws Exception {
            JsonObject meta = root.getAsJsonObject("ResponseMetadata");
            if (meta != null && meta.has("Error")) {
                JsonElement err = meta.get("Error");
                if (err != null && err.isJsonObject()) {
                    throw new IllegalStateException(str(err.getAsJsonObject(), "Message",
                            ctx.getString(R.string.err_provider_response)));
                }
            }
            JsonObject result = root.getAsJsonObject("Result");
            if (result == null) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            double available = num(result, "AvailableBalance");
            double cash = num(result, "CashBalance");
            double credit = num(result, "CreditLimit");
            double arrears = num(result, "ArrearsBalance");
            double freeze = num(result, "FreezeAmount");
            String currency = normalizeCurrency(str(result, "Currency", "CNY"));
            if (currency.isEmpty()) currency = "CNY";
            // CashBalance 才是现金/充值余额；CreditLimit 是信控额度，不能塞进“赠金”或“充值”。
            BalanceResult r = BalanceResult.balance(currency, available, 0, cash);
            StringBuilder footer = new StringBuilder();
            if (credit > 0) footer.append(ctx.getString(R.string.billing_credit_fmt,
                    String.format(Locale.US, "%.2f", credit)));
            if (arrears != 0) {
                if (footer.length() > 0) footer.append(" · ");
                footer.append(ctx.getString(R.string.billing_arrears_fmt,
                        String.format(Locale.US, "%.2f", arrears)));
            }
            if (freeze > 0) {
                if (footer.length() > 0) footer.append(" · ");
                footer.append(ctx.getString(R.string.billing_freeze_fmt,
                        String.format(Locale.US, "%.2f", freeze)));
            }
            return footer.length() == 0 ? r : r.withFooter(footer.toString());
        }

        /** Kimi Code：limits[] 里最短窗口是 5 小时窗口，usage 是每周窗口。 */
        private BalanceResult parseKimiCode(Context ctx, JsonObject root) throws Exception {
            if (root.has("error")) {
                JsonElement error = root.get("error");
                String msg = error != null && error.isJsonObject()
                        ? str(error.getAsJsonObject(), "message", ctx.getString(R.string.err_provider_response))
                        : ctx.getString(R.string.err_provider_response);
                throw new IllegalStateException(msg);
            }
            JsonObject five = null;
            JsonElement limits = root.get("limits");
            if (limits != null && limits.isJsonArray()) {
                long shortest = Long.MAX_VALUE;
                for (JsonElement el : limits.getAsJsonArray()) {
                    if (el == null || !el.isJsonObject()) continue;
                    JsonObject item = el.getAsJsonObject();
                    JsonObject detail = object(item, "detail");
                    if (detail == null) continue;
                    JsonObject window = object(item, "window");
                    long duration = (long) num(window, "duration");
                    String unit = str(window, "timeUnit", "").toUpperCase(Locale.US);
                    if (unit.contains("MINUTE")) duration *= 60L;
                    else if (unit.contains("HOUR")) duration *= 3600L;
                    else if (unit.contains("DAY")) duration *= 86400L;
                    // 5 小时窗口是 limits[] 里最短的窗口；不能假设它永远排第一。
                    if (duration > 0 && duration < shortest) {
                        shortest = duration;
                        five = detail;
                    }
                }
                if (five == null) {
                    JsonElement first = limits.getAsJsonArray().size() > 0
                            ? limits.getAsJsonArray().get(0) : null;
                    if (first != null && first.isJsonObject()) {
                        five = object(first.getAsJsonObject(), "detail");
                    }
                }
            }
            JsonObject weekly = object(root, "usage");
            if (five == null && weekly == null) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            String main = quotaText(five, true);
            String sub = quotaText(weekly, true);
            int mainPct = quotaPercent(five, true);
            String reset = resetCountdown(ctx, five != null ? rawText(five, "resetTime") : "");
            String weeklyReset = resetCountdown(ctx, weekly != null ? rawText(weekly, "resetTime") : "");
            String membership = "";
            JsonObject user = object(root, "user");
            JsonObject membershipObj = user == null ? null : object(user, "membership");
            if (membershipObj != null) membership = str(membershipObj, "level", "");
            String footer = joinFooter(ctx, reset, weeklyReset, membership);
            String monthly = monthlyQuotaText(ctx, root);
            if (!monthly.isEmpty()) {
                footer = footer.isEmpty() ? monthly : footer + " · " + monthly;
            }
            return BalanceResult.quota(ctx.getString(R.string.quota_5h_left), main, mainPct,
                    ctx.getString(R.string.quota_weekly_left), sub, footer);
        }

        /**
         * 月额度：新计划在 usages.limit_month_total 里按 used_ratio 上报，
         * 老计划没有这个字段，读不到就当没有，不影响 5 小时和周两条。
         */
        private String monthlyQuotaText(Context ctx, JsonObject root) {
            JsonObject usages = object(root, "usages");
            JsonObject window = null;
            for (JsonObject src : new JsonObject[]{usages, root}) {
                if (src == null) continue;
                for (String key : new String[]{"limit_month_total", "monthTotal",
                        "limit_month_code", "monthCode"}) {
                    JsonObject w = object(src, key);
                    if (w != null) {
                        window = w;
                        break;
                    }
                }
                if (window != null) break;
            }
            if (window == null) return "";
            double ratio = dbl(window, "used_ratio", dbl(window, "usedRatio", -1));
            if (ratio < 0 || ratio > 1) return "";
            int left = (int) Math.round((1 - ratio) * 100);
            return ctx.getString(R.string.quota_30d_left) + " " + left + "%";
        }

        /** GLM Coding：data.limits[] 的 type 可能是 TOKENS_LIMIT，也可能已经变成 CREDIT_LIMIT；unit=3 表示 5 小时，unit=6 表示每周。 */
        private BalanceResult parseGlmCode(Context ctx, JsonObject root) throws Exception {
            if (root.has("success") && root.get("success").isJsonPrimitive()
                    && !root.get("success").getAsBoolean()) {
                throw new IllegalStateException(str(root, "msg", ctx.getString(R.string.err_provider_response)));
            }
            JsonObject data = object(root, "data");
            if (data == null) throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            JsonArray limits = data.has("limits") && data.get("limits").isJsonArray()
                    ? data.getAsJsonArray("limits") : new JsonArray();
            JsonObject five = null;
            JsonObject weekly = null;
            for (JsonElement el : limits) {
                if (el == null || !el.isJsonObject()) continue;
                JsonObject item = el.getAsJsonObject();
                String type = str(item, "type", "").toLowerCase(Locale.US);
                if (!type.equals("tokens_limit") && !type.equals("credit_limit")) continue;
                int unit = (int) num(item, "unit");
                if (unit == 3 && five == null) five = item;
                else if (unit == 6 && weekly == null) weekly = item;
            }
            if (five == null && weekly == null) {
                for (JsonElement el : limits) {
                    if (el == null || !el.isJsonObject()) continue;
                    JsonObject item = el.getAsJsonObject();
                    String type = str(item, "type", "").toLowerCase(Locale.US);
                    if (!type.contains("limit")) continue;
                    if (five == null) five = item;
                    else if (weekly == null) weekly = item;
                }
            }
            if (five == null && weekly == null) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            String main = quotaTextGlm(five);
            String sub = quotaTextGlm(weekly);
            int mainPct = quotaPercentGlm(five);
            String reset = resetText(five != null ? rawText(five, "nextResetTime") : "");
            String weeklyReset = resetText(weekly != null ? rawText(weekly, "nextResetTime") : "");
            return BalanceResult.quota(ctx.getString(R.string.quota_5h_left), main, mainPct,
                    ctx.getString(R.string.quota_weekly_left), sub,
                    joinFooter(ctx, reset, weeklyReset, ""));
        }

        /** Codex：rate_limit.primary_window / secondary_window。 */
        private BalanceResult parseCodex(Context ctx, JsonObject root) throws Exception {
            JsonObject rate = object(root, "rate_limit");
            if (rate == null) throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            JsonObject primary = object(rate, "primary_window");
            JsonObject secondary = object(rate, "secondary_window");
            if (primary == null && secondary == null) {
                throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
            }
            String mainLabel = codexWindowLabel(ctx, primary);
            String subLabel = codexWindowLabel(ctx, secondary);
            String main = quotaTextCodex(primary);
            String sub = quotaTextCodex(secondary);
            int mainPct = quotaPercentCodex(primary);
            String reset = resetText(primary != null ? rawText(primary, "reset_at") : "");
            String weeklyReset = resetText(secondary != null ? rawText(secondary, "reset_at") : "");
            return BalanceResult.quota(mainLabel, main, mainPct, subLabel, sub,
                    joinFooter(ctx, reset, weeklyReset, ""));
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
            return copy;
        }

        /** 明细卡换标签；非赠金语义的服务商靠这个避免把套餐额度说成赠金。 */
        public BalanceResult withLabels(String granted, String topped) {
            this.grantedLabel = granted;
            this.toppedLabel = topped;
            return this;
        }

        public boolean isQuota() {
            return quota;
        }

        public boolean isCredit() {
            return credit;
        }
    }

    private static JsonObject object(JsonObject parent, String key) {
        if (parent == null) return null;
        JsonElement el = parent.get(key);
        return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
    }

    private static double num(JsonObject o, String key) {
        return primitiveNumber(o == null ? null : o.get(key), 0);
    }

    private static double dbl(JsonObject o, String key, double def) {
        JsonElement v = o == null ? null : o.get(key);
        if (v == null || v.isJsonNull() || !v.isJsonPrimitive()) return def;
        if (v.getAsJsonPrimitive().isNumber()) return v.getAsDouble();
        if (v.getAsJsonPrimitive().isString()) {
            try { return Double.parseDouble(v.getAsString().trim()); } catch (Exception diagErr) { Diag.w("ProviderConfig", diagErr); }
        }
        return def;
    }

    private static double primitiveNumber(JsonElement v, double def) {
        if (v == null || v.isJsonNull() || !v.isJsonPrimitive()) return def;
        if (v.getAsJsonPrimitive().isNumber()) return v.getAsDouble();
        if (v.getAsJsonPrimitive().isString()) {
            try { return Double.parseDouble(v.getAsString().trim()); } catch (Exception diagErr) { Diag.w("ProviderConfig", diagErr); }
        }
        return def;
    }

    private static String str(JsonObject o, String key, String def) {
        JsonElement v = o == null ? null : o.get(key);
        if (v == null || v.isJsonNull() || !v.isJsonPrimitive()) return def;
        return v.getAsJsonPrimitive().isString() ? v.getAsString() : def;
    }

    /** 重置时间既可能是字符串，也可能是数字时间戳；两者都按原文交给 resetText。 */
    private static String rawText(JsonObject o, String key) {
        JsonElement v = o == null ? null : o.get(key);
        if (v == null || v.isJsonNull() || !v.isJsonPrimitive()) return "";
        return v.getAsJsonPrimitive().getAsString();
    }

    /** 兼容旧响应：递归汇总 amount 字段。 */
    private static double sumAmounts(JsonElement node) {
        double sum = 0;
        if (node == null || node.isJsonNull()) return sum;
        if (node.isJsonObject()) {
            JsonObject o = node.getAsJsonObject();
            JsonElement amt = o.get("amount");
            if (amt != null && amt.isJsonPrimitive()) {
                if (amt.getAsJsonPrimitive().isNumber()) sum += amt.getAsDouble();
                else if (amt.getAsJsonPrimitive().isString()) {
                    try { sum += Double.parseDouble(amt.getAsString().trim()); } catch (Exception diagErr) { Diag.w("ProviderConfig", diagErr); }
                }
            }
            for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                if (!"amount".equals(e.getKey())) sum += sumAmounts(e.getValue());
            }
        } else if (node.isJsonArray()) {
            for (JsonElement e : node.getAsJsonArray()) sum += sumAmounts(e);
        }
        return sum;
    }

    private static int quotaPercent(JsonObject o, boolean usedPercent) {
        if (o == null) return -1;
        double limit = num(o, "limit");
        double remaining = num(o, "remaining");
        if (limit > 0) return (int) Math.round(Math.max(0, Math.min(100, (remaining / limit) * 100)));
        if (o.has("percentage")) {
            double pct = num(o, "percentage");
            return (int) Math.round(Math.max(0, Math.min(100, usedPercent ? 100 - pct : pct)));
        }
        return -1;
    }

    private static int quotaPercentGlm(JsonObject o) {
        if (o == null || !o.has("percentage")) return -1;
        double used = num(o, "percentage");
        return (int) Math.round(Math.max(0, Math.min(100, 100 - used)));
    }

    private static int quotaPercentCodex(JsonObject o) {
        if (o == null || !o.has("used_percent")) return -1;
        double used = num(o, "used_percent");
        return (int) Math.round(Math.max(0, Math.min(100, 100 - used)));
    }

    private static String quotaText(JsonObject o, boolean usedPercent) {
        if (o == null) return "—";
        double limit = num(o, "limit");
        double remaining = num(o, "remaining");
        if (limit > 0) {
            double pct = Math.max(0, Math.min(100, (remaining / limit) * 100));
            return Math.round(pct) + "%";
        }
        double pct = num(o, "percentage");
        if (pct > 0 || o.has("percentage")) {
            return Math.round(Math.max(0, Math.min(100, usedPercent ? 100 - pct : pct))) + "%";
        }
        return "—";
    }

    private static String quotaTextGlm(JsonObject o) {
        if (o == null || !o.has("percentage")) return "—";
        double used = num(o, "percentage");
        double remaining = Math.max(0, Math.min(100, 100 - used));
        return Math.round(remaining) + "%";
    }

    private static String quotaTextCodex(JsonObject o) {
        if (o == null || !o.has("used_percent")) return "—";
        double used = num(o, "used_percent");
        return Math.round(Math.max(0, Math.min(100, 100 - used))) + "%";
    }

    private static String codexWindowLabel(Context ctx, JsonObject o) {
        if (o == null) return ctx.getString(R.string.quota_window_left);
        long secs = (long) num(o, "limit_window_seconds");
        if (secs == 18000) return ctx.getString(R.string.quota_5h_left);
        if (secs == 604800) return ctx.getString(R.string.quota_7d_left);
        if (secs == 2592000) return ctx.getString(R.string.quota_30d_left);
        long hours = secs / 3600;
        if (hours >= 24) return ctx.getString(R.string.quota_days_left_fmt, (int) (hours / 24));
        return ctx.getString(R.string.quota_hours_left_fmt, (int) Math.max(1, hours));
    }

    /**
     * 窗口重置用倒计时而不是绝对时间：用户关心的是「还能用多久」，不是某个日期。
     * 解析不出来就退回原样，绝不给错误的剩余时长。
     */
    private static String resetCountdown(Context ctx, String raw) {
        long at = parseMillis(raw);
        if (at <= 0) return resetText(raw);
        long diff = at - System.currentTimeMillis();
        if (diff <= 0) return ctx.getString(R.string.dur_min, 0);
        long min = diff / 60000L;
        if (min < 60) return ctx.getString(R.string.dur_min, Math.max(min, 1L));
        long hours = min / 60L;
        long restMin = min % 60L;
        if (hours < 24) {
            return restMin == 0 ? ctx.getString(R.string.dur_hour, hours)
                    : ctx.getString(R.string.dur_hour_min, hours, restMin);
        }
        long days = hours / 24L;
        long restHour = hours % 24L;
        return restHour == 0 ? ctx.getString(R.string.dur_day, days)
                : ctx.getString(R.string.dur_day_hour, days, restHour);
    }

    /** 把接口给的重置时间解析成毫秒：支持秒级/毫秒级时间戳与 ISO 时间。解析失败返回 -1。 */
    private static long parseMillis(String raw) {
        if (raw == null || raw.trim().isEmpty()) return -1;
        String s = raw.trim();
        try {
            if (s.matches("\\d+")) {
                long ms = Long.parseLong(s);
                if (ms < 100000000000L) ms *= 1000L;
                return ms;
            }
            return java.time.OffsetDateTime.parse(s.replace("Z", "+00:00"))
                    .toInstant().toEpochMilli();
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private static String resetText(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String s = raw.trim();
        try {
            long ms;
            if (s.matches("\\d+")) {
                ms = Long.parseLong(s);
                if (ms < 100000000000L) ms *= 1000;
            } else {
                String normalized = s.replace("Z", "+00:00");
                ms = java.time.OffsetDateTime.parse(normalized).toInstant().toEpochMilli();
            }
            SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
            return f.format(new Date(ms));
        } catch (Throwable ignored) {
            return s;
        }
    }

    private static String joinFooter(Context ctx, String a, String b, String membership) {
        StringBuilder sb = new StringBuilder();
        if (a != null && !a.isEmpty()) {
            sb.append(ctx.getString(R.string.quota_5h_reset)).append(" ").append(a);
        }
        if (b != null && !b.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(ctx.getString(R.string.quota_weekly_reset)).append(" ").append(b);
        }
        if (membership != null && !membership.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(membership);
        }
        return sb.toString();
    }

    private static String normalizeCurrency(String c) {
        if (c == null) return "CNY";
        String u = c.trim().toUpperCase(Locale.US);
        return u.contains("USD") ? "USD" : "CNY";
    }

    private static double valueAtPath(JsonObject root, String path) throws Exception {
        JsonElement cur = root;
        Matcher m = Pattern.compile("([^.\\[\\]]+)|\\[(\\d+)\\]").matcher(path);
        while (m.find()) {
            if (cur == null || cur.isJsonNull()) {
                throw new IllegalStateException("余额字段路径不存在：" + path);
            }
            if (m.group(1) != null) {
                String key = m.group(1);
                if (!cur.isJsonObject() || !cur.getAsJsonObject().has(key)) {
                    throw new IllegalStateException("余额字段路径不存在：" + path);
                }
                cur = cur.getAsJsonObject().get(key);
            } else {
                int idx = Integer.parseInt(m.group(2));
                if (!cur.isJsonArray()) {
                    throw new IllegalStateException("余额字段路径不是数组：" + path);
                }
                JsonArray arr = cur.getAsJsonArray();
                if (idx < 0 || idx >= arr.size()) {
                    throw new IllegalStateException("余额字段路径下标越界：" + path);
                }
                cur = arr.get(idx);
            }
        }
        if (cur == null || !cur.isJsonPrimitive() || !cur.getAsJsonPrimitive().isNumber()) {
            throw new IllegalStateException("余额字段不是数字：" + path);
        }
        return cur.getAsDouble();
    }
}
