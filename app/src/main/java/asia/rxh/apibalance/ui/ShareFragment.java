package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.BalanceHistoryStore;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.util.MoneyFmt;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 余额分享页：生成品牌格式的余额卡片图（非截图），支持分享到微信/QQ 或保存相册。 */
public class ShareFragment extends Fragment {

    private Bitmap cardBitmap;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_share, container, false);

        ImageView btnBack = view.findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> {
            if (getActivity() != null && getFragmentManager().getBackStackEntryCount() > 0) {
                getFragmentManager().popBackStack();
            } else {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.switchTab(0);
            }
        });

        ImageView ivPreview = view.findViewById(R.id.iv_preview);
        TextView btnShare = view.findViewById(R.id.btn_share);
        TextView btnSave = view.findViewById(R.id.btn_save);
        TextView btnStyle = view.findViewById(R.id.btn_style);
        TextView btnTemplate = view.findViewById(R.id.btn_template);

        // 用最近一条余额历史生成分享图
        cardBitmap = buildCard();
        if (cardBitmap != null) {
            ivPreview.setImageBitmap(cardBitmap);
        }

        // v1.5：长按预览图选择卡片配色
        ivPreview.setOnLongClickListener(v -> {
            showCardStylePicker();
            return true;
        });

        btnShare.setOnClickListener(v -> shareImage());
        btnShare.setOnLongClickListener(v -> {
            showTemplatePicker();
            return true;
        });
        btnSave.setOnClickListener(v -> saveToGallery());
        if (btnStyle != null) btnStyle.setOnClickListener(v -> showCardStylePicker());
        if (btnTemplate != null) btnTemplate.setOnClickListener(v -> showTemplatePicker());

        ThemeUtils.apply(view);
        return view;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (cardBitmap != null && !cardBitmap.isRecycled()) {
            cardBitmap.recycle();
            cardBitmap = null;
        }
    }

    /** 用 Canvas 绘制品牌格式余额卡（1080x1440）。 */
    private Bitmap buildCard() {
        Context ctx = getActivity();
        if (ctx == null) return null;
        int W = 1080, H = 1440;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // v1.5：卡片配色由用户在预览图上长按选择（默认 / 粉色 / 极简白 / 跟随主题）
        final int cardStyle = AppPrefs.getShareCardStyle(ctx);
        final int cTop, cBottom, cTitle, cMain, cSub, cLine;
        if (cardStyle == 1) {
            cTop = 0xFFFFE3F1; cBottom = 0xFFFFC2DE; cTitle = 0xFFD81B60;
            cMain = 0xFF4A1F33; cSub = 0xFF8A5A72; cLine = 0x33D81B60;
        } else if (cardStyle == 2) {
            cTop = 0xFFFFFFFF; cBottom = 0xFFF2F3F5; cTitle = 0xFF111111;
            cMain = 0xFF111111; cSub = 0xFF6B7280; cLine = 0x22000000;
        } else if (cardStyle == 3) {
            int acc = ThemePrefs.getColor(ctx);
            cTop = 0xFF101828; cBottom = acc; cTitle = 0xFFFFFFFF;
            cMain = 0xFFFFFFFF; cSub = 0xFFC7CDD8; cLine = 0x33FFFFFF;
        } else if (cardStyle == 4) {
            cTop = 0xFFFFF7ED; cBottom = 0xFFFED7AA; cTitle = 0xFFC2410C;
            cMain = 0xFF7C2D12; cSub = 0xFF9A3412; cLine = 0x33EA580C;
        } else if (cardStyle == 5) {
            cTop = 0xFFECFDF5; cBottom = 0xFFA7F3D0; cTitle = 0xFF047857;
            cMain = 0xFF064E3B; cSub = 0xFF047857; cLine = 0x3310B981;
        } else if (cardStyle == 6) {
            cTop = 0xFFF5F3FF; cBottom = 0xFFDDD6FE; cTitle = 0xFF6D28D9;
            cMain = 0xFF2E1065; cSub = 0xFF6D28D9; cLine = 0x338B5CF6;
        } else if (cardStyle == 7) {
            cTop = 0xFF111827; cBottom = 0xFF374151; cTitle = 0xFFF9FAFB;
            cMain = 0xFFFFFFFF; cSub = 0xFFD1D5DB; cLine = 0x44FFFFFF;
        } else {
            cTop = 0xFF101828; cBottom = 0xFF1E1B4B; cTitle = 0xFF00E676;
            cMain = 0xFFFFFFFF; cSub = 0xFF8B949E; cLine = 0xFF2A3550;
        }

        Paint bg = new Paint();
        android.graphics.LinearGradient lg = new android.graphics.LinearGradient(
                0, 0, 0, H, cTop, cBottom, android.graphics.Shader.TileMode.CLAMP);
        bg.setShader(lg);
        c.drawRect(0, 0, W, H, bg);

        // 品牌标题
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setColor(cTitle);
        title.setTextSize(44);
        title.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        c.drawText("APIBalance", 80, 120, title);

        Paint sub = new Paint(Paint.ANTI_ALIAS_FLAG);
        sub.setColor(cSub);
        sub.setTextSize(30);
        c.drawText("Multi-Provider API Balance", 80, 170, sub);

        // 服务商
        MainActivity act = (MainActivity) getActivity();
        int pid = act != null ? act.getCurrentProviderId() : ProviderConfig.PROVIDER_DEEPSEEK;
        ProviderConfig.Provider provider = ProviderConfig.get(getActivity(), pid);

        Paint providerName = new Paint(Paint.ANTI_ALIAS_FLAG);
        providerName.setColor(cMain);
        providerName.setTextSize(56);
        providerName.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        c.drawText(provider.name, 80, 340, providerName);

        // 余额大字
        List<BalanceHistoryStore.HistoryItem> items = BalanceHistoryStore.getAll(ctx);
        double total = 0;
        double granted = 0;
        double topped = 0;
        String currency = "CNY";
        BalanceHistoryStore.HistoryItem last = null;
        if (!items.isEmpty()) {
            last = items.get(items.size() - 1);
            total = last.total;
            granted = last.granted;
            topped = last.topped;
            currency = last.currency;
        }
        String symbol = "CNY".equals(currency) ? "¥" : "$";

        Paint balance = new Paint(Paint.ANTI_ALIAS_FLAG);
        balance.setColor(cMain);
        balance.setTextSize(150);
        balance.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        String balanceText = MoneyFmt.withSymbol(symbol, total);
        c.drawText(balanceText, 80, 560, balance);

        Paint currencyTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
        currencyTxt.setColor(cSub);
        currencyTxt.setTextSize(36);
        c.drawText(currency + " · " + provider.name + getString(R.string.j_104), 80, 640, currencyTxt);

        // 分隔线
        Paint line = new Paint();
        line.setColor(cLine);
        line.setStrokeWidth(4);
        c.drawLine(80, 720, W - 80, 720, line);

        // 明细两列
        Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        label.setColor(cSub);
        label.setTextSize(34);
        c.drawText(getString(R.string.j_160), 80, 820, label);
        c.drawText(getString(R.string.j_161), 580, 820, label);

        Paint value = new Paint(Paint.ANTI_ALIAS_FLAG);
        value.setColor(cMain);
        value.setTextSize(48);
        value.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        c.drawText(MoneyFmt.withSymbol(symbol, granted), 80, 890, value);
        c.drawText(MoneyFmt.withSymbol(symbol, topped), 580, 890, value);

        // 时间戳
        Paint time = new Paint(Paint.ANTI_ALIAS_FLAG);
        time.setColor(cSub);
        time.setTextSize(30);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
        long ts = (last != null) ? last.ts : System.currentTimeMillis();
        c.drawText(getString(R.string.j_162) + sdf.format(new Date(ts)), 80, 1060, time);

        // 分享文案：用户选中的模板直接画进图片，不再只出现在分享文字里
        Paint sharePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sharePaint.setColor(cSub);
        sharePaint.setTextSize(32);
        String shareText = buildShareText(provider.name, total);
        drawWrappedText(c, shareText, 80, 1140, W - 160, 44, 4, sharePaint);

        // 品牌水印
        Paint watermark = new Paint(Paint.ANTI_ALIAS_FLAG);
        watermark.setColor(0xFF3A4660);
        watermark.setTextSize(28);
        c.drawText(getString(R.string.j_163), 80, H - 90, watermark);

        return bmp;
    }


    /** 按字符宽度折行，最多 maxLines 行，超出部分省略。 */
    private void drawWrappedText(Canvas c, String text, float x, float y,
                                 float maxWidth, float lineHeight, int maxLines, Paint p) {
        if (text == null || text.isEmpty()) return;
        java.util.ArrayList<String> lines = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\n') {
                lines.add(line.toString());
                line.setLength(0);
                continue;
            }
            String next = line.toString() + ch;
            if (p.measureText(next) > maxWidth && line.length() > 0) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(ch);
        }
        if (line.length() > 0) lines.add(line.toString());
        for (int i = 0; i < lines.size() && i < maxLines; i++) {
            String out = lines.get(i);
            if (i == maxLines - 1 && lines.size() > maxLines) out = out + "…";
            c.drawText(out, x, y + i * lineHeight, p);
        }
    }

    /** 文案或配色变了以后重画预览图。 */
    private void refreshCard() {
        if (cardBitmap != null && !cardBitmap.isRecycled()) cardBitmap.recycle();
        cardBitmap = buildCard();
        View root = getView();
        if (root != null && cardBitmap != null) {
            ImageView iv = root.findViewById(R.id.iv_preview);
            if (iv != null) iv.setImageBitmap(cardBitmap);
        }
    }

    /** 内置 10 套分享文案，最后一项是自定义。%1$s=服务商 %2$s=余额（文案在 string-array/share_templates）。 */
    private static String[] templates(Context ctx) {
        if (ctx == null) return new String[0];
        android.content.res.Resources r = ctx.getResources();
        android.content.res.TypedArray ta = r.obtainTypedArray(R.array.share_templates);
        String[] out = new String[ta.length()];
        for (int i = 0; i < out.length; i++) out[i] = ta.getString(i);
        ta.recycle();
        return out;
    }

    private static String placeholderProvider(Context ctx) {
        return ctx == null ? "" : ctx.getString(R.string.share_ph_provider);
    }

    private static String placeholderBalance(Context ctx) {
        return ctx == null ? "" : ctx.getString(R.string.share_ph_balance);
    }

    private String templatePreview(int idx) {
        String[] tpls = templates(getActivity());
        if (idx == tpls.length) {
            String c = AppPrefs.getShareTplCustom(getActivity());
            return (c == null || c.isEmpty()) ? getString(R.string.share_tpl_custom) : c;
        }
        if (idx < 0 || idx >= tpls.length) idx = 0;
        return tpls[idx].replace("%1$s", placeholderProvider(getActivity()))
                .replace("%2$s", placeholderBalance(getActivity()));
    }

    private String buildShareText(String provider, double total) {
        Context ctx = getActivity();
        if (ctx == null) return provider + " " + MoneyFmt.format(total);
        int idx = AppPrefs.getShareTpl(ctx);
        String[] tpls = templates(ctx);
        if (tpls.length == 0) return provider + " " + MoneyFmt.format(total);
        String tpl;
        if (idx == tpls.length) {
            tpl = AppPrefs.getShareTplCustom(ctx);
            if (tpl == null || tpl.isEmpty()) tpl = tpls[0];
        } else {
            if (idx < 0 || idx >= tpls.length) idx = 0;
            tpl = tpls[idx];
        }
        try {
            return String.format(java.util.Locale.getDefault(), tpl, provider,
                    String.format(java.util.Locale.getDefault(), "%.2f", total));
        } catch (Throwable t) {
            return tpl;
        }
    }

    /** 长按分享按钮：挑一套文案，或者自己写。 */
    private void showTemplatePicker() {
        final Context ctx = getActivity();
        if (ctx == null) return;
        int n = templates(ctx).length;
        String[] items = new String[n + 1];
        for (int i = 0; i < n; i++) items[i] = templatePreview(i);
        items[n] = getString(R.string.share_tpl_custom);
        UiDialog.showPicker(ctx, getString(R.string.share_tpl_title), items,
                Math.min(AppPrefs.getShareTpl(ctx), n), idx -> {
                    if (idx == n) {
                        UiDialog.showInputWithDesc(ctx, getString(R.string.share_tpl_custom),
                                getString(R.string.share_tpl_hint),
                                getString(R.string.share_tpl_hint), AppPrefs.getShareTplCustom(ctx),
                                text -> {
                                    AppPrefs.setShareTplCustom(ctx, text);
                                    AppPrefs.setShareTpl(ctx, n);
                                    refreshCard();
                                    Toast.makeText(ctx, getString(R.string.share_tpl_saved),
                                            Toast.LENGTH_SHORT).show();
                                });
                    } else {
                        AppPrefs.setShareTpl(ctx, idx);
                        refreshCard();
                        Toast.makeText(ctx, getString(R.string.share_tpl_saved),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private double lastTotal() {
        try {
            List<BalanceHistoryStore.HistoryItem> items = BalanceHistoryStore.getAll(getActivity());
            if (!items.isEmpty()) return items.get(items.size() - 1).total;
        } catch (Throwable diagErr) {
            Diag.w("ShareFragment", diagErr);
        }
        return 0;
    }

    /** 分享卡片配色选择（v1.5 新增自定义项）。 */
    private void showCardStylePicker() {
        final android.content.Context ctx = getActivity();
        if (ctx == null) return;
        final String[] items = {
                getString(R.string.share_style_default),
                getString(R.string.share_style_pink),
                getString(R.string.share_style_minimal),
                getString(R.string.share_style_theme),
                getString(R.string.share_style_orange),
                getString(R.string.share_style_green),
                getString(R.string.share_style_purple),
                getString(R.string.share_style_mono)};
        final int[] swatches = {
                0xFF101828,
                0xFFD81B60,
                0xFFE5E7EB,
                ThemeUtils.accent(ctx),
                0xFFEA580C,
                0xFF10B981,
                0xFF8B5CF6,
                0xFF374151};
        UiDialog.showPalettePicker(ctx, getString(R.string.share_style_title), null,
                items, swatches, AppPrefs.getShareCardStyle(ctx), which -> {
                    AppPrefs.setShareCardStyle(ctx, which);
                    if (cardBitmap != null && !cardBitmap.isRecycled()) cardBitmap.recycle();
                    cardBitmap = buildCard();
                    ImageView iv = getView() == null ? null
                            : (ImageView) getView().findViewById(R.id.iv_preview);
                    if (iv != null && cardBitmap != null) iv.setImageBitmap(cardBitmap);
                    android.widget.Toast.makeText(ctx, getString(R.string.share_style_saved),
                            android.widget.Toast.LENGTH_SHORT).show();
                });
    }

    private void shareImage() {
        Context ctx = getActivity();
        if (ctx == null || cardBitmap == null) return;
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Uri uri = saveToMediaStore(ctx, cardBitmap, "APIBalance_share_" + System.currentTimeMillis() + ".png");
                if (uri == null) {
                    Toast.makeText(ctx, getString(R.string.j_164), Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("image/png");
                share.putExtra(Intent.EXTRA_STREAM, uri);
                share.setClipData(android.content.ClipData.newRawUri("APIBalance", uri));
                share.putExtra(Intent.EXTRA_TEXT, buildShareText(ProviderConfig.get(ctx, currentPid()).name, lastTotal()));
                share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(share, getString(R.string.j_167)));
            } catch (Exception e) {
                Toast.makeText(ctx, getString(R.string.j_168) + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        } else {
            // Android 9-：降级为文字分享
            MainActivity act = (MainActivity) getActivity();
            double total = 0;
            List<BalanceHistoryStore.HistoryItem> items = BalanceHistoryStore.getAll(ctx);
            if (!items.isEmpty()) {
                total = items.get(items.size() - 1).total;
            }
            try {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, buildShareText(ProviderConfig.get(ctx, currentPid()).name, total));
                startActivity(Intent.createChooser(share, getString(R.string.j_172)));
            } catch (Exception e) {
                Diag.w("ShareFragment.text", e);
                Toast.makeText(ctx, getString(R.string.j_168) + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    private int currentPid() {
        MainActivity act = (MainActivity) getActivity();
        return act != null ? act.getCurrentProviderId() : ProviderConfig.PROVIDER_DEEPSEEK;
    }

    private void saveToGallery() {
        Context ctx = getActivity();
        if (ctx == null || cardBitmap == null) return;
        if (Build.VERSION.SDK_INT >= 29) {
            Uri uri = saveToMediaStore(ctx, cardBitmap, "APIBalance_" + System.currentTimeMillis() + ".png");
            Toast.makeText(ctx, uri != null ? getString(R.string.j_173) : getString(R.string.j_174), Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(ctx, getString(R.string.j_175), Toast.LENGTH_SHORT).show();
        }
    }

    /** API 29+：MediaStore 保存图片（无需存储权限）。 */
    private Uri saveToMediaStore(Context ctx, Bitmap bmp, String name) {
        try {
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
            values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (Build.VERSION.SDK_INT >= 29) {
                values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/APIBalance");
            }
            Uri uri = ctx.getContentResolver().insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return null;
            java.io.OutputStream os = ctx.getContentResolver().openOutputStream(uri);
            if (os == null) {
                ctx.getContentResolver().delete(uri, null, null);
                return null;
            }
            try {
                if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, os)) {
                    ctx.getContentResolver().delete(uri, null, null);
                    return null;
                }
            } finally {
                try { os.close(); } catch (Exception diagErr) { Diag.w("ShareFragment", diagErr); }
            }
            return uri;
        } catch (Exception e) {
            return null;
        }
    }
}
