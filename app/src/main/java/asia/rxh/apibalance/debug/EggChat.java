package asia.rxh.apibalance.debug;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 彩蛋：连续点击「我的」页面上的 DeepSeek 小图标 5 次后出现的对话。 */
public final class EggChat {

    private static final long TYPING_MS = 750L;
    private static final long GAP_MS = 380L;
    private static final int ONLINE_COLOR = 0xFF10B981;
    private static final int TYPING_COLOR = 0xFF9CA3AF;

    private final Activity act;
    private final Dialog dialog;
    private final LinearLayout transcript;
    private final LinearLayout options;
    private final TextView status;
    private final View statusDot;
    private final ScrollView scroll;
    private final Handler handler = new Handler(Looper.getMainLooper());
    /** 同一时间只允许一个彩蛋窗口，反复点不会叠出一堆。 */
    private static boolean showing = false;
    /** 对话框是否还活着；关掉之后所有延时回调直接作废。 */
    private volatile boolean alive = true;

    /** 把彩蛋的内部状态打回初始（调试页用）。 */
    public static void resetState() {
        showing = false;
    }

    private EggChat(Activity act) {
        this.act = act;
        dialog = new Dialog(act);
        int cardColor = ThemeUtils.cardBg(act);
        int fieldColor = ThemeUtils.sectionBg(act);
        int accent = ThemeUtils.accent(act);
        float radius20 = dp(20);
        float radius18 = dp(18);

        FrameLayout outside = new FrameLayout(act);
        outside.setBackgroundColor(Color.TRANSPARENT);
        outside.setPadding(dp(16), dp(12), dp(16), dp(12));
        WindowInsetsUtil.applyBottomInset(outside);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(cardColor, radius20, 0, 0));
        card.setElevation(dp(10));
        card.setClipToOutline(true);

        // ---------- 头部 ----------
        LinearLayout header = new LinearLayout(act);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(10), dp(14));
        header.setBackgroundColor(cardColor);

        ImageView icon = new ImageView(act);
        icon.setImageResource(R.drawable.ic_deepseek);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setShape(GradientDrawable.OVAL);
        iconBg.setColor(ThemeUtils.accentContainer(act));
        icon.setBackground(iconBg);
        icon.setClipToOutline(true);
        header.addView(icon, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout titles = new LinearLayout(act);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(12), 0, 0, 0);
        TextView name = new TextView(act);
        name.setText(act.getString(R.string.egg_title));
        name.setTextSize(16f);
        name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        name.setTextColor(ThemeUtils.textPrimary(act));
        titles.addView(name);
        LinearLayout stateRow = new LinearLayout(act);
        stateRow.setOrientation(LinearLayout.HORIZONTAL);
        stateRow.setGravity(Gravity.CENTER_VERTICAL);
        stateRow.setPadding(0, dp(2), 0, 0);
        statusDot = new View(act);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(ONLINE_COLOR);
        statusDot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(7), dp(7));
        dotLp.rightMargin = dp(5);
        stateRow.addView(statusDot, dotLp);
        status = new TextView(act);
        status.setTextSize(11.5f);
        status.setTextColor(ThemeUtils.textSecondary(act));
        status.setText(act.getString(R.string.egg_online));
        stateRow.addView(status);
        titles.addView(stateRow);
        header.addView(titles, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView restart = headerAction(act.getString(R.string.egg_restart));
        restart.setOnClickListener(v -> restartChat());
        header.addView(restart, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        TextView close = headerAction("✕");
        close.setContentDescription(act.getString(R.string.dlg_cancel));
        close.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        closeLp.leftMargin = dp(2);
        header.addView(close, closeLp);
        card.addView(header);

        View line = new View(act);
        line.setBackgroundColor(ThemeUtils.divider(act));
        card.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // ---------- 消息区 ----------
        scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(fieldColor);
        scroll.setClipToPadding(false);
        scroll.setPadding(dp(4), dp(4), dp(4), dp(6));
        transcript = new LinearLayout(act);
        transcript.setOrientation(LinearLayout.VERTICAL);
        transcript.setPadding(dp(8), dp(6), dp(8), dp(6));
        scroll.addView(transcript);
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View line2 = new View(act);
        line2.setBackgroundColor(ThemeUtils.divider(act));
        card.addView(line2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // ---------- 选项区 ----------
        options = new LinearLayout(act);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPadding(dp(16), dp(10), dp(16), dp(14));
        options.setBackgroundColor(cardColor);
        card.addView(options, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        outside.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        dialog.setContentView(outside);

        // 弹出后 700ms 内禁止点击外部关闭，避免连续点击误关。
        dialog.setCanceledOnTouchOutside(false);
        handler.postDelayed(() -> {
            try {
                dialog.setCanceledOnTouchOutside(true);
            } catch (Throwable diagErr) {
                Diag.w("EggChat", diagErr);
            }
        }, 700L);
        dialog.setOnDismissListener(d -> {
            showing = false;
            alive = false;
            // 关闭时清空延时任务，防止旧任务操作新对话框。
            handler.removeCallbacksAndMessages(null);
        });

        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        // 卡片高度收在屏幕 70% 以内，太矮或太扁时留出上下呼吸空间
        int screenH = act.getResources().getDisplayMetrics().heightPixels;
        card.post(() -> {
            try {
                int maxH = Math.min((int) (screenH * 0.72f), dp(620));
                ViewGroup.LayoutParams lp = card.getLayoutParams();
                lp.height = Math.max(dp(360), maxH);
                card.setLayoutParams(lp);
            } catch (Throwable ignored) {
            }
        });
        // 让 accent 等变量不至于被优化警告
        if (accent == 0 && radius18 == 0) android.util.Log.d("EggChat", "");
    }

    private TextView headerAction(String label) {
        TextView tv = new TextView(act);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setTextColor(ThemeUtils.textSecondary(act));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setPadding(dp(10), 0, dp(10), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ThemeUtils.inputBg(act));
        bg.setCornerRadius(dp(17));
        tv.setBackground(bg);
        tv.setClickable(true);
        return tv;
    }

    public static void show(Activity act) {
        if (act == null || showing) return;
        showing = true;
        try {
            new EggChat(act).start();
        } catch (Throwable ignored) {
            showing = false;
        }
    }

    /** 打开：有记录就先恢复，没有才从头演。 */
    private void start() {
        animateIn();
        String log = "";
        try {
            // 打开就把重复的记录清掉，别攒成一份像微信聊天记录一样的东西
            AppPrefs.dedupeEggLog(act);
            log = AppPrefs.getEggLog(act);
        } catch (Throwable diagErr) {
            Diag.w("EggChat", diagErr);
        }
        if (log != null && !log.isEmpty()) {
            for (String line : log.split("\u0002")) {
                int i = line.indexOf('\u0001');
                if (i < 0) continue;
                bubble(line.substring(i + 1), "1".equals(line.substring(0, i)));
            }
            bot(getString(R.string.egg_resume), () -> { });
            return;
        }
        replay();
    }

    /** 清空当前对话和本地记录，从第一条重新开始。 */
    private void restartChat() {
        try {
            handler.removeCallbacksAndMessages(null);
            if (transcript != null) transcript.removeAllViews();
            if (options != null) options.removeAllViews();
            AppPrefs.clearEggLog(act);
            replay();
        } catch (Throwable diagErr) {
            Diag.w("EggChat", diagErr);
        }
    }

    private void replay() {
        try {
            AppPrefs.clearEggLog(act);
        } catch (Throwable diagErr) {
            Diag.w("EggChat", diagErr);
        }
        handler.postDelayed(() -> { if (!alive) return; bot(getString(R.string.egg_1), () ->
                bot(getString(R.string.egg_2), () ->
                        bot(getString(R.string.egg_3), () ->
                                bot(getString(R.string.egg_4), this::askBloat)))); }, 260L);
    }

    /** 弹出来的时候淡入 + 轻微放大，别那么生硬。 */
    private void animateIn() {
        try {
            dialog.show();
            Window w = dialog.getWindow();
            if (w != null) {
                w.setWindowAnimations(0);
                w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            }
            View deco = w == null ? null : w.getDecorView();
            if (deco != null) {
                deco.setAlpha(0f);
                deco.setScaleX(0.96f);
                deco.setScaleY(0.96f);
                deco.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start();
            }
        } catch (Throwable diagErr) {
            Diag.w("EggChat", diagErr);
        }
    }

    private String getString(int id) {
        return act.getString(id);
    }

    private void askBloat() {
        choose(new String[]{getString(R.string.egg_yes), getString(R.string.egg_no)}, which -> {
            if (which == 0) {
                bot(getString(R.string.egg_5), this::goOffline);
            } else {
                bot(getString(R.string.egg_6), () ->
                        bot(getString(R.string.egg_7), () ->
                                bot(getString(R.string.egg_8), () ->
                                        bot(getString(R.string.egg_9), this::askAlthough))));
            }
        });
    }

    private void askAlthough() {
        choose(new String[]{getString(R.string.egg_10)}, which ->
                bot(getString(R.string.egg_11), this::askFarewell));
    }

    private void askFarewell() {
        choose(new String[]{getString(R.string.egg_14), getString(R.string.egg_15),
                getString(R.string.egg_16)}, which -> {
            if (which == 2) {
                bot(getString(R.string.egg_12), this::grantTheme);
            } else {
                goOffline();
            }
        });
    }

    /** 最后一条线：偷偷送一个粉粉的隐藏主题。 */
    private void grantTheme() {
        handler.postDelayed(() -> {
            try {
                AppPrefs.setPink(act, true);
                ThemePrefs.setStyle(act, ThemePrefs.STYLE_PINK);
                android.widget.Toast.makeText(act, getString(R.string.egg_theme_added),
                        android.widget.Toast.LENGTH_LONG).show();
            } catch (Throwable diagErr) {
                Diag.w("EggChat", diagErr);
            }
            goOffline();
        }, GAP_MS);
    }

    private void goOffline() {
        setStatus(getString(R.string.egg_offline), TYPING_COLOR);
    }

    private void setStatus(String text, int color) {
        status.setText(text);
        try {
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(color);
            statusDot.setBackground(dotBg);
        } catch (Throwable ignored) {
        }
    }

    private void bot(final String text, final Runnable next) {
        setStatus(getString(R.string.egg_typing), TYPING_COLOR);
        handler.postDelayed(() -> {
            if (!alive) return;
            bubble(text, false);
            setStatus(getString(R.string.egg_online), ONLINE_COLOR);
            if (next != null) handler.postDelayed(() -> {
                if (alive) next.run();
            }, GAP_MS);
        }, TYPING_MS);
    }

    private void me(String text) {
        bubble(text, true);
    }

    private void bubble(String text, boolean mine) {
        int accent = ThemeUtils.accent(act);
        int cardColor = ThemeUtils.cardBg(act);

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(mine ? Gravity.END : Gravity.START);
        row.setPadding(0, dp(6), 0, 0);

        ImageView avatar = new ImageView(act);
        avatar.setImageResource(mine ? R.drawable.ic_dev_avatar_default : R.drawable.ic_deepseek_fish);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable avatarBg = new GradientDrawable();
        avatarBg.setShape(GradientDrawable.OVAL);
        avatarBg.setColor(mine ? ThemeUtils.inputBg(act) : ThemeUtils.accentContainer(act));
        avatar.setBackground(avatarBg);
        avatar.setClipToOutline(true);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(30), dp(30));
        ap.leftMargin = dp(6);
        ap.rightMargin = dp(6);
        ap.topMargin = dp(2);

        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextSize(14f);
        tv.setLineSpacing(dp(2), 1.0f);
        tv.setTextColor(mine ? Color.WHITE : ThemeUtils.textPrimary(act));
        tv.setPadding(dp(13), dp(9), dp(13), dp(9));
        tv.setMaxWidth((int) (act.getResources().getDisplayMetrics().widthPixels * 0.66f));
        float r15 = dp(15), r5 = dp(5);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(mine ? accent : cardColor);
        // 靠头像那一侧的上角收尖，像聊天气泡的尾巴
        bg.setCornerRadii(mine
                ? new float[]{r15, r15, r5, r5, r15, r15, r15, r15}
                : new float[]{r5, r5, r15, r15, r15, r15, r15, r15});
        if (!mine) bg.setStroke(dp(1), ThemeUtils.divider(act));
        tv.setBackground(bg);
        tv.setElevation(dp(1));
        tv.setClipToOutline(false);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(1);

        if (mine) {
            row.addView(tv, lp);
            row.addView(avatar, ap);
        } else {
            row.addView(avatar, ap);
            row.addView(tv, lp);
        }
        transcript.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setAlpha(0f);
        row.setTranslationY(dp(10));
        row.animate().alpha(1f).translationY(0f).setDuration(180).start();
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        try {
            AppPrefs.appendEggLog(act, mine, text);
        } catch (Throwable diagErr) {
            Diag.w("EggChat", diagErr);
        }
    }

    /** 用户可选项：整行圆角按钮，点了以后隐藏按钮并把这句话当成用户消息发出去。 */
    private void choose(final String[] labels, final java.util.function.IntConsumer cb) {
        options.removeAllViews();
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView b = new TextView(act);
            b.setText(labels[i]);
            b.setTextSize(13.5f);
            b.setTextColor(ThemeUtils.onAccentContainer(act));
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(14), dp(10), dp(14), dp(10));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(ThemeUtils.accentContainer(act));
            bg.setCornerRadius(dp(14));
            b.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.topMargin = dp(8);
            b.setLayoutParams(lp);
            b.setClickable(true);
            b.setOnClickListener(v -> {
                options.removeAllViews();
                me(labels[idx]);
                if (cb != null) handler.postDelayed(() -> cb.accept(idx), GAP_MS);
            });
            options.addView(b);
        }
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private GradientDrawable round(int color, float radius, int strokeW, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        if (strokeW > 0) g.setStroke(strokeW, strokeColor);
        return g;
    }

    private int dp(int v) {
        return (int) (v * act.getResources().getDisplayMetrics().density);
    }
}
