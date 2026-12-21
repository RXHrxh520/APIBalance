package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.ImageStore;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.service.FloatingWindowService;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

public class FloatBgPickerActivity extends Activity {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    private static final int REQ_PICK = 41;
    private ProgressBar progress;
    private TextView pickButton, resetButton;
    private ImageView preview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(ThemeManager.themeRes(this));
        super.onCreate(savedInstanceState);
        LinearLayout root = buildView();
        setContentView(root);
        Adaptive.applyRootContentWidth(this, 840);
        ThemeUtils.apply(root);
        loadPreview();
    }

    private LinearLayout buildView() {
        ThemeSpec spec = ThemeUtils.spec(this);
        int pad = dp(20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, 0, pad, pad);
        root.setBackgroundColor(spec.bg);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(0, dp(8), 0, dp(12));
        WindowInsetsUtil.applyTopInset(top);

        TextView back = new TextView(this);
        back.setText("←");
        back.setTextSize(26);
        back.setGravity(Gravity.CENTER);
        back.setTextColor(spec.accent);
        back.setPadding(dp(4), 0, dp(12), 0);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(dp(40), dp(44)));

        TextView title = new TextView(this);
        title.setText(getString(R.string.float_bg_title));
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(spec.textPrimary);
        top.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(top);

        TextView desc = new TextView(this);
        desc.setText(getString(R.string.float_bg_desc));
        desc.setTextSize(13);
        desc.setTextColor(spec.textSecondary);
        desc.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.bottomMargin = dp(14);
        root.addView(desc, dlp);

        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setClipToOutline(true);
        preview.setBackground(round(spec.input, 16));
        preview.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(150));
        plp.bottomMargin = dp(10);
        root.addView(preview, plp);

        progress = new ProgressBar(this);
        progress.setIndeterminate(true);
        progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(spec.accent));
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        prlp.gravity = Gravity.CENTER_HORIZONTAL;
        prlp.bottomMargin = dp(8);
        root.addView(progress, prlp);

        pickButton = action(getString(R.string.float_bg_pick), true);
        pickButton.setOnClickListener(v -> pickImage());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        blp.topMargin = dp(4);
        root.addView(pickButton, blp);

        resetButton = action(getString(R.string.float_bg_reset), false);
        resetButton.setOnClickListener(v -> {
            AppPrefs.setFloatBgUri(this, "");
            notifyService();
            finish();
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        rlp.topMargin = dp(10);
        root.addView(resetButton, rlp);
        return root;
    }

    private TextView action(String label, boolean primary) {
        ThemeSpec spec = ThemeUtils.spec(this);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(15);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setTextColor(primary ? spec.onAccent : spec.textPrimary);
        tv.setBackground(round(primary ? spec.accent : spec.input, 14));
        // 这两个按钮的颜色已经是最终值；再交给 ThemeUtils 按背景猜前景会把 深色主按钮上的白字刷成黑色，必须跳过二次刷色。
        tv.setTag(R.id.tag_theme_skip, Boolean.TRUE);
        tv.setClickable(true);
        tv.setFocusable(true);
        return tv;
    }

    /** 解码当前背景做预览；只在本地读文件，不上传。 */
    private void loadPreview() {
        final String path = ImageStore.localPathOf(AppPrefs.getFloatBgUri(this));
        if (path == null || path.trim().isEmpty()) return;
        AppExecutors.io().execute(() -> {
            final android.graphics.Bitmap bmp = BitmapFactory.decodeFile(path);
            if (bmp == null) return;
            runOnUiThread(() -> {
                if (isFinishing()) {
                    bmp.recycle();
                    return;
                }
                preview.setImageBitmap(bmp);
                preview.setVisibility(View.VISIBLE);
            });
        });
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (Throwable t) {
            // 没有 DocumentsUI 的 ROM 退回普通选择器
            Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
            fallback.setType("image/*");
            try {
                startActivityForResult(fallback, REQ_PICK);
            } catch (Throwable t2) {
                Toast.makeText(this, getString(R.string.float_bg_failed), Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        Toast.makeText(this, getString(R.string.float_bg_processing), Toast.LENGTH_SHORT).show();
        if (progress != null) progress.setVisibility(View.VISIBLE);
        if (pickButton != null) pickButton.setEnabled(false);
        if (resetButton != null) resetButton.setEnabled(false);
        AppExecutors.io().execute(() -> {
            try {
                String path = ImageStore.importImage(this, uri, "float_bg", 1600);
                runOnUiThread(() -> {
                    AppPrefs.setFloatBgUri(this, path);
                    Toast.makeText(this, getString(R.string.float_bg_saved), Toast.LENGTH_SHORT).show();
                    notifyService();
                    finish();
                });
            } catch (Throwable t) {
                runOnUiThread(() -> {
                    Toast.makeText(this, getString(R.string.float_bg_failed), Toast.LENGTH_LONG).show();
                    if (progress != null) progress.setVisibility(View.GONE);
                    if (pickButton != null) pickButton.setEnabled(true);
                    if (resetButton != null) resetButton.setEnabled(true);
                });
            }
        });
    }

    private void notifyService() {
        try {
            Intent i = new Intent(this, FloatingWindowService.class);
            i.setAction("float_bg");
            startService(i);
        } catch (Throwable diagErr) { Diag.w("FloatBgPickerActivity", diagErr); }
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusDp * getResources().getDisplayMetrics().density);
        return d;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
