/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.model.CustomProviderStore;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.net.RequestCancel;
import asia.rxh.apibalance.util.AndroidThemeManager;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.ErrorText;
import asia.rxh.apibalance.util.ProviderVisuals;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import android.graphics.drawable.GradientDrawable;


/** 首次打开引导：合并「登录」与「初始化设置」，6 步快速走完（约半分钟）。 */
public class OnboardingActivity extends Activity {

    private static final String PREFS_NAME = "balance_prefs";
    private static final String KEY_PROVIDER = "provider_id";
    private static final String KEY_AUTO_LOGIN = "auto_login";
    private static final String KEY_API_KEY = "api_key";
    private static final int REQ_PROVIDER_CENTER = 3103;
    private static final String STATE_STEP = "ob_step";
    private static final String STATE_PROVIDER = "ob_provider";
    private static final String STATE_API_KEY = "ob_api_key";
    private static final String STATE_KEY_DRAFT = "ob_key_draft";
    private static final String STATE_LANG = "ob_lang";
    private static final String STATE_THEME = "ob_theme";
    private static final String STATE_PRO_MODE = "ob_pro_mode";
    private static final String STATE_LEGACY_UI = "ob_legacy_ui";
    private static final String STATE_TEST_STATE = "ob_test_state";
    private static final String STATE_TEST_ERROR = "ob_test_error";

    private ViewGroup content;
    private TextView btnSkip, btnNext;
    private TextView tvStep;
    private LinearLayout stepBar;
    private LinearLayout railSteps;
    /** 内容舞台：让旧页与新页可以同时存在，做交叉过渡而不是硬切。 */
    private FrameLayout stage;

    private int step = 0;
    private int providerId = ProviderConfig.PROVIDER_DEEPSEEK;
    private String apiKey = "";

    // 个性化选择
    private int langChoice = 0;   // 0=跟随 1=中文 2=English 3=繁體 4=萌语 5=世界语
    private int themeChoice = 0;  // 完整主题 id（含 Material You / 年代主题 / 界面风格）
    private boolean proMode = false;
    private String keyDraft = "";

    // 测试连接状态：0 未测 1 测中 2 成功 3 失败
    private int testState = 0;
    private String testError = "";
    private TextView tvTestStatus;
    private View progTest;

    private EditText etKey;
    private Switch swPro;
    private Switch swLegacy;
    private boolean legacyUi = false;

    // 屏幕形态：平板走左轨双栏，电视只做焦点与可点面积的实验性适配。
    private boolean wideLayout;
    /** 手表：不建模块，只用更紧的留白与更小字号，保证 192dp 圆屏上不被裁。 */
    private boolean watchLayout;
    private boolean tvLayout;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applyThemeBeforeSuper();
        super.onCreate(savedInstanceState);
        // 从设置里重新运行引导时保留用户已有的专业模式/旧版界面选择，
        // 不能因为点了一次跳过或返回就把已有设置重置成默认关闭。
        proMode = AppPrefs.isProMode(this);
        legacyUi = AppPrefs.isLegacyUi(this);

        boolean rerunFromSettings = getIntent() != null
                && getIntent().getBooleanExtra("from_start", false);
        if (AppPrefs.isOnboardingDone(this) && !rerunFromSettings) {
            gotoMain();
            return;
        }

        setContentView(R.layout.activity_onboarding);
        installPredictiveBack();
        View onboardingRoot = findViewById(R.id.onboarding_root);
        // 引导页有一半控件是 XML 静态颜色，只改背景/按钮会留下紫色按钮、默认灰输入框。
        // 这里整页刷一次，动态创建出来的步骤再用 showStep() 单独刷。
        ThemeUtils.apply(onboardingRoot);
        ThemeUtils.applySystemBars(this);
        showAgreementOnce();
        content = findViewById(R.id.onboarding_content);
        if (content != null) {
            stage = new FrameLayout(this);
            content.addView(stage, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        styleHero();
        btnSkip = findViewById(R.id.btn_onboard_skip);
        btnNext = findViewById(R.id.btn_onboard_next);
        tvStep = findViewById(R.id.tv_onboard_step);
        stepBar = findViewById(R.id.onboarding_steps);
        railSteps = findViewById(R.id.onboarding_rail_steps);

        int windowWidthDp = getResources().getConfiguration().screenWidthDp;
        if (windowWidthDp <= 0) {
            windowWidthDp = Math.round(getResources().getDisplayMetrics().widthPixels
                    / getResources().getDisplayMetrics().density);
        }
        wideLayout = windowWidthDp >= 600;
        tvLayout = isTelevision();
        watchLayout = Adaptive.isWatch(this);
        float density = getResources().getDisplayMetrics().density;
        int rootSideDp = Math.round(onboardingRoot.getPaddingLeft() / density);
        if (watchLayout) {
            // 192dp 圆屏：左右 20dp 留白太奢侈，收窄到 10dp 给内容腾位置。
            onboardingRoot.setPadding(dp(10), dp(8), dp(10), dp(8));
            rootSideDp = 10;
            LinearLayout.LayoutParams nlp = (LinearLayout.LayoutParams) btnNext.getLayoutParams();
            nlp.width = dp(100);
            btnNext.setLayoutParams(nlp);
            btnNext.setTextSize(13);
            btnNext.setSingleLine(true);
            btnSkip.setMinWidth(0);
            btnSkip.setPadding(dp(6), 0, dp(6), 0);
            btnSkip.setTextSize(13);
            btnSkip.setSingleLine(true);
        }
        if (railSteps != null) {
            // 平板：左侧步骤轨取代顶部圆点，两处同时显示会重复。
            // 如果设备宽度够但当前处于窄分屏/小窗，sw840dp 仍可能被加载，必须隐藏左轨让正文占满。
            if (windowWidthDp < 600) {
                View railCol = findViewById(R.id.onboarding_rail_col);
                if (railCol != null) railCol.setVisibility(View.GONE);
                View divider = findViewById(R.id.onboarding_divider);
                if (divider != null) divider.setVisibility(View.GONE);
            }
            buildRail();
            if (stepBar != null) stepBar.setVisibility(View.GONE);
        } else {
            // sw600dp 的底部控制栏以前写死 560dp，窗口只有 600dp 时连 padding 一起超出；
            // 现在按当前窗口宽度收紧，同时兼容大屏居中与窄分屏。
            View bottom = findViewById(R.id.onboard_bottom);
            if (bottom != null) {
                int availDp = Math.max(0, windowWidthDp - rootSideDp * 2);
                int targetDp = Math.min(560, availDp);
                if (targetDp > 0 && bottom.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams blp = (LinearLayout.LayoutParams) bottom.getLayoutParams();
                    blp.width = dp(targetDp);
                    blp.gravity = Gravity.CENTER_HORIZONTAL;
                    bottom.setLayoutParams(blp);
                }
            }
        }
        if (tvLayout) {
            View hint = findViewById(R.id.tv_onboard_tv_hint);
            if (hint != null) hint.setVisibility(View.VISIBLE);
            prepareTvFocus();
        }

        btnSkip.setOnClickListener(v -> skip());
        btnNext.setOnClickListener(v -> next());

        boolean restoring = savedInstanceState != null;
        if (restoring) {
            step = savedInstanceState.getInt(STATE_STEP, 0);
            providerId = savedInstanceState.getInt(STATE_PROVIDER, ProviderConfig.PROVIDER_DEEPSEEK);
            apiKey = savedInstanceState.getString(STATE_API_KEY, "");
            keyDraft = savedInstanceState.getString(STATE_KEY_DRAFT, "");
            langChoice = savedInstanceState.getInt(STATE_LANG, AppPrefs.getLanguage(this));
            themeChoice = savedInstanceState.getInt(STATE_THEME, ThemeManager.themeId(this));
            proMode = savedInstanceState.getBoolean(STATE_PRO_MODE, proMode);
            legacyUi = savedInstanceState.getBoolean(STATE_LEGACY_UI, legacyUi);
            testState = savedInstanceState.getInt(STATE_TEST_STATE, 0);
            testError = savedInstanceState.getString(STATE_TEST_ERROR, "");
        } else {
            langChoice = AppPrefs.getLanguage(this);
            themeChoice = ThemeManager.themeId(this);
            if (rerunFromSettings) {
                // 从设置重新引导时清空临时进度，从第一步开始。
                getSharedPreferences("onboarding_tmp", MODE_PRIVATE).edit().clear().apply();
                step = 0;
                providerId = ProviderConfig.PROVIDER_DEEPSEEK;
                apiKey = "";
                keyDraft = "";
                testState = 0;
                testError = "";
            } else {
                step = getSharedPreferences("onboarding_tmp", MODE_PRIVATE).getInt("step", 0);
            }
        }
        if (step < 0 || step > 6) step = 0;
        // 没有 Key 不允许停在测试/完成阶段（例如上次进程被杀在测试页），退回输入页。
        if (step >= 3 && step <= 6 && (apiKey == null || apiKey.trim().isEmpty())) {
            step = 2;
            testState = 0;
            testError = "";
        }
        showStep(step);
        // 重建/旋转时测试任务已被取消：未测或测中状态要重新发起，否则用户会卡在第 3 步。
        if (step == 3 && (testState == 0 || testState == 1)) {
            startTest();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (step == 2 && etKey != null) keyDraft = etKey.getText().toString();
        if (swPro != null) proMode = swPro.isChecked();
        if (swLegacy != null) legacyUi = swLegacy.isChecked();
        outState.putInt(STATE_STEP, step);
        outState.putInt(STATE_PROVIDER, providerId);
        outState.putString(STATE_API_KEY, apiKey);
        outState.putString(STATE_KEY_DRAFT, keyDraft);
        outState.putInt(STATE_LANG, langChoice);
        outState.putInt(STATE_THEME, themeChoice);
        outState.putBoolean(STATE_PRO_MODE, proMode);
        outState.putBoolean(STATE_LEGACY_UI, legacyUi);
        outState.putInt(STATE_TEST_STATE, testState);
        outState.putString(STATE_TEST_ERROR, testError);
        super.onSaveInstanceState(outState);
    }

    private void applyThemeBeforeSuper() {
        int themeMode = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getInt("theme_mode", 0);
        int nightFlag;
        if (themeMode == 2) nightFlag = Configuration.UI_MODE_NIGHT_YES;
        else if (themeMode == 1) nightFlag = Configuration.UI_MODE_NIGHT_NO;
        else nightFlag = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        Configuration cfg = new Configuration(getResources().getConfiguration());
        cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | nightFlag;
        getResources().updateConfiguration(cfg, getResources().getDisplayMetrics());

        setTheme(ThemeManager.themeRes(this));
    }

    private void gotoMain() {
        // 用 CLEAR_TASK 重建 MainActivity，确保主题、语言和界面版本生效。
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    /** 硬件键盘 Esc：等同系统返回（重新运行引导时不回设置页，统一回主界面）。 */
    void handleKeyboardBack() {
        gotoMain();
    }

    // API 33+ 的预测式返回走已注册的 OnBackInvokedCallback；这里只是旧系统与按钮返回的兜底。
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() {
        // v1.5：从设置里重新运行引导时，按返回或侧滑不应回到设置页（那样等于白引导一次），统一回主界面并清掉旧任务栈。
        gotoMain();
    }

    /** Android 13+ 预测式返回：手势、侧滑、三键返回统一走 gotoMain。 */
    private void installPredictiveBack() {
        if (android.os.Build.VERSION.SDK_INT < 33) {
            return;
        }
        try {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::gotoMain);
        } catch (Throwable diagErr) {
            Diag.w("OnboardingActivity", diagErr);
        }
    }

    private void skip() {
        // 跳过也要把当前这一屏选好的东西存下来，否则用户会觉得跳过根本没用
        try {
            readPersonalize();
            // 跳过时专业模式已在开关那一步通过免责声明确认，这里只保存状态。
            AppPrefs.setLanguage(this, langChoice);
            ThemeManager.setTheme(this, themeChoice);
            AppPrefs.setProMode(this, proMode);
            AppPrefs.setLegacyUi(this, legacyUi);
        } catch (Throwable diagErr) {
            Diag.w("OnboardingActivity", diagErr);
        }
        AppPrefs.setOnboardingDone(this, true);
        gotoMain();
    }

    private void next() {
        switch (step) {
            case 0:
                showStep(1);
                break;
            case 1:
                showStep(2);
                break;
            case 2:
                if (validateKey()) {
                    showStep(3);
                    startTest();
                }
                break;
            case 3:
                if (testState == 2) {
                    showStep(4);
                } else if (testState == 3) {
                    startTest(); // 失败重试
                }
                break;
            case 4:
                showStep(5);
                break;
            case 5:
                readPersonalize();
                showStep(6);
                break;
            case 6:
                finishOnboarding();
                break;
        }
    }

    private void showStep(int s) {
        final int previous = step;
        step = s;
        tvTestStatus = null;
        progTest = null;
        View v = buildStep(s);
        // 动态页里的卡片/文字是代码拼的，不会自动享受根布局那一次刷色。
        if (v != null) ThemeUtils.apply(v);
        transitionPage(v, s >= previous);
        if (tvStep != null) tvStep.setText(getString(R.string.onb_step_fmt, s + 1, 7));
        syncStepBar(s);
        if (content instanceof ScrollView) ((ScrollView) content).scrollTo(0, 0);
        if (tvLayout) requestTvFocus();
        try {
            getSharedPreferences("onboarding_tmp", MODE_PRIVATE).edit().putInt("step", s).apply();
        } catch (Throwable diagErr) { Diag.w("OnboardingActivity", diagErr); }

        // 引导全程允许跳过：设置密钥不是使用 App 的前置条件，用户可以先看看再回来填。
        boolean canSkip = s < 6;
        if (s == 6) {
            btnSkip.setVisibility(View.GONE);
            btnNext.setText(getString(R.string.onb_done_btn));
        } else {
            btnSkip.setVisibility(canSkip ? View.VISIBLE : View.GONE);
            btnNext.setText(s == 3 && testState == 3 ? getString(R.string.onb_retry) : getString(R.string.onb_next));
        }
    }

    /**
     * 换页动画：Material 的共享 X 轴 + 内容错峰。
     * 整页沿横向进出表达「前后关系」，页内标题、说明、控件再依次入场，读起来是一段连续的推进，
     * 而不是把一屏整块滑走。时长压在 400ms 内，来回点也不拖。
     */
    private void transitionPage(final View incoming, boolean forward) {
        if (stage == null) {
            if (incoming != null && content != null) content.addView(incoming);
            return;
        }
        // 上一段动画没走完就又被点了一次：只保留最后一页，避免叠出三层。
        while (stage.getChildCount() > 1) stage.removeViewAt(0);
        final View outgoing = stage.getChildCount() > 0 ? stage.getChildAt(0) : null;
        final int shift = dp(28);
        if (outgoing != null) {
            outgoing.animate().cancel();
            outgoing.animate()
                    .alpha(0f)
                    .translationX(forward ? -shift : shift)
                    .setDuration(150)
                    .setInterpolator(new AccelerateInterpolator())
                    .start();
        }
        if (incoming == null) {
            if (outgoing != null) stage.removeView(outgoing);
            return;
        }
        incoming.setAlpha(0f);
        incoming.setTranslationX(forward ? shift : -shift);
        stage.addView(incoming, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        final long base = outgoing == null ? 0 : 110;
        incoming.animate()
                .alpha(1f).translationX(0f)
                .setStartDelay(base)
                .setDuration(280)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();
        staggerIn(incoming, base + 30);

        if (outgoing != null) {
            stage.postDelayed(() -> {
                if (outgoing.getParent() == stage && stage.getChildCount() > 1) {
                    stage.removeView(outgoing);
                }
            }, 170);
        }
    }

    /** 页内元素依次入场：标题先到，正文与按钮跟上，间隔 26ms 就够看出层次。 */
    private void staggerIn(View page, long startDelay) {
        if (!(page instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) page;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(10));
            child.animate()
                    .alpha(1f).translationY(0f)
                    .setStartDelay(startDelay + i * 26L)
                    .setDuration(240)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    /** 宽屏左栏的品牌区：跟着主题换色，浅色下一层淡淡的强调色渐变。 */
    private void styleHero() {
        View hero = findViewById(R.id.onboarding_hero);
        if (hero == null) return;
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{ThemeUtils.accentContainer(this), ThemeUtils.cardBg(this)});
        bg.setCornerRadius(dp(26));
        hero.setBackground(bg);
    }

    private void animatePop(View v, long delay) {
        if (v == null) return;
        v.setAlpha(0f);
        v.setScaleX(0.6f);
        v.setScaleY(0.6f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setStartDelay(delay).setDuration(420)
                .setInterpolator(new OvershootInterpolator(1.2f))
                .start();
    }

    private LinearLayout page(String title, String subtitle) {
        return OnboardingPageScaffold.create(this, step, wideLayout, tvLayout, watchLayout,
                railSteps != null, title, subtitle);
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(ThemeUtils.textSecondary(this));
        t.setPadding(0, dp(10), 0, dp(6));
        return t;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ---- 6 个步骤 ----

    private void syncStepBar(int current) {
        if (railSteps != null) {
            // 平板只有左轨，顶部圆点不画。
            syncRail(current);
            return;
        }
        if (stepBar == null) return;
        stepBar.removeAllViews();
        for (int i = 0; i < 7; i++) {
            boolean active = i == current;
            boolean done = i < current;
            TextView dot = new TextView(this);
            dot.setText(done ? "✓" : String.valueOf(i + 1));
            dot.setTextSize(watchLayout ? 8 : 11);
            dot.setTypeface(null, android.graphics.Typeface.BOLD);
            dot.setGravity(Gravity.CENTER);
            int size = dp(watchLayout ? (active ? 20 : 18) : (active ? 28 : 24));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.leftMargin = dp(watchLayout ? 1 : 3);
            lp.rightMargin = dp(watchLayout ? 1 : 3);
            dot.setLayoutParams(lp);
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            bg.setColor(active ? ThemeUtils.accent(this)
                    : done ? ThemeUtils.accentContainer(this) : ThemeUtils.inputBg(this));
            dot.setBackground(bg);
            dot.setTextColor(active ? ThemeUtils.spec(this).onAccent
                    : done ? ThemeUtils.spec(this).onAccentContainer : ThemeUtils.textDisabled(this));
            stepBar.addView(dot);
        }
    }

    /** 电视 / 投影：系统 uiMode 与 Leanback 特性两者认一个即可。 */
    private boolean isTelevision() {
        int uiMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK;
        if (uiMode == Configuration.UI_MODE_TYPE_TELEVISION) return true;
        return getPackageManager().hasSystemFeature("android.software.leanback");
    }

    /** 平板左轨：七个步骤竖排，当前步高亮，已走过的打勾。 */
    private void buildRail() {
        if (railSteps == null) return;
        railSteps.removeAllViews();
        int[] titles = {R.string.onb_welcome_title, R.string.onb_provider_title, R.string.onb_key_title,
                R.string.onb_test_title, R.string.onb_perm_title, R.string.onb_pers_title,
                R.string.onb_done_title};
        for (int i = 0; i < titles.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(10), dp(9));

            TextView badge = new TextView(this);
            badge.setTextSize(11);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            badge.setGravity(Gravity.CENTER);
            row.addView(badge, new LinearLayout.LayoutParams(dp(24), dp(24)));

            TextView label = new TextView(this);
            label.setText(titles[i]);
            label.setTextSize(14);
            label.setMaxLines(1);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setPadding(dp(12), 0, 0, 0);
            row.addView(label, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(2);
            railSteps.addView(row, rlp);
        }
        syncRail(step);
    }

    private void syncRail(int current) {
        if (railSteps == null) return;
        for (int i = 0; i < railSteps.getChildCount(); i++) {
            View child = railSteps.getChildAt(i);
            if (!(child instanceof LinearLayout)) continue;
            LinearLayout row = (LinearLayout) child;
            TextView badge = (TextView) row.getChildAt(0);
            TextView label = (TextView) row.getChildAt(1);
            boolean active = i == current;
            boolean done = i < current;

            badge.setText(done ? "✓" : String.valueOf(i + 1));
            badge.setTextColor(active || done
                    ? ThemeUtils.spec(this).onAccent : ThemeUtils.textDisabled(this));
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            bg.setColor(active ? ThemeUtils.accent(this)
                    : done ? ThemeUtils.accentContainer(this) : ThemeUtils.inputBg(this));
            badge.setBackground(bg);

            label.setTextColor(active ? ThemeUtils.accent(this)
                    : done ? ThemeUtils.textPrimary(this) : ThemeUtils.textDisabled(this));
            label.setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);

            if (active) {
                android.graphics.drawable.GradientDrawable rowBg = new android.graphics.drawable.GradientDrawable();
                rowBg.setColor(ThemeUtils.accentContainer(this));
                rowBg.setCornerRadius(dp(14));
                row.setBackground(rowBg);
            } else {
                row.setBackground(null);
            }
        }
    }

    /** 电视上没法点按，焦点就是唯一的“手指”：放大当前焦点，别让人看不出选到了哪。 */
    private void prepareTvFocus() {
        View[] targets = {btnSkip, btnNext};
        for (View v : targets) {
            if (v == null) continue;
            v.setFocusable(true);
            v.setFocusableInTouchMode(false);
            TvFocus.bindFocusChangeListener(v, (view, hasFocus) -> view.animate()
                    .scaleX(hasFocus ? 1.05f : 1f)
                    .scaleY(hasFocus ? 1.05f : 1f)
                    .setDuration(120)
                    .start());
        }
    }

    private void requestTvFocus() {
        if (btnNext != null) btnNext.requestFocus();
    }

    private View featureRow(int iconRes, String title, String desc) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setBackgroundResource(R.drawable.bg_card_balance);
        row.addView(OnboardingPageScaffold.iconTile(this, iconRes), new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, 0, 0);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(14);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setTextColor(ThemeUtils.textPrimary(this));
        texts.addView(t);
        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextSize(12);
        d.setTextColor(ThemeUtils.textSecondary(this));
        texts.addView(d);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View buildStep(int s) {
        switch (s) {
            case 0: return buildWelcome();
            case 1: return buildProvider();
            case 2: return buildKey();
            case 3: return buildTest();
            case 4: return buildPermission();
            case 5: return buildPersonalize();
            case 6: return buildDone();
            default: return null;
        }
    }

    /** 应用风格的下拉选择行（替代原生 Spinner 的古老外观）。 */
    private TextView pickRow(LinearLayout root, String[] options, int selected) {
        TextView tv = new TextView(this);
        tv.setText(options[selected]);
        tv.setTextSize(15);
        tv.setTextColor(ThemeUtils.textPrimary(this));
        tv.setGravity(android.view.Gravity.CENTER_VERTICAL);
        tv.setPadding(dp(16), dp(12), dp(16), dp(12));
        tv.setMinHeight(dp(52));
        ThemeUtils.inputField(tv);
        android.graphics.drawable.Drawable chev = getDrawable(R.drawable.ic_chevron_down);
        if (chev != null) chev.setTint(ThemeUtils.textSecondary(this));
        tv.setCompoundDrawablesWithIntrinsicBounds(null, null, chev, null);
        tv.setCompoundDrawablePadding(dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        root.addView(tv, lp);
        return tv;
    }

    private View buildWelcome() {
        LinearLayout root = page(getString(R.string.onb_welcome_title), getString(R.string.onb_welcome_sub));

        FrameLayout hero = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable heroBg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{ThemeUtils.accentContainer(this), ThemeUtils.cardBg(this)});
        heroBg.setCornerRadius(dp(34));
        hero.setBackground(heroBg);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(126), dp(126));
        hlp.bottomMargin = dp(20);
        root.addView(hero, hlp);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        hero.addView(logo, new FrameLayout.LayoutParams(dp(82), dp(82), Gravity.CENTER));
        animatePop(hero, 60);

        addFeature(root, featureRow(R.drawable.ic_n_tune, getString(R.string.onb_welcome_f1_title),
                getString(R.string.onb_welcome_f1_desc, ProviderConfig.list().length)));
        addFeature(root, featureRow(R.drawable.ic_n_shield, getString(R.string.onb_welcome_f2_title),
                getString(R.string.onb_welcome_f2_desc)));
        addFeature(root, featureRow(R.drawable.ic_n_palette, getString(R.string.onb_welcome_f3_title),
                getString(R.string.onb_welcome_f3_desc)));
        return root;
    }

    private void addFeature(LinearLayout root, View row) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        root.addView(row, lp);
    }

    private View buildProvider() {
        LinearLayout root = page(getString(R.string.onb_provider_title), getString(R.string.onb_provider_sub));

        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackgroundResource(R.drawable.bg_card_balance);
        card.setOnClickListener(v -> {
            android.content.Intent it = new android.content.Intent(this, ProviderCenterActivity.class);
            it.putExtra(ProviderCenterActivity.EXTRA_CURRENT, providerId);
            startActivityForResult(it, REQ_PROVIDER_CENTER);
        });
        card.addView(ProviderVisuals.badge(this, providerId, 48));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(14), 0, 0, 0);
        TextView name = new TextView(this);
        name.setText(ProviderConfig.get(this, providerId).name);
        name.setTextSize(16);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setTextColor(ThemeUtils.textPrimary(this));
        texts.addView(name);
        TextView hint = new TextView(this);
        hint.setText(getString(R.string.onb_provider_pick_hint));
        hint.setTextSize(12);
        hint.setTextColor(ThemeUtils.textSecondary(this));
        texts.addView(hint);
        card.addView(texts, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextSize(26);
        arrow.setTextColor(ThemeUtils.textSecondary(this));
        card.addView(arrow);
        root.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView note = new TextView(this);
        note.setText(getString(R.string.onb_provider_note));
        note.setTextSize(12);
        note.setTextColor(ThemeUtils.textSecondary(this));
        note.setPadding(0, dp(14), 0, 0);
        root.addView(note);
        return root;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PROVIDER_CENTER && resultCode == RESULT_OK && data != null) {
            providerId = data.getIntExtra(ProviderCenterActivity.EXTRA_PICK, providerId);
            showStep(2);
        }
    }

    /** 与服务商匹配的 Key 提示，避免选了魔搭还显示 sk-；与服务商中心共用同一份映射。 */
    private String keyHintFor(int pid) {
        return KeyHints.forProvider(this, pid);
    }

    private View buildKey() {
        LinearLayout root = page(getString(R.string.onb_key_title), getString(R.string.onb_key_sub));

        etKey = new EditText(this);
        etKey.setHint(keyHintFor(providerId));
        etKey.setSingleLine(true);
        etKey.setTextSize(15);
        ThemeUtils.inputField(etKey);
        etKey.setTextColor(ThemeUtils.textPrimary(this));
        etKey.setHintTextColor(ThemeUtils.textSecondary(this));
        ThemeUtils.tintEditCursor(etKey, ThemeUtils.accent(this));
        etKey.setPadding(dp(14), dp(12), dp(14), dp(12));
        etKey.setMinHeight(dp(52));
        if (keyDraft == null) keyDraft = "";
        etKey.setText(keyDraft);
        etKey.setSelection(keyDraft.length());
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        root.addView(etKey, klp);

        return root;
    }

    /** 只校验 Key 是否填了；格式问题交给服务商返回，不再设本地算术题。 */
    private boolean validateKey() {
        String key = etKey.getText().toString().trim();
        if (key.isEmpty()) {
            toast(getString(R.string.h_054));
            return false;
        }
        keyDraft = key;
        apiKey = key;
        return true;
    }

    private View buildTest() {
        LinearLayout root = page(getString(R.string.onb_test_title), getString(R.string.onb_test_sub));

        progTest = new android.widget.ProgressBar(this);
        progTest.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(44), dp(44));
        plp.topMargin = dp(18);
        root.addView(progTest, plp);

        tvTestStatus = new TextView(this);
        tvTestStatus.setTextSize(15);
        tvTestStatus.setTextColor(ThemeUtils.textSecondary(this));
        tvTestStatus.setGravity(Gravity.CENTER);
        tvTestStatus.setPadding(dp(12), dp(18), dp(12), 0);
        root.addView(tvTestStatus);

        updateTestUi();
        return root;
    }

    private final java.util.concurrent.atomic.AtomicInteger testSeq =
            new java.util.concurrent.atomic.AtomicInteger();
    private RequestCancel activeTestCancel;

    private void cancelActiveTest() {
        testSeq.incrementAndGet();
        final RequestCancel old = activeTestCancel;
        activeTestCancel = null;
        if (old != null) old.cancel();
    }

    private void startTest() {
        testState = 1;
        testError = "";
        updateTestUi();
        final int seq = testSeq.incrementAndGet();
        final RequestCancel cancel = new RequestCancel();
        final RequestCancel previous = activeTestCancel;
        activeTestCancel = cancel;
        if (previous != null) previous.cancel();
        AppExecutors.io().execute(() -> {
            if (cancel.isCancelled()) return;
            try {
                ProviderConfig.BalanceResult r = NetworkClient.fetch(OnboardingActivity.this, providerId, apiKey, cancel);
                if (cancel.isCancelled()) return;
                runOnUiThread(() -> {
                    if (seq != testSeq.get() || cancel.isCancelled() || isFinishing() || isDestroyed()) return;
                    testState = 2;
                    testError = String.format(java.util.Locale.US, "%.2f %s", r.totalBalance, r.currency);
                    updateTestUi();
                    btnNext.setText(getString(R.string.onb_next));
                });
            } catch (Exception e) {
                if (RequestCancel.isCanceled(e) || cancel.isCancelled()) return;
                runOnUiThread(() -> {
                    if (seq != testSeq.get() || cancel.isCancelled() || isFinishing() || isDestroyed()) return;
                    testState = 3;
                    testError = ErrorText.message(OnboardingActivity.this, providerId, e);
                    updateTestUi();
                    btnNext.setText(getString(R.string.onb_retry));
                });
            }
        });
    }

    private void updateTestUi() {
        if (tvTestStatus == null) return;
        if (progTest != null) progTest.setVisibility(View.GONE);
        switch (testState) {
            case 1:
                if (progTest != null) progTest.setVisibility(View.VISIBLE);
                tvTestStatus.setText(getString(R.string.onb_connecting));
                tvTestStatus.setTextColor(ThemeUtils.textSecondary(this));
                break;
            case 2:
                tvTestStatus.setText(getString(R.string.onb_test_ok, testError));
                tvTestStatus.setTextColor(ThemeUtils.accent(this));
                break;
            case 3:
                tvTestStatus.setText(getString(R.string.onb_test_fail, testError));
                tvTestStatus.setTextColor(ThemeUtils.textPrimary(this));
                break;
        }
    }

    private View buildPermission() {
        LinearLayout root = page(getString(R.string.onb_perm_title), getString(R.string.onb_perm_sub));
        boolean notif = true;
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            notif = checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        final boolean overlay = android.provider.Settings.canDrawOverlays(this);
        TextView tvN = new TextView(this);
        tvN.setTextSize(15);
        tvN.setTextColor(ThemeUtils.textPrimary(this));
        tvN.setPadding(0, dp(10), 0, dp(10));
        tvN.setText(getString(R.string.label_value_fmt, getString(R.string.onb_perm_notif),
                getString(notif ? R.string.onb_perm_granted : R.string.onb_perm_denied)));
        if (!notif) {
            tvN.setClickable(true);
            tvN.setOnClickListener(v -> {
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 9002);
                }
            });
        }
        root.addView(tvN);
        TextView tvO = new TextView(this);
        tvO.setTextSize(15);
        tvO.setTextColor(ThemeUtils.textPrimary(this));
        tvO.setPadding(0, dp(10), 0, dp(10));
        tvO.setText(getString(R.string.label_value_fmt, getString(R.string.onb_perm_overlay),
                getString(overlay ? R.string.onb_perm_granted : R.string.onb_perm_denied)));
        if (!overlay) {
            tvO.setClickable(true);
            tvO.setOnClickListener(v -> {
                try {
                    startActivity(new android.content.Intent(
                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            android.net.Uri.parse("package:" + getPackageName())));
                } catch (Throwable diagErr) {
                    Diag.w("OnboardingActivity", diagErr);
                }
            });
        }
        root.addView(tvO);
        TextView tvTip = new TextView(this);
        tvTip.setTextSize(13);
        tvTip.setTextColor(ThemeUtils.textSecondary(this));
        tvTip.setPadding(0, dp(6), 0, dp(6));
        tvTip.setText(getString(R.string.onb_perm_tip));
        root.addView(tvTip);
        TextView btn = new TextView(this);
        btn.setTextSize(15);
        btn.setTextColor(ThemeUtils.accent(this));
        btn.setPadding(0, dp(16), 0, 0);
        btn.setText(getString(R.string.onb_perm_open));
        btn.setOnClickListener(v -> {
            try {
                // ACTION_APP_NOTIFICATION_SETTINGS 是 API 26+；Android 7 直接进系统设置
                android.content.Intent i = android.os.Build.VERSION.SDK_INT >= 26
                        ? new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())
                        : new android.content.Intent(android.provider.Settings.ACTION_SETTINGS);
                startActivity(i);
            } catch (Exception ex) {
                try { startActivity(new android.content.Intent(android.provider.Settings.ACTION_SETTINGS)); } catch (Exception diagErr) { Diag.w("OnboardingActivity", diagErr); }
            }
        });
        root.addView(btn);
        return root;
    }

    private View buildPersonalize() {
        LinearLayout root = page(getString(R.string.onb_pers_title), getString(R.string.onb_pers_sub));
        addLanguagePicker(root);
        addThemePicker(root);
        addProModeRow(root);
        addLegacyUiRow(root);
        ThemeUtils.tintSwitches(root);
        return root;
    }

    private void addLanguagePicker(LinearLayout root) {
        root.addView(label(getString(R.string.h_057)));
        final String[] langs = new String[]{getString(R.string.h_058), getString(R.string.h_059),
                "English", getString(R.string.h_060), getString(R.string.h_061),
                getString(R.string.lang_eo)};
        final int[] current = {langChoice >= 0 && langChoice < langs.length ? langChoice : 0};
        final TextView tvLang = pickRow(root, langs, current[0]);
        tvLang.setOnClickListener(v -> UiDialog.showPicker(this, getString(R.string.h_057),
                langs, current[0], pos -> {
                    if (pos < 0 || pos >= langs.length) return;
                    langChoice = pos;
                    current[0] = pos;
                    tvLang.setText(langs[pos]);
                    AppPrefs.setLanguage(OnboardingActivity.this, pos);
                    // 重建自己让新语言立刻生效；记下当前步，重建后回到原处（其他状态由 saved state 保留）。
                    getSharedPreferences("onboarding_tmp", MODE_PRIVATE).edit()
                            .putInt("step", step).apply();
                    recreate();
                }));
    }

    private void addThemePicker(LinearLayout root) {
        root.addView(label(getString(R.string.h_062)));
        final int[] ids = ThemeManager.visibleThemes();
        final String[] themes = new String[ids.length];
        int selected = 0;
        for (int i = 0; i < ids.length; i++) {
            themes[i] = ThemeManager.name(this, ids[i]);
            if (ids[i] == themeChoice) selected = i;
        }
        if (ids.length > 0) themeChoice = ids[selected];
        final int[] current = {selected};
        final TextView tvTheme = pickRow(root, themes, selected);
        tvTheme.setOnClickListener(v -> UiDialog.showPicker(this, getString(R.string.h_062),
                themes, current[0], pos -> {
                    if (pos < 0 || pos >= ids.length) return;
                    current[0] = pos;
                    themeChoice = ids[pos];
                    tvTheme.setText(themes[pos]);
                }));
    }

    private void addProModeRow(LinearLayout root) {
        LinearLayout proRow = new LinearLayout(this);
        proRow.setOrientation(LinearLayout.HORIZONTAL);
        proRow.setGravity(Gravity.CENTER_VERTICAL);
        proRow.setPadding(0, dp(16), 0, 0);

        LinearLayout proText = new LinearLayout(this);
        proText.setOrientation(LinearLayout.VERTICAL);
        TextView proTitle = new TextView(this);
        proTitle.setText(getString(R.string.onb_pro_title));
        proTitle.setTextSize(15);
        proTitle.setTextColor(ThemeUtils.textPrimary(this));
        proTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        proText.addView(proTitle);
        TextView proDesc = new TextView(this);
        proDesc.setText(getString(R.string.onb_pro_desc));
        proDesc.setTextSize(12);
        proDesc.setTextColor(ThemeUtils.textSecondary(this));
        proText.addView(proDesc);
        proRow.addView(proText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        swPro = new Switch(this);
        swPro.setChecked(proMode);
        // 专业模式开关处先弹免责声明，明确同意后才开启。
        swPro.setOnCheckedChangeListener((b, checked) -> {
            if (checked && !proMode) {
                swPro.setChecked(false);
                ProModeDisclaimer.showForEnable(OnboardingActivity.this, () -> {
                    proMode = true;
                    if (swPro != null) swPro.setChecked(true);
                });
                return;
            }
            proMode = checked;
        });
        proRow.addView(swPro);
        root.addView(proRow);
    }

    private void addLegacyUiRow(LinearLayout root) {
        LinearLayout uiRow = new LinearLayout(this);
        uiRow.setOrientation(LinearLayout.HORIZONTAL);
        uiRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        uiRow.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout uiText = new LinearLayout(this);
        uiText.setOrientation(LinearLayout.VERTICAL);
        TextView uiTitle = new TextView(this);
        uiTitle.setText(getString(R.string.onb_ui_title));
        uiTitle.setTextSize(15);
        uiTitle.setTextColor(ThemeUtils.textPrimary(this));
        uiTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        uiText.addView(uiTitle);
        TextView uiDesc = new TextView(this);
        uiDesc.setText(getString(R.string.onb_ui_desc));
        uiDesc.setTextSize(12);
        uiDesc.setTextColor(ThemeUtils.textSecondary(this));
        uiText.addView(uiDesc);
        uiRow.addView(uiText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        swLegacy = new Switch(this);
        swLegacy.setChecked(legacyUi);
        swLegacy.setText(getString(R.string.onb_ui_legacy));
        uiRow.addView(swLegacy);
        root.addView(uiRow);
    }

    private void readPersonalize() {
        // langChoice / themeChoice 已由下拉弹窗回调直接更新
        if (swPro != null) proMode = swPro.isChecked();
        if (swLegacy != null) legacyUi = swLegacy.isChecked();
        boolean validTheme = false;
        for (int id : ThemeManager.visibleThemes()) {
            if (id == themeChoice) {
                validTheme = true;
                break;
            }
        }
        if (!validTheme) themeChoice = ThemeManager.themeId(this);
    }

    private View buildDone() {
        LinearLayout root = page(getString(R.string.onb_done_title), getString(R.string.onb_done_sub));

        ImageView check = new ImageView(this);
        check.setImageResource(R.drawable.ic_check_circle);
        check.setColorFilter(ThemeUtils.accent(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(88), dp(88));
        lp.bottomMargin = dp(20);
        root.addView(check, lp);
        animatePop(check, 80);
        return root;
    }

    private void finishOnboarding() {
        // 保存 Key 与所选服务商（与 MainActivity 同一份存储）
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit()
                .putInt(KEY_PROVIDER, providerId)
                .putBoolean(KEY_AUTO_LOGIN, true)
                .apply();
        if (!CryptoManager.save(this, "provider_" + providerId + "_" + KEY_API_KEY, apiKey)) {
            android.widget.Toast.makeText(this, getString(R.string.key_save_failed),
                    android.widget.Toast.LENGTH_LONG).show();
        }

        // 保存个性化
        AppPrefs.setLanguage(this, langChoice);
        ThemeManager.setTheme(this, themeChoice);
        // 开关阶段已弹出免责声明确认，这里只保存状态。
        AppPrefs.setProMode(this, proMode);
        AppPrefs.setLegacyUi(this, legacyUi);

        AppPrefs.setOnboardingDone(this, true);
        gotoMain();
    }

    private void saveCustomProvider(String name, String url, int auth, String path) {
        String err = ProviderConfig.validateCustom(this, name, url, auth, path, "CNY");
        if (err != null) {
            toast(err);
            return;
        }
        CustomProviderStore.Item item = new CustomProviderStore.Item();
        item.name = name.trim();
        item.url = url.trim();
        item.auth = auth;
        item.currency = "CNY";
        item.path = path.trim();
        item.mode = AppPrefs.CUSTOM_MODE_SINGLE;
        int newId = CustomProviderStore.add(this, item);
        if (newId < 0) {
            toast(getString(R.string.custom_limit_reached));
            return;
        }
        providerId = newId;
        toast(getString(R.string.custom_saved) + name.trim());
        showStep(1); // 刷新下拉
    }

    private void showCustomProviderEditor() {
        UiDialog.showInput(this, getString(R.string.custom_title), getString(R.string.custom_name_hint),
                "", name -> {
            UiDialog.showInput(this, getString(R.string.custom_title), getString(R.string.custom_url_hint),
                    "", url -> {
                UiDialog.showPicker(this, getString(R.string.custom_auth),
                        new String[]{getString(R.string.custom_auth_bearer), getString(R.string.custom_auth_xkey)},
                        0, auth -> {
                    UiDialog.showInput(this, getString(R.string.h_050),
                            getString(R.string.custom_path_hint),
                            "", path -> {
                        saveCustomProvider(name, url, auth, path);
                    });
                });
            });
        });
    }

    private void toast(String msg) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show();
    }

    /** 首次进入引导页前先展示用户协议与隐私政策，不同意则直接退出。 */
    private void showAgreementOnce() {
        try {
            if (AppPrefs.isLegalAccepted(this)) {
                DevicePreflight.showTvReportOnce(this);
                return;
            }
            String body = getString(R.string.agreement_user) + "\n\n"
                    + getString(R.string.agreement_privacy);
            UiDialog.showConfirm(this,
                    getString(R.string.agreement_title),
                    body,
                    getString(R.string.agreement_agree),
                    getString(R.string.agreement_reject),
                    () -> {
                        AppPrefs.acceptLegal(this);
                        DevicePreflight.showTvReportOnce(this);
                    },
                    this::finish);
        } catch (Throwable diagErr) {
            Diag.w("OnboardingActivity", diagErr);
        }
    }

    @Override
    protected void onDestroy() {
        cancelActiveTest();
        super.onDestroy();
    }

}
