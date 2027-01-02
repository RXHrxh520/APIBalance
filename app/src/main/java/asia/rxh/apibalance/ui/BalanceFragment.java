package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.BalanceHistoryStore;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.RemoteConfig;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.service.BalanceWidgetProvider;
import asia.rxh.apibalance.util.AppIconManager;
import asia.rxh.apibalance.util.MoneyFmt;
import asia.rxh.apibalance.util.Notifier;
import asia.rxh.apibalance.util.PeakOffpeak;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class BalanceFragment extends Fragment {

    private static final String ARG_API_KEY = "api_key";
    private static final String ARG_PROVIDER = "provider_id";
    private static final int REQ_PROVIDER_CENTER = 3100;

    private String apiKey;
    private int providerId = ProviderConfig.PROVIDER_DEEPSEEK;

    private TextView tvProviderTitle;
    private TextView tvCurrencySymbol, tvTotalBalance, tvCurrency;
    private TextView tvGrantedBalance, tvToppedUpBalance, tvRefreshLabel;
    private TextView tvTotalLabel, tvGrantedLabel, tvToppedLabel, tvAppNotice;
    private TextView tvBalanceError;
    private ImageView ivBalanceLogo;
    private LinearLayout layoutLoading;
    private LinearLayout cardTotal, cardGranted, cardTopped, cardDetails, btnRefresh;
    private android.widget.ProgressBar quotaProgress;
    private View cardPeak;
    private TextView tvPeakName, tvPeakQuip, tvPeakBadge;
    private View blockCost;
    private CostBarsView costBars;
    private TextView tvCostSummary;
    private android.widget.ScrollView balanceScroll;
    private View.OnLayoutChangeListener revealListener;
    private boolean isFirstLoad = true;
    private String lastCurrency = "";
    private double lastTotal = 0, lastGranted = 0, lastTopped = 0;

    public static BalanceFragment newInstance(String apiKey, int providerId) {
        BalanceFragment frag = new BalanceFragment();
        Bundle args = new Bundle();
        args.putString(ARG_API_KEY, apiKey);
        args.putInt(ARG_PROVIDER, providerId);
        frag.setArguments(args);
        return frag;
    }

    /** 统一入口：设置主余额后按卡片可用宽度收缩字号，避免 7 位以上大额数字撑出卡片。 */
    private void setBalanceText(CharSequence text) {
        if (tvTotalBalance == null) return;
        tvTotalBalance.setText(text);
        TextFit.fitBalance(tvTotalBalance);
        ensureTotalCardVisible();
    }

    /**
     * 矮屏/小屏首屏里总额卡片可能有一部分落在滚动视口下方，被固定底部区域裁掉。
     * 只在卡片底边确实超出视口时向下滚到刚好完整露出，不打扰已经滚动查看其他内容的用户。
     */
    private void ensureTotalCardVisible() {
        if (balanceScroll == null || cardTotal == null) return;
        if (balanceScroll.getHeight() > 0 && cardTotal.getHeight() > 0) {
            balanceScroll.post(this::scrollTotalCardIntoView);
            return;
        }
        // setBalanceText 可能在首次 layout 之前就调用，此时 ScrollView 高度还是 0；
        // 等真正完成一次布局再计算滚动位置，否则会直接 return 导致矮屏仍然裁切。
        if (revealListener != null) return;
        revealListener = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (balanceScroll == null || balanceScroll.getHeight() <= 0) return;
                balanceScroll.removeOnLayoutChangeListener(this);
                revealListener = null;
                balanceScroll.post(BalanceFragment.this::scrollTotalCardIntoView);
            }
        };
        balanceScroll.addOnLayoutChangeListener(revealListener);
    }

    private void scrollTotalCardIntoView() {
        if (balanceScroll == null || cardTotal == null || getView() == null) return;
        if (cardTotal.getVisibility() != View.VISIBLE) return;
        View child = balanceScroll.getChildAt(0);
        int viewport = balanceScroll.getHeight();
        if (child == null || viewport <= 0) return;
        int margin = Math.round(12 * getResources().getDisplayMetrics().density);
        int target = cardTotal.getBottom() + margin - viewport;
        int max = Math.max(0, child.getHeight() - viewport);
        target = Math.max(0, Math.min(target, max));
        if (target > balanceScroll.getScrollY()) {
            balanceScroll.smoothScrollTo(0, target);
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            apiKey = getArguments().getString(ARG_API_KEY);
            providerId = getArguments().getInt(ARG_PROVIDER, ProviderConfig.PROVIDER_DEEPSEEK);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_balance, container, false);

        tvProviderTitle = view.findViewById(R.id.tv_provider_title);
        tvCurrencySymbol = view.findViewById(R.id.tv_currency_symbol);
        tvTotalBalance = view.findViewById(R.id.tv_total_balance);
        tvCurrency = view.findViewById(R.id.tv_currency);
        quotaProgress = view.findViewById(R.id.quota_progress);
        if (quotaProgress != null) {
            ThemeSpec ts = ThemeUtils.spec(getActivity());
            quotaProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(ts.onAccent));
            quotaProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    ThemeSpec.withAlpha(ts.onAccent, 0x33)));
        }
        tvGrantedBalance = view.findViewById(R.id.tv_granted_balance);
        tvToppedUpBalance = view.findViewById(R.id.tv_topped_up_balance);
        tvTotalLabel = view.findViewById(R.id.tv_total_label);
        tvGrantedLabel = view.findViewById(R.id.tv_granted_label);
        tvToppedLabel = view.findViewById(R.id.tv_topped_label);
        tvAppNotice = view.findViewById(R.id.tv_app_notice);
        tvBalanceError = view.findViewById(R.id.tv_balance_error);
        layoutLoading = view.findViewById(R.id.layout_loading);
        cardTotal = view.findViewById(R.id.card_total);
        balanceScroll = view.findViewById(R.id.balance_scroll);
        blockCost = view.findViewById(R.id.block_cost);
        costBars = view.findViewById(R.id.cost_bars);
        tvCostSummary = view.findViewById(R.id.tv_cost_summary);
        cardGranted = view.findViewById(R.id.card_granted);
        cardTopped = view.findViewById(R.id.card_topped);
        cardDetails = view.findViewById(R.id.card_details);
        btnRefresh = view.findViewById(R.id.btn_refresh);
        tvRefreshLabel = view.findViewById(R.id.tv_refresh_label);
        ivBalanceLogo = view.findViewById(R.id.iv_balance_logo);
        // 应用自定义应用图标（主界面图标），无自定义则保留默认
        AppIconManager.applyIconTo(ivBalanceLogo, getActivity());
        cardPeak = view.findViewById(R.id.card_peak);
        tvPeakName = view.findViewById(R.id.tv_peak_name);
        tvPeakQuip = view.findViewById(R.id.tv_peak_quip);
        tvPeakBadge = view.findViewById(R.id.tv_peak_badge);

        // 标题和金额区按服务商类型显示，避免把套餐、成本说成余额。
        ProviderConfig.Provider startProvider = ProviderConfig.get(getActivity(), providerId);
        tvProviderTitle.setText(startProvider.name + " · " + startProvider.modeLabel);
        tvProviderTitle.setTextColor(ThemePrefs.getColor(getActivity()));
        if (tvTotalLabel != null) {
            tvTotalLabel.setText(startProvider.isQuotaMode() ? getString(R.string.quota_left_label)
                    : startProvider.isCostMode() ? getString(R.string.cost_total_label)
                    : getString(R.string.str_012));
        }
        if (startProvider.isCostMode() || startProvider.isQuotaMode()) {
            if (cardDetails != null) cardDetails.setVisibility(View.GONE);
            if (cardPeak != null) cardPeak.setVisibility(View.GONE);
        }
        applyBreakdownVisibility(startProvider);
        bindRemoteNotice();

        // 峰谷卡片：仅 DeepSeek 展示（其它服务商无此定价规则）
        boolean showPeak = PeakOffpeak.isApplicable(providerId);
        if (cardPeak != null) {
            cardPeak.setVisibility(showPeak ? View.VISIBLE : View.GONE);
        }
        if (showPeak && tvPeakName != null) {
            updatePeakCardText();
            // 长按卡片文案即可自定义，长按对话框留空则恢复默认 首次进页面提示一次：这句话可以长按自定义
            if (!AppPrefs.isQuipHintShown(getActivity())) {
                AppPrefs.setQuipHintShown(getActivity(), true);
                tvPeakQuip.postDelayed(() -> {
                    if (getActivity() == null) return;
                    android.widget.Toast.makeText(getActivity(), getString(R.string.quip_hint),
                            android.widget.Toast.LENGTH_LONG).show();
                }, 1200L);
            }
            tvPeakQuip.setOnLongClickListener(v -> {
                final String cur = AppPrefs.getCustomQuip(getActivity());
                UiDialog.showInputWithDesc(getActivity(), getString(R.string.quip_edit_title),
                        getString(R.string.quip_edit_hint), getString(R.string.quip_edit_field),
                        cur == null ? "" : cur, q -> {
                            AppPrefs.setCustomQuip(getActivity(), q == null ? "" : q.trim());
                            tvPeakQuip.setText(PeakOffpeak.displayQuip(getActivity()));
                        });
                return true;
            });
        }
        tvProviderTitle.setClickable(true);
        tvProviderTitle.setFocusable(true);
        tvProviderTitle.setOnClickListener(v -> openProviderCenter());
        View providerSwitch = view.findViewById(R.id.btn_provider_switch);
        if (providerSwitch != null) providerSwitch.setOnClickListener(v -> openProviderCenter());

        btnRefresh.setOnClickListener(v -> {
            if (tvRefreshLabel.getText().toString().equals(getString(R.string.j_106))) {
                tvRefreshLabel.setText(getString(R.string.j_107));
                btnRefresh.setAlpha(0.6f);
                fetchBalanceData();
            }
        });

        // 硬件键盘 Ctrl+R / F5 走同一个刷新按钮的点击流程，避免复制状态判断。
        // 实际入口见 MainActivity.dispatchKeyEvent。


        // 分享余额（品牌格式卡片图）
        ImageView btnShare = view.findViewById(R.id.btn_share);
        if (btnShare != null) {
            btnShare.setOnClickListener(v -> {
                MainActivity activity = (MainActivity) getActivity();
                if (activity != null) {
                    activity.showShareFragment();
                }
            });
        }

        // 峰谷趣味卡片：点击查看说明
        View peakCard = view.findViewById(R.id.card_peak);
        if (peakCard != null) {
            peakCard.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act == null) return;
                boolean peak = PeakOffpeak.isPeak();
                UiDialog.showConfirm(act, peak ? getString(R.string.j_108) : getString(R.string.j_109),
                        peak
                                ? getString(R.string.j_110)
                                : getString(R.string.j_111),
                        getString(R.string.j_112), null, null, null);
            });
        }
        // 总额/赠金/充值卡片：点击查看含义
        View totalCard = view.findViewById(R.id.card_total);
        if (totalCard != null) {
            totalCard.setOnClickListener(v -> android.widget.Toast.makeText(getActivity(),
                    getString(R.string.j_113), android.widget.Toast.LENGTH_SHORT).show());
        }
        View grantedCard = view.findViewById(R.id.card_granted);
        if (grantedCard != null) {
            grantedCard.setOnClickListener(v -> android.widget.Toast.makeText(getActivity(),
                    getString(R.string.j_114), android.widget.Toast.LENGTH_SHORT).show());
        }
        View toppedCard = view.findViewById(R.id.card_topped);
        if (toppedCard != null) {
            toppedCard.setOnClickListener(v -> android.widget.Toast.makeText(getActivity(),
                    getString(R.string.j_115), android.widget.Toast.LENGTH_SHORT).show());
        }

        showLoading();
        fetchBalanceData();

        ThemeUtils.apply(view);
        ensureTotalCardVisible();
        return view;
    }

    /** 查余额中心：只负责选服务商，选完仍走原来的 switchProviderQuick。 */
    private void openProviderCenter() {
        if (getActivity() == null) return;
        android.content.Intent intent = new android.content.Intent(getActivity(), ProviderCenterActivity.class);
        intent.putExtra(ProviderCenterActivity.EXTRA_CURRENT, providerId);
        startActivityForResult(intent, REQ_PROVIDER_CENTER);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PROVIDER_CENTER || resultCode != android.app.Activity.RESULT_OK || data == null) {
            return;
        }
        int pid = data.getIntExtra(ProviderCenterActivity.EXTRA_PICK, providerId);
        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) activity.switchProviderQuick(pid);
    }

    /** 硬件键盘 Ctrl+R / F5：与点击刷新按钮完全相同的流程（按钮内部自带防重复判断）。 */
    public boolean refreshFromShortcut() {
        if (btnRefresh == null) return false;
        btnRefresh.performClick();
        return true;
    }

    private void fetchBalanceData() {
        MainActivity activity = (MainActivity) getActivity();
        if (activity == null) return;

        activity.fetchBalance(apiKey, providerId, new BalanceFetchListener() {
            @Override
            public void onSuccess(int pid, ProviderConfig.BalanceResult result) {
                if (getActivity() == null) return;
                // 套餐配额、魔粒没有金额，不写余额历史，避免趋势图被 0 污染。
                if (!result.isQuota() && !result.isCredit()) {
                    BalanceHistoryStore.add(getActivity().getApplicationContext(), pid, result);
                    BalanceWidgetProvider.updateAll(getActivity().getApplicationContext());
                }
                MainActivity act = (MainActivity) getActivity();
                if (act != null && AppPrefs.isStickyNotify(act)) act.showStickyNotify();
                // 余额提醒
                if (!result.isQuota() && !result.isCredit() && AppPrefs.isAlertEnabled(getActivity())) {
                    // 阈值统一按 CNY 保存；先换算到该服务商的币种再比较，避免 USD 账户被 CNY 阈值误判
                    double threshold = result.totalBalance;
                    double thresholdCny = AppPrefs.getAlertThreshold(getActivity());
                    double thresholdLocal = "USD".equals(result.currency)
                            ? thresholdCny / AppPrefs.getUsdCnyRate(getActivity()) : thresholdCny;
                    threshold = thresholdLocal;
                    if (result.totalBalance < thresholdLocal) {
                        Notifier.notifyBalance(getActivity(), getString(R.string.j_116),
                                ProviderConfig.get(getActivity(), pid).name + getString(R.string.j_117)
                                        + PrivacyPrefs.maskBalance(getActivity(), MoneyFmt.format(result.totalBalance) + " " + result.currency)
                                        + getString(R.string.j_118) + PrivacyPrefs.maskBalance(getActivity(), MoneyFmt.format(thresholdLocal) + " " + result.currency));
                    }
                }
                if (isFirstLoad) {
                    updateUIFirst(result);
                    isFirstLoad = false;
                } else {
                    updateUIQuiet(result);
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (getActivity() == null) return;
                if (isFirstLoad) {
                    showError(errorMessage);
                } else {
                    // 后续刷新失败：Toast 提示，保留旧数据与界面（B3）
                    hideLoading();
                    android.widget.Toast.makeText(getActivity(), errorMessage, android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    /** 首次加载：根据余额、成本或套餐切换整块内容。 */
    private void updateUIFirst(ProviderConfig.BalanceResult result) {
        hideLoading();
        if (result.isCredit()) {
            showCredit(result);
            animateLogo();
            MainActivity activity = (MainActivity) getActivity();
            if (activity != null) activity.animateCardEntrance(cardTotal, 100);
            return;
        }
        if (result.isQuota()) {
            showQuota(result);
            animateLogo();
            MainActivity activity = (MainActivity) getActivity();
            if (activity != null) activity.animateCardEntrance(cardTotal, 100);
            return;
        }
        ProviderConfig.Provider provider = ProviderConfig.get(getActivity(), providerId);
        boolean oneApi = isOneApiCustom();
        tvCurrencySymbol.setVisibility(View.VISIBLE);
        if (quotaProgress != null) quotaProgress.setVisibility(View.GONE);
        tvTotalLabel.setText(oneApi ? getString(R.string.custom_remaining)
                : provider.isCostMode() ? getString(R.string.cost_total_label) : getString(R.string.str_012));
        tvGrantedLabel.setText(oneApi ? getString(R.string.custom_total)
                : provider.isCostMode() ? getString(R.string.cost_note_label) : getString(R.string.str_018));
        tvToppedLabel.setText(oneApi ? getString(R.string.custom_used)
                : provider.isCostMode() ? getString(R.string.cost_note_label) : getString(R.string.str_019));
        if (cardDetails != null) cardDetails.setVisibility(provider.isCostMode() ? View.GONE : View.VISIBLE);
        if (cardPeak != null && provider.isCostMode()) cardPeak.setVisibility(View.GONE);
        applyBreakdownVisibility(provider, result);
        applyCostBlock(provider, result);

        double[] conv = BalanceFormatting.convertBalance(getActivity(), result);
        lastCurrency = BalanceFormatting.currencyLabel(getActivity(), result.currency);
        lastTotal = conv[0];
        lastGranted = conv[1];
        lastTopped = conv[2];

        tvCurrency.setText(BalanceFormatting.appendFooter(provider.isCostMode()
                ? BalanceFormatting.costWindowLabel(getActivity(), provider) + " · " + lastCurrency
                : BalanceFormatting.currencyLabel(getActivity(), result.currency), result.footer));
        String symbol = lastCurrency.contains("CNY") ? "¥" : "$";
        tvCurrencySymbol.setText(symbol);

        animateLogo();

        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            activity.animateCardEntrance(cardTotal, 100);
            if (!provider.isCostMode()) {
                activity.animateCardEntrance(cardGranted, 250);
                activity.animateCardEntrance(cardTopped, 350);
            }
            if (PrivacyPrefs.isHideBalance(getActivity())) {
                setBalanceText("****");
            } else if (lastTotal < 0) {
                setBalanceText(BalanceFormatting.formatBalance(getContext(), lastTotal));
            } else {
                activity.animateNumberCount(tvTotalBalance, 0, lastTotal, "", "");
            }
            TextFit.fitBalance(tvTotalBalance);
        }
        tvGrantedBalance.setText(BalanceFormatting.formatBalance(getContext(), lastGranted));
        tvToppedUpBalance.setText(BalanceFormatting.formatBalance(getContext(), lastTopped));
    }

    /** OpenAI / Anthropic 的成本接口没有“赠送/充值”两栏，隐藏两张空卡，避免两个 0.00 占位。 */
    /**
     * 成本口径：Anthropic 按自然月统计，OpenAI 是滚动 30 天窗口，
     * 副标题必须跟着接口的真实区间走，不能一律写“本月至今”。
     */
    private void applyBreakdownVisibility(ProviderConfig.Provider provider) {
        applyBreakdownVisibility(provider, null);
    }

    private void applyBreakdownVisibility(ProviderConfig.Provider provider,
            ProviderConfig.BalanceResult result) {
        // 阶跃星辰的 total_cash_balance / total_voucher_balance 是累计值，不是当前余额；
        // 当前版本没有“累计”卡片位，隐藏两张 0.00 卡，累计值放在 footer。
        boolean show = provider != null && !provider.isCostMode()
                && provider.id != ProviderConfig.PROVIDER_STEPFUN;
        // 只报一个数字的服务商（AiHubMix、Vercel AI Gateway 这类）没有赠金/充值之分，
        // 摆两张 0.00 会让人以为余额被拆错，直接收起，只留总额。
        if (show && result != null && !result.isQuota() && !result.isCredit()
                && result.grantedBalance == 0 && result.toppedUpBalance == 0) {
            show = false;
        }
        if (cardGranted != null) cardGranted.setVisibility(show ? View.VISIBLE : View.GONE);
        if (cardTopped != null) cardTopped.setVisibility(show ? View.VISIBLE : View.GONE);
        // 成本区块默认收起，等真正的分桶数据到位再展开
        if (blockCost != null) blockCost.setVisibility(View.GONE);
    }

    /**
     * 成本型服务商没有“剩余余额”这个概念，接口按天分桶返回的消耗才是它真正的形态。
     * 有分桶就画每日柱状并给日均与峰值，没有数据就整块收起，不留空卡。
     */
    private void applyCostBlock(ProviderConfig.Provider provider, ProviderConfig.BalanceResult result) {
        if (blockCost == null || costBars == null || tvCostSummary == null) return;
        double[] daily = result == null ? null : result.dailyCosts;
        if (provider == null || !provider.isCostMode() || daily == null || daily.length == 0) {
            blockCost.setVisibility(View.GONE);
            return;
        }
        blockCost.setVisibility(View.VISIBLE);
        costBars.setData(daily);
        double sum = 0;
        double peak = 0;
        for (double value : daily) {
            sum += value;
            if (value > peak) peak = value;
        }
        tvCostSummary.setText(getString(R.string.cost_daily_summary,
                daily.length, MoneyFmt.format(sum / daily.length), MoneyFmt.format(peak)));
    }

    private void animateLogo() {
        ivBalanceLogo.setAlpha(0f);
        ivBalanceLogo.setScaleX(0f);
        ivBalanceLogo.setScaleY(0f);
        ivBalanceLogo.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(500)
                .setInterpolator(android.view.animation.AnimationUtils.loadInterpolator(
                        getActivity(), R.interpolator.overshoot))
                .start();
    }

    /** 后续刷新：只更新该服务商真正有意义的数字。 */
    private void updateUIQuiet(ProviderConfig.BalanceResult result) {
        hideLoading();
        if (result.isCredit()) {
            showCredit(result);
            hideError();
            return;
        }
        if (result.isQuota()) {
            showQuota(result);
            hideError();
            return;
        }
        ProviderConfig.Provider provider = ProviderConfig.get(getActivity(), providerId);
        boolean oneApi = isOneApiCustom();
        tvCurrencySymbol.setVisibility(View.VISIBLE);
        if (quotaProgress != null) quotaProgress.setVisibility(View.GONE);
        tvTotalLabel.setText(oneApi ? getString(R.string.custom_remaining)
                : provider.isCostMode() ? getString(R.string.cost_total_label) : getString(R.string.str_012));
        tvGrantedLabel.setText(oneApi ? getString(R.string.custom_total)
                : provider.isCostMode() ? getString(R.string.cost_note_label) : getString(R.string.str_018));
        tvToppedLabel.setText(oneApi ? getString(R.string.custom_used)
                : provider.isCostMode() ? getString(R.string.cost_note_label) : getString(R.string.str_019));
        // 套餐额度、已购积分不是赠金/充值：服务商自带说法时照它的标签，别硬套默认两栏。
        if (!oneApi && !provider.isCostMode() && result != null) {
            if (result.grantedLabel != null) tvGrantedLabel.setText(result.grantedLabel);
            if (result.toppedLabel != null) tvToppedLabel.setText(result.toppedLabel);
        }
        if (cardDetails != null) {
            cardDetails.setVisibility(provider.isCostMode() ? View.GONE : View.VISIBLE);
        }
        applyBreakdownVisibility(provider, result);
        applyCostBlock(provider, result);
        double[] conv = BalanceFormatting.convertBalance(getActivity(), result);
        tvCurrency.setText(BalanceFormatting.appendFooter(provider.isCostMode()
                ? BalanceFormatting.costWindowLabel(getActivity(), provider) + " · " + BalanceFormatting.currencyLabel(getActivity(), result.currency)
                : BalanceFormatting.currencyLabel(getActivity(), result.currency), result.footer));
        String symbol = BalanceFormatting.currencyLabel(getActivity(), result.currency).contains("CNY") ? "¥" : "$";
        tvCurrencySymbol.setText(symbol);

        double newTotal = conv[0];
        double newGranted = conv[1];
        double newTopped = conv[2];

        if (!isFirstLoad && Math.abs(newTotal - lastTotal) > 0.0001) {
            boolean up = newTotal > lastTotal;
            int color = up ? 0xFF2E7D32 : 0xFFC62828;
            tvProviderTitle.setTextColor(color);
            tvProviderTitle.setText(provider.name + (up ? " ↑" : " ↓"));
            tvProviderTitle.postDelayed(() -> {
                if (tvProviderTitle != null && getActivity() != null) {
                    tvProviderTitle.setTextColor(ThemePrefs.getColor(getActivity()));
                    tvProviderTitle.setText(provider.name + " · " + provider.modeLabel);
                }
            }, 2500);
        } else if (getActivity() != null) {
            tvProviderTitle.setTextColor(ThemePrefs.getColor(getActivity()));
            tvProviderTitle.setText(provider.name + " · " + provider.modeLabel);
        }

        if (PrivacyPrefs.isHideBalance(getActivity())) {
            setBalanceText("****");
        } else if (newTotal < 0) {
            setBalanceText(BalanceFormatting.formatBalance(getContext(), newTotal));
        } else if (Math.abs(newTotal - lastTotal) > 0.001) {
            MainActivity activity = (MainActivity) getActivity();
            if (activity != null) activity.animateNumberCount(tvTotalBalance, lastTotal, newTotal, "", "");
            TextFit.fitBalance(tvTotalBalance);
        } else {
            setBalanceText(BalanceFormatting.formatBalance(getContext(), newTotal));
        }
        lastTotal = newTotal;

        tvGrantedBalance.setText(BalanceFormatting.formatBalance(getContext(), newGranted));
        lastGranted = newGranted;
        tvToppedUpBalance.setText(BalanceFormatting.formatBalance(getContext(), newTopped));
        lastTopped = newTopped;

        hideError();
    }

    /** 套餐配额不伪装成金额，直接展示窗口剩余百分比与重置时间。 */
    private void showQuota(ProviderConfig.BalanceResult result) {
        ProviderConfig.Provider provider = ProviderConfig.get(getActivity(), providerId);
        tvProviderTitle.setTextColor(ThemePrefs.getColor(getActivity()));
        tvProviderTitle.setText(provider.name + " · " + provider.modeLabel);
        tvTotalLabel.setText(result.mainLabel == null ? getString(R.string.quota_left_label) : result.mainLabel);
        setBalanceText(result.mainValue == null ? "—" : result.mainValue);
        tvCurrencySymbol.setVisibility(View.GONE);
        updateQuotaProgress(result.mainValue, result.mainPercent);
        tvCurrency.setText(result.footer == null || result.footer.isEmpty()
                ? getString(R.string.quota_footer_none) : result.footer);
        if (cardDetails != null) cardDetails.setVisibility(View.VISIBLE);
        if (cardGranted != null) cardGranted.setVisibility(View.VISIBLE);
        if (cardTopped != null) cardTopped.setVisibility(View.VISIBLE);
        if (tvGrantedLabel != null) tvGrantedLabel.setText(result.subLabel == null ? getString(R.string.quota_next_window) : result.subLabel);
        if (tvGrantedBalance != null) tvGrantedBalance.setText(result.subValue == null ? "—" : result.subValue);
        if (tvToppedLabel != null) tvToppedLabel.setText(getString(R.string.quota_status));
        if (tvToppedUpBalance != null) tvToppedUpBalance.setText(getString(R.string.quota_plan));
        if (cardPeak != null) cardPeak.setVisibility(View.GONE);
        lastTotal = 0;
        lastGranted = 0;
        lastTopped = 0;
    }

    /** 配额服务商用结构化百分比画进度条；旧字符串解析只作为兜底。 */
    private void updateQuotaProgress(String mainValue, int structuredPercent) {
        if (quotaProgress == null) return;
        int pct = structuredPercent;
        if (pct < 0 && mainValue != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(\\d{1,3})\\%").matcher(mainValue);
            if (m.find()) {
                try { pct = Integer.parseInt(m.group(1)); } catch (Throwable diagErr) { Diag.w("BalanceFragment", diagErr); }
            }
        }
        if (pct < 0) {
            quotaProgress.setVisibility(View.GONE);
            return;
        }
        quotaProgress.setProgress(Math.max(0, Math.min(100, pct)));
        quotaProgress.setVisibility(View.VISIBLE);
    }

    /** 魔搭魔粒：不是货币，单独走一张积分卡，避免出现 ¥/$ 符号。 */
    private void showCredit(ProviderConfig.BalanceResult result) {
        ProviderConfig.Provider provider = ProviderConfig.get(getActivity(), providerId);
        tvProviderTitle.setTextColor(ThemePrefs.getColor(getActivity()));
        tvProviderTitle.setText(provider.name + " · " + provider.modeLabel);
        tvTotalLabel.setText(result.mainLabel == null ? getString(R.string.credit_available) : result.mainLabel);
        setBalanceText(PrivacyPrefs.isHideBalance(getActivity())
                ? "****" : BalanceFormatting.formatBalance(getContext(), result.totalBalance));
        tvCurrencySymbol.setVisibility(View.GONE);
        if (quotaProgress != null) quotaProgress.setVisibility(View.GONE);
        tvCurrency.setText(getString(R.string.credit_summary_fmt,
                BalanceFormatting.formatBalance(getContext(), result.grantedBalance), BalanceFormatting.formatBalance(getContext(), result.toppedUpBalance)));
        if (cardDetails != null) cardDetails.setVisibility(View.VISIBLE);
        if (cardGranted != null) cardGranted.setVisibility(View.VISIBLE);
        if (cardTopped != null) cardTopped.setVisibility(View.VISIBLE);
        if (tvGrantedLabel != null) tvGrantedLabel.setText(result.creditTotalLabel == null
                ? getString(R.string.credit_total) : result.creditTotalLabel);
        if (tvGrantedBalance != null) tvGrantedBalance.setText(BalanceFormatting.formatBalance(getContext(), result.grantedBalance));
        if (tvToppedLabel != null) tvToppedLabel.setText(result.creditFrozenLabel == null
                ? getString(R.string.credit_frozen) : result.creditFrozenLabel);
        if (tvToppedUpBalance != null) tvToppedUpBalance.setText(BalanceFormatting.formatBalance(getContext(), result.toppedUpBalance));
        if (cardPeak != null) cardPeak.setVisibility(View.GONE);
        lastTotal = result.totalBalance;
        lastGranted = result.grantedBalance;
        lastTopped = result.toppedUpBalance;
    }

    private boolean isOneApiCustom() {
        return ProviderConfig.isOneApiCustom(getActivity(), providerId);
    }

    /** 峰谷卡片文案随当前时段刷新，避免跨过 09:00 / 12:00 / 14:00 / 18:00 后仍停在旧状态。 */
    private void updatePeakCardText() {
        if (getActivity() == null || cardPeak == null || cardPeak.getVisibility() != View.VISIBLE
                || tvPeakName == null || tvPeakBadge == null || tvPeakQuip == null) return;
        tvPeakName.setText(PeakOffpeak.name(getActivity()));
        tvPeakBadge.setText(PeakOffpeak.iconText(getActivity()));
        tvPeakQuip.setText(PeakOffpeak.displayQuip(getActivity()));
        applyPeakBadge(PeakOffpeak.isPeak() ? 0xFFE65100 : 0xFF2E7D32);
    }

    /**
     * 峰谷徽章底色：必须保持圆角。直接 setBackgroundColor 会把布局里的圆角抹成直角方块，
     * 所以这里自己造一个带圆角的 shape，颜色随峰谷切换。
     */
    private void applyPeakBadge(int color) {
        if (tvPeakBadge == null || getResources() == null) return;
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        gd.setColor(color);
        gd.setCornerRadius(20f * getResources().getDisplayMetrics().density);
        tvPeakBadge.setBackground(gd);
    }

    @Override
    public void onResume() {
        super.onResume();
        updatePeakCardText();
    }

    private void bindRemoteNotice() {
        if (tvAppNotice == null || getActivity() == null) return;
        RemoteConfig.get(getActivity(), config -> {
            if (getActivity() == null || tvAppNotice == null) return;
            String notice = config == null ? "" : config.notice;
            if (notice == null || notice.trim().isEmpty()) {
                tvAppNotice.setVisibility(View.GONE);
                return;
            }
            tvAppNotice.setText(notice);
            tvAppNotice.setVisibility(View.VISIBLE);
            tvAppNotice.setOnClickListener(v -> {
                if (config.noticeUrl != null && !config.noticeUrl.isEmpty()) {
                    try {
                        startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(config.noticeUrl)));
                    } catch (Throwable diagErr) {
                        Diag.w("BalanceFragment.noticeUrl", diagErr);
                        if (getActivity() != null) {
                            android.widget.Toast.makeText(getActivity(), getString(R.string.link_open_failed),
                                    android.widget.Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            });
        });
    }

    private void hideError() {
        if (tvBalanceError.getVisibility() == View.VISIBLE) {
            tvBalanceError.animate().alpha(0f).setDuration(200)
                    .withEndAction(() -> tvBalanceError.setVisibility(View.GONE)).start();
        }
    }


    private void showLoading() {
        layoutLoading.setVisibility(View.VISIBLE);
        tvBalanceError.setVisibility(View.GONE);
        cardTotal.setAlpha(0f);
        cardGranted.setAlpha(0f);
        cardTopped.setAlpha(0f);
    }

    private void hideLoading() {
        layoutLoading.setVisibility(View.GONE);
        cardTotal.setVisibility(View.VISIBLE);
        cardTotal.setAlpha(1f);
        cardTotal.setTranslationY(0f);
        cardTotal.setScaleX(1f);
        cardTotal.setScaleY(1f);
        cardGranted.setVisibility(View.VISIBLE);
        cardGranted.setAlpha(1f);
        cardGranted.setTranslationY(0f);
        cardGranted.setScaleX(1f);
        cardGranted.setScaleY(1f);
        cardTopped.setVisibility(View.VISIBLE);
        cardTopped.setAlpha(1f);
        cardTopped.setTranslationY(0f);
        cardTopped.setScaleX(1f);
        cardTopped.setScaleY(1f);
        tvRefreshLabel.setText(getString(R.string.j_106));
        btnRefresh.setAlpha(1f);
    }

    private void showError(String msg) {
        hideLoading();
        tvBalanceError.setText(msg);
        tvBalanceError.setVisibility(View.VISIBLE);
        tvBalanceError.setAlpha(0f);
        tvBalanceError.animate().alpha(1f).setDuration(300).start();
    }
}
