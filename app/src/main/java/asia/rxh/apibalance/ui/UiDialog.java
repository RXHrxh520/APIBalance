package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Dialog;
import android.os.Build;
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

/** 自定义 UI 弹窗：圆角卡片风格，替代系统 AlertDialog。 */
public final class UiDialog {

    /** 全局唯一弹窗：新弹窗出现前先关掉旧的，避免层层堆叠导致界面点不动。 */
    private static android.app.Dialog activeDialog;
    /** 弹窗高度限制的布局监听清理器，避免页面销毁后监听器泄漏。 */
    private static final java.util.WeakHashMap<Dialog, Runnable> CAP_CLEANUP =
            new java.util.WeakHashMap<>();

    private static void runCapCleanup(Dialog d) {
        try {
            Runnable r = CAP_CLEANUP.remove(d);
            if (r != null) r.run();
        } catch (Throwable diagErr) { Diag.w("UiDialog", diagErr); }
    }

    private static void dismissActive() {
        try {
            if (activeDialog != null && activeDialog.isShowing()) activeDialog.dismiss();
        } catch (Throwable diagErr) { Diag.w("UiDialog", diagErr); }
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
        opts.setPadding(0, 0, 0, dp(ctx, 8));
        titleView.setText(title);

        // 超过 12 项改成四列网格：24 个整点排 6 行，弹窗不会再变成一列长条。
        final boolean grid = options.length > 12;
        final int gridCols = 4;
        opts.setVisibility(View.VISIBLE);

        View selectedRow = null;
        LinearLayout gridLine = null;
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(ctx, grid ? 38 : 44));
            row.setPadding(dp(ctx, grid ? 6 : 14), dp(ctx, grid ? 7 : 12),
                    dp(ctx, grid ? 6 : 14), dp(ctx, grid ? 7 : 12));
            row.setBackgroundResource(R.drawable.bg_ripple_24);
            LinearLayout.LayoutParams lp = grid
                    ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (grid) {
                if (i % gridCols != 0) lp.leftMargin = dp(ctx, 6);
                if (i >= gridCols) lp.topMargin = dp(ctx, 6);
            } else if (i > 0) {
                lp.topMargin = dp(ctx, 6);
            }
            row.setLayoutParams(lp);

            TextView tv = new TextView(ctx);
            tv.setText(options[i]);
            tv.setTextSize(grid ? 14 : 15);
            // 行是 baseDialog 之后动态加的，不能再取静态 @color，否则深色主题下会黑字黑底。
            tv.setTextColor(ThemeUtils.textPrimary(ctx));
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tv.setLayoutParams(tvLp);
            if (grid) tv.setGravity(Gravity.CENTER);
            row.addView(tv);

            // 只有明确传入当前值时才高亮；-1 表示纯操作列表，不预选。
            if (selected >= 0 && i == selected) {
                // 选中行文字使用容器对比色，不用强调色。
                tv.setTextColor(ThemeUtils.onAccentContainer(ctx));
                tv.setTypeface(null, android.graphics.Typeface.BOLD);
                android.graphics.drawable.GradientDrawable sel =
                        new android.graphics.drawable.GradientDrawable();
                sel.setColor(ThemeUtils.accentContainer(ctx));
                sel.setCornerRadius(10 * ctx.getResources().getDisplayMetrics().density);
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
        // 24 个整点自动滚到当前值，避免误以为只能选到 12:00。
        if (selectedRow != null) {
            final View target = selectedRow;
            opts.post(() -> {
                android.view.ViewParent p = opts.getParent();
                android.widget.ScrollView sv = null;
                while (p != null) {
                    if (p instanceof android.widget.ScrollView) {
                        sv = (android.widget.ScrollView) p;
                        break;
                    }
                    p = p.getParent();
                }
                if (sv != null) {
                    // target 在 gridLine 里的 top 不是它在整张列表里的位置，需要逐层累加。
                    int y = 0;
                    View cur = target;
                    while (cur != null && cur != opts) {
                        y += cur.getTop();
                        android.view.ViewParent vp = cur.getParent();
                        cur = vp instanceof View ? (View) vp : null;
                    }
                    sv.smoothScrollTo(0, Math.max(0, y - dp(ctx, 40)));
                }
            });
        }
        showSafely(d);
    }

    /**
     * 带颜色圆点的两列选择器：分享卡片配色这种“名字 + 颜色”的选项，
     * 比纯文字列表更直观，也不会排成一条又高又灰的长弹窗。
     */
    public static void showPalettePicker(Context ctx, String title, String description,
                                         String[] labels, int[] colors, int selected,
                                         OnPickListener l) {
        Dialog d = baseDialog(ctx);
        TextView titleView = d.findViewById(R.id.dialog_title);
        TextView msg = d.findViewById(R.id.dialog_message);
        titleView.setText(title);
        if (description != null && !description.isEmpty()) {
            msg.setText(description);
            msg.setVisibility(View.VISIBLE);
        }
        LinearLayout opts = d.findViewById(R.id.dialog_options);
        opts.setVisibility(View.VISIBLE);
        opts.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));

        final int cols = 2;
        LinearLayout line = null;
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(ctx);
            cell.setOrientation(LinearLayout.HORIZONTAL);
            cell.setGravity(Gravity.CENTER_VERTICAL);
            cell.setMinimumHeight(dp(ctx, 54));
            cell.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));
            cell.setBackgroundResource(R.drawable.bg_ripple_24);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % cols != 0) lp.leftMargin = dp(ctx, 8);
            if (i >= cols) lp.topMargin = dp(ctx, 8);
            cell.setLayoutParams(lp);

            View dot = new View(ctx);
            android.graphics.drawable.GradientDrawable dotBg =
                    new android.graphics.drawable.GradientDrawable();
            dotBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            dotBg.setColor(colors.length == 0 ? ThemeUtils.accent(ctx)
                    : colors[Math.min(i, colors.length - 1)]);
            dotBg.setStroke(dp(ctx, 1), ThemeUtils.divider(ctx));
            dot.setBackground(dotBg);
            // 配色选择器的颜色是内容本身，不能被主题刷色器改成当前强调色。
            dot.setTag(R.id.tag_theme_skip, Boolean.TRUE);
            cell.addView(dot, new LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26)));

            TextView tv = new TextView(ctx);
            tv.setText(labels[i]);
            tv.setTextSize(14);
            tv.setTextColor(ThemeUtils.textPrimary(ctx));
            tv.setMaxLines(1);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tvLp.leftMargin = dp(ctx, 10);
            cell.addView(tv, tvLp);

            if (selected == i) {
                android.graphics.drawable.GradientDrawable sel =
                        new android.graphics.drawable.GradientDrawable();
                sel.setColor(ThemeUtils.accentContainer(ctx));
                sel.setCornerRadius(dp(ctx, 14));
                sel.setStroke(dp(ctx, 2), ThemeUtils.accent(ctx));
                cell.setBackground(sel);
                tv.setTextColor(ThemeUtils.onAccentContainer(ctx));
                tv.setTypeface(null, android.graphics.Typeface.BOLD);
            }

            cell.setOnClickListener(v -> {
                if (l != null) l.onPick(idx);
                d.dismiss();
            });
            if (i % cols == 0) {
                line = new LinearLayout(ctx);
                line.setOrientation(LinearLayout.HORIZONTAL);
                opts.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            line.addView(cell);
        }

        d.findViewById(R.id.dialog_negative).setVisibility(View.GONE);
        d.findViewById(R.id.dialog_positive).setVisibility(View.GONE);
        showSafely(d);
    }

    /** 双按钮确认弹窗（可带 message）。 */
    public static void showConfirm(Context ctx, String title, String message,
                                   String posText, String negText,
                                   OnConfirmListener pos, OnConfirmListener neg) {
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

    public static void showInput(Context ctx, String title, String hint, String initial,
                                 final OnInputListener l) {
        showInputWithDesc(ctx, title, null, hint, initial, l);
    }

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
        inputArea.setVisibility(View.VISIBLE);
        titleView.setText(title);

        final EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setText(initial == null ? "" : initial);
        ThemeUtils.inputField(et);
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

    /** 代理设置：主机、端口、类型、用户名、密码放在同一个弹窗里。 */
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

        // 只有 HTTP 与 SOCKS5 两条真实链路。HTTPS 代理（TLS 连到代理再 CONNECT）没有实现，
        // 留着这个选项等于让用户以为流量加密到了代理，实际是明文，先拿掉。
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
            int t = selectedType[0];
            styleChip(ctx, http, t == 0);
            styleChip(ctx, socks, t == 1);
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
        etPass.setTypeface(android.graphics.Typeface.DEFAULT);

        // 主机和端口放在同一行，避免四个输入框纵向堆满、键盘一弹就要滚动。
        LinearLayout hostPortRow = new LinearLayout(ctx);
        hostPortRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout hostCol = new LinearLayout(ctx);
        hostCol.setOrientation(LinearLayout.VERTICAL);
        hostCol.addView(smallLabel(ctx, ctx.getString(R.string.proxy_host)));
        hostCol.addView(etHost);
        LinearLayout portCol = new LinearLayout(ctx);
        portCol.setOrientation(LinearLayout.VERTICAL);
        portCol.addView(smallLabel(ctx, ctx.getString(R.string.proxy_port)));
        portCol.addView(etPort);
        LinearLayout.LayoutParams hostLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 2.2f);
        hostPortRow.addView(hostCol, hostLp);
        LinearLayout.LayoutParams portLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        portLp.leftMargin = dp(ctx, 8);
        hostPortRow.addView(portCol, portLp);
        area.addView(hostPortRow);

        // 用户名和密码也补上标签，和主机/端口一样有名字，不然两个空框连着排看不出是什么。
        etUser.setHint("");
        etPass.setHint("");
        LinearLayout userCol = new LinearLayout(ctx);
        userCol.setOrientation(LinearLayout.VERTICAL);
        userCol.addView(smallLabel(ctx, ctx.getString(R.string.proxy_user)));
        userCol.addView(etUser);
        area.addView(userCol);
        LinearLayout passCol = new LinearLayout(ctx);
        passCol.setOrientation(LinearLayout.VERTICAL);
        passCol.addView(smallLabel(ctx, ctx.getString(R.string.proxy_pass)));
        passCol.addView(etPass);
        area.addView(passCol);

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
        ThemeUtils.inputField(et);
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

    /** 仅 Debug 截图用：拿到当前 UiDialog 的窗口内容。 */
    static android.app.Dialog activeForDebug() {
        return activeDialog;
    }

    private static void showSafely(Dialog d) {
        dismissActive();
        if (d == null) return;
        try {
            android.app.Activity owner = TvFocus.findActivity(d.getContext());
            final View previousFocus = owner == null ? null : owner.getCurrentFocus();
            remember(d);
            d.setOnDismissListener(dialog -> {
                if (activeDialog == dialog) activeDialog = null;
                TvFocus.restoreFocus(previousFocus);
                runCapCleanup(dialog instanceof android.app.Dialog
                        ? (android.app.Dialog) dialog : d);
            });
            d.show();
            centerWindow(d);
            capBodyToScreen(d);
            // 弹窗内容在 show 之前才拼完：显示后补一次电视遥控焦点。
            TvFocus.installDialog(d);
        } catch (android.view.WindowManager.BadTokenException diagErr) {
            // 页面已销毁时 show() 必然抛这个，属于正常竞态：留痕即可，不打扰用户。
            Diag.w("UiDialog.show", diagErr);
        } catch (Exception otherErr) { Diag.w("UiDialog", otherErr); }
    }

    /**
     * 正文高度按屏幕剩余空间夹住：标题、按钮、上下留白算掉，剩下的才是正文能用的高度。
     * 以前只对超长文案限高，短文案里塞一堆选项照样能顶穿屏幕，底部按钮直接消失。
     */
    private static void capBodyToScreen(final Dialog d) {
        final View body = d.findViewById(R.id.dialog_body_scroll);
        final View root = d.findViewById(R.id.dialog_root);
        if (body == null || root == null) return;

        final int[] tries = {0};
        final Runnable applyCap = new Runnable() {
            @Override
            public void run() {
                if (!d.isShowing()) return;
                if (body.getHeight() <= 0 || root.getHeight() <= 0) {
                    if (tries[0]++ < 60) body.postDelayed(this, 32);
                    return;
                }
                tries[0] = 0;
                try {
                    Context ctx = d.getContext();
                    View title = d.findViewById(R.id.dialog_title);
                    View buttons = d.findViewById(R.id.dialog_buttons);
                    int buttonsH = buttons == null ? 0 : buttons.getHeight();
                    if (buttons != null && buttonsH <= 0) {
                        int wSpec = View.MeasureSpec.makeMeasureSpec(
                                Math.max(1, root.getWidth()), View.MeasureSpec.AT_MOST);
                        int hSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
                        buttons.measure(wSpec, hSpec);
                        buttonsH = buttons.getMeasuredHeight();
                    }
                    int fixed = root.getPaddingTop() + root.getPaddingBottom()
                            + (title == null ? 0 : title.getHeight())
                            + buttonsH
                            + dp(ctx, 16);
                    // 可用高度同时扣掉系统栏/刘海和输入法；键盘弹出或旋转后重新算，
                    // 不能把之前算好的固定高度继续留着，否则底部按钮会被顶出窗口。
                    int screen = ctx.getResources().getDisplayMetrics().heightPixels;
                    int usable = screen;
                    try {
                        android.view.WindowInsets wi = root.getRootWindowInsets();
                        if (wi != null && Build.VERSION.SDK_INT >= 30) {
                            android.graphics.Insets bars = wi.getInsets(
                                    android.view.WindowInsets.Type.systemBars()
                                            | android.view.WindowInsets.Type.displayCutout());
                            int imeBottom = wi.getInsets(android.view.WindowInsets.Type.ime()).bottom;
                            usable = screen - bars.top - Math.max(bars.bottom, imeBottom);
                        }
                    } catch (Throwable diagErr) { Diag.w("UiDialog", diagErr); }
                    int limit = Math.min(root.getHeight(), usable);
                    // 以前这里有一个 140dp 下限，横屏/键盘弹出时会把上限反向撑大，
                    // 根布局比屏幕还高、按钮直接被裁；现在只保证非负，不再反向撑大。
                    int max = Math.max(dp(ctx, 1), limit - fixed);
                    ViewGroup.LayoutParams lp = body.getLayoutParams();
                    if (lp == null) return;
                    // 用 ScrollView 内部内容的自然高度判断，不能拿 ScrollView 自身当前高度判断：
                    // 夹高后 body.getHeight()==max，再按“是否大于 max”会翻回 wrap_content，
                    // 下一帧又超限翻成 max，导致弹窗高度来回抖动、底部按钮被顶出屏幕。
                    int contentH = body.getHeight();
                    if (body instanceof android.widget.ScrollView) {
                        View child = ((android.widget.ScrollView) body).getChildAt(0);
                        if (child != null && child.getHeight() > 0) contentH = child.getHeight();
                    }
                    int desired = contentH > max
                            ? max : ViewGroup.LayoutParams.WRAP_CONTENT;
                    if (lp.height != desired) {
                        lp.height = desired;
                        body.setLayoutParams(lp);
                    }
                } catch (Throwable diagErr) { Diag.w("UiDialog", diagErr); }
            }
        };

        final android.view.ViewTreeObserver.OnGlobalLayoutListener global =
                () -> body.post(applyCap);
        root.getViewTreeObserver().addOnGlobalLayoutListener(global);
        final View.OnLayoutChangeListener layout = (v, l, t, r, b, ol, ot, or, ob) -> {
            if ((b - t) != (ob - ot) || (r - l) != (or - ol)) body.post(applyCap);
        };
        root.addOnLayoutChangeListener(layout);
        CAP_CLEANUP.put(d, () -> {
            try {
                root.getViewTreeObserver().removeOnGlobalLayoutListener(global);
                root.removeOnLayoutChangeListener(layout);
            } catch (Throwable diagErr) { Diag.w("UiDialog", diagErr); }
        });
        body.post(applyCap);
    }

    /** 弹窗宽度：手机接近满宽，平板封顶；小屏/手表/窄分屏绝不超出可用宽度。 */
    public static int dialogWidth(Context ctx) {
        try {
            android.util.DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            android.content.res.Configuration cfg = ctx.getResources().getConfiguration();
            // 多窗口/分屏/折叠屏下 Configuration 的宽高才是当前窗口尺寸，DisplayMetrics 可能还是整块屏幕。
            int widthDp = cfg.screenWidthDp > 0 ? cfg.screenWidthDp
                    : (int) (dm.widthPixels / dm.density);
            int heightDp = cfg.screenHeightDp > 0 ? cfg.screenHeightDp
                    : (int) (dm.heightPixels / dm.density);
            int shortDp = Math.min(widthDp, heightDp);
            int targetDp = Math.min(520, (int) (shortDp * 0.92f));
            targetDp = Math.min(targetDp, (int) (widthDp * 0.92f));
            if (targetDp < 1) targetDp = 1;
            return Math.round(targetDp * dm.density);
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
        } catch (Throwable diagErr) { Diag.w("UiDialog", diagErr); }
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
            // 输入类弹窗弹键盘时整体上移压缩，别让键盘盖住按钮
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            try {
                w.setWindowAnimations(android.R.style.Animation_Dialog);
            } catch (Throwable diagErr) { Diag.w("UiDialog", diagErr); }
        }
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
