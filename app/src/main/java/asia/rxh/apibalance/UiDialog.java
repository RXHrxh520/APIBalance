package asia.rxh.apibalance;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 自定义 UI 弹窗：圆角卡片风格，替代系统 AlertDialog。
 * 支持：单选列表 / 双按钮确认 / 文本输入。
 */
public final class UiDialog {

    /** 全局唯一弹窗：新弹窗出现前先关掉旧的，避免层层堆叠导致界面点不动。 */
    private static android.app.Dialog activeDialog;

    private static void dismissActive() {
        try {
            if (activeDialog != null && activeDialog.isShowing()) activeDialog.dismiss();
        } catch (Throwable ignored) {
        }
        activeDialog = null;
    }


    private UiDialog() {
    }

    public interface OnPickListener {
        void onPick(int index);
    }

    public interface OnConfirmListener {
        void onConfirm();
    }

    /** 单选项列表：当前值用 selected 标出；纯操作列表请用 showActions。 */
    public static void showPicker(Context ctx, String title, String[] options, int selected, OnPickListener l) {
        showPickerWithDesc(ctx, title, null, options, selected, l);
    }

    /** 纯操作列表：不默认选中任何一项，避免每个弹窗第一行都亮着。 */
    public static void showActions(Context ctx, String title, String description,
                                   String[] options, OnPickListener l) {
        showPickerWithDesc(ctx, title, description, options, -1, l);
    }

    /** 单选列表弹窗（带使用说明：在标题下显示一行灰字）。 */
    public static void showPickerWithDesc(Context ctx, String title, String description,
                                          String[] options, int selected, OnPickListener l) {
        Dialog d = baseDialog(ctx);
        TextView titleView = d.findViewById(R.id.dialog_title);
        TextView msg = d.findViewById(R.id.dialog_message);
        if (description != null && !description.isEmpty()) {
            msg.setText(description);
            msg.setVisibility(View.VISIBLE);
        }
        LinearLayout opts = d.findViewById(R.id.dialog_options);
        // 最后一项滚到底时也要有下边距，否则 23:00/24:00 这类末项会被圆角裁掉。
        opts.setPadding(0, 0, 0, dp(ctx, 12));
        titleView.setText(title);

        // ScrollView 本身没有 maxHeight；静音时段 24 项要手动限制高度，
        // 否则弹窗仍会被内容撑出屏幕，只看得到前 12:00。
        // 超过 12 项的小时列表改成三列网格，24 个整点一屏可见，
        // 不再需要用户猜“是不是只能选到 12:00”。
        final boolean grid = options.length > 12;
        final int gridCols = 3;
        android.view.ViewParent optionParent = opts.getParent();
        if (optionParent instanceof android.widget.ScrollView) {
            android.widget.ScrollView sv = (android.widget.ScrollView) optionParent;
            android.view.ViewGroup.LayoutParams slp = sv.getLayoutParams();
            int rows = grid ? (options.length + gridCols - 1) / gridCols : options.length;
            int rowH = grid ? dp(ctx, 42) : dp(ctx, 48);
            slp.height = Math.min(dp(ctx, 420),
                    Math.max(dp(ctx, 52), rows * rowH + dp(ctx, 16)));
            sv.setLayoutParams(slp);
        }

        View selectedRow = null;
        LinearLayout gridLine = null;
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(ctx, grid ? 8 : 14), dp(ctx, grid ? 8 : 12),
                    dp(ctx, grid ? 8 : 14), dp(ctx, grid ? 8 : 12));
            // 未选中项只保留点击波纹，不再整行套一层淡紫 input_bg。
            // 这样“操作列表”与“当前值选择”在视觉上能区分开。
            row.setBackgroundResource(R.drawable.bg_ripple_24);
            LinearLayout.LayoutParams lp = grid
                    ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (grid) {
                if (i % gridCols != 0) lp.leftMargin = dp(ctx, 4);
                if (i >= gridCols) lp.topMargin = dp(ctx, 4);
            } else if (i > 0) {
                lp.topMargin = dp(ctx, 6);
            }
            row.setLayoutParams(lp);

            TextView tv = new TextView(ctx);
            tv.setText(options[i]);
            tv.setTextSize(15);
            // 行是 baseDialog 之后动态加的，不能再取静态 @color，否则深色主题下会黑字黑底。
            tv.setTextColor(ThemeUtils.textPrimary(ctx));
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tv.setLayoutParams(tvLp);
            if (grid) tv.setGravity(Gravity.CENTER);
            row.addView(tv);

            // 只有明确传入当前值时才高亮；-1 表示纯操作列表，不预选。
            if (selected >= 0 && i == selected) {
                // 选中行是浅色容器，文字必须用容器上的对比色；继续用 accent 会出现
                // 粉字压粉底、紫字压紫底，实际不可读。
                tv.setTextColor(ThemeUtils.onAccentContainer(ctx));
                tv.setTypeface(null, android.graphics.Typeface.BOLD);
                android.graphics.drawable.GradientDrawable sel =
                        new android.graphics.drawable.GradientDrawable();
                sel.setColor(ThemeUtils.accentContainer(ctx));
                sel.setCornerRadius(12 * ctx.getResources().getDisplayMetrics().density);
                row.setBackground(sel);
                selectedRow = row;
            }

            final Dialog fd = d;
            row.setOnClickListener(v -> {
                if (l != null) l.onPick(idx);
                fd.dismiss();
            });
            if (grid) {
                if (i % gridCols == 0) {
                    gridLine = new LinearLayout(ctx);
                    gridLine.setOrientation(LinearLayout.HORIZONTAL);
                    opts.addView(gridLine, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                gridLine.addView(row);
            } else {
                opts.addView(row);
            }
        }

        TextView neg = d.findViewById(R.id.dialog_negative);
        neg.setVisibility(View.GONE);
        d.findViewById(R.id.dialog_positive).setVisibility(View.GONE);
        // 24 个整点的列表必须自动滚到当前值，否则默认 23:00 时打开看到的是 0:00–12:00，
        // 会被误判成“最多只能选到 12:00”。
        if (selectedRow != null) {
            final View target = selectedRow;
            opts.post(() -> {
                android.view.ViewParent p = opts.getParent();
                while (p != null && !(p instanceof android.widget.ScrollView)) p = p.getParent();
                if (p instanceof android.widget.ScrollView) {
                    ((android.widget.ScrollView) p).smoothScrollTo(0, target.getTop());
                }
            });
        }
        showSafely(d);
    }

    /** 双按钮确认弹窗（可带 message）。 */
    public static void showConfirm(Context ctx, String title, String message,
                                   String posText, String negText,
                                   OnConfirmListener pos, OnConfirmListener neg) {
        // 没传取消文案的，一律补一个「取消」，避免弹窗只能点确定
        if (negText == null || negText.trim().isEmpty()) {
            negText = ctx.getString(R.string.dlg_cancel);
        }
        Dialog d = baseDialog(ctx);
        TextView titleView = d.findViewById(R.id.dialog_title);
        TextView msg = d.findViewById(R.id.dialog_message);
        TextView posBtn = d.findViewById(R.id.dialog_positive);
        TextView negBtn = d.findViewById(R.id.dialog_negative);
        titleView.setText(title);
        if (message != null) {
            msg.setText(message);
            msg.setVisibility(View.VISIBLE);
        }
        if (posText != null) posBtn.setText(posText);
        if (negText != null) negBtn.setText(negText);
        posBtn.setOnClickListener(v -> {
            if (pos != null) pos.onConfirm();
            d.dismiss();
        });
        negBtn.setOnClickListener(v -> {
            if (neg != null) neg.onConfirm();
            d.dismiss();
        });
        showSafely(d);
    }

    /** 纯信息弹窗：只有一个「知道了」，用于查看协议、说明等长文本。 */
    public static void showInfo(Context ctx, String title, String message) {
        Dialog d = baseDialog(ctx);
        TextView titleView = d.findViewById(R.id.dialog_title);
        TextView msg = d.findViewById(R.id.dialog_message);
        TextView posBtn = d.findViewById(R.id.dialog_positive);
        TextView negBtn = d.findViewById(R.id.dialog_negative);
        titleView.setText(title);
        if (message != null) {
            msg.setText(message);
            msg.setVisibility(View.VISIBLE);
        }
        posBtn.setText(ctx.getString(R.string.update_notice_ok));
        negBtn.setVisibility(View.GONE);
        posBtn.setOnClickListener(v -> d.dismiss());
        showSafely(d);
    }

    /** 文本输入弹窗（单输入框）。 */
    public static void showInput(Context ctx, String title, String hint, String initial,
                                 final OnInputListener l) {
        showInputWithDesc(ctx, title, null, hint, initial, l);
    }

    /** 文本输入弹窗（带使用说明）。 */
    public static void showInputWithDesc(Context ctx, String title, String description,
                                         String hint, String initial, final OnInputListener l) {
        showInputWithDesc(ctx, title, description, hint, initial, l, false);
    }

    /** 密码输入：与普通文本相同，但输入内容以圆点遮罩。 */
    public static void showPasswordWithDesc(Context ctx, String title, String description,
                                            String hint, String initial, final OnInputListener l) {
        showInputWithDesc(ctx, title, description, hint, initial, l, true);
    }

    private static void showInputWithDesc(Context ctx, String title, String description,
                                          String hint, String initial, final OnInputListener l,
                                          boolean password) {
        Dialog d = baseDialog(ctx);
        TextView titleView = d.findViewById(R.id.dialog_title);
        TextView msg = d.findViewById(R.id.dialog_message);
        if (description != null && !description.isEmpty()) {
            msg.setText(description);
            msg.setVisibility(View.VISIBLE);
        }
        LinearLayout inputArea = d.findViewById(R.id.dialog_input_area);
        titleView.setText(title);

        final EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setText(initial == null ? "" : initial);
        et.setBackgroundResource(R.drawable.bg_input_field);
        et.setTextColor(ThemeUtils.textPrimary(ctx));
        et.setHintTextColor(ThemeUtils.textSecondary(ctx));
        et.setTextSize(15);
        et.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10));
        ThemeUtils.tintEditCursor(et, ThemeUtils.accent(ctx));
        // 固定输入区高度：大量文本时内部滚动，对话框永不超过屏幕
        et.setMaxLines(6);
        et.setMaxHeight(dp(ctx, 180));
        if (password) {
            et.setSingleLine(true);
            et.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                    | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            et.setTransformationMethod(PasswordTransformationMethod.getInstance());
        } else {
            et.setInputType(et.getInputType() | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        }
        et.setVerticalScrollBarEnabled(true);
        inputArea.addView(et);
        inputArea.setVisibility(View.VISIBLE);

        TextView posBtn = d.findViewById(R.id.dialog_positive);
        TextView negBtn = d.findViewById(R.id.dialog_negative);
        if (negBtn != null) {
            if (negBtn.getText() == null || negBtn.getText().toString().trim().isEmpty()) {
                negBtn.setText(ctx.getString(R.string.dlg_cancel));
            }
            negBtn.setVisibility(View.VISIBLE);
            negBtn.setOnClickListener(v -> d.dismiss());
        }
        posBtn.setOnClickListener(v -> {
            if (l != null) l.onInput(et.getText().toString().trim());
            d.dismiss();
        });
        showSafely(d);
    }

    public interface OnInputListener {
        void onInput(String text);
    }

    public interface OnProxyListener {
        void onSave(String host, int port, String user, String pass, int type);
    }

    /**
     * 代理设置：主机、端口、类型、用户名、密码放在同一个弹窗里。
     * 1.5.6 把它拆成两次输入，用户需要来回确认两次；这里恢复单页表单。
     */
    public static void showProxyEditor(Context ctx, String title, String description,
                                       String host, int port, String user, String pass,
                                       int type, final OnProxyListener l) {
        Dialog d = baseDialog(ctx);
        TextView titleView = d.findViewById(R.id.dialog_title);
        TextView msg = d.findViewById(R.id.dialog_message);
        titleView.setText(title);
        if (description != null && !description.isEmpty()) {
            msg.setText(description);
            msg.setVisibility(View.VISIBLE);
        }
        LinearLayout area = d.findViewById(R.id.dialog_input_area);
        area.setVisibility(View.VISIBLE);

        final int[] selectedType = {type == 1 ? 1 : 0};

        TextView typeLabel = smallLabel(ctx, ctx.getString(R.string.proxy_type));
        area.addView(typeLabel);

        LinearLayout typeRow = new LinearLayout(ctx);
        typeRow.setOrientation(LinearLayout.HORIZONTAL);
        typeRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 10));
        final TextView http = typeChip(ctx, "HTTP");
        final TextView socks = typeChip(ctx, "SOCKS5");
        typeRow.addView(http, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams socksLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        socksLp.leftMargin = dp(ctx, 8);
        typeRow.addView(socks, socksLp);
        area.addView(typeRow);

        final Runnable refreshType = () -> {
            boolean isSocks = selectedType[0] == 1;
            styleChip(ctx, http, !isSocks);
            styleChip(ctx, socks, isSocks);
        };
        http.setOnClickListener(v -> {
            selectedType[0] = 0;
            refreshType.run();
        });
        socks.setOnClickListener(v -> {
            selectedType[0] = 1;
            refreshType.run();
        });
        refreshType.run();

        final EditText etHost = input(ctx, ctx.getString(R.string.proxy_host), host);
        final EditText etPort = input(ctx, ctx.getString(R.string.proxy_port),
                port > 0 ? String.valueOf(port) : "7890");
        etPort.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        final EditText etUser = input(ctx, ctx.getString(R.string.proxy_user), user);
        final EditText etPass = input(ctx, ctx.getString(R.string.proxy_pass), pass);
        etPass.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        // 密码框默认会被系统换成等宽字体，和上面的用户名/主机不一致；
        // 这里强制回正文字体，密码圆点仍由 InputType 控制。
        etPass.setTypeface(android.graphics.Typeface.DEFAULT);

        area.addView(etHost);
        area.addView(etPort);
        area.addView(etUser);
        area.addView(etPass);

        TextView posBtn = d.findViewById(R.id.dialog_positive);
        TextView negBtn = d.findViewById(R.id.dialog_negative);
        posBtn.setText(ctx.getString(R.string.dlg_save));
        negBtn.setText(ctx.getString(R.string.dlg_cancel));
        negBtn.setVisibility(View.VISIBLE);
        negBtn.setOnClickListener(v -> d.dismiss());
        posBtn.setOnClickListener(v -> {
            String h = etHost.getText().toString().trim();
            int p;
            try {
                p = Integer.parseInt(etPort.getText().toString().trim());
            } catch (Exception e) {
                p = -1;
            }
            if (h.isEmpty() || p < 1 || p > 65535) {
                android.widget.Toast.makeText(ctx, ctx.getString(R.string.proxy_invalid),
                        android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            if (l != null) l.onSave(h, p, etUser.getText().toString().trim(),
                    etPass.getText().toString(), selectedType[0]);
            d.dismiss();
        });
        showSafely(d);
    }

    private static TextView smallLabel(Context ctx, String text) {
        TextView label = new TextView(ctx);
        label.setText(text);
        label.setTextSize(12);
        label.setTextColor(ThemeUtils.textSecondary(ctx));
        label.setPadding(0, dp(ctx, 6), 0, dp(ctx, 2));
        return label;
    }

    private static EditText input(Context ctx, String hint, String initial) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setText(initial == null ? "" : initial);
        et.setSingleLine(true);
        et.setBackgroundResource(R.drawable.bg_input_field);
        et.setTextColor(ThemeUtils.textPrimary(ctx));
        et.setHintTextColor(ThemeUtils.textSecondary(ctx));
        et.setTextSize(15);
        et.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10));
        ThemeUtils.tintEditCursor(et, ThemeUtils.accent(ctx));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 4);
        et.setLayoutParams(lp);
        return et;
    }

    private static TextView typeChip(Context ctx, String text) {
        TextView chip = new TextView(ctx);
        chip.setText(text);
        chip.setGravity(Gravity.CENTER);
        chip.setTextSize(13);
        chip.setPadding(dp(ctx, 10), dp(ctx, 9), dp(ctx, 10), dp(ctx, 9));
        return chip;
    }

    private static void styleChip(Context ctx, TextView chip, boolean selected) {
        chip.setTextColor(selected ? ThemeUtils.onAccentContainer(ctx) : ThemeUtils.textSecondary(ctx));
        chip.setTypeface(null, selected ? android.graphics.Typeface.BOLD
                : android.graphics.Typeface.NORMAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? ThemeUtils.accentContainer(ctx)
                : ThemeUtils.inputBg(ctx));
        bg.setCornerRadius(10 * ctx.getResources().getDisplayMetrics().density);
        chip.setBackground(bg);
    }

    /** 弹窗安全显示：异步回调时 Activity 可能已销毁，捕获 BadTokenException。 */
    private static void remember(android.app.Dialog d) {
        activeDialog = d;
    }

    private static void showSafely(Dialog d) {
        dismissActive();
        if (d == null) return;
        try {
            remember(d);
            fitLongMessage(d);
            d.show();
            centerWindow(d);
        } catch (android.view.WindowManager.BadTokenException ignored) {
        } catch (Exception ignored) {
        }
    }

    /**
     * 长文案（用户协议 / 隐私政策）必须限制正文高度。
     * 否则正文会把弹窗撑到超出屏幕，确定键被顶到屏幕外，怎么点都点不到。
     */
    private static void fitLongMessage(Dialog d) {
        try {
            TextView msg = d.findViewById(R.id.dialog_message);
            View scroll = d.findViewById(R.id.dialog_message_scroll);
            if (msg == null || scroll == null) return;
            CharSequence cs = msg.getText();
            if (cs == null || cs.length() <= 500) return;
            android.util.DisplayMetrics dm = d.getContext().getResources().getDisplayMetrics();
            ViewGroup.LayoutParams lp = scroll.getLayoutParams();
            lp.height = (int) (dm.heightPixels * 0.40f);
            scroll.setLayoutParams(lp);
        } catch (Throwable ignored) {
        }
    }

    /** 弹窗宽度：手机接近满宽，平板封顶，避免固定 320dp 在大屏上变成一条窄缝。 */
    static int dialogWidth(Context ctx) {
        try {
            android.util.DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            // 全程用 dp 计算：短边 92%，下限 300dp，上限 520dp。
            // 不能拿 dp 数值去和 px 的 min/max 比较，否则高密度屏会算出超屏宽度，
            // 低密度大屏则可能只剩三分之一屏宽，看起来就是一条窄缝。
            int screenDp = (int) (Math.min(dm.widthPixels, dm.heightPixels) / dm.density);
            int targetDp = (int) (screenDp * 0.92f);
            if (targetDp < 300) targetDp = 300;
            if (targetDp > 520) targetDp = 520;
            return dp(ctx, targetDp);
        } catch (Throwable t) {
            return dp(ctx, 320);
        }
    }

    /** 部分系统会在 show() 时把过高的弹窗挤偏，这里再固定一次宽度与居中位置。 */
    private static void centerWindow(Dialog d) {
        try {
            Window w = d.getWindow();
            if (w == null) return;
            w.setGravity(Gravity.CENTER);
            w.setLayout(dialogWidth(d.getContext()), ViewGroup.LayoutParams.WRAP_CONTENT);
        } catch (Throwable ignored) {
        }
    }

    private static Dialog baseDialog(Context ctx) {
        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(R.layout.dialog_custom);
        WindowInsetsUtil.applyBottomInset(d.findViewById(R.id.dialog_root));
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new GradientDrawable());
            w.setLayout(dialogWidth(ctx), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            // 轻量入场动画：缩放 + 淡入，不做大幅位移
            try {
                w.setWindowAnimations(android.R.style.Animation_Dialog);
            } catch (Throwable ignored) {
            }
        }
        // 允许点外部与返回键关闭，避免只有「确定」一条退路
        d.setCanceledOnTouchOutside(true);
        d.setCancelable(true);
        // 深色主题（复古2000/CLI）下，弹窗也跟随主题配色
        ThemeUtils.apply(d.getWindow() != null ? d.getWindow().getDecorView() : d.findViewById(R.id.dialog_root));
        return d;
    }

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }
}
