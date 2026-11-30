package asia.rxh.apibalance;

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

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_login, container, false);

        etApiKey = view.findViewById(R.id.et_api_key);
        etCaptcha = view.findViewById(R.id.et_captcha);
        tvProvider = view.findViewById(R.id.row_provider);
        tvKimiRegion = view.findViewById(R.id.row_kimi_region);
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
        setupProviderSpinner();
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
                // 关键：这里全部用 act.getString（捕获的 Activity 引用），
                // 不能用 getString()——Fragment 在登录成功后已被替换（detach），会抛 IllegalStateException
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
            default:
                return getString(R.string.key_hint_default);
        }
    }

    /** 下拉选择器：列出可选服务商，末尾带「配置自定义服务商」入口。 */
    private void setupProviderSpinner() {
        final int[] ids = ProviderConfig.pickableIds();
        final String[] opts = new String[ids.length + 1];
        for (int i = 0; i < ids.length; i++) {
            opts[i] = ProviderConfig.get(getActivity(), ids[i]).name;
        }
        opts[ids.length] = AppPrefs.hasCustomProvider(getActivity())
                ? AppPrefs.getCustomProviderName(getActivity())
                : getString(R.string.onb_custom_entry);
        int cur = 0;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] == providerId) cur = i;
        }
        if (providerId == ProviderConfig.PROVIDER_CUSTOM && AppPrefs.hasCustomProvider(getActivity())) {
            cur = ids.length;
        }
        final int init = cur;
        if (init < ids.length) providerId = ids[init];
        final int[] sel = { init };
        if (tvProvider == null) return;
        tvProvider.setText(opts[init]);
        applyKeyHint();
        android.graphics.drawable.Drawable chev = getResources().getDrawable(R.drawable.ic_chevron_down);
        if (chev != null) chev.setTint(ThemeUtils.textSecondary(getActivity()));
        tvProvider.setCompoundDrawablesWithIntrinsicBounds(null, null, chev, null);
        tvProvider.setCompoundDrawablePadding((int) (8 * getResources().getDisplayMetrics().density));
        tvProvider.setOnClickListener(v -> UiDialog.showPicker(getActivity(),
                getString(R.string.onb_provider_title), opts, sel[0], pos -> {
                    if (pos == ids.length) {
                        if (!AppPrefs.hasCustomProvider(getActivity())) {
                            showCustomProviderEditor();
                            return;
                        }
                        sel[0] = pos;
                        providerId = ProviderConfig.PROVIDER_CUSTOM;
                        tvProvider.setText(opts[pos]);
                        return;
                    }
                    sel[0] = pos;
                    providerId = ids[pos];
                    tvProvider.setText(opts[pos]);
                    applyKeyHint();
                    maybeShowCostHint(providerId);
                }));
    }

    /**
     * 成本型服务商（Anthropic / OpenAI）只有「花了多少」，没有余额。
     * 简体中文用户首次选到这类服务商时说明一次，避免把成本当成余额；
     * 同时提醒需要 Admin Key，普通密钥必然 403。
     */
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
        } catch (Throwable ignored) {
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
        if (requestCode == REQ_CUSTOM_PROVIDER && resultCode == android.app.Activity.RESULT_OK) {
            providerId = ProviderConfig.PROVIDER_CUSTOM;
            setupProviderSpinner();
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