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
import android.widget.LinearLayout;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Random;

public class LoginFragment extends Fragment {

    private EditText etApiKey, etCaptcha;
    private Switch swAutoLogin;
    private TextView tvProvider;
    private TextView tvKimiRegion;
    private TextView tvSavedAccounts;
    private TextView btnQuery;
    private TextView tvError;
    private ImageView ivLogo;
    private LinearLayout cardCaptcha;
    private TextView tvCaptchaQuestion;
    private View cardLogin;
    private boolean isQuerying = false;
    private int captchaAnswer;
    private int providerId = ProviderConfig.PROVIDER_DEEPSEEK;
    private Random random = new Random();
    private static final int REQ_CUSTOM_PROVIDER = 3101;
    private static final int REQ_PROVIDER_CENTER = 3102;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_login, container, false);

        etApiKey = view.findViewById(R.id.et_api_key);
        etCaptcha = view.findViewById(R.id.et_captcha);
        tvProvider = view.findViewById(R.id.row_provider);
        tvKimiRegion = view.findViewById(R.id.row_kimi_region);
        tvSavedAccounts = view.findViewById(R.id.tv_saved_accounts);
        swAutoLogin = view.findViewById(R.id.sw_auto_login);
        btnQuery = view.findViewById(R.id.btn_query);
        tvError = view.findViewById(R.id.tv_error);
        ivLogo = view.findViewById(R.id.iv_logo);
        cardLogin = view.findViewById(R.id.card_login);
        cardCaptcha = view.findViewById(R.id.card_captcha);
        tvCaptchaQuestion = view.findViewById(R.id.tv_captcha_question);

        swAutoLogin.setChecked(true);

        // 服务商选择：下拉选择器；Kimi 额外显示国内 / 国际区域切换。
        MainActivity activity0 = (MainActivity) getActivity();
        if (activity0 != null) {
            providerId = activity0.getCurrentProviderId();
        }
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

        // Entrance animations
        ivLogo.setAlpha(0f);
        ivLogo.setScaleX(0.5f);
        ivLogo.setScaleY(0.5f);
        ivLogo.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(600)
                .setStartDelay(100)
                .setInterpolator(new OvershootInterpolator(1.2f))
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

        btnQuery.setOnClickListener(v -> {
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
            // If captcha not shown yet → show it first
            if (cardCaptcha.getVisibility() != View.VISIBLE) {
                showCaptcha();
                return;
            }
            // Verify captcha
            String answerStr = etCaptcha.getText().toString().trim();
            if (answerStr.isEmpty()) {
                showError(getString(R.string.err_empty_captcha));
                return;
            }
            try {
                int answer = Integer.parseInt(answerStr);
                if (answer != captchaAnswer) {
                    // Wrong answer → new question
                    showError(getString(R.string.err_bad_captcha));
                    setRandomCaptcha();
                    etCaptcha.setText("");
                    return;
                }
            } catch (NumberFormatException e) {
                showError(getString(R.string.err_captcha_num));
                return;
            }
            doQuery(apiKey);
        });

        ThemeUtils.apply(view);
        return view;
    }

    private void showCaptcha() {
        hideError();
        setRandomCaptcha();
        cardCaptcha.setVisibility(View.VISIBLE);
        cardCaptcha.setAlpha(0f);
        cardCaptcha.setTranslationY(30f);
        cardCaptcha.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(350)
                .setInterpolator(new OvershootInterpolator(0.6f))
                .start();
    }

    private void setRandomCaptcha() {
        int a = random.nextInt(10) + 1; // 1-10，避免 0+10 这类带零题
        int b = random.nextInt(10) + 1; // 1-10
        captchaAnswer = a + b;
        tvCaptchaQuestion.setText(a + " + " + b + " = ?");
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
        activity.fetchBalance(apiKey, providerId, new MainActivity.OnBalanceFetchListener() {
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
        tvKimiRegion.setText(getString(R.string.provider_center_kimi_region) + "："
                + getString(region == 1
                ? R.string.provider_center_kimi_intl : R.string.provider_center_kimi_cn));
    }

    private String keyHint() {
        switch (providerId) {
            case ProviderConfig.PROVIDER_VOLCENGINE:
                return getString(R.string.key_hint_volc);
            case ProviderConfig.PROVIDER_CODEX:
                return getString(R.string.key_hint_codex);
            case ProviderConfig.PROVIDER_KIMI_CODE:
                return getString(R.string.key_hint_kimi_code);
            case ProviderConfig.PROVIDER_GLM_CODE:
                return getString(R.string.key_hint_glm_code);
            case ProviderConfig.PROVIDER_ANTHROPIC:
                return getString(R.string.key_hint_anthropic);
            case ProviderConfig.PROVIDER_MODELSCOPE:
                return getString(R.string.key_hint_modelscope);
            case ProviderConfig.PROVIDER_SILICONFLOW:
                return getString(R.string.key_hint_siliconflow);
            case ProviderConfig.PROVIDER_OPENROUTER:
                return getString(R.string.key_hint_openrouter);
            case ProviderConfig.PROVIDER_STEPFUN:
                return getString(R.string.key_hint_stepfun);
            case ProviderConfig.PROVIDER_PPIO:
                return getString(R.string.key_hint_ppio);
            case ProviderConfig.PROVIDER_NOVITA:
                return getString(R.string.key_hint_novita);
            case ProviderConfig.PROVIDER_MIMO:
                return getString(R.string.key_hint_mimo);
            case ProviderConfig.PROVIDER_ZHIYUN:
                return getString(R.string.key_hint_zhiyun);
            case ProviderConfig.PROVIDER_WULIANG:
                return getString(R.string.key_hint_wuliang);
            case ProviderConfig.PROVIDER_ZAI:
                return getString(R.string.key_hint_zai);

            case ProviderConfig.PROVIDER_AIHUBMIX:
                return getString(R.string.key_hint_aihubmix);
            case ProviderConfig.PROVIDER_VERCEL:
                return getString(R.string.key_hint_vercel);
            case ProviderConfig.PROVIDER_OLLAMA:
                return getString(R.string.key_hint_ollama);
            default:
                return getString(R.string.key_hint_default);
        }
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
        providerId = pid;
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
