/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.debug.ProQuiz;
import asia.rxh.apibalance.model.CustomProviderStore;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.net.NetworkClient;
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
    private int langChoice = 1;   // 0=跟随 1=中文 2=English 3=繁體 4=萌语
    private int themeChoice = AndroidThemeManager.THEME_MATERIAL_YOU;
    private boolean proMode = false;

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
        int lang = AppPrefs.getLanguage(base);
        if (lang >= 1 && lang <= 5) {
            android.content.res.Configuration cfg =
                    new android.content.res.Configuration(base.getResources().getConfiguration());
            if (lang == 2) cfg.setLocale(new java.util.Locale("en"));
            else if (lang == 3) cfg.setLocale(java.util.Locale.TRADITIONAL_CHINESE);
            else if (lang == 4) cfg.setLocale(java.util.Locale.forLanguageTag("zh-MEOW"));
            else if (lang == 5) cfg.setLocale(new java.util.Locale("eo"));
            else cfg.setLocale(new java.util.Locale("zh"));
            base = base.createConfigurationContext(cfg);
        }
        super.attachBaseContext(base);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applyThemeBeforeSuper();
        super.onCreate(savedInstanceState);

        if (AppPrefs.isOnboardingDone(this)) {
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

        wideLayout = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        tvLayout = isTelevision();
        watchLayout = Adaptive.isWatch(this);
        if (railSteps != null) {
            // 平板：左侧步骤轨取代顶部圆点，两处同时显示会重复。
            buildRail();
            if (stepBar != null) stepBar.setVisibility(View.GONE);
        }
        if (tvLayout) {
            View hint = findViewById(R.id.tv_onboard_tv_hint);
            if (hint != null) hint.setVisibility(View.VISIBLE);
            prepareTvFocus();
        }

        btnSkip.setOnClickListener(v -> skip());
        btnNext.setOnClickListener(v -> next());
        // 从设置重新引导时清空临时进度，从第一步开始。
        boolean fromStart = getIntent() != null && getIntent().getBooleanExtra("from_start", false);
        if (fromStart) {
            getSharedPreferences("onboarding_tmp", MODE_PRIVATE).edit().clear().apply();
            step = 0;
            providerId = ProviderConfig.PROVIDER_DEEPSEEK;
        }
        int resumeStep = fromStart ? 0
                : getSharedPreferences("onboarding_tmp", MODE_PRIVATE).getInt("step", 0);
        showStep(resumeStep);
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
            // 跳过时专业模式已经在开关那一步答过题，别再丢「待答题」给主界面
            AppPrefs.setProMode(this, proMode);
            AppPrefs.setPendingProQuiz(this, false);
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
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(8);
        if (wideLayout) {
            // 宽屏：正文左对齐并限宽。有左轨时算上轨道与分隔占位，避免 640dp 撑出容器。
            root.setGravity(Gravity.START);
            root.setPadding(pad, dp(4), pad, pad);
            int width;
            if (railSteps != null) {
                // 左轨 320 + 页面左右内边距 64 + 轨道右内边距 28 + 分隔线 1 + 分隔线右外边距 28
                int avail = getResources().getConfiguration().screenWidthDp - 441;
                // 窄一点的 expanded（840dp）上可用只有 400dp 左右，正文必须跟着收，不能写死 640
                width = Math.max(280, Math.min(avail, 640));
            } else {
                width = 560;
            }
            root.setLayoutParams(new FrameLayout.LayoutParams(dp(width),
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        } else {
            root.setGravity(Gravity.CENTER_HORIZONTAL);
            root.setPadding(pad, dp(12), pad, pad);
        }
        final int titleSize = tvLayout ? 30 : watchLayout ? 20 : wideLayout ? 24 : 26;
        final int subSize = tvLayout ? 16 : watchLayout ? 12 : 14;
        final int gravity = wideLayout ? Gravity.START : Gravity.CENTER;

        if (step > 0 && !watchLayout) {
            root.addView(iconTile(stepIcon(step)), new LinearLayout.LayoutParams(dp(54), dp(54)));
            View spacer = new View(this);
            root.addView(spacer, new LinearLayout.LayoutParams(1, dp(12)));
        }

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(ThemeUtils.textPrimary(this));
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitle.setTextSize(titleSize);
        tvTitle.setGravity(gravity);
        root.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(this);
            tvSub.setText(subtitle);
            tvSub.setTextSize(subSize);
            tvSub.setTextColor(ThemeUtils.textSecondary(this));
            tvSub.setGravity(gravity);
            tvSub.setPadding(0, dp(10), 0, dp(18));
            root.addView(tvSub);
        }
        return root;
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
            dot.setTextSize(11);
            dot.setTypeface(null, android.graphics.Typeface.BOLD);
            dot.setGravity(Gravity.CENTER);
            int size = dp(active ? 28 : 24);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.leftMargin = dp(3);
            lp.rightMargin = dp(3);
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
            v.setOnFocusChangeListener((view, hasFocus) -> view.animate()
                    .scaleX(hasFocus ? 1.05f : 1f)
                    .scaleY(hasFocus ? 1.05f : 1f)
                    .setDuration(120)
                    .start());
        }
    }

    private void requestTvFocus() {
        if (btnNext != null) btnNext.requestFocus();
    }

    private View iconTile(int res) {
        FrameLayout tile = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(ThemeUtils.accentContainer(this));
        bg.setCornerRadius(dp(17));
        tile.setBackground(bg);
        ImageView icon = new ImageView(this);
        icon.setImageResource(res);
        icon.setColorFilter(ThemeUtils.accent(this));
        tile.addView(icon, new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER));
        return tile;
    }

    private int stepIcon(int step) {
        switch (step) {
            case 1: return R.drawable.ic_n_globe;
            case 2: return R.drawable.ic_shield;
            case 3: return R.drawable.ic_n_tune;
            case 4: return R.drawable.ic_permission;
            case 5: return R.drawable.ic_n_palette;
            default: return R.drawable.ic_check_circle;
        }
    }

    private View featureRow(int iconRes, String title, String desc) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setBackgroundResource(R.drawable.bg_card_balance);
        row.addView(iconTile(iconRes), new LinearLayout.LayoutParams(dp(38), dp(38)));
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
        tv.setPadding(dp(16), 0, dp(16), 0);
        tv.setBackgroundResource(R.drawable.bg_input_field);
        android.graphics.drawable.Drawable chev = getDrawable(R.drawable.ic_chevron_down);
        if (chev != null) chev.setTint(ThemeUtils.textSecondary(this));
        tv.setCompoundDrawablesWithIntrinsicBounds(null, null, chev, null);
        tv.setCompoundDrawablePadding(dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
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
                getString(R.string.onb_welcome_f1_desc)));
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

    /** 与服务商匹配的 Key 提示，避免选了魔搭还显示 sk-。 */
    private String keyHintFor(int pid) {
        switch (pid) {
            case ProviderConfig.PROVIDER_VOLCENGINE: return getString(R.string.key_hint_volc);
            case ProviderConfig.PROVIDER_CODEX: return getString(R.string.key_hint_codex);
            case ProviderConfig.PROVIDER_KIMI_CODE: return getString(R.string.key_hint_kimi_code);
            case ProviderConfig.PROVIDER_GLM_CODE: return getString(R.string.key_hint_glm_code);
            case ProviderConfig.PROVIDER_ANTHROPIC: return getString(R.string.key_hint_anthropic);
            case ProviderConfig.PROVIDER_MODELSCOPE: return getString(R.string.key_hint_modelscope);
            case ProviderConfig.PROVIDER_SILICONFLOW: return getString(R.string.key_hint_siliconflow);
            case ProviderConfig.PROVIDER_OPENROUTER: return getString(R.string.key_hint_openrouter);
            case ProviderConfig.PROVIDER_STEPFUN: return getString(R.string.key_hint_stepfun);
            case ProviderConfig.PROVIDER_PPIO: return getString(R.string.key_hint_ppio);
            case ProviderConfig.PROVIDER_NOVITA: return getString(R.string.key_hint_novita);
            case ProviderConfig.PROVIDER_MIMO: return getString(R.string.key_hint_mimo);
            case ProviderConfig.PROVIDER_ZHIYUN: return getString(R.string.key_hint_zhiyun);
            case ProviderConfig.PROVIDER_WULIANG: return getString(R.string.key_hint_wuliang);
            case ProviderConfig.PROVIDER_ZAI: return getString(R.string.key_hint_zai);
            case ProviderConfig.PROVIDER_AIHUBMIX: return getString(R.string.key_hint_aihubmix);
            case ProviderConfig.PROVIDER_VERCEL: return getString(R.string.key_hint_vercel);
            case ProviderConfig.PROVIDER_OLLAMA: return getString(R.string.key_hint_ollama);
            default: return getString(R.string.key_hint_default);
        }
    }

    private View buildKey() {
        LinearLayout root = page(getString(R.string.onb_key_title), getString(R.string.onb_key_sub));

        etKey = new EditText(this);
        etKey.setHint(keyHintFor(providerId));
        etKey.setSingleLine(true);
        etKey.setTextSize(15);
        etKey.setBackgroundResource(R.drawable.bg_input_field);
        etKey.setTextColor(ThemeUtils.textPrimary(this));
        etKey.setHintTextColor(ThemeUtils.textSecondary(this));
        ThemeUtils.tintEditCursor(etKey, ThemeUtils.accent(this));
        etKey.setPadding(dp(14), 0, dp(14), 0);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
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

    private void startTest() {
        testState = 1;
        testError = "";
        updateTestUi();
        AppExecutors.io().execute(() -> {
            try {
                ProviderConfig.BalanceResult r = NetworkClient.fetch(OnboardingActivity.this, providerId, apiKey);
                runOnUiThread(() -> {
                    testState = 2;
                    testError = String.format(java.util.Locale.US, "%.2f %s", r.totalBalance, r.currency);
                    updateTestUi();
                    btnNext.setText(getString(R.string.onb_next));
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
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
        tvN.setText(getString(R.string.onb_perm_notif) + "：" + (notif ? getString(R.string.onb_perm_granted) : getString(R.string.onb_perm_denied)));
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
        tvO.setText(getString(R.string.onb_perm_overlay) + "：" + (overlay ? getString(R.string.onb_perm_granted) : getString(R.string.onb_perm_denied)));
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
                android.content.Intent i = new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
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

        root.addView(label(getString(R.string.h_057)));
        final String[] langs = new String[]{getString(R.string.h_058), getString(R.string.h_059),
                "English", getString(R.string.h_060), getString(R.string.h_061)};
        final TextView tvLang = pickRow(root, langs, langChoice);
        tvLang.setOnClickListener(v -> UiDialog.showPicker(this, getString(R.string.h_057),
                langs, langChoice, pos -> {
                    langChoice = pos;
                    tvLang.setText(langs[pos]);
                    AppPrefs.setLanguage(OnboardingActivity.this, pos);
                    // 重建自己让新语言立刻生效；记下当前步，重建后回到原处
                    getSharedPreferences("onboarding_tmp", MODE_PRIVATE).edit()
                            .putInt("step", step).apply();
                    recreate();
                }));

        root.addView(label(getString(R.string.h_062)));
        final String[] themes = AndroidThemeManager.names(this);
        final TextView tvTheme = pickRow(root, themes, themeChoice);
        tvTheme.setOnClickListener(v -> UiDialog.showPicker(this, getString(R.string.h_062),
                themes, themeChoice, pos -> {
                    themeChoice = pos;
                    tvTheme.setText(themes[pos]);
                }));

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
        // 专业模式开关处立即答题，答对后才开启。
        swPro.setOnCheckedChangeListener((b, checked) -> {
            if (checked && !proMode) {
                // 先退回关闭，答对了再打开
                swPro.setChecked(false);
                ProQuiz.start(OnboardingActivity.this,
                        () -> {
                            proMode = true;
                            swPro.setChecked(true);
                        }, null);
                return;
            }
            proMode = checked;
        });
        proRow.addView(swPro);
        root.addView(proRow);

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
        ThemeUtils.tintSwitches(root);
        return root;
    }

    private void readPersonalize() {
        // langChoice / themeChoice 已由下拉弹窗回调直接更新
        if (swPro != null) proMode = swPro.isChecked();
        if (swLegacy != null) legacyUi = swLegacy.isChecked();
        if (themeChoice < AndroidThemeManager.THEME_KITKAT) themeChoice = AndroidThemeManager.THEME_MATERIAL_YOU;
        if (themeChoice > AndroidThemeManager.THEME_MATERIAL_YOU) themeChoice = AndroidThemeManager.THEME_MATERIAL_YOU;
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
        AndroidThemeManager.set(this, themeChoice);
        // 开关阶段已答题，这里只保存状态。
        AppPrefs.setProMode(this, proMode);
        AppPrefs.setPendingProQuiz(this, false);
        AppPrefs.setLegacyUi(this, legacyUi);

        AppPrefs.setOnboardingDone(this, true);
        gotoMain();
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
                        String err = ProviderConfig.validateCustom(this,name, url, auth, path, "CNY");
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
                return;
            }
            String body = getString(R.string.agreement_user) + "\n\n"
                    + getString(R.string.agreement_privacy);
            UiDialog.showConfirm(this,
                    getString(R.string.agreement_title),
                    body,
                    getString(R.string.agreement_agree),
                    getString(R.string.agreement_reject),
                    () -> AppPrefs.acceptLegal(this),
                    this::finish);
        } catch (Throwable diagErr) {
            Diag.w("OnboardingActivity", diagErr);
        }
    }
}
