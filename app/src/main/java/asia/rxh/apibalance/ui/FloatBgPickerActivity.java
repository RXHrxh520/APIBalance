package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.ImageStore;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.service.FloatingWindowService;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 悬浮窗背景选择：统一页面骨架 + 预览卡片 + 列表行操作，保存失败/未授权时明确告知。 */
public class FloatBgPickerActivity extends Activity {

    private static final int REQ_PICK = 41;
    private ProgressBar progress;
    private ImageView preview;
    private TextView empty;
    private View pickRow;
    private View resetRow;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(ThemeManager.themeRes(this));
        super.onCreate(savedInstanceState);
        LinearLayout root = buildView();
        setContentView(root);
        ThemeUtils.applySystemBars(this);
        PageScaffold.install(this, root, getString(R.string.float_bg_title), v -> finish());
        ThemeUtils.apply(root);
        loadPreview();
    }

    private LinearLayout buildView() {
        ThemeSpec spec = ThemeUtils.spec(this);
        final int pad = dp(16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(spec.bg);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, pad, pad, dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView desc = new TextView(this);
        desc.setText(R.string.float_bg_desc);
        desc.setTextSize(13f);
        desc.setTextColor(spec.textSecondary);
        desc.setLineSpacing(dp(2), 1.12f);
        content.addView(desc);

        // 预览卡片：当前背景或空态，统一用卡片圆角，避免整页只有两个大色块按钮。
        FrameLayout previewCard = new FrameLayout(this);
        previewCard.setBackgroundResource(R.drawable.bg_card_balance);
        previewCard.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams pclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(190));
        pclp.topMargin = dp(14);
        pclp.bottomMargin = dp(12);
        content.addView(previewCard, pclp);

        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setClipToOutline(true);
        preview.setBackground(round(ThemeUtils.inputBg(this), 14));
        preview.setVisibility(View.GONE);
        previewCard.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = new TextView(this);
        empty.setText(R.string.float_bg_empty);
        empty.setTextSize(13f);
        empty.setTextColor(ThemeUtils.textSecondary(this));
        empty.setGravity(Gravity.CENTER);
        previewCard.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progress = new ProgressBar(this);
        progress.setIndeterminate(true);
        progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(spec.accent));
        progress.setVisibility(View.GONE);
        previewCard.addView(progress, new FrameLayout.LayoutParams(
                dp(36), dp(36), Gravity.CENTER));

        TextView hint = new TextView(this);
        hint.setText(R.string.float_bg_pending_hint);
        hint.setTextSize(12f);
        hint.setTextColor(ThemeUtils.textSecondary(this));
        hint.setLineSpacing(dp(2), 1.12f);
        hint.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable hintBg = new GradientDrawable();
        hintBg.setColor(ThemeUtils.inputBg(this));
        hintBg.setCornerRadius(dp(12));
        hint.setBackground(hintBg);
        boolean ready = AppPrefs.isFloatWin(this) && FloatingWindowService.hasOverlayPermission(this);
        hint.setVisibility(ready ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(12);
        content.addView(hint, hlp);

        UiKit.Row pick = UiKit.row(this, R.drawable.ic_image, UiKit.PALETTE[0],
                getString(R.string.float_bg_pick), null, null, true);
        pick.view.setId(R.id.fbg_pick);
        pickRow = pick.view;
        UiKit.clickable(pick.view, v -> pickImage());
        content.addView(pick.view, UiKit.cardLp(this, 10));

        UiKit.Row reset = UiKit.row(this, R.drawable.ic_autorenew, UiKit.PALETTE[3],
                getString(R.string.float_bg_reset), null, null, true);
        reset.view.setId(R.id.fbg_reset);
        resetRow = reset.view;
        UiKit.clickable(reset.view, v -> {
            AppPrefs.setFloatBgUri(this, "");
            notifyService();
            Toast.makeText(this, getString(R.string.float_bg_reset_done), Toast.LENGTH_SHORT).show();
            finish();
        });
        content.addView(reset.view, UiKit.cardLp(this, 0));

        return root;
    }

    /** 解码当前背景做预览；只在本地读文件，不上传。 */
    private void loadPreview() {
        final String path = ImageStore.localPathOf(AppPrefs.getFloatBgUri(this));
        if (path == null || path.trim().isEmpty()) return;
        AppExecutors.io().execute(() -> {
            final Bitmap bmp = decodePreview(path);
            if (bmp == null) return;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    bmp.recycle();
                    return;
                }
                preview.setImageBitmap(bmp);
                preview.setVisibility(View.VISIBLE);
                if (empty != null) empty.setVisibility(View.GONE);
            });
        });
    }

    private Bitmap decodePreview(String path) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int sample = 1;
            int longSide = Math.max(bounds.outWidth, bounds.outHeight);
            while (longSide / (sample * 2) > 1080) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, opts);
        } catch (Throwable t) {
            Diag.w("FloatBgPickerActivity.preview", t);
            return null;
        }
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
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        Toast.makeText(this, getString(R.string.float_bg_processing), Toast.LENGTH_SHORT).show();
        if (progress != null) progress.setVisibility(View.VISIBLE);
        if (pickRow != null) pickRow.setEnabled(false);
        if (resetRow != null) resetRow.setEnabled(false);
        AppExecutors.io().execute(() -> {
            try {
                final String path = ImageStore.importImage(this, uri, "float_bg", 1600);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    AppPrefs.setFloatBgUri(this, path);
                    boolean active = AppPrefs.isFloatWin(this)
                            && FloatingWindowService.hasOverlayPermission(this);
                    if (active) {
                        notifyService();
                        Toast.makeText(this, getString(R.string.float_bg_saved), Toast.LENGTH_SHORT).show();
                    } else {
                        // 未开启悬浮球或没授权时绝不假装“已更新”，明确告诉用户背景已保存但尚未生效。
                        Toast.makeText(this, getString(R.string.float_bg_saved_pending), Toast.LENGTH_LONG).show();
                    }
                    finish();
                });
            } catch (Throwable t) {
                Diag.w("FloatBgPickerActivity.import", t);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, getString(R.string.float_bg_failed), Toast.LENGTH_LONG).show();
                    if (progress != null) progress.setVisibility(View.GONE);
                    if (pickRow != null) pickRow.setEnabled(true);
                    if (resetRow != null) resetRow.setEnabled(true);
                });
            }
        });
    }

    private void notifyService() {
        if (!AppPrefs.isFloatWin(this)) return;
        if (!FloatingWindowService.hasOverlayPermission(this)) return;
        FloatingWindowService.startSafely(this, "float_bg");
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
