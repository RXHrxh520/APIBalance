package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.content.Context;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.util.MoneyFmt;
import asia.rxh.apibalance.model.ProviderConfig.BalanceResult;
import asia.rxh.apibalance.model.ProviderConfig.Provider;

import static asia.rxh.apibalance.model.ProviderConfig.*;

/** 各内置服务商的余额/成本/额度响应解析，从 ProviderConfig.Provider 拆出便于维护与测试。 */
final class ProviderParsers {

    private ProviderParsers() {
    }

    /** 解析单测没有 Android 资源上下文时，标签留空由界面回退；正式运行不会走到空上下文。 */
    private static String label(Context ctx, int res) {
        return ctx == null ? null : ctx.getString(res);
    }

    private static String responseError(Context ctx) {
        return ctx == null ? "Invalid provider response" : ctx.getString(R.string.err_provider_response);
    }

    static BalanceResult parse(Provider p, Context ctx, String json) throws Exception {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        if (p.balancePath != null && !p.balancePath.isEmpty()) {
            double total = JsonRead.valueAtPath(root, p.balancePath);
            return BalanceResult.balance(p.defaultCurrency, total, 0, 0);
        }
        return switch (p.id) {
            case PROVIDER_DEEPSEEK -> parseDeepSeek(p, ctx, root);
            case PROVIDER_KIMI -> parseKimi(p, ctx, root);
            case PROVIDER_GLM -> parseGlm(p, ctx, root);
            case PROVIDER_ANTHROPIC -> parseAnthropicCost(p, ctx, root);
            case PROVIDER_OPENAI -> parseOpenAiCost(p, ctx, root);
            case PROVIDER_VOLCENGINE -> parseVolcengine(p, ctx, root);
            case PROVIDER_KIMI_CODE -> parseKimiCode(p, ctx, root);
            case PROVIDER_GLM_CODE -> parseGlmCode(p, ctx, root);
            case PROVIDER_CODEX -> parseCodex(p, ctx, root);
            case PROVIDER_MODELSCOPE -> parseModelScope(p, ctx, root);
            case PROVIDER_SILICONFLOW -> parseSiliconFlow(p, ctx, root);
            case PROVIDER_OPENROUTER -> parseOpenRouter(p, ctx, root);
            case PROVIDER_STEPFUN -> parseStepFun(p, ctx, root);
            case PROVIDER_PPIO -> parsePpio(p, ctx, root);
            case PROVIDER_NOVITA -> parseNovita(p, ctx, root);
            case PROVIDER_MIMO -> parseMimo(p, ctx, root);
            case PROVIDER_ZHIYUN -> parseZhiyun(p, ctx, root);
            case PROVIDER_WULIANG -> parseWuliang(p, ctx, root);
            case PROVIDER_ZAI -> parseGlm(p, ctx, root);
            case PROVIDER_AIHUBMIX -> parseAiHubMix(p, ctx, root);
            case PROVIDER_VERCEL -> parseVercel(p, ctx, root);
            case PROVIDER_OLLAMA -> parseOllama(p, ctx, root);
            case PROVIDER_KEDANG -> parseKedang(p, ctx, root);
            case PROVIDER_GITEE_AI -> parseGiteeAi(p, ctx, root);
            case PROVIDER_302AI -> parse302Ai(p, ctx, root);
            case PROVIDER_KIE -> parseKie(p, ctx, root);
            case PROVIDER_SEGMIND -> parseSegmind(p, ctx, root);
            case PROVIDER_COMPSHARE -> parseCompshare(p, ctx, root);
            case PROVIDER_RECRAFT -> parseRecraft(p, ctx, root);
            case PROVIDER_STABILITY -> parseStability(p, ctx, root);
            case PROVIDER_AIMLAPI -> parseAimlApi(p, ctx, root);
            case PROVIDER_WAVESPEED -> parseWaveSpeed(p, ctx, root);
            default -> throw new IllegalStateException(ctx.getString(R.string.g_012));
        };
    }

    /** 可当AI：金币钱包，返回体只有 object + balance 一个数字，1 元 = 100 金币。 */
    static BalanceResult parseKedang(Provider p, Context ctx, JsonObject root) throws Exception {
        JsonObject data = JsonRead.object(root, "data");
        JsonObject scope = data != null && data.has("balance") ? data : root;
        if (!scope.has("balance") || scope.get("balance").isJsonNull()) {
            throw new IllegalStateException(JsonRead.str(root, "message",
                    ctx.getString(R.string.err_provider_response)));
        }
        double balance = JsonRead.num(scope, "balance");
        return BalanceResult.credit(ctx.getString(R.string.coin_available), balance, balance, 0)
                .withCreditLabels(ctx.getString(R.string.coin_total), ctx.getString(R.string.coin_frozen));
    }

    /** 模力方舟：资源包余额，total_amount / used_amount / balance 三个数，剩余按元展示。 */
    static BalanceResult parseGiteeAi(Provider p, Context ctx, JsonObject root) throws Exception {
        if (!root.has("balance") || root.get("balance").isJsonNull()) {
            throw new IllegalStateException(JsonRead.str(root, "message",
                    ctx.getString(R.string.err_provider_response)));
        }
        double balance = JsonRead.num(root, "balance");
        double used = JsonRead.num(root, "used_amount");
        return BalanceResult.balance(p.defaultCurrency, balance, used, balance)
                .withLabels(ctx.getString(R.string.custom_used), ctx.getString(R.string.custom_remaining));
    }

    /** 302.AI：data.balance 是十进制字符串，单位 PTC（1 PTC = 1 USD）；Key 需单独开启余额查询权限。 */
    static BalanceResult parse302Ai(Provider p, Context ctx, JsonObject root) throws Exception {
        JsonObject data = JsonRead.object(root, "data");
        if (data == null || !data.has("balance") || data.get("balance").isJsonNull()) {
            throw new IllegalStateException(JsonRead.str(root, "message",
                    ctx.getString(R.string.ai_302_no_balance)));
        }
        return BalanceResult.balance(p.defaultCurrency, JsonRead.num(data, "balance"), 0,
                JsonRead.num(data, "balance"));
    }

    /**
     * Kie.ai：返回 {code,msg,data}，data 直接是积分数字。
     * 鉴权失败时 HTTP 状态码仍是 200，只在 code 里给 401，所以必须检查 code 才能报错。
     */
    static BalanceResult parseKie(Provider p, Context ctx, JsonObject root) throws Exception {
        if (root.has("code")) {
            double code = JsonRead.primitiveNumber(root.get("code"), Double.NaN);
            if (!Double.isFinite(code) || code != 200) {
                String msg = JsonRead.str(root, "msg", "");
                throw new IllegalStateException(msg.isEmpty() ? responseError(ctx) : msg);
            }
        }
        double balance = JsonRead.primitiveNumber(root.get("data"), Double.NaN);
        if (!Double.isFinite(balance)) {
            throw new IllegalStateException(responseError(ctx));
        }
        return BalanceResult.credit(label(ctx, R.string.points_available), balance, balance, 0)
                .withCreditLabels(label(ctx, R.string.points_total), label(ctx, R.string.points_frozen));
    }

    /**
     * Segmind：credits 是控制台显示的可用余额（美元计价），free-credits 单独返回、不叠加。
     * 官方响应只有两个数字字段，缺失 credits 时按接口异常处理。
     */
    static BalanceResult parseSegmind(Provider p, Context ctx, JsonObject root) throws Exception {
        double credits = JsonRead.primitiveNumber(root.get("credits"), Double.NaN);
        if (!Double.isFinite(credits)) {
            throw new IllegalStateException(responseError(ctx));
        }
        return BalanceResult.credit(label(ctx, R.string.credits_available), credits, credits, 0)
                .withCreditLabels(label(ctx, R.string.credits_total), label(ctx, R.string.credits_frozen));
    }

    /** 优云智算 MiniMax H3：total_points 含预占，reserved_points 是冻结，available_points = 两者之差。 */
    static BalanceResult parseCompshare(Provider p, Context ctx, JsonObject root) throws Exception {
        double total = JsonRead.primitiveNumber(root.get("total_points"), Double.NaN);
        double available = JsonRead.primitiveNumber(root.get("available_points"), Double.NaN);
        if (!Double.isFinite(total) || !Double.isFinite(available)) {
            throw new IllegalStateException(responseError(ctx));
        }
        double reserved = JsonRead.primitiveNumber(root.get("reserved_points"), 0);
        return BalanceResult.credit(label(ctx, R.string.points_available), available, total, reserved)
                .withCreditLabels(label(ctx, R.string.points_total), label(ctx, R.string.points_frozen));
    }

    /** Recraft：/v1/users/me 里的 credits 是剩余 API 额度（1000 额度 = 1 USD）。 */
    static BalanceResult parseRecraft(Provider p, Context ctx, JsonObject root) throws Exception {
        double credits = JsonRead.primitiveNumber(root.get("credits"), Double.NaN);
        if (!Double.isFinite(credits)) {
            throw new IllegalStateException(responseError(ctx));
        }
        return BalanceResult.credit(label(ctx, R.string.api_units_available), credits, credits, 0)
                .withCreditLabels(label(ctx, R.string.api_units_total), label(ctx, R.string.api_units_frozen));
    }

    /** Stability AI：/v1/user/balance 只返回一个 credits 数字。 */
    static BalanceResult parseStability(Provider p, Context ctx, JsonObject root) throws Exception {
        double credits = JsonRead.primitiveNumber(root.get("credits"), Double.NaN);
        if (!Double.isFinite(credits)) {
            throw new IllegalStateException(responseError(ctx));
        }
        return BalanceResult.credit(label(ctx, R.string.credits_available), credits, credits, 0)
                .withCreditLabels(label(ctx, R.string.credits_total), label(ctx, R.string.credits_frozen));
    }

    /** AI/ML API：/v2/billing 的轻量摘要，current_balance 直接是美元余额。 */
    static BalanceResult parseAimlApi(Provider p, Context ctx, JsonObject root) throws Exception {
        double balance = JsonRead.primitiveNumber(root.get("current_balance"), Double.NaN);
        if (!Double.isFinite(balance)) {
            throw new IllegalStateException(responseError(ctx));
        }
        String currency = JsonRead.str(root, "currency", "USD");
        return BalanceResult.balance(JsonRead.normalizeCurrency(currency), balance, 0, 0);
    }

    /** WaveSpeedAI：data.balance 是账户美元余额，code 非 200 时抛服务端的 message。 */
    static BalanceResult parseWaveSpeed(Provider p, Context ctx, JsonObject root) throws Exception {
        if (root.has("code")) {
            double code = JsonRead.primitiveNumber(root.get("code"), Double.NaN);
            if (!Double.isFinite(code) || code != 200) {
                String msg = JsonRead.str(root, "message", "");
                throw new IllegalStateException(msg.isEmpty() ? responseError(ctx) : msg);
            }
        }
        JsonObject data = JsonRead.object(root, "data");
        double balance = JsonRead.primitiveNumber(data == null ? null : data.get("balance"), Double.NaN);
        if (!Double.isFinite(balance)) {
            throw new IllegalStateException(responseError(ctx));
        }
        return BalanceResult.balance(p.defaultCurrency, balance, 0, 0);
    }

    static BalanceResult parseModelScope(Provider p, Context ctx, JsonObject root) throws Exception {
        if (root.has("success") && root.get("success").isJsonPrimitive()
                && !root.get("success").getAsBoolean()) {
            throw new IllegalStateException(JsonRead.str(root, "message", ctx.getString(R.string.err_provider_response)));
        }
        JsonObject data = root.has("data") && root.get("data").isJsonObject()
                ? root.getAsJsonObject("data") : root;
        if (!data.has("available_balance") && !data.has("total_balance")) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        double available = JsonRead.num(data, "available_balance");
        double total = JsonRead.num(data, "total_balance");
        double frozen = JsonRead.num(data, "frozen_amount");
        return BalanceResult.credit(ctx.getString(R.string.credit_available),
                available, total, frozen);
    }

    static BalanceResult parseSiliconFlow(Provider p, Context ctx, JsonObject root) throws Exception {
        int code = (int) JsonRead.num(root, "code");
        if (code != 0 && code != 20000) {
            throw new IllegalStateException(JsonRead.str(root, "message", ctx.getString(R.string.err_provider_response)));
        }
        JsonObject data = JsonRead.object(root, "data");
        if (data == null) throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        double total = JsonRead.num(data, "totalBalance");
        double gift = JsonRead.num(data, "balance");
        double cash = JsonRead.num(data, "chargeBalance");
        if (total == 0 && gift == 0 && cash == 0 && !data.has("totalBalance")) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        // 国际站（api.siliconflow.com）的旧端点已返回 410，这里只按国内站配置解析。
        return BalanceResult.balance(p.defaultCurrency, total, gift, cash);
    }

    /** OpenRouter credits：total_credits - total_usage；管理 Key 才能读账户总额。 */
    static BalanceResult parseOpenRouter(Provider p, Context ctx, JsonObject root) throws Exception {
        JsonObject data = JsonRead.object(root, "data");
        if (data == null) throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        if (data.has("total_credits")) {
            double total = JsonRead.num(data, "total_credits");
            double used = JsonRead.num(data, "total_usage");
            // total_credits 是历史购买/充值总额，total_usage 是已用；没有赠金字段。
            return BalanceResult.balance("USD", total - used, 0, total);
        }
        // 普通 Key 的 /api/v1/key：limit / limit_remaining / usage；limit 可能为 null（无上限）
        double used = JsonRead.num(data, "usage");
        double remaining = JsonRead.num(data, "limit_remaining");
        double limit = data.has("limit") && !data.get("limit").isJsonNull()
                ? JsonRead.num(data, "limit") : remaining + used;
        // limit 是 Key 的额度上限，不是赠金；放到“充值/额度”栏，避免标签错位。
        return BalanceResult.balance("USD", remaining, 0, limit);
    }

    static BalanceResult parseStepFun(Provider p, Context ctx, JsonObject root) throws Exception {
        if (!root.has("balance") && !root.has("total_cash_balance")) {
            throw new IllegalStateException(JsonRead.str(root, "message", ctx.getString(R.string.err_provider_response)));
        }
        double total = JsonRead.num(root, "balance");
        double cashTotal = JsonRead.num(root, "total_cash_balance");
        double voucherTotal = JsonRead.num(root, "total_voucher_balance");
        // total_cash_balance / total_voucher_balance 是累计充值/累计赠送，不是当前余额，不能当赠金/充值卡片。
        BalanceResult r = BalanceResult.balance("CNY", total, 0, 0);
        return r.withFooter(ctx.getString(R.string.stepfun_history_fmt,
                String.format(Locale.US, "%.2f", cashTotal),
                String.format(Locale.US, "%.2f", voucherTotal)));
    }

    /** PPIO/Novita 的金额单位是 1/10000 元/美元。 */
    static BalanceResult parsePpio(Provider p, Context ctx, JsonObject root) throws Exception {
        return parseTenThousand(p, root, "CNY", ctx);
    }

    static BalanceResult parseNovita(Provider p, Context ctx, JsonObject root) throws Exception {
        return parseTenThousand(p, root, "USD", ctx);
    }

    /** 小米 MiMo：balance_infos[0] 的 total_available 含现金、赠金和可用授信。 */
    static BalanceResult parseMimo(Provider p, Context ctx, JsonObject root) throws Exception {
        JsonElement infosEl = root.get("balance_infos");
        if (infosEl == null || !infosEl.isJsonArray() || infosEl.getAsJsonArray().size() == 0) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        JsonObject info = infosEl.getAsJsonArray().get(0).getAsJsonObject();
        String currency = JsonRead.normalizeCurrency(JsonRead.str(info, "currency", "CNY"));
        if (currency.isEmpty()) currency = "CNY";
        double cash = JsonRead.num(info, "cash_balance");
        double gift = JsonRead.num(info, "gift_balance");
        double credit = JsonRead.num(info, "credit_available");
        double frozen = JsonRead.num(info, "frozen_balance");
        double total = info.has("total_available")
                ? JsonRead.num(info, "total_available") : cash + gift + credit;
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
    static BalanceResult parseZhiyun(Provider p, Context ctx, JsonObject root) throws Exception {
        // code 可能是数字 0，也可能是字符串 "0"/"000000"；直接 getAsInt 会抛 NumberFormatException。
        if (root.has("code") && root.get("code").isJsonPrimitive()) {
            String code = root.get("code").getAsString().trim();
            if (!code.isEmpty() && !"0".equals(code) && !"200".equals(code)) {
                throw new IllegalStateException(JsonRead.str(root, "message",
                        ctx.getString(R.string.err_provider_response)));
            }
        }
        JsonObject data = JsonRead.object(root, "data");
        if (data == null || !data.has("balance")) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        String currency = JsonRead.normalizeCurrency(JsonRead.str(data, "currency", "CNY"));
        if (currency.isEmpty()) currency = "CNY";
        double balance = JsonRead.num(data, "balance");
        double frozen = JsonRead.num(data, "frozenBalance");
        BalanceResult result = BalanceResult.balance(currency, balance, 0, balance);
        if (frozen > 0) {
            return result.withFooter(ctx.getString(R.string.zhiyun_frozen_fmt,
                    String.format(Locale.US, "%.2f", frozen)));
        }
        return result;
    }

    /** 无量AI：balance 是人民币可用总额，包含充值与赠金。 */
    static BalanceResult parseWuliang(Provider p, Context ctx, JsonObject root) throws Exception {
        if (!root.has("balance") || root.get("balance").isJsonNull()) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        String currency = JsonRead.normalizeCurrency(JsonRead.str(root, "currency", "CNY"));
        if (currency.isEmpty()) currency = "CNY";
        double balance = JsonRead.num(root, "balance");
        return BalanceResult.balance(currency, balance, 0, balance);
    }

    /**
     * AiHubMix：官方账户接口 GET /api/user/self，需控制台生成的系统访问令牌（Manage Key），
     * 原样放 Authorization（不加 Bearer）。data.quota 是账户余额，单位 1/500000 美元。
     */
    static BalanceResult parseAiHubMix(Provider p, Context ctx, JsonObject root) throws Exception {
        if (root.has("success") && root.get("success").isJsonPrimitive()
                && root.get("success").getAsJsonPrimitive().isBoolean()
                && !root.get("success").getAsBoolean()) {
            throw new IllegalStateException(JsonRead.str(root, "message",
                    ctx.getString(R.string.err_provider_response)));
        }
        JsonObject data = JsonRead.object(root, "data");
        if (data == null || !data.has("quota") || data.get("quota").isJsonNull()) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        double balance = JsonRead.num(data, "quota") / 500000.0;
        return BalanceResult.balance(p.defaultCurrency, balance, 0, balance);
    }

    /** Vercel AI Gateway：balance 是团队剩余美元，total_used 是累计消耗，两个都是十进制字符串。 */
    static BalanceResult parseVercel(Provider p, Context ctx, JsonObject root) throws Exception {
        if (!root.has("balance") || root.get("balance").isJsonNull()) {
            throw new IllegalStateException(JsonRead.str(root, "error",
                    ctx.getString(R.string.err_provider_response)));
        }
        double balance = JsonRead.num(root, "balance");
        double used = JsonRead.num(root, "total_used");
        return BalanceResult.balance(p.defaultCurrency, balance, 0, 0)
                .withFooter(ctx.getString(R.string.vercel_used_fmt, MoneyFmt.format(used)));
    }

    /**
     * Ollama Cloud：included 是本期套餐额度，purchased 是额外买的积分，两笔都能花。
     * 套餐额度与充值不是同一笔钱，所以总额相加、两块分开列，标签也跟着换，不套「赠金/充值」。
     */
    static BalanceResult parseOllama(Provider p, Context ctx, JsonObject root) throws Exception {
        JsonObject included = JsonRead.object(root, "included");
        JsonObject purchased = JsonRead.object(root, "purchased");
        if (included == null && purchased == null) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        boolean hasPlan = included != null
                && (included.has("balance_usd") || included.has("allowance_usd"));
        double planLeft = hasPlan ? JsonRead.dbl(included, "balance_usd", 0) : 0;
        double allowance = hasPlan ? JsonRead.dbl(included, "allowance_usd", 0) : 0;
        double credits = purchased == null ? 0 : JsonRead.dbl(purchased, "balance_usd", 0);
        if (!hasPlan && credits <= 0) {
            // 早期套餐只上报会话/每周的剩余百分比，没有美元余额可算。
            throw new IllegalStateException(ctx.getString(R.string.ollama_window_only));
        }
        BalanceResult result = BalanceResult.balance(p.defaultCurrency,
                Math.max(0, planLeft) + Math.max(0, credits),
                Math.max(0, planLeft), Math.max(0, credits))
                .withLabels(ctx.getString(R.string.ollama_plan_left),
                        ctx.getString(R.string.ollama_credits));
        StringBuilder footer = new StringBuilder();
        if (hasPlan && allowance > 0) {
            footer.append(ctx.getString(R.string.ollama_allowance_fmt,
                    MoneyFmt.format(allowance)));
            JsonObject period = JsonRead.object(included, "period");
            String until = period == null ? "" : QuotaFormat.resetText(JsonRead.rawText(period, "until"));
            if (!until.isEmpty()) {
                footer.append(" · ").append(ctx.getString(R.string.ollama_reset_fmt, until));
            }
        }
        String legacy = ollamaLegacyText(p, ctx, included);
        if (!legacy.isEmpty()) {
            if (footer.length() > 0) footer.append(" · ");
            footer.append(legacy);
        }
        return footer.length() == 0 ? result : result.withFooter(footer.toString());
    }

    /** 早期套餐的会话/每周剩余百分比，只作为附加说明，不画进度条。 */
    static String ollamaLegacyText(Provider p, Context ctx, JsonObject included) {
        if (included == null) return "";
        JsonObject session = JsonRead.object(included, "session");
        JsonObject weekly = JsonRead.object(included, "weekly");
        StringBuilder sb = new StringBuilder();
        if (session != null && session.has("remaining_percent")) {
            sb.append(Math.round(Math.max(0, Math.min(100, JsonRead.num(session, "remaining_percent")))))
                    .append("%");
        }
        if (weekly != null && weekly.has("remaining_percent")) {
            if (sb.length() > 0) sb.append(" / ");
            sb.append(Math.round(Math.max(0, Math.min(100, JsonRead.num(weekly, "remaining_percent")))))
                    .append("%");
        }
        return sb.length() == 0 ? ""
                : sb.append(" ").append(ctx.getString(R.string.ollama_session_weekly)).toString();
    }

    static BalanceResult parseTenThousand(Provider p, JsonObject root, String currency, Context ctx) throws Exception {
        if (!root.has("availableBalance") && !root.has("cashBalance")) {
            throw new IllegalStateException(JsonRead.str(root, "message", ctx.getString(R.string.err_provider_response)));
        }
        double available = JsonRead.num(root, "availableBalance") / 10000.0;
        double cash = JsonRead.num(root, "cashBalance") / 10000.0;
        double credit = JsonRead.num(root, "creditLimit") / 10000.0;
        double pending = JsonRead.num(root, "pendingCharges") / 10000.0;
        double outstanding = JsonRead.num(root, "outstandingInvoices") / 10000.0;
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

    static BalanceResult parseDeepSeek(Provider p, Context ctx, JsonObject root) throws Exception {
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
            double abs = Math.abs(JsonRead.num(candidate, "total_balance"));
            if (abs > bestAbs) {
                bestAbs = abs;
                best = candidate;
            }
        }
        if (best == null) best = infosEl.getAsJsonArray().get(0).getAsJsonObject();
        String currency = JsonRead.normalizeCurrency(JsonRead.str(best, "currency", p.defaultCurrency));
        double total = JsonRead.num(best, "total_balance");
        double granted = JsonRead.num(best, "granted_balance");
        double topped = JsonRead.num(best, "topped_up_balance");
        // 欠费时接口有时把 total 抹成 0，真实差额留在 topped / granted 上
        if (total == 0.0 && !MoneyFmt.isNegativeZero(total)) {
            double alt = granted + topped;
            if (alt < 0 || MoneyFmt.isNegativeZero(alt)) total = alt;
        }
        return BalanceResult.balance(currency, total, granted, topped);
    }

    static BalanceResult parseKimi(Provider p, Context ctx, JsonObject root) throws Exception {
        JsonElement dataEl = root.get("data");
        if (dataEl == null || !dataEl.isJsonObject()) {
            throw new IllegalStateException(ctx.getString(R.string.g_014));
        }
        JsonObject data = dataEl.getAsJsonObject();
        double available = JsonRead.dbl(data, "available_balance", 0);
        double voucher = JsonRead.dbl(data, "voucher_balance", 0);
        double cash = JsonRead.dbl(data, "cash_balance", 0);
        // 国际站（api.moonshot.ai）按美元计价，币种跟着区域开关走。
        String currency = p.id == PROVIDER_KIMI && AppPrefs.getKimiRegion(ctx) == 1
                ? "USD" : p.defaultCurrency;
        return BalanceResult.balance(currency, available, voucher, cash);
    }

    static BalanceResult parseGlm(Provider p, Context ctx, JsonObject root) throws Exception {
        // 平台把拒绝写在 HTTP 200 里：success=false + msg，必须先看信封再取 data。
        if (root.has("success") && root.get("success").isJsonPrimitive()
                && root.get("success").getAsJsonPrimitive().isBoolean()
                && !root.get("success").getAsBoolean()) {
            throw new IllegalStateException(JsonRead.str(root, "msg",
                    ctx.getString(R.string.err_provider_response)));
        }
        JsonElement dataEl = root.get("data");
        if (dataEl == null || !dataEl.isJsonObject()) {
            throw new IllegalStateException(ctx.getString(R.string.g_014));
        }
        JsonObject data = dataEl.getAsJsonObject();
        double available = JsonRead.dbl(data, "availableBalance", JsonRead.dbl(data, "balance", 0));
        double grant = JsonRead.dbl(data, "giveAmount", 0);
        double recharge = JsonRead.dbl(data, "rechargeAmount", 0);
        // 直接用 available - grant 推导充值额；rechargeAmount 字段在赠金混算时会把赠金算进充值，只有接口没给 available 时才退回使用它。
        double topped = available > 0 ? Math.max(0, available - grant) : Math.max(0, recharge);
        return BalanceResult.balance(p.defaultCurrency, available, grant, topped);
    }

    /** Anthropic Cost Report 的 amount 单位是美分。 */
    static BalanceResult parseAnthropicCost(Provider p, Context ctx, JsonObject root) throws Exception {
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
                    bucketCents += JsonRead.primitiveNumber(amount, 0);
                }
                daily.add(bucketCents / 100.0);
                cents += bucketCents;
            }
        } else {
            cents = JsonRead.sumAmounts(root);
        }
        BalanceResult result = BalanceResult.balance("USD", cents / 100.0, 0, 0);
        result.dailyCosts = toArray(daily);
        return result;
    }

    /** OpenAI Organization Costs：amount.value 单位是美元。 */
    static BalanceResult parseOpenAiCost(Provider p, Context ctx, JsonObject root) throws Exception {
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
                        bucketUsd += JsonRead.primitiveNumber(amount.getAsJsonObject().get("value"), 0);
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
    static BalanceResult parseVolcengine(Provider p, Context ctx, JsonObject root) throws Exception {
        JsonObject meta = root.getAsJsonObject("ResponseMetadata");
        if (meta != null && meta.has("Error")) {
            JsonElement err = meta.get("Error");
            if (err != null && err.isJsonObject()) {
                throw new IllegalStateException(JsonRead.str(err.getAsJsonObject(), "Message",
                        ctx.getString(R.string.err_provider_response)));
            }
        }
        JsonObject result = root.getAsJsonObject("Result");
        if (result == null) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        double available = JsonRead.num(result, "AvailableBalance");
        double cash = JsonRead.num(result, "CashBalance");
        double credit = JsonRead.num(result, "CreditLimit");
        double arrears = JsonRead.num(result, "ArrearsBalance");
        double freeze = JsonRead.num(result, "FreezeAmount");
        String currency = JsonRead.normalizeCurrency(JsonRead.str(result, "Currency", "CNY"));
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
    static BalanceResult parseKimiCode(Provider p, Context ctx, JsonObject root) throws Exception {
        if (root.has("error")) {
            JsonElement error = root.get("error");
            String msg = error != null && error.isJsonObject()
                    ? JsonRead.str(error.getAsJsonObject(), "message", ctx.getString(R.string.err_provider_response))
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
                JsonObject detail = JsonRead.object(item, "detail");
                if (detail == null) continue;
                JsonObject window = JsonRead.object(item, "window");
                long duration = (long) JsonRead.num(window, "duration");
                String unit = JsonRead.str(window, "timeUnit", "").toUpperCase(Locale.US);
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
                    five = JsonRead.object(first.getAsJsonObject(), "detail");
                }
            }
        }
        JsonObject weekly = JsonRead.object(root, "usage");
        String monthlyPct = monthlyQuotaPercent(root);
        if (five == null && weekly == null && monthlyPct.isEmpty()) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        String main = QuotaFormat.quotaText(five, true);
        String subLabel = ctx.getString(R.string.quota_weekly_left);
        String sub = QuotaFormat.quotaText(weekly, true);
        int mainPct = QuotaFormat.quotaPercent(five, true);
        String reset = QuotaFormat.resetCountdown(ctx, five != null ? JsonRead.rawText(five, "resetTime") : "");
        String weeklyReset = QuotaFormat.resetCountdown(ctx, weekly != null ? JsonRead.rawText(weekly, "resetTime") : "");
        String membership = "";
        JsonObject user = JsonRead.object(root, "user");
        JsonObject membershipObj = user == null ? null : JsonRead.object(user, "membership");
        if (membershipObj != null) membership = JsonRead.str(membershipObj, "level", "");
        String footer = QuotaFormat.joinFooter(ctx, reset, weeklyReset, membership);
        // 个人套餐已取消每周额度，新版接口只在 usages.limit_month_total 里报月度共享池；
        // 没有 weekly 时把第二行让给月度额度，避免显示一条空的「每周剩余」。
        if (weekly == null && !monthlyPct.isEmpty()) {
            subLabel = ctx.getString(R.string.quota_30d_left);
            sub = monthlyPct;
        } else if (!monthlyPct.isEmpty()) {
            String monthly = ctx.getString(R.string.quota_30d_left) + " " + monthlyPct;
            footer = footer.isEmpty() ? monthly : footer + " · " + monthly;
        }
        return BalanceResult.quota(ctx.getString(R.string.quota_5h_left), main, mainPct,
                subLabel, sub, footer);
    }

    /**
     * 月额度：新计划在 usages.limit_month_total 里按 used_ratio 上报，
     * 老计划没有这个字段，读不到就当没有，不影响 5 小时和周两条。
     */
    static String monthlyQuotaPercent(JsonObject root) {
        JsonObject usages = JsonRead.object(root, "usages");
        JsonObject window = null;
        for (JsonObject src : new JsonObject[]{usages, root}) {
            if (src == null) continue;
            for (String key : new String[]{"limit_month_total", "monthTotal",
                    "limit_month_code", "monthCode"}) {
                JsonObject w = JsonRead.object(src, key);
                if (w != null) {
                    window = w;
                    break;
                }
            }
            if (window != null) break;
        }
        if (window == null) return "";
        double ratio = JsonRead.dbl(window, "used_ratio", JsonRead.dbl(window, "usedRatio", -1));
        if (ratio < 0 || ratio > 1) return "";
        int left = (int) Math.round((1 - ratio) * 100);
        return left + "%";
    }

    /** GLM Coding：data.limits[] 的 type 可能是 TOKENS_LIMIT，也可能已经变成 CREDIT_LIMIT；unit=3 表示 5 小时，unit=6 表示每周。 */
    static BalanceResult parseGlmCode(Provider p, Context ctx, JsonObject root) throws Exception {
        if (root.has("success") && root.get("success").isJsonPrimitive()
                && !root.get("success").getAsBoolean()) {
            throw new IllegalStateException(JsonRead.str(root, "msg", ctx.getString(R.string.err_provider_response)));
        }
        JsonObject data = JsonRead.object(root, "data");
        if (data == null) throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        JsonArray limits = data.has("limits") && data.get("limits").isJsonArray()
                ? data.getAsJsonArray("limits") : new JsonArray();
        JsonObject five = null;
        JsonObject weekly = null;
        for (JsonElement el : limits) {
            if (el == null || !el.isJsonObject()) continue;
            JsonObject item = el.getAsJsonObject();
            String type = JsonRead.str(item, "type", "").toLowerCase(Locale.US);
            if (!type.equals("tokens_limit") && !type.equals("credit_limit")) continue;
            int unit = (int) JsonRead.num(item, "unit");
            if (unit == 3 && five == null) five = item;
            else if (unit == 6 && weekly == null) weekly = item;
        }
        if (five == null && weekly == null) {
            for (JsonElement el : limits) {
                if (el == null || !el.isJsonObject()) continue;
                JsonObject item = el.getAsJsonObject();
                String type = JsonRead.str(item, "type", "").toLowerCase(Locale.US);
                if (!type.contains("limit")) continue;
                if (five == null) five = item;
                else if (weekly == null) weekly = item;
            }
        }
        if (five == null && weekly == null) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        String main = QuotaFormat.quotaTextGlm(five);
        String sub = QuotaFormat.quotaTextGlm(weekly);
        int mainPct = QuotaFormat.quotaPercentGlm(five);
        String reset = QuotaFormat.resetText(five != null ? JsonRead.rawText(five, "nextResetTime") : "");
        String weeklyReset = QuotaFormat.resetText(weekly != null ? JsonRead.rawText(weekly, "nextResetTime") : "");
        return BalanceResult.quota(ctx.getString(R.string.quota_5h_left), main, mainPct,
                ctx.getString(R.string.quota_weekly_left), sub,
                QuotaFormat.joinFooter(ctx, reset, weeklyReset, ""));
    }

    /** Codex：rate_limit.primary_window / secondary_window。 */
    static BalanceResult parseCodex(Provider p, Context ctx, JsonObject root) throws Exception {
        JsonObject rate = JsonRead.object(root, "rate_limit");
        if (rate == null) throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        JsonObject primary = JsonRead.object(rate, "primary_window");
        JsonObject secondary = JsonRead.object(rate, "secondary_window");
        if (primary == null && secondary == null) {
            throw new IllegalStateException(ctx.getString(R.string.err_provider_response));
        }
        String mainLabel = QuotaFormat.codexWindowLabel(ctx, primary);
        String subLabel = QuotaFormat.codexWindowLabel(ctx, secondary);
        String main = QuotaFormat.quotaTextCodex(primary);
        String sub = QuotaFormat.quotaTextCodex(secondary);
        int mainPct = QuotaFormat.quotaPercentCodex(primary);
        String reset = QuotaFormat.resetText(primary != null ? JsonRead.rawText(primary, "reset_at") : "");
        String weeklyReset = QuotaFormat.resetText(secondary != null ? JsonRead.rawText(secondary, "reset_at") : "");
        return BalanceResult.quota(mainLabel, main, mainPct, subLabel, sub,
                QuotaFormat.joinFooter(ctx, reset, weeklyReset, ""));
    }
}
