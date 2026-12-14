package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.data.GhCache;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.NavAnim;
import asia.rxh.apibalance.util.Navigator;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Fragment;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

/** 开发人员页面：头像取自 GitHub，背景默认用内置图，两者都能点一下换成相册里的。 */
public class DevelopersFragment extends Fragment {

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_developer, container, false);
        ImageView avatar = view.findViewById(R.id.iv_dev_avatar);
        loadDeveloperAvatar(avatar);
        loadGithubProfile(view);
        bindBack(view);
        bindLinks(view);
        NavAnim.animateIn(view);
        ThemeUtils.apply(view);
        return view;
    }

    private static final String GH_USER = "RXHrxh520";
    private static final String GH_AVATAR_URL = "https://github.com/" + GH_USER + ".png";

    /** 开发者头像：只认 GitHub 官方地址，本地缓存优先，离线时用内置占位图。 */
    private void loadDeveloperAvatar(final ImageView iv) {
        if (iv == null || getActivity() == null) return;
        final java.io.File cache;
        try {
            cache = ghAvatarFile();
        } catch (Throwable t) {
            return;
        }
        try {
            if (cache.exists() && cache.length() > 0) {
                android.graphics.Bitmap bm = BitmapFactory.decodeFile(cache.getAbsolutePath());
                if (bm != null) {
                    iv.setImageBitmap(bm);
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                }
            }
        } catch (Throwable diagErr) { Diag.w("DevelopersFragment", diagErr); }

        final android.app.Activity act = getActivity();
        AppExecutors.io().execute(() -> {
            final android.graphics.Bitmap bm;
            try {
                bm = downloadGithubAvatar(cache, act);
            } catch (Throwable t) {
                return;
            }
            if (bm == null) return;
            act.runOnUiThread(() -> {
                if (!isAdded() || getView() == null) return;
                ImageView target = (ImageView) getView().findViewById(R.id.iv_dev_avatar);
                if (target != null) {
                    target.setImageBitmap(bm);
                    target.setScaleType(ImageView.ScaleType.CENTER_CROP);
                }
            });
        });
    }

    /** 读取 GitHub 公开资料中的昵称和简介；接口没有性别字段，不做任何推断。 */
    private void loadGithubProfile(final View view) {
        if (view == null || getActivity() == null) return;
        final android.app.Activity act = getActivity();
        AppExecutors.io().execute(() -> {
            String name = null;
            String bio = null;
            try {
                // 同一天内用缓存，跨零点才重新拉取，避免每次进页面都打 GitHub 接口
                String body = GhCache.get(act, "https://api.github.com/users/" + GH_USER);
                org.json.JSONObject o = new org.json.JSONObject(body);
                name = o.optString("name", "");
                bio = o.optString("bio", "");
            } catch (Throwable diagErr) { Diag.w("DevelopersFragment", diagErr); }
            final String n = name;
            final String b = bio;
            act.runOnUiThread(() -> {
                if (!isAdded() || getView() == null) return;
                android.widget.TextView tvName = view.findViewById(R.id.tv_dev_name);
                android.widget.TextView tvNote = view.findViewById(R.id.tv_dev_note);
                android.widget.TextView tvIntro = view.findViewById(R.id.tv_dev_intro_title);
                if (tvName != null && n != null && !n.trim().isEmpty()) tvName.setText(n.trim());
                if (tvNote != null && b != null && !b.trim().isEmpty()) {
                    tvNote.setText(b.trim());
                    tvNote.setVisibility(View.VISIBLE);
                    if (tvIntro != null) tvIntro.setVisibility(View.VISIBLE);
                } else {
                    // 网络不可用 / GitHub 没填简介时不要留一个空白卡片
                    if (tvNote != null) tvNote.setVisibility(View.GONE);
                    if (tvIntro != null) tvIntro.setVisibility(View.GONE);
                }
            });
        });
    }

    private java.io.File ghAvatarFile() {
        return new java.io.File(getActivity().getCacheDir(), "gh_avatar_" + GH_USER + ".png");
    }

    /** 从 GitHub 头像地址下载并写入缓存；任何失败都返回 null，不抛出。 */
    private static android.graphics.Bitmap downloadGithubAvatar(java.io.File cache, android.content.Context ctx) {
        java.io.File tmp = new java.io.File(cache.getAbsolutePath() + ".tmp");
        try (okhttp3.Response resp = NetworkClient.http(ctx).newCall(
                new okhttp3.Request.Builder()
                        .url(GH_AVATAR_URL)
                        .header("User-Agent", "APIBalance")
                        .build()).execute()) {
            if (resp.code() != 200 || resp.body() == null) return null;
            try (java.io.InputStream in = resp.body().byteStream();
                 java.io.FileOutputStream fos = new java.io.FileOutputStream(tmp)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                fos.flush();
            }
            if (tmp.length() <= 0) {
                tmp.delete();
                return null;
            }
            if (cache.exists() && !cache.delete()) {
                tmp.delete();
                return null;
            }
            if (!tmp.renameTo(cache)) {
                tmp.delete();
                return null;
            }
            return BitmapFactory.decodeFile(cache.getAbsolutePath());
        } catch (Throwable t) {
            if (tmp.exists()) tmp.delete();
            return null;
        }
    }

    /** v1.5：相关链接区（GitHub 主页 / 仓库 / QQ 群）。 */
    private void bindLinks(View v) {
        ThemeUtils.applyBrandIcon(
                (android.widget.ImageView) v.findViewById(R.id.dev_github_icon),
                R.drawable.ic_github);
        bindUrl(v.findViewById(R.id.row_github), "https://github.com/" + GH_USER);
        bindUrl(v.findViewById(R.id.row_repo), "https://github.com/" + GH_USER + "/APIBalance");
        android.widget.TextView from = v.findViewById(R.id.tv_dev_avatar_from);
        if (from != null) {
            from.setText(getString(R.string.dev_avatar_from));
        }
    }

    private void bindUrl(View row, final String url) {
        if (row == null) return;
        row.setOnClickListener(x -> {
            try {
                startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(url)));
            } catch (Throwable diagErr) { Diag.w("DevelopersFragment", diagErr); }
        });
    }

    private void bindBack(View v) {
        View b = v.findViewById(R.id.btn_dev_back);
        if (b != null) b.setOnClickListener(x -> Navigator.up(this));
    }
}
