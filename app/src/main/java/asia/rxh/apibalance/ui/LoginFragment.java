package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.model.AccountManager;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.util.AppIconManager;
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
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

public class LoginFragment extends Fragment {

    private EditText etApiKey;
    private Switch swAutoLogin;
    private TextView tvProvider;
    private TextView tvKimiRegion;
    private TextView tvSavedAccounts;
    private TextView btnQuery;
    private TextView tvError;
    private ImageView ivLogo;
    private View cardLogin;
    private boolean isQuerying = false;
    private int providerId = ProviderConfig.PROVIDER_DEEPSEEK;
    private static final int REQ_CUSTOM_PROVIDER = 3101;
    private static final int REQ_PROVIDER_CENTER = 3102;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_login, container, false);

        etApiKey = view.findViewById(R.id.et_api_key);
        tvProvider = view.findViewById(R.id.row_provider);
        tvKimiRegion = view.findViewById(R.id.row_kimi_region);
        tvSavedAccounts = view.findViewById(R.id.tv_saved_accounts);
        swAutoLogin = view.findViewById(R.id.sw_auto_login);
        btnQuery = view.findViewById(R.id.btn_query);
        tvError = view.findViewById(R.id.tv_error);
        ivLogo = view.findViewById(R.id.iv_logo);
        cardLogin = view.findViewById(R.id.card_login);
        final View loginContent = view.findViewById(R.id.login_content);
        if (loginContent != null) {
            // 平板/横屏限制表单宽度并居中，避免输入框拉满整块屏幕。
            view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                int w = r - l;
                if (w <= 0) return;
                float d = getResources().getDisplayMetrics().density;
                int base = Math.round(28 * d);
                int target = Math.round(520 * d);
                int pad = w > target ? Math.max(base, (w - target) / 2) : base;
                if (loginContent.getPaddingLeft() != pad || loginContent.getPaddingRight() != pad) {
                    loginContent.setPadding(pad, loginContent.getPaddingTop(), pad, loginContent.getPaddingBottom());
                }
            });
        }

        // 服务商选择：下拉选择器；Kimi 额外显示国内 / 国际区域切换。
        MainActivity activity0 = (MainActivity) getActivity();
        if (activity0 != null) {
            providerId = activity0.getCurrentProviderId();
        }

        // 开关状态必须跟着已存的选择走：写死 true 会把用户上次关掉的选择悄悄改回来，
        // 再点一次查询就把 Key 又落盘了。没有存过则沿用默认打开。
        swAutoLogin.setChecked(activity0 == null || activity0.isAutoLoginOn());

        setupProviderRow();
        if (tvKimiRegion != null) {
            tvKimiRegion.setOnClickListener(v -> {
                int next = AppPrefs.getKimiRegion(getActivity()) == 0 ? 1 : 0;
                AppPrefs.setKimiRegion(getActivity(), next);
                updateKimiRegionRow();
            });
        }

        // 应用自定义应用图标（登录小头像），无自定义则保留默认
        AppIconManager.applyIconTo(ivLogo, getActivity());

        // 登录页小徽章只做轻微淡入，把视觉重点留给输入框和查询按钮。
        ivLogo.setAlpha(0f);
        ivLogo.animate()
                .alpha(1f)
                .setDuration(260)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();

        cardLogin.setAlpha(0f);
        cardLogin.setTranslationY(100f);
        cardLogin.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(500)
                .setStartDelay(300)
                .setInterpolator(new OvershootInterpolator(0.8f))
                .start();

        btnQuery.setOnClickListener(v -> submitQuery());

        // 键盘「完成」= 直接查询：以前只写了 imeOptions，按下去没有任何反应。
        etApiKey.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_UNSPECIFIED) {
                submitQuery();
                return true;
            }
            return false;
        });

        // 硬件键盘 Enter 直接查询（软键盘仍走上面的 IME Action）。
        etApiKey.setOnKeyListener((v, keyCode, event) -> {
            if (event != null && event.getAction() == android.view.KeyEvent.ACTION_DOWN
                    && (keyCode == android.view.KeyEvent.KEYCODE_ENTER
                    || keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                submitQuery();
                return true;
            }
            return false;
        });

        ThemeUtils.apply(view);
        return view;
    }

    /** 查余额前置校验：空 Key、格式、正在查询三种情况都在这里拦。 */
    private void submitQuery() {
        if (isQuerying) return;
        String apiKey = etApiKey.getText().toString().trim();
        if (apiKey.isEmpty()) {
            showError(getString(R.string.err_empty_key));
            return;
        }
        if (!ProviderConfig.isValidKey(providerId, apiKey)) {
            showError(getString(R.string.err_bad_key) + " " + keyHint());
            return;
        }
        doQuery(apiKey);
    }

    private void doQuery(String apiKey) {
        isQuerying = true;
        hideError();
        btnQuery.setText(R.string.querying);
        btnQuery.setAlpha(0.7f);
        btnQuery.setClickable(false);

        MainActivity activity = (MainActivity) getActivity();
        if (activity == null) return;

        final MainActivity act = activity; // 捕获引用：登录成功后本 Fragment 会被替换，getActivity() 会变 null
        activity.fetchBalance(apiKey, providerId, new BalanceFetchListener() {
            @Override
            public void onSuccess(int pid, ProviderConfig.BalanceResult result) {
                if (act == null) return;
                boolean autoLogin = swAutoLogin.isChecked();
                act.onLoginSuccess(apiKey, pid, autoLogin);
                // 询问是否保存为账户（多账户）；用捕获的 act 而非 getActivity()，避免 NPE
                final int fpid = pid;
                final String fkey = apiKey;
                // 关键：这里全部用 act.getString（捕获的 Activity 引用），不能用 getString()——Fragment 在登录成功后已被替换（detach），会抛 IllegalStateException
                UiDialog.showInput(act, act.getString(R.string.j_099),
                        act.getString(R.string.j_100), "",
                        name -> {
                            if (name == null || name.trim().isEmpty()) {
                                android.widget.Toast.makeText(act,
                                        act.getString(R.string.j_101), android.widget.Toast.LENGTH_SHORT).show();
                                return;
                            }
                            if (AccountManager.saveAccount(act.getApplicationContext(), fpid, name.trim(), fkey)) {
                                android.widget.Toast.makeText(act,
                                        act.getString(R.string.j_102) + name.trim(), android.widget.Toast.LENGTH_SHORT).show();
                            } else {
                                android.widget.Toast.makeText(act,
                                        act.getString(R.string.j_103), android.widget.Toast.LENGTH_SHORT).show();
                            }
                        });
            }

            @Override
            public void onError(String errorMessage) {
                if (getActivity() == null) return;
                isQuerying = false;
                btnQuery.setText(R.string.query_balance);
                btnQuery.setAlpha(1f);
                btnQuery.setClickable(true);
                showError(errorMessage);
                // Shake error
                tvError.setTranslationX(0f);
                tvError.animate()
                        .translationX(10f).setDuration(50)
                        .withEndAction(() -> tvError.animate()
                                .translationX(-10f).setDuration(50)
                                .withEndAction(() -> tvError.animate()
                                        .translationX(5f).setDuration(50)
                                        .withEndAction(() -> tvError.animate()
                                                .translationX(0f).setDuration(50).start())))
                        .start();
            }
        });
    }

    /** 不同服务商的密钥形态差异很大，输入框直接给出对应提示。 */
    private void applyKeyHint() {
        if (etApiKey == null) return;
        etApiKey.setHint(keyHint());
        updateKimiRegionRow();
    }

    /** Kimi 国内站 / 国际站是两套完全不同的 host，登录前就要能选。 */
    private void updateKimiRegionRow() {
        if (tvKimiRegion == null) return;
        boolean kimi = providerId == ProviderConfig.PROVIDER_KIMI;
        tvKimiRegion.setVisibility(kimi ? View.VISIBLE : View.GONE);
        if (!kimi) return;
        int region = AppPrefs.getKimiRegion(getActivity());
        tvKimiRegion.setText(getString(R.string.label_value_fmt,
                getString(R.string.provider_center_kimi_region),
                getString(region == 1
                        ? R.string.provider_center_kimi_intl : R.string.provider_center_kimi_cn)));
    }

    private String keyHint() {
        return KeyHints.forProvider(getActivity(), providerId);
    }

    /** 服务商入口：不再把所有服务商塞进下拉框，统一跳到服务商中心挑选。 */
    private void setupProviderRow() {
        if (tvProvider == null) return;
        ProviderConfig.Provider p = ProviderConfig.get(getActivity(), providerId);
        tvProvider.setText(p.name);
        applyKeyHint();
        updateAccountsHint();
        android.graphics.drawable.Drawable chev = getResources().getDrawable(R.drawable.ic_chevron_down);
        if (chev != null) chev.setTint(ThemeUtils.textSecondary(getActivity()));
        tvProvider.setCompoundDrawablesWithIntrinsicBounds(null, null, chev, null);
        tvProvider.setCompoundDrawablePadding((int) (8 * getResources().getDisplayMetrics().density));
        tvProvider.setOnClickListener(v -> {
            android.content.Intent it = new android.content.Intent(getActivity(), ProviderCenterActivity.class);
            it.putExtra(ProviderCenterActivity.EXTRA_CURRENT, providerId);
            startActivityForResult(it, REQ_PROVIDER_CENTER);
        });
    }

    private void applyProvider(int pid) {
        MainActivity host = (MainActivity) getActivity();
        if (host != null) host.cancelActiveBalanceFetch();
        if (isQuerying) {
            isQuerying = false;
            if (btnQuery != null) {
                btnQuery.setText(R.string.query_balance);
                btnQuery.setAlpha(1f);
                btnQuery.setClickable(true);
            }
        }
        providerId = pid;
        hideError();
        ProviderConfig.Provider p = ProviderConfig.get(getActivity(), pid);
        if (tvProvider != null) tvProvider.setText(p.name);
        applyKeyHint();
        updateAccountsHint();
        maybeShowCostHint(pid);
    }

    /** 多账户不再只藏在设置里：当前服务商有存档时，登录页直接给出入口。 */
    private void updateAccountsHint() {
        if (tvSavedAccounts == null || getActivity() == null) return;
        final java.util.List<AccountManager.Account> accounts =
                AccountManager.getAccounts(getActivity(), providerId);
        if (accounts.isEmpty()) {
            tvSavedAccounts.setVisibility(View.GONE);
            return;
        }
        tvSavedAccounts.setVisibility(View.VISIBLE);
        tvSavedAccounts.setText(getString(R.string.login_saved_accounts, accounts.size()));
        tvSavedAccounts.setOnClickListener(v -> {
            String[] names = new String[accounts.size()];
            for (int i = 0; i < accounts.size(); i++) names[i] = accounts.get(i).name;
            UiDialog.showPicker(getActivity(), getString(R.string.login_saved_accounts_title),
                    names, -1, w -> {
                        AccountManager.Account a = accounts.get(w);
                        if (a.key == null || a.key.isEmpty()) {
                            showError(getString(R.string.login_saved_account_empty));
                            return;
                        }
                        // 选择已保存账户 = 直接登录，而不是只把 Key 填进输入框。
                        MainActivity act = (MainActivity) getActivity();
                        if (act != null) act.onLoginSuccess(a.key, providerId, true);
                    });
        });
    }

    /** 成本型服务商（Anthropic / OpenAI）只有「花了多少」，没有余额。 */
    private void maybeShowCostHint(int pid) {
        try {
            if (getActivity() == null) return;
            ProviderConfig.Provider p = ProviderConfig.get(getActivity(), pid);
            if (!p.isCostMode()) return;
            // 用 App 内选择的语言判断，而不是系统 Locale：英文界面 + 中文系统时不该弹中文提示
            if (AppPrefs.getLanguage(getActivity()) != 1) return;
            String key = "cost_hint_shown_" + pid;
            android.content.SharedPreferences sp = getActivity()
                    .getSharedPreferences("provider_hints", android.content.Context.MODE_PRIVATE);
            if (sp.getBoolean(key, false)) return;
            sp.edit().putBoolean(key, true).apply();
            UiDialog.showConfirm(getActivity(),
                    getString(R.string.cost_hint_title),
                    getString(R.string.cost_admin_hint),
                    getString(R.string.cost_hint_ok),
                    null, null, null);
        } catch (Throwable diagErr) {
            Diag.w("LoginFragment", diagErr);
        }
    }

    /** 打开独立的自定义服务商表单；保存成功后回到本页并选中它。 */
    private void showCustomProviderEditor() {
        startActivityForResult(new android.content.Intent(getActivity(), CustomProviderActivity.class),
                REQ_CUSTOM_PROVIDER);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != android.app.Activity.RESULT_OK || data == null) return;
        if (requestCode == REQ_CUSTOM_PROVIDER) {
            int savedId = data.getIntExtra(CustomProviderActivity.EXTRA_SAVED_ID, 0);
            applyProvider(savedId > 0 ? savedId : ProviderConfig.PROVIDER_CUSTOM);
        } else if (requestCode == REQ_PROVIDER_CENTER) {
            int pid = data.getIntExtra(ProviderCenterActivity.EXTRA_PICK, providerId);
            applyProvider(pid);
        }
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
        tvError.setAlpha(0f);
        tvError.animate().alpha(1f).setDuration(200).start();
    }

    private void hideError() {
        tvError.animate().alpha(0f).setDuration(150)
                .withEndAction(() -> tvError.setVisibility(View.GONE)).start();
    }
}
