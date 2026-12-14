package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.debug.EggChat;
import asia.rxh.apibalance.net.UpdateChecker;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/** 「我的」页面：顶部个人信息，下方捐赠 / 设置 / 贡献者 / 开发人员 / 检查更新 / 构建信息。 */
public class MineFragment extends Fragment {

    private int eggTaps;
    private int avatarId = R.id.iv_mine_avatar;
    private long lastEggTap;

    private TextView tvName;
    private TextView tvSub;
    private android.widget.EditText etName;
    private boolean editingName;
    private View content;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_mine, container, false);
        content = view;
        tvName = view.findViewById(R.id.tv_mine_name);
        tvSub = view.findViewById(R.id.tv_mine_sub);
        etName = view.findViewById(R.id.et_mine_name);
        if (tvName != null) tvName.setOnClickListener(v -> beginEditName());
        if (tvSub != null) {
            tvSub.setClickable(true);
            tvSub.setOnClickListener(v -> beginEditName());
        }
        if (etName != null) {
            etName.setOnEditorActionListener((v, action, e) -> {
                commitName();
                return true;
            });
            etName.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus) commitName();
            });
        }
        // 点空白处直接收起昵称输入框：输入框自己有焦点时，点旁边不一定会触发失焦，
        // 键盘就赖在那儿。这里在整页兜一层，按下的位置不在输入框里就等于“确定”。
        view.setOnTouchListener((v, e) -> {
            if (editingName && etName != null && e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                int[] loc = new int[2];
                int[] size = new int[]{etName.getWidth(), etName.getHeight()};
                etName.getLocationOnScreen(loc);
                float x = e.getRawX();
                float y = e.getRawY();
                boolean inside = x >= loc[0] && x <= loc[0] + size[0]
                        && y >= loc[1] && y <= loc[1] + size[1];
                if (!inside) commitName();
            }
            return false;
        });
        TextView tvBuildTime = view.findViewById(R.id.tv_build_time);
        TextView tvBuildVersion = view.findViewById(R.id.tv_build_version);
        refreshAccount();

        if (tvBuildTime != null) {
            tvBuildTime.setText(realBuildTime());
        }
        if (tvBuildVersion != null) {
            tvBuildVersion.setText("v" + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")");
        }

        View rowDonate = view.findViewById(R.id.row_donate);
        if (rowDonate != null) {
            rowDonate.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.showDonateFragment();
            });
        }
        View rowSettings = view.findViewById(R.id.row_settings);
        if (rowSettings != null) {
            rowSettings.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.showSettingsHome();
            });
        }
        View rowContrib = view.findViewById(R.id.row_contributors);
        if (rowContrib != null) {
            rowContrib.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.showContributorsFragment();
            });
        }
        View rowDev = view.findViewById(R.id.row_developers);
        if (rowDev != null) {
            rowDev.setOnClickListener(v -> {
                MainActivity act = (MainActivity) getActivity();
                if (act != null) act.showDevelopersFragment();
            });
        }
        View rowUpdate = view.findViewById(R.id.row_update);
        if (rowUpdate != null) {
            rowUpdate.setOnClickListener(v -> {
                if (getActivity() != null) UpdateChecker.check(getActivity(), true);
            });
        }
        // 连续点击 DeepSeek 小图标 5 次触发彩蛋
        View ds = view.findViewById(R.id.iv_deepseek);
        // 图标在代码里加载：万一矢量图解析失败也只回退图标，绝不让页面崩掉
        try {
            ((android.widget.ImageView) ds).setImageResource(R.drawable.ic_deepseek_fish);
        } catch (Throwable t) {
            try {
                ((android.widget.ImageView) ds).setImageResource(R.drawable.ic_ds_logo);
            } catch (Throwable diagErr) {
                Diag.w("MineFragment", diagErr);
            }
        }
        // 彩蛋挂在那条黑色 DeepSeek 小鱼上（头像那一条），不是整张卡片
        View eggRow = view.findViewById(R.id.egg_row);
        View eggBox = ds;
        android.view.View.OnClickListener eggTap = v -> {
                long now = System.currentTimeMillis();
                if (now - lastEggTap > 1500L) eggTaps = 0;
                lastEggTap = now;
                eggTaps++;
                if (eggTaps >= 3) {
                    eggTaps = 0;
                    EggChat.show(getActivity());
                }
        };
        if (eggBox != null) eggBox.setOnClickListener(eggTap);
        if (eggRow != null) eggRow.setOnClickListener(eggTap);
        // 点头像换照片，点名字改昵称，两者互不抢
        View avatarView = view.findViewById(avatarId);
        if (avatarView != null) {
            avatarView.setOnClickListener(v -> showAvatarActions());
        }
        // 「我的」页图标恢复固定多色，不随主题/取色器变色。
        applyPalette(view);
        ThemeUtils.apply(view);
        return view;
    }

    private void applyPalette(View view) {
        if (view == null || getActivity() == null) return;
        final int[] PALETTE = {0xFF6750A4, 0xFF0EA5E9, 0xFF10B981, 0xFFF59E0B,
                0xFFEF4444, 0xFF8B5CF6, 0xFFEC4899};
        final int[] ROWS = {R.id.row_donate, R.id.row_settings, R.id.row_contributors,
                R.id.row_developers, R.id.row_update, R.id.row_build_time, R.id.row_build_version};
        for (int i = 0; i < ROWS.length; i++) {
            View r = view.findViewById(ROWS[i]);
            if (!(r instanceof android.view.ViewGroup)) continue;
            android.view.ViewGroup g = (android.view.ViewGroup) r;
            for (int k = 0; k < g.getChildCount(); k++) {
                View ch = g.getChildAt(k);
                if (ch instanceof android.widget.ImageView) {
                    ThemeUtils.tintIconFixed((android.widget.ImageView) ch,
                            PALETTE[i % PALETTE.length]);
                    break;
                }
            }
        }
    }

    private static final int REQ_AVATAR = 8201;

    private void pickAvatar(int viewId) {
        try {
            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
            it.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            it.setType("image/*");
            startActivityForResult(it, REQ_AVATAR);
        } catch (Throwable diagErr) {
            Diag.w("MineFragment", diagErr);
        }
    }

    @Override
    public void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_AVATAR || res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
        try {
            getActivity().getContentResolver().takePersistableUriPermission(data.getData(),
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable diagErr) {
            Diag.w("MineFragment", diagErr);
        }
        AppPrefs.setAvatarUri(getActivity(), data.getData().toString());
        applyAvatar();
        android.widget.Toast.makeText(getActivity(), getString(R.string.mine_avatar_done),
                android.widget.Toast.LENGTH_SHORT).show();
    }

    private void applyAvatar() {
        if (getView() == null || avatarId == 0) return;
        View v = getView().findViewById(avatarId);
        if (!(v instanceof android.widget.ImageView)) return;
        String uri = AppPrefs.getAvatarUri(getActivity());
        if (uri == null || uri.isEmpty()) {
            ((android.widget.ImageView) v).setImageResource(R.drawable.ic_app_logo);
            ((android.widget.ImageView) v).setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            return;
        }
        try {
            java.io.InputStream in = getActivity().getContentResolver().openInputStream(android.net.Uri.parse(uri));
            android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(in);
            if (in != null) in.close();
            if (bm != null) {
                ((android.widget.ImageView) v).setImageBitmap(bm);
                ((android.widget.ImageView) v).setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            }
        } catch (Throwable diagErr) {
            Diag.w("MineFragment", diagErr);
        }
    }

    /** 真实构建时间：取已安装 APK 的文件时间，比配置期写入的准。 */
    private String realBuildTime() {
        try {
            String path = null;
            if (getActivity() != null) {
                path = getActivity().getPackageCodePath();
                if (path == null) path = getActivity().getApplicationInfo().sourceDir;
            }
            if (path != null) {
                long t = new java.io.File(path).lastModified();
                if (t > 0) {
                    return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",
                            java.util.Locale.getDefault()).format(new java.util.Date(t));
                }
            }
        } catch (Throwable diagErr) {
            Diag.w("MineFragment", diagErr);
        }
        return BuildConfig.BUILD_TIME;
    }

    @Override
    public void onResume() {
        super.onResume();
        // 切页离开时可能还停在编辑态，回来先落盘，避免输入内容丢失
        if (editingName) commitName();
        refreshAccount();
        applyAvatar();
        if (content != null) {
            ThemeUtils.apply(content);
            applyPalette(content);
        }
    }

    /** 昵称为空时显示默认名称，避免把内部空值直接暴露成 NULL。 */
    private void refreshAccount() {
        if (tvName == null || getActivity() == null) return;
        String nick = AppPrefs.getNickname(getActivity());
        if (nick == null || nick.trim().isEmpty()) {
            tvName.setText(getString(R.string.mine_default_name));
            if (tvSub != null) tvSub.setText(getString(R.string.mine_account_hint));
        } else {
            tvName.setText(nick);
            if (tvSub != null) tvSub.setText(getString(R.string.mine_account_edit));
        }
    }

    /** 昵称就地编辑：点一下名字，原地变成输入框，回车或点别处保存。 */
    private void beginEditName() {
        if (tvName == null || etName == null || getActivity() == null) return;
        if (editingName) return;
        editingName = true;
        String cur = AppPrefs.getNickname(getActivity());
        etName.setText(cur == null ? "" : cur);
        etName.setSelection(etName.getText().length());
        tvName.setVisibility(View.GONE);
        etName.setVisibility(View.VISIBLE);
        etName.requestFocus();
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getActivity()
                            .getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(etName, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            }
        } catch (Throwable diagErr) {
            Diag.w("MineFragment", diagErr);
        }
    }

    private void commitName() {
        if (!editingName || etName == null || getActivity() == null) return;
        editingName = false;
        AppPrefs.setNickname(getActivity(), etName.getText().toString().trim());
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getActivity()
                            .getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(etName.getWindowToken(), 0);
        } catch (Throwable diagErr) {
            Diag.w("MineFragment", diagErr);
        }
        etName.setVisibility(View.GONE);
        if (tvName != null) tvName.setVisibility(View.VISIBLE);
        refreshAccount();
    }

    /** 点头像弹操作表：选图或恢复默认，比直接跳相册多一层确认。 */
    private void showAvatarActions() {
        if (getActivity() == null) return;
        String uri = AppPrefs.getAvatarUri(getActivity());
        final boolean hasCustom = uri != null && !uri.isEmpty();
        final String[] opts = hasCustom
                ? new String[]{getString(R.string.mine_avatar_pick),
                        getString(R.string.mine_avatar_clear), getString(R.string.dlg_cancel)}
                : new String[]{getString(R.string.mine_avatar_pick), getString(R.string.dlg_cancel)};
        UiDialog.showActions(getActivity(), getString(R.string.mine_avatar_title), null, opts,
                index -> {
                    if (index == 0) {
                        pickAvatar(avatarId);
                    } else if (hasCustom && index == 1) {
                        AppPrefs.setAvatarUri(getActivity(), "");
                        applyAvatar();
                    }
                });
    }
}
