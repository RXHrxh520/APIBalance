package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.PrivacyPrefs;
import asia.rxh.apibalance.util.LockToken;
import asia.rxh.apibalance.util.SystemAuth;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** 密码锁界面：支持首次设置、确认和验证。指纹使用系统 BiometricPrompt。 */
public class LockFragment extends Fragment {

    private static final int MODE_VERIFY = 0;
    private static final int MODE_SET_FIRST = 1;
    private static final int MODE_SET_CONFIRM = 2;

    private int mode = MODE_VERIFY;
    private final StringBuilder input = new StringBuilder();
    private String firstPass = "";
    private boolean autoTried;
    private boolean checking;
    private android.os.CancellationSignal biometricCancel;

    private TextView tvTitle;
    private TextView tvError;
    private TextView tvFinger;
    private LinearLayout dotRow;
    private View keypad;
    private TextView tvSystem;
    private static final int REQ_SYSTEM_AUTH = 7101;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_lock, container, false);
        tvTitle = view.findViewById(R.id.tv_lock_title);
        tvError = view.findViewById(R.id.tv_lock_error);
        tvFinger = view.findViewById(R.id.tv_lock_finger);
        dotRow = view.findViewById(R.id.dot_row);
        keypad = view.findViewById(R.id.lock_keypad);
        tvSystem = view.findViewById(R.id.tv_lock_system);
        TextView tvForgot = view.findViewById(R.id.tv_forgot);

        int[] digits = {R.id.btn_key_1, R.id.btn_key_2, R.id.btn_key_3, R.id.btn_key_4,
                R.id.btn_key_5, R.id.btn_key_6, R.id.btn_key_7, R.id.btn_key_8, R.id.btn_key_9};
        for (int i = 0; i < digits.length; i++) {
            final String d = String.valueOf(i + 1);
            View k = view.findViewById(digits[i]);
            if (k != null) k.setOnClickListener(v -> onKey(d));
        }
        View zero = view.findViewById(R.id.btn_key_0);
        if (zero != null) zero.setOnClickListener(v -> onKey("0"));
        View del = view.findViewById(R.id.btn_key_del);
        if (del != null) del.setOnClickListener(v -> onDelete());
        View ok = view.findViewById(R.id.btn_key_ok);
        if (ok != null) ok.setOnClickListener(v -> submit());
        if (tvForgot != null) tvForgot.setOnClickListener(v -> showForgot());
        if (tvFinger != null) tvFinger.setOnClickListener(v -> tryBiometric());

        boolean systemMode = isSystemMode();
        mode = (PrivacyPrefs.hasPassword(getActivity()) || systemMode)
                ? MODE_VERIFY : MODE_SET_FIRST;
        if (tvSystem != null) {
            tvSystem.setOnClickListener(v -> showSystemAuth());
            tvSystem.setTextColor(ThemeUtils.accent(getActivity()));
        }
        updateTitle();
        renderDots();
        updateMethodUi();
        ThemeUtils.apply(view);
        styleKeypad(view);
        if (tvFinger != null) tvFinger.setTextColor(ThemeUtils.accent(getActivity()));
        if (tvForgot != null) tvForgot.setTextColor(ThemeUtils.textSecondary(getActivity()));
        if (tvError != null) tvError.setTextColor(ThemeUtils.spec(getActivity()).error);
        final View lockContent = view.findViewById(R.id.lock_content);
        if (keypad != null && lockContent != null) {
            final Runnable fit = () -> fitKeypadWidth(view, lockContent, keypad);
            view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if ((r - l) != (or - ol) && (r - l) > 0) fit.run();
            });
            view.post(fit);
        }
        return view;
    }

    /** 小屏/手表/窄分屏上键盘不能固定 300dp，否则左右两列会被裁掉。 */
    private void fitKeypadWidth(View root, View content, View pad) {
        int width = root.getWidth();
        if (width <= 0) return;
        boolean watch = Adaptive.isWatch(getActivity());
        int side = dp(watch ? 10 : 24);
        if (content.getPaddingLeft() != side || content.getPaddingRight() != side) {
            content.setPadding(side, content.getPaddingTop(), side, content.getPaddingBottom());
        }
        int avail = Math.max(0, width - side * 2);
        int target = Math.min(dp(300), avail);
        if (target <= 0) return;
        android.view.ViewGroup.LayoutParams lp = pad.getLayoutParams();
        if (lp != null && lp.width != target) {
            lp.width = target;
            pad.setLayoutParams(lp);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mode != MODE_VERIFY || autoTried) return;
        autoTried = true;
        if (isSystemMode()) {
            showSystemAuth();
        } else {
            tryBiometric();
        }
    }

    /** 密码键盘统一成圆角胶囊，避免默认 TextView 的方角/灰底显得廉价。 */
    private void styleKeypad(View view) {
        int[] ids = {R.id.btn_key_1, R.id.btn_key_2, R.id.btn_key_3, R.id.btn_key_4,
                R.id.btn_key_5, R.id.btn_key_6, R.id.btn_key_7, R.id.btn_key_8,
                R.id.btn_key_9, R.id.btn_key_0, R.id.btn_key_del, R.id.btn_key_ok};
        for (int id : ids) {
            View key = view.findViewById(id);
            if (key == null) continue;
            boolean ok = id == R.id.btn_key_ok;
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(ok ? ThemeUtils.accent(getActivity()) : ThemeUtils.inputBg(getActivity()));
            bg.setCornerRadius(dp(26));
            bg.setStroke(Math.max(1, (int) (0.8f * getResources().getDisplayMetrics().density)),
                    ThemeUtils.spec(getActivity()).outline);
            key.setBackground(bg);
            key.setElevation(dp(1));
            android.view.ViewGroup.LayoutParams klp = key.getLayoutParams();
            if (klp != null && klp.height != android.view.ViewGroup.LayoutParams.WRAP_CONTENT) {
                klp.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                key.setMinimumHeight(dp(56));
                key.setLayoutParams(klp);
            }
            if (key instanceof TextView) {
                ((TextView) key).setTextColor(ok
                        ? ThemeUtils.spec(getActivity()).onAccent
                        : ThemeUtils.textPrimary(getActivity()));
                ((TextView) key).setTypeface(null, android.graphics.Typeface.BOLD);
            }
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void onKey(String d) {
        if (isSystemMode()) {
            showSystemAuth();
            return;
        }
        if (input.length() >= 16) return;
        input.append(d);
        hideError();
        renderDots();
    }

    private void onDelete() {
        if (input.length() > 0) {
            input.deleteCharAt(input.length() - 1);
            renderDots();
        }
    }

    private void renderDots() {
        if (dotRow == null || getActivity() == null) return;
        dotRow.removeAllViews();
        int n = Math.max(4, input.length());
        int density = (int) getResources().getDisplayMetrics().density;
        for (int i = 0; i < n; i++) {
            View dot = new View(getActivity());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(12 * density, 12 * density);
            lp.leftMargin = 7 * density;
            lp.rightMargin = 7 * density;
            dot.setLayoutParams(lp);
            dot.setBackgroundResource(R.drawable.bg_lock_dot);
            if (i < input.length()) {
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                g.setColor(ThemeUtils.accent(getActivity()));
                dot.setBackground(g);
            }
            dotRow.addView(dot);
        }
    }

    private void updateTitle() {
        if (tvTitle == null) return;
        if (mode == MODE_SET_FIRST) {
            tvTitle.setText(getString(R.string.j_lock_set_title) + " · " + getString(R.string.j_lock_set_hint));
        } else if (mode == MODE_SET_CONFIRM) {
            tvTitle.setText(getString(R.string.lock_confirm_title));
        } else if (PrivacyPrefs.getLockMethod(getActivity()) == 1) {
            tvTitle.setText(getString(R.string.lock_enter_system));
        } else {
            tvTitle.setText(getString(R.string.lock_enter));
        }
    }

    private void showError(String msg) {
        if (tvError == null) return;
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        if (tvError != null) tvError.setVisibility(View.GONE);
    }

    private static final String GUARD_PREFS = "lock_guard";
    private static final int MAX_FAILS = 5;
    private static final long BLOCK_MS = 60_000L;

    /** 连续输错达到上限后返回剩余锁定毫秒数，未锁定返回 0。 */
    private long lockRemainMs() {
        if (getActivity() == null || !AppPrefs.isLockLimitEnabled(getActivity())) return 0;
        long until = getActivity().getSharedPreferences(GUARD_PREFS, 0).getLong("until", 0);
        return Math.max(0, until - System.currentTimeMillis());
    }

    private void registerFailure() {
        if (getActivity() == null) return;
        android.content.SharedPreferences sp = getActivity().getSharedPreferences(GUARD_PREFS, 0);
        int fails = sp.getInt("fails", 0) + 1;
        android.content.SharedPreferences.Editor e = sp.edit();
        if (fails >= MAX_FAILS) {
            e.putInt("fails", 0).putLong("until", System.currentTimeMillis() + BLOCK_MS);
        } else {
            e.putInt("fails", fails);
        }
        e.apply();
    }

    private void clearFailures() {
        if (getActivity() == null) return;
        getActivity().getSharedPreferences(GUARD_PREFS, 0).edit()
                .putInt("fails", 0).putLong("until", 0).apply();
    }

    private void submit() {
        if (isSystemMode()) {
            showSystemAuth();
            return;
        }
        String pw = input.toString();
        long remain = lockRemainMs();
        if (remain > 0) {
            showError(getString(R.string.lock_too_many_fmt, (int) Math.ceil(remain / 1000.0)));
            input.setLength(0);
            renderDots();
            return;
        }
        if (mode == MODE_SET_FIRST) {
            if (pw.length() < 4) {
                showError(getString(R.string.j_lock_set_hint));
                return;
            }
            firstPass = pw;
            input.setLength(0);
            mode = MODE_SET_CONFIRM;
            updateTitle();
            renderDots();
            hideError();
            return;
        }
        if (mode == MODE_SET_CONFIRM) {
            if (!pw.equals(firstPass)) {
                showError(getString(R.string.lock_mismatch));
                input.setLength(0);
                mode = MODE_SET_FIRST;
                updateTitle();
                renderDots();
                return;
            }
            if (checking) return;
            checking = true;
            setCheckingUi(true);
            final android.app.Activity act = getActivity();
            if (act == null) { checking = false; return; }
            new Thread(() -> {
                PrivacyPrefs.setPassword(act, pw);
                act.runOnUiThread(() -> {
                    checking = false;
                    if (getActivity() == null) return;
                    setCheckingUi(false);
                    LockToken.provision(getActivity()); // 新密码 → 新钥匙，重建指纹绑定
                    if (!PrivacyPrefs.hasPassword(getActivity())) {
                        showError(getString(R.string.lock_set_failed));
                        input.setLength(0);
                        return;
                    }
                    PrivacyPrefs.setLockEnabled(getActivity(), true);
                    Toast.makeText(getActivity(), getString(R.string.lock_set_done), Toast.LENGTH_SHORT).show();
                    unlock();
                });
            }, "lock-set").start();
            return;
        }
        if (checking) return;
        checking = true;
        setCheckingUi(true);
        final android.app.Activity act = getActivity();
        if (act == null) { checking = false; setCheckingUi(false); return; }
        // PBKDF2 放在后台线程：600k 次迭代在低端机/模拟器上会明显等待，先给用户一个“正在校验”的反馈。
        new Thread(() -> {
            final boolean ok = PrivacyPrefs.checkPassword(act, pw);
            act.runOnUiThread(() -> {
                checking = false;
                if (getActivity() == null) return;
                setCheckingUi(false);
                if (ok) {
                    clearFailures();
                    if (!LockToken.isAvailable(getActivity())) LockToken.provision(getActivity());
                    unlock();
                } else {
                    registerFailure();
                    showError(getString(R.string.lock_wrong));
                    input.setLength(0);
                    renderDots();
                }
            });
        }, "lock-verify").start();
    }

    /** 校验期间给出明确反馈，避免低端机 PBKDF2 计算时看起来“点了没反应”。 */
    private void setCheckingUi(boolean on) {
        if (tvTitle != null) {
            if (on) tvTitle.setText(R.string.lock_checking);
            else updateTitle();
        }
        if (keypad != null) {
            keypad.setAlpha(on ? 0.45f : 1f);
            keypad.setEnabled(!on);
            for (int i = 0; i < ((android.view.ViewGroup) keypad).getChildCount(); i++) {
                android.view.View row = ((android.view.ViewGroup) keypad).getChildAt(i);
                if (row instanceof android.view.ViewGroup) {
                    row.setEnabled(!on);
                    for (int j = 0; j < ((android.view.ViewGroup) row).getChildCount(); j++) {
                        ((android.view.ViewGroup) row).getChildAt(j).setEnabled(!on);
                    }
                }
            }
        }
    }

    private void unlock() {
        MainActivity act = (MainActivity) getActivity();
        if (act != null) act.onLockPassed();
    }

    /** 系统锁屏模式：隐藏数字键盘，只保留系统确认入口，避免用户误以为还要输 App 密码。 */
    private void updateMethodUi() {
        boolean system = isSystemMode();
        if (tvSystem != null) tvSystem.setVisibility(system && mode == MODE_VERIFY ? View.VISIBLE : View.GONE);
        if (keypad != null) keypad.setVisibility(system ? View.GONE : View.VISIBLE);
        if (dotRow != null) dotRow.setVisibility(system ? View.GONE : View.VISIBLE);
        if (tvFinger != null) tvFinger.setVisibility(system ? View.GONE : View.VISIBLE);
        if (system && tvTitle != null) tvTitle.setText(R.string.lock_enter_system);
    }

    /** 只有“选了系统验证”且设备确实设了安全锁屏时才进入系统模式；否则回退到 App 密码，避免卡死。 */
    private boolean isSystemMode() {
        return mode == MODE_VERIFY
                && PrivacyPrefs.getLockMethod(getActivity()) == 1
                && SystemAuth.isDeviceSecure(getActivity());
    }

    private void showSystemAuth() {
        if (getActivity() == null) return;
        if (mode != MODE_VERIFY) return;
        if (!SystemAuth.isDeviceSecure(getActivity())) {
            Toast.makeText(getActivity(), getString(R.string.lock_system_unavailable),
                    Toast.LENGTH_LONG).show();
            return;
        }
        android.content.Intent intent = SystemAuth.confirmIntent(getActivity(),
                getString(R.string.lock_enter_system), getString(R.string.lock_method_desc));
        if (intent == null) {
            Toast.makeText(getActivity(), getString(R.string.lock_system_unavailable),
                    Toast.LENGTH_LONG).show();
            return;
        }
        try {
            startActivityForResult(intent, REQ_SYSTEM_AUTH);
        } catch (Throwable t) {
            Toast.makeText(getActivity(), getString(R.string.lock_system_unavailable),
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_SYSTEM_AUTH) return;
        if (resultCode == android.app.Activity.RESULT_OK) {
            clearFailures();
            unlock();
        } else {
            // 用户取消：留在锁屏页，不要反复拉起系统弹窗造成“卡死”的错觉。
            showError(getString(R.string.lock_enter_system));
        }
    }

    /** API 28+ 使用系统 BiometricPrompt；更低版本没有统一接口，保留密码验证。 */
    private void tryBiometric() {
        final android.app.Activity act = getActivity();
        if (act == null) return;
        if (Build.VERSION.SDK_INT < 28) {
            Toast.makeText(act, getString(R.string.lock_fp_none), Toast.LENGTH_SHORT).show();
            return;
        }
        // 先确认本机有指纹硬件，避免点下去毫无反应。
        if (!act.getPackageManager().hasSystemFeature(
                android.content.pm.PackageManager.FEATURE_FINGERPRINT)) {
            Toast.makeText(act, getString(R.string.lock_fp_none), Toast.LENGTH_SHORT).show();
            return;
        }
        if (!LockToken.isAvailable(act)) {
            Toast.makeText(act, getString(R.string.lock_fp_none), Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            final javax.crypto.Cipher cipher = LockToken.decryptCipher(act);
            if (biometricCancel != null) biometricCancel.cancel();
            biometricCancel = new android.os.CancellationSignal();
            android.hardware.biometrics.BiometricPrompt prompt =
                    new android.hardware.biometrics.BiometricPrompt.Builder(act)
                            .setTitle(getString(R.string.lock_enter))
                            .setNegativeButton(getString(R.string.dlg_cancel),
                                    act.getMainExecutor(), (dialog, which) -> {
                                    })
                            .build();
            prompt.authenticate(
                    new android.hardware.biometrics.BiometricPrompt.CryptoObject(cipher),
                    biometricCancel, act.getMainExecutor(),
                    new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(
                                android.hardware.biometrics.BiometricPrompt.AuthenticationResult result) {
                            final android.app.Activity a = getActivity();
                            if (a == null || result == null) return;
                            android.hardware.biometrics.BiometricPrompt.CryptoObject obj = result.getCryptoObject();
                            final javax.crypto.Cipher used = obj == null ? null : obj.getCipher();
                            final boolean passed = LockToken.verify(a, used);
                            a.runOnUiThread(() -> {
                                if (passed) {
                                    clearFailures();
                                    unlock();
                                } else {
                                    Toast.makeText(a, getString(R.string.lock_fp_fail),
                                            Toast.LENGTH_SHORT).show();
                                }
                            });
                        }

                        @Override
                        public void onAuthenticationError(int errorCode, CharSequence errString) {
                            final android.app.Activity a = getActivity();
                            if (a == null) return;
                            Toast.makeText(a, getString(R.string.lock_fp_fail),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
        } catch (Throwable t) {
            LockToken.invalidate(act);
            Toast.makeText(act, getString(R.string.lock_fp_none), Toast.LENGTH_SHORT).show();
        }
    }

    private void showForgot() {
        UiDialog.showConfirm(getActivity(), getString(R.string.lock_forgot),
                getString(R.string.lock_forgot_clear_desc),
                getString(R.string.lock_forgot_code_new), getString(R.string.lock_forgot_clear),
                this::askF2a, this::confirmClear);
    }

    /** 恢复代码必须提前在已解锁状态设置。 */
    private void askF2a() {
        if (!PrivacyPrefs.hasF2a(getActivity())) {
            Toast.makeText(getActivity(), getString(R.string.lock_forgot_no_code),
                    Toast.LENGTH_LONG).show();
            return;
        }
        UiDialog.showInput(getActivity(), getString(R.string.lock_forgot_code),
                getString(R.string.lock_forgot_code_hint), "", code -> {
                    if (PrivacyPrefs.checkF2a(getActivity(), code)) {
                        PrivacyPrefs.clearPassword(getActivity());
                        PrivacyPrefs.setLockEnabled(getActivity(), false);
                        LockToken.invalidate(getActivity());
                        Toast.makeText(getActivity(), getString(R.string.lock_reset_done),
                                Toast.LENGTH_SHORT).show();
                        unlock();
                    } else {
                        Toast.makeText(getActivity(), getString(R.string.lock_forgot_wrong),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void confirmClear() {
        UiDialog.showConfirm(getActivity(), getString(R.string.lock_forgot_clear),
                getString(R.string.lock_clear_confirm),
                getString(R.string.lock_forgot_clear), getString(R.string.dlg_cancel),
                this::clearEverything, null);
    }

    private void clearEverything() {
        MainActivity act = (MainActivity) getActivity();
        if (act != null) act.wipeAndRestart();
    }
}

