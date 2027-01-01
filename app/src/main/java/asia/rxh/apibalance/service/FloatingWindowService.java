package asia.rxh.apibalance.service;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.BalanceHistoryStore;
import asia.rxh.apibalance.data.ImageStore;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.net.RequestCancel;
import asia.rxh.apibalance.ui.FloatBgPickerActivity;
import asia.rxh.apibalance.ui.MainActivity;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.MoneyFmt;
import asia.rxh.apibalance.util.StorageReadiness;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** 桌面悬浮球：点击弹出最近余额。 */
public class FloatingWindowService extends Service {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    private WindowManager wm;
    private View floatBall;
    private View floatPanel;
    private WindowManager.LayoutParams ballParams;
    private WindowManager.LayoutParams panelParams;
    private boolean isDragging = false;
    private boolean dragFramePosted = false;
    private ProviderConfig.BalanceResult lastPanelResult;
    private int lastPanelPid = -1;

    /** 当前进程是否还有 Activity 在前台；前台时隐藏悬浮球，避免遮挡 App 自身内容。 */
    private static boolean appForeground;
    private static FloatingWindowService current;

    public static void setAppForeground(boolean foreground) {
        appForeground = foreground;
        FloatingWindowService service = current;
        if (service != null) service.applyForegroundVisibility();
    }

    /** 统一判断悬浮窗权限，兼容个别 ROM 的异常实现。 */
    public static boolean hasOverlayPermission(Context c) {
        if (c == null) return false;
        try {
            return android.provider.Settings.canDrawOverlays(c);
        } catch (Throwable t) {
            Diag.w("FloatingWindowService.overlay", t);
            return false;
        }
    }

    /** 从设置页/前台服务入口启动悬浮球；Android 8+ 走 startForegroundService，避免后台限制。 */
    public static void startSafely(Context c) {
        startSafely(c, null);
    }

    public static void startSafely(Context c, String action) {
        if (c == null || !hasOverlayPermission(c)) return;
        try {
            Intent i = new Intent(c, FloatingWindowService.class);
            if (action != null) i.setAction(action);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable t) {
            Diag.w("FloatingWindowService.startSafely", t);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        current = this;
    }

    private void applyForegroundVisibility() {
        if (floatBall != null) {
            floatBall.setVisibility(appForeground ? View.GONE : View.VISIBLE);
        }
        if (appForeground) hidePanel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            // 开机恢复 START_STICKY 时存储可能还没就绪，读偏好会直接崩掉整个进程。
            if (!StorageReadiness.isReady(this)) {
                stopSelf();
                return START_NOT_STICKY;
            }
            boolean canOverlay = hasOverlayPermission(this);
            if (!canOverlay) {
                // 拿不到悬浮窗权限：明确告知用户，而不是静默退出
                try {
                    android.widget.Toast.makeText(this, getString(R.string.j_014),
                            android.widget.Toast.LENGTH_LONG).show();
                } catch (Throwable ignored) {
                }
                stopSelf();
                return START_NOT_STICKY;
            }
            String action = intent == null ? null : intent.getAction();
            // 样式/背景/主题刷新只在用户已经开启悬浮球时运行，不能因为改样式偷偷把球拉起来。
            if (("theme".equals(action) || "float_bg".equals(action) || "float_style".equals(action))
                    && !AppPrefs.isFloatWin(this)) {
                stopSelf();
                return START_NOT_STICKY;
            }
            if (!startForegroundCompat()) return START_NOT_STICKY;
            if (intent != null && "theme".equals(intent.getAction())) {
                if (floatBall == null && AppPrefs.isFloatWin(this)) createFloatBall();
                applyBallTheme();
                if (floatPanel != null) {
                    ThemeUtils.apply(floatPanel);
                    applyPanelBackground();
                }
                return START_STICKY;
            }
            if (intent != null && ("float_bg".equals(intent.getAction()) || "float_style".equals(intent.getAction()))) {
                if (floatBall == null) createFloatBall();
                applyBallTheme();
                applyPanelBackground();
                return START_STICKY;
            }
            if (floatBall == null) {
                createFloatBall();
            } else {
                applyBallTheme();
            }
            return START_STICKY;
        } catch (Throwable t) {
            // 任一环节失败（开机服务未就绪、窗口令牌异常等）都只停服务，不能带崩主界面。
            Diag.w("FloatingWindowService.start", t);
            stopSelf();
            return START_NOT_STICKY;
        }
    }


    /** Android 8+ 后台服务需要前台通知；Android 14+ 由清单声明 specialUse 类型。 */
    private boolean startForegroundCompat() {
        try {
            final String channelId = "floating_balance";
            if (Build.VERSION.SDK_INT >= 26) {
                android.app.NotificationManager nm =
                        getSystemService(android.app.NotificationManager.class);
                if (nm != null) {
                    android.app.NotificationChannel ch = new android.app.NotificationChannel(
                            channelId, getString(R.string.float_channel),
                            android.app.NotificationManager.IMPORTANCE_LOW);
                    nm.createNotificationChannel(ch);
                }
            }
            android.content.Intent open = new android.content.Intent(this, MainActivity.class);
            // 常驻通知点多次也只回同一个主界面，不叠实例
            open.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                    | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP);
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(
                    this, 0, open,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                            | android.app.PendingIntent.FLAG_IMMUTABLE);
            android.app.Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new android.app.Notification.Builder(this, channelId)
                    : new android.app.Notification.Builder(this);
            android.app.Notification n = b.setSmallIcon(R.drawable.ic_wallet)
                    .setContentTitle(getString(R.string.float_running))
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .build();
            startForeground(1003, n);
            return true;
        } catch (Throwable t) {
            Diag.w("FloatingWindowService.foreground", t);
            stopSelf();
            return false;
        }
    }

    private void createFloatBall() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        int size = dp(56);
        ballParams = new WindowManager.LayoutParams(
                size, size,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        if (PrivacyPrefs.shouldMaskBalance(this) || AppPrefs.noScreenshot(this)) {
            ballParams.flags |= WindowManager.LayoutParams.FLAG_SECURE;
        }
        ballParams.gravity = Gravity.TOP | Gravity.START;
        int[] bounds = safeScreenBounds();
        ballParams.x = Math.max(bounds[0] + dp(8), bounds[2] - size - dp(12));
        ballParams.y = bounds[1] + dp(160);

        TextView ball = new TextView(this);
        // 悬浮球直接显示余额数字（紧凑），点击即刷新
        ball.setText(compactBalance());
        ball.setTextSize(14);
        ball.setSingleLine(true);
        ball.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ball.setIncludeFontPadding(false);
        ball.setGravity(Gravity.CENTER);
        ball.setPadding(dp(6), 0, dp(6), 0);
        ball.setAlpha(0.80f);
        floatBall = ball;
        applyBallTheme();
        try {
            wm.addView(floatBall, ballParams);
        } catch (Exception ignored) {
            stopSelf();
            return;
        }
        applyForegroundVisibility();
        // 点击/拖动统一走 onTouch：未拖动且 <300ms 视为点击，触发刷新并展开面板；拖动只移动位置。
        // 拖动按「系统触摸阈值 + 过阈值后才 1:1 跟手 + 每帧最多一次 relayout」处理：
        // 旧实现用 10px 作为阈值且在 MOVE 里逐事件双窗口 relayout，高密度屏上手指轻微抖动就会
        // 反复触发窗口重排，看起来像弹簧一样黏手、抖动。
        final int touchSlop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        floatBall.setOnTouchListener(new View.OnTouchListener() {
            private final FloatDragTracker drag = new FloatDragTracker();
            private long downTime;
            private final Runnable applyDrag = new Runnable() {
                @Override
                public void run() {
                    dragFramePosted = false;
                    if (wm == null || floatBall == null || ballParams == null) return;
                    int[] sb = safeScreenBounds();
                    int w = ballParams.width > 0 ? ballParams.width : dp(56);
                    int h = ballParams.height > 0 ? ballParams.height : dp(56);
                    int nx = FloatDragTracker.clamp(drag.targetX(), sb[0],
                            Math.max(sb[0], sb[2] - w));
                    int ny = FloatDragTracker.clamp(drag.targetY(), sb[1],
                            Math.max(sb[1], sb[3] - h));
                    if (nx == ballParams.x && ny == ballParams.y) return;
                    ballParams.x = nx;
                    ballParams.y = ny;
                    try {
                        wm.updateViewLayout(floatBall, ballParams);
                        // 展开的面板跟随小球一起移动，并按真实屏幕安全区夹紧，不能被拖出屏幕。
                        if (floatPanel != null && panelParams != null) {
                            int oldX = panelParams.x;
                            int oldY = panelParams.y;
                            placePanelNearBall();
                            if (panelParams.x != oldX || panelParams.y != oldY) {
                                wm.updateViewLayout(floatPanel, panelParams);
                            }
                        }
                    } catch (Throwable diagErr) {
                        Diag.w("FloatingWindowService.drag", diagErr);
                    }
                }
            };

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        drag.begin(e.getRawX(), e.getRawY(), ballParams.x, ballParams.y);
                        downTime = android.os.SystemClock.uptimeMillis();
                        isDragging = false;
                        dragFramePosted = false;
                        if (floatBall != null) floatBall.removeCallbacks(applyDrag);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (!drag.move(e.getRawX(), e.getRawY(), touchSlop)) return true;
                        isDragging = true;
                        if (!dragFramePosted) {
                            dragFramePosted = true;
                            if (floatBall != null) floatBall.postOnAnimation(applyDrag);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        boolean wasDragging = drag.isDragging();
                        if (dragFramePosted && floatBall != null) {
                            floatBall.removeCallbacks(applyDrag);
                            dragFramePosted = false;
                            applyDrag.run();
                        }
                        isDragging = false;
                        long held = android.os.SystemClock.uptimeMillis() - downTime;
                        if (!wasDragging && held >= 700) {
                            openFloatBgPicker();
                            return true;
                        }
                        if (!wasDragging && held < 300) {
                            refreshAndUpdate();
                            togglePanel();
                        }
                        return true;
                    case MotionEvent.ACTION_POINTER_DOWN:
                    case MotionEvent.ACTION_POINTER_UP:
                        // 多指触摸时只认第一根手指的拖动，其余手指不打断跟手。
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        if (floatBall != null) floatBall.removeCallbacks(applyDrag);
                        dragFramePosted = false;
                        isDragging = false;
                        return true;
                }
                return false;
            }
        });
    }

    private int screenWidth() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    private int screenHeight() {
        return getResources().getDisplayMetrics().heightPixels;
    }

    /** 当前屏幕可用安全区 [left, top, right, bottom]：API 30+ 跟随旋转/折叠/分屏，并避开系统栏与刘海。 */
    private int[] safeScreenBounds() {
        int left = 0, top = 0, right = screenWidth(), bottom = screenHeight();
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                WindowManager w = (WindowManager) getSystemService(WINDOW_SERVICE);
                if (w != null) {
                    android.view.WindowMetrics metrics = w.getCurrentWindowMetrics();
                    android.graphics.Rect rect = metrics.getBounds();
                    android.graphics.Insets ins = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                            android.view.WindowInsets.Type.systemBars()
                                    | android.view.WindowInsets.Type.displayCutout());
                    left = rect.left + ins.left;
                    top = rect.top + ins.top;
                    right = rect.right - ins.right;
                    bottom = rect.bottom - ins.bottom;
                }
            } catch (Throwable diagErr) {
                Diag.w("FloatingWindowService.bounds", diagErr);
            }
        }
        if (right - left <= 0 || bottom - top <= 0) {
            left = 0;
            top = 0;
            right = screenWidth();
            bottom = screenHeight();
        }
        return new int[]{left, top, right, bottom};
    }

    private void clampBallToScreen() {
        if (ballParams == null || floatBall == null) return;
        int[] sb = safeScreenBounds();
        int w = ballParams.width > 0 ? ballParams.width
                : (floatBall.getWidth() > 0 ? floatBall.getWidth() : dp(56));
        int h = ballParams.height > 0 ? ballParams.height
                : (floatBall.getHeight() > 0 ? floatBall.getHeight() : dp(56));
        ballParams.x = FloatDragTracker.clamp(ballParams.x, sb[0],
                Math.max(sb[0], sb[2] - w));
        ballParams.y = FloatDragTracker.clamp(ballParams.y, sb[1],
                Math.max(sb[1], sb[3] - h));
    }

    /** 面板贴着悬浮球展开；下方放不下就翻到球上方，左右/上下都按真实面板宽高夹紧。 */
    private void placePanelNearBall() {
        if (panelParams == null || ballParams == null) return;
        int[] sb = safeScreenBounds();
        int margin = dp(8);
        int panelW = panelParams.width > 0 ? panelParams.width
                : (floatPanel != null && floatPanel.getWidth() > 0 ? floatPanel.getWidth() : dp(220));
        int minX = sb[0] + margin;
        int maxX = Math.max(minX, sb[2] - panelW - margin);
        int prefX = ballParams.x - dp(30);
        panelParams.x = FloatDragTracker.clamp(prefX, minX, maxX);

        int panelH = floatPanel != null && floatPanel.getHeight() > 0 ? floatPanel.getHeight() : dp(132);
        int ballH = ballParams.height > 0 ? ballParams.height : dp(56);
        int minY = sb[1] + margin;
        int maxY = Math.max(minY, sb[3] - panelH - margin);
        int below = ballParams.y + ballH + dp(8);
        int above = ballParams.y - panelH - dp(8);
        int prefY = below <= maxY ? below : above;
        panelParams.y = FloatDragTracker.clamp(prefY, minY, maxY);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (wm == null) return;
        try {
            if (floatBall != null && ballParams != null) {
                int oldX = ballParams.x;
                int oldY = ballParams.y;
                clampBallToScreen();
                if (ballParams.x != oldX || ballParams.y != oldY) {
                    wm.updateViewLayout(floatBall, ballParams);
                }
            }
            if (floatPanel != null && panelParams != null) {
                final View panel = floatPanel;
                panel.post(() -> {
                    if (panel != floatPanel || panelParams == null || wm == null) return;
                    int oldX = panelParams.x;
                    int oldY = panelParams.y;
                    placePanelNearBall();
                    if (panelParams.x != oldX || panelParams.y != oldY) {
                        try {
                            wm.updateViewLayout(panel, panelParams);
                        } catch (Throwable diagErr) {
                            Diag.w("FloatingWindowService.config", diagErr);
                        }
                    }
                });
            }
        } catch (Throwable diagErr) {
            Diag.w("FloatingWindowService.config", diagErr);
        }
    }

    /** 悬浮球按用户自定义样式渲染：形状 / 大小 / 配色 / 透明度，切主题或改设置后都会刷新。 */
    private void applyBallTheme() {
        if (!(floatBall instanceof TextView)) return;
        TextView ball = (TextView) floatBall;
        ThemeSpec spec = ThemeUtils.spec(this);
        int style = AppPrefs.getFloatStyle(this);
        int sizeIdx = AppPrefs.getFloatSizeIdx(this);
        int base = FloatingBallStyle.baseSizeDp(sizeIdx);
        int w = FloatingBallStyle.widthDp(style, base);
        int h = FloatingBallStyle.heightDp(style, base);
        try {
            if (floatParamsUpdatable(w, h)) {
                ballParams.width = dp(w);
                ballParams.height = dp(h);
                clampBallToScreen();
                wm.updateViewLayout(floatBall, ballParams);
            }
        } catch (Throwable ignored) {
        }
        int colorPref = AppPrefs.getFloatColor(this);
        int accent = FloatingBallStyle.accentColor(colorPref, spec.accent);
        try {
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            int textColor;
            if (style == 3) {
                boolean night = (getResources().getConfiguration().uiMode
                        & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                        == android.content.res.Configuration.UI_MODE_NIGHT_YES;
                bg.setColor(night ? 0xCC111827 : 0xCCFFFFFF);
                bg.setCornerRadius(dp(FloatingBallStyle.cornerRadiusDp(style, base, h)));
                bg.setStroke(dp(1), accent);
                textColor = FloatingBallStyle.textColor(style, colorPref, accent, spec.accent);
            } else {
                bg.setOrientation(android.graphics.drawable.GradientDrawable.Orientation.TL_BR);
                bg.setColors(new int[]{accent, ThemeSpec.gradientEnd(accent)});
                bg.setCornerRadius(dp(FloatingBallStyle.cornerRadiusDp(style, base, h)));
                textColor = FloatingBallStyle.textColor(style, colorPref, accent, spec.accent);
            }
            ball.setBackground(bg);
            ball.setTextColor(textColor);
            ball.setTextSize(FloatingBallStyle.textSizeSp(style, sizeIdx));
            int pxPad = dp(FloatingBallStyle.horizontalPaddingDp(style));
            ball.setPadding(pxPad, 0, pxPad, 0);
            ball.setAlpha(AppPrefs.getFloatOpacity(this) / 100f);
        } catch (Throwable diagErr) {
            Diag.w("FloatingWindowService", diagErr);
        }
    }

    private boolean floatParamsUpdatable(int wDp, int hDp) {
        return wm != null && ballParams != null && floatBall != null
                && (ballParams.width != dp(wDp) || ballParams.height != dp(hDp));
    }

    /** 从最近历史取余额，紧凑显示（如 ¥12.34）。 */
    private String compactBalance() {
        int currentPid = AppPrefs.getProviderId(this);
        ProviderConfig.Provider cp = ProviderConfig.get(this, currentPid);
        if (cp.isQuotaMode()) return getString(R.string.float_mode_quota);
        if (cp.isCostMode()) return getString(R.string.float_mode_cost);
        if (cp.isCreditMode()) {
            return getString(ProviderConfig.creditFloatLabelRes(cp.id));
        }
        List<BalanceHistoryStore.HistoryItem> items = BalanceHistoryStore.getAll(this);
        // 只认当前服务商的记录，切服务商后不能还挂着上一家的金额
        BalanceHistoryStore.HistoryItem last = null;
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).providerId == currentPid) {
                last = items.get(i);
                break;
            }
        }
        if (last == null) return "¥?";
        if (PrivacyPrefs.shouldMaskBalance(this)) return "••••";
        String symbol = "CNY".equals(last.currency) ? "¥" : "$";
        return MoneyFmt.withSymbol(symbol, last.total);
    }

    /** 悬浮球刷新序号与取消信号：连点刷新时旧请求立刻取消，旧结果不能再覆盖新面板。 */
    private final java.util.concurrent.atomic.AtomicInteger refreshSeq =
            new java.util.concurrent.atomic.AtomicInteger();
    private final Object refreshLock = new Object();
    private RequestCancel activeRefresh;

    private void cancelActiveRefresh() {
        refreshSeq.incrementAndGet();
        final RequestCancel old;
        synchronized (refreshLock) {
            old = activeRefresh;
            activeRefresh = null;
        }
        if (old != null) old.cancel();
    }

    /** 点击悬浮球：后台刷新余额并更新悬浮球文本（无需打开 App）。 */
    private void refreshAndUpdate() {
        final android.widget.TextView ball = (android.widget.TextView) floatBall;
        if (ball != null) ball.setText("…");
        final int pid = AppPrefs.getProviderId(this);
        final String key = CryptoManager.read(this, "provider_" + pid + "_api_key");
        if (key == null || key.isEmpty()) {
            cancelActiveRefresh();
            if (ball != null) ball.setText(compactBalance());
            return;
        }
        final int seq = refreshSeq.incrementAndGet();
        final RequestCancel cancel = new RequestCancel();
        final RequestCancel previous;
        synchronized (refreshLock) {
            previous = activeRefresh;
            activeRefresh = cancel;
        }
        if (previous != null) previous.cancel();
        AppExecutors.io().execute(() -> {
            if (cancel.isCancelled()) return;
            try {
                ProviderConfig.BalanceResult result = NetworkClient.fetch(this, pid, key, cancel);
                if (cancel.isCancelled()) return;
                if (!result.isQuota() && !result.isCredit()) {
                    BalanceHistoryStore.add(this, pid, result);
                    BalanceWidgetProvider.updateAll(this);
                }
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    if (seq != refreshSeq.get() || cancel.isCancelled()) return;
                    if (pid != AppPrefs.getProviderId(this)) return;
                    lastPanelResult = result;
                    lastPanelPid = pid;
                    if (floatBall != null) {
                        ((TextView) floatBall).setText(compactBalance());
                    }
                    if (floatPanel != null) renderPanelResult(result);
                });
            } catch (Exception e) {
                if (RequestCancel.isCanceled(e) || cancel.isCancelled()) return;
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    if (seq != refreshSeq.get() || cancel.isCancelled()) return;
                    if (floatBall != null) {
                        ((TextView) floatBall).setText(compactBalance());
                    }
                });
            }
        });
    }

    /** 长按悬浮球打开背景选择器。 */
    private void openFloatBgPicker() {
        try {
            android.content.Intent i = new android.content.Intent(this, FloatBgPickerActivity.class);
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable diagErr) {
            Diag.w("FloatingWindowService", diagErr);
        }
    }

    /** 面板背景优先使用用户选的图片，数字和控件仍由原布局渲染。 */
    private void applyPanelBackground() {
        if (floatPanel == null) return;
        floatPanel.setTag(R.id.tag_theme_orig_bg, null);
        String uri = AppPrefs.getFloatBgUri(this);
        if (uri == null || uri.trim().isEmpty()) {
            floatPanel.setBackground(defaultPanelBackground());
            applyPanelForeground(false);
            return;
        }
        // 先挂默认背景，解码放到后台线程：大图在主线程解码会直接把悬浮窗卡住
        floatPanel.setBackground(defaultPanelBackground());
        final View panel = floatPanel;
        AppExecutors.io().execute(() -> {
            android.graphics.Bitmap bmp = decodePanelBackground(uri);
            if (bmp == null) return;
            new android.os.Handler(getMainLooper()).post(() -> {
                if (panel == floatPanel && floatPanel != null) {
                    panel.setBackground(customPanelBackground(bmp));
                    applyPanelForeground(true);
                } else {
                    bmp.recycle();
                }
            });
        });
    }

    /** 自定义背景必须铺满面板，但不能用图片的原始像素尺寸反过来撑大窗口。 */
    private android.graphics.drawable.Drawable customPanelBackground(android.graphics.Bitmap bmp) {
        FillBitmapDrawable image = new FillBitmapDrawable(getResources(), bmp);
        image.setGravity(android.view.Gravity.FILL);
        android.graphics.drawable.ColorDrawable scrim =
                new android.graphics.drawable.ColorDrawable(0xB8000000);
        return new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{image, scrim});
    }

    /** 图片背景上统一用白色前景；恢复默认背景时再交还给主题刷色。 */
    private void applyPanelForeground(boolean onImage) {
        if (floatPanel == null) return;
        int primary = onImage ? 0xFFFFFFFF : ThemeUtils.textPrimary(this);
        int secondary = onImage ? 0xE6FFFFFF : ThemeUtils.textSecondary(this);
        int accent = onImage ? 0xFFFFFFFF : ThemeUtils.accent(this);
        setTextColor(R.id.float_provider, accent);
        setTextColor(R.id.float_balance, primary);
        setTextColor(R.id.float_hint, secondary);
        setTextColor(R.id.btn_float_refresh, secondary);
        setTextColor(R.id.btn_float_close, secondary);
    }

    private void setTextColor(int id, int color) {
        try {
            TextView tv = floatPanel.findViewById(id);
            if (tv != null) tv.setTextColor(color);
        } catch (Throwable diagErr) {
            Diag.w("FloatingWindowService", diagErr);
        }
    }

    /** 没有内在尺寸的 BitmapDrawable，避免背景图把 wrap_content 面板撑成大图。 */
    private static class FillBitmapDrawable extends android.graphics.drawable.BitmapDrawable {
        FillBitmapDrawable(android.content.res.Resources res, android.graphics.Bitmap bmp) {
            super(res, bmp);
        }

        @Override public int getIntrinsicWidth() { return -1; }
        @Override public int getIntrinsicHeight() { return -1; }
        @Override public int getMinimumWidth() { return 0; }
        @Override public int getMinimumHeight() { return 0; }
    }

    /** 默认面板底色也走主题 token，不直接用静态 bg_dialog（否则换主题仍是紫色）。 */
    private android.graphics.drawable.Drawable defaultPanelBackground() {
        int style = AppPrefs.getFloatPanelStyle(this);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(ThemeUtils.cardBg(this));
        if (style == 1) {          // 极简描边
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(1), ThemeUtils.accent(this));
        } else if (style == 2) {   // 票据直角
            bg.setCornerRadius(dp(8));
            bg.setStroke(dp(1), ThemeUtils.divider(this));
        } else {                   // 圆角卡片
            bg.setCornerRadius(dp(24));
        }
        return bg;
    }

    /** 背景图降采样解码；优先读应用私有文件，兼容旧的 content:// 记录。 */
    private android.graphics.Bitmap decodePanelBackground(String stored) {
        try {
            String path = ImageStore.localPathOf(stored);
            java.io.InputStream in = path != null
                    ? new java.io.FileInputStream(path)
                    : getContentResolver().openInputStream(android.net.Uri.parse(stored));
            if (in == null) return null;
            android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeStream(in, null, bounds);
            in.close();
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) > Math.max(720, screenW)) {
                sample *= 2;
            }
            android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
            opts.inSampleSize = sample;
            in = path != null
                    ? new java.io.FileInputStream(path)
                    : getContentResolver().openInputStream(android.net.Uri.parse(stored));
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(in, null, opts);
            if (in != null) in.close();
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    private void togglePanel() {
        if (floatPanel != null) {
            hidePanel();
            return;
        }
        showPanel();
    }

    private void showPanel() {
        int[] sb = safeScreenBounds();
        int margin = dp(8);
        int availW = Math.max(dp(80), sb[2] - sb[0] - margin * 2);
        int panelWidth = Math.min(dp(220), availW);
        panelParams = new WindowManager.LayoutParams(
                panelWidth, WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        panelParams.gravity = Gravity.TOP | Gravity.START;

        floatPanel = LayoutInflater.from(this).inflate(R.layout.float_panel, null);
        // 布局 XML 里有 minWidth=200dp，窄屏/手表/窄分屏上会撑出窗口；宽度由窗口参数统一控制。
        floatPanel.setMinimumWidth(0);
        placePanelNearBall();
        fillPanel();

        View btnRefresh = floatPanel.findViewById(R.id.btn_float_refresh);
        if (btnRefresh != null) {
            btnRefresh.setOnClickListener(v -> refreshAndUpdate());
        }
        View btnClose = floatPanel.findViewById(R.id.btn_float_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> {
                hidePanel();
                stopSelf();
            });
        }
        floatPanel.setOnClickListener(v -> {
            hidePanel();
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        });
        try {
            ThemeUtils.apply(floatPanel);
        } catch (Throwable diagErr) {
            Diag.w("FloatingWindowService", diagErr);
        }
        // 用户背景最后应用，避免被 ThemeUtils 的主题色覆盖。
        applyPanelBackground();

        try {
            wm.addView(floatPanel, panelParams);
            // 布局完成才知道真实高度：再按真实高度夹一次上下边界。
            floatPanel.post(() -> {
                if (floatPanel == null || panelParams == null || wm == null) return;
                int oldX = panelParams.x;
                int oldY = panelParams.y;
                placePanelNearBall();
                if (panelParams.x != oldX || panelParams.y != oldY) {
                    try {
                        wm.updateViewLayout(floatPanel, panelParams);
                    } catch (Throwable diagErr) {
                        Diag.w("FloatingWindowService.panel", diagErr);
                    }
                }
            });
        } catch (Exception diagErr) {
            Diag.w("FloatingWindowService", diagErr);
        }
    }

    /** 把最近一次余额填进面板；刷新按钮与首次显示都走这里。 */
    private void fillPanel() {
        if (floatPanel == null) return;
        try {
            TextView tvBalance = floatPanel.findViewById(R.id.float_balance);
            TextView tvProvider = floatPanel.findViewById(R.id.float_provider);
            int pid = AppPrefs.getProviderId(this);
            ProviderConfig.Provider cp = ProviderConfig.get(this, pid);
            tvProvider.setText(cp.name);
            if (lastPanelPid == pid && lastPanelResult != null) {
                renderPanelResult(lastPanelResult);
                return;
            }
            // 只认当前服务商的历史，避免切换服务商后展示上一家的余额
            java.util.List<BalanceHistoryStore.HistoryItem> items = BalanceHistoryStore.getAll(this);
            BalanceHistoryStore.HistoryItem last = null;
            for (int i = items.size() - 1; i >= 0; i--) {
                if (items.get(i).providerId == pid) {
                    last = items.get(i);
                    break;
                }
            }
            if (last != null) {
                String symbol = "CNY".equals(last.currency) ? "¥" : "$";
                tvBalance.setText(PrivacyPrefs.maskBalance(this, MoneyFmt.withSymbol(symbol, last.total)));
                return;
            }
            // 魔粒/配额没有金额历史，显示当前服务商对应的类型而不是英文 No data
            if (cp.isCreditMode()) {
                tvBalance.setText(getString(ProviderConfig.creditFloatLabelRes(cp.id)));
            } else if (cp.isQuotaMode()) {
                tvBalance.setText(getString(R.string.float_mode_quota));
            } else if (cp.isCostMode()) {
                tvBalance.setText(getString(R.string.float_mode_cost));
            } else {
                tvBalance.setText(PrivacyPrefs.maskBalance(this, getString(R.string.j_139)));
            }
        } catch (Throwable diagErr) {
            Diag.w("FloatingWindowService", diagErr);
        }
    }

    /** 把一次实时查询结果画到面板；金额、魔粒、配额分别处理。 */
    private void renderPanelResult(ProviderConfig.BalanceResult result) {
        if (floatPanel == null || result == null) return;
        TextView tvBalance = floatPanel.findViewById(R.id.float_balance);
        if (tvBalance == null) return;
        if (result.isCredit() || result.isQuota()) {
            String value = result.mainValue != null && !result.mainValue.trim().isEmpty()
                    ? result.mainValue : MoneyFmt.format(result.totalBalance);
            tvBalance.setText(PrivacyPrefs.maskBalance(this, value));
        } else {
            String symbol = "CNY".equals(result.currency) ? "¥" : "$";
            tvBalance.setText(PrivacyPrefs.maskBalance(this, MoneyFmt.withSymbol(symbol, result.totalBalance)));
        }
    }

    private void hidePanel() {
        if (floatPanel != null) {
            try {
                wm.removeView(floatPanel);
            } catch (Exception diagErr) {
                Diag.w("FloatingWindowService", diagErr);
            }
            floatPanel = null;
        }
        panelParams = null;
    }

    @Override
    public void onDestroy() {
        cancelActiveRefresh();
        if (current == this) current = null;
        if (floatBall != null) {
            try {
                wm.removeView(floatBall);
            } catch (Exception diagErr) {
                Diag.w("FloatingWindowService", diagErr);
            }
            floatBall = null;
        }
        hidePanel();
        super.onDestroy();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
