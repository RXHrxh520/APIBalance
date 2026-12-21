package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.BuildConfig;
import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.GhCache;
import asia.rxh.apibalance.data.ThemePrefs;
import asia.rxh.apibalance.net.NetworkClient;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.NavAnim;
import asia.rxh.apibalance.util.Navigator;
import asia.rxh.apibalance.util.PressFeedback;
import asia.rxh.apibalance.util.ThemeUtils;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.app.Fragment;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.LruCache;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;

/** GitHub 贡献者：头像、昵称、简介、贡献次数。只读取公开接口，不推测性别等未提供的信息。 */
public class ContributorsFragment extends Fragment {

    private static final String API =
            "https://api.github.com/repos/RXHrxh520/APIBalance";
    private static final String USER_AGENT = "APIBalance/" + BuildConfig.VERSION_NAME;
    private static final int LIST_LIMIT = 12;

    /** 头像内存缓存：滚动/返回页面不必重复下载，配合 OkHttp 的异步请求避免卡顿。 */
    private static final LruCache<String, Bitmap> AVATAR_CACHE = new LruCache<String, Bitmap>(
            (int) Math.min(4 * 1024, Runtime.getRuntime().maxMemory() / 1024 / 16)) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value == null ? 0 : Math.max(1, value.getByteCount() / 1024);
        }
    };

    private LinearLayout container;
    private final List<Call> calls = new ArrayList<Call>();
    private final Map<String, Holder> holders = new HashMap<String, Holder>();
    private int loadToken;
    private boolean hasContent;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        View view = inflater.inflate(R.layout.fragment_contributors, parent, false);
        PageScaffold.install(getActivity(), view, getString(R.string.contrib_title),
                v -> Navigator.up(this));
        container = view.findViewById(R.id.contrib_container);
        NavAnim.animateIn(view);
        // 先把骨架屏摆出来：网络慢/断网时页面也有内容结构，不会空荡荡一片
        showSkeleton();
        ThemeUtils.apply(view);
        load(false);
        return view;
    }

    @Override
    public void onDestroyView() {
        // 离开页面取消仍在排队的请求，避免回调打到已经销毁的视图
        loadToken++;
        cancelCalls();
        holders.clear();
        container = null;
        super.onDestroyView();
    }

    private void cancelCalls() {
        for (Call c : calls) {
            try {
                c.cancel();
            } catch (Throwable ignored) {
            }
        }
        calls.clear();
    }

    private void showSkeleton() {
        if (container == null || getActivity() == null) return;
        container.removeAllViews();
        for (int i = 0; i < 3; i++) {
            container.addView(UiKit.skeletonRow(getActivity()), UiKit.cardLp(getActivity(), 10));
        }
    }

    private void load(boolean force) {
        final Activity act = getActivity();
        if (act == null || container == null) return;
        final Context app = act.getApplicationContext();
        final int token = ++loadToken;
        cancelCalls();
        holders.clear();
        hasContent = false;

        final String listUrl = API + "/contributors?per_page=20";
        String cached = GhCache.peek(app, listUrl);
        boolean fresh = GhCache.isFresh(app, listUrl);
        if (cached != null) {
            List<Person> cachedList = parsePeople(cached);
            if (!cachedList.isEmpty()) {
                renderPeople(cachedList, token);
                if (!force && fresh) {
                    // 当天已有完整缓存：先秒开，头像/资料缓存命中就不再打网络；
                    // 个别缺失的资料仍会异步补齐，不阻塞首屏。
                    return;
                }
            }
        }
        if (!hasContent) showSkeleton();

        Request req = new Request.Builder().url(listUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", USER_AGENT)
                .build();
        Call call = NetworkClient.http(app).newCall(req);
        calls.add(call);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(Call c, IOException e) {
                if (token != loadToken || c.isCanceled()) return;
                Diag.w("ContributorsFragment.list", e);
                post(act, token, () -> {
                    if (!hasContent) showError();
                });
            }

            @Override
            public void onResponse(Call c, Response response) {
                try (Response r = response) {
                    if (!r.isSuccessful() || r.body() == null) {
                        throw new IOException("HTTP " + r.code());
                    }
                    String body = r.body().string();
                    GhCache.put(app, listUrl, body);
                    final List<Person> people = parsePeople(body);
                    post(act, token, () -> {
                        if (people.isEmpty()) {
                            showEmpty();
                        } else {
                            renderPeople(people, token);
                        }
                    });
                } catch (Throwable t) {
                    Diag.w("ContributorsFragment.list", t);
                    post(act, token, () -> {
                        if (!hasContent) showError();
                    });
                }
            }
        });
    }

    private void post(Activity act, int token, Runnable r) {
        if (act == null) return;
        act.runOnUiThread(() -> {
            if (token != loadToken || getActivity() == null) return;
            r.run();
        });
    }

    private List<Person> parsePeople(String json) {
        List<Person> people = new ArrayList<Person>();
        try {
            JSONArray arr = new JSONArray(json);
            int limit = Math.min(arr.length(), LIST_LIMIT);
            for (int i = 0; i < limit; i++) {
                JSONObject c = arr.optJSONObject(i);
                if (c == null) continue;
                Person p = new Person();
                p.login = c.optString("login", "");
                p.avatar = c.optString("avatar_url", "");
                p.contributions = c.optInt("contributions", 0);
                p.url = c.optString("html_url", "https://github.com/" + p.login);
                if (p.login.isEmpty()) continue;
                people.add(p);
            }
        } catch (Throwable t) {
            Diag.w("ContributorsFragment.parse", t);
        }
        return people;
    }

    private void renderPeople(List<Person> people, int token) {
        if (container == null || getActivity() == null) return;
        if (people.isEmpty()) {
            showEmpty();
            return;
        }
        hasContent = true;
        container.removeAllViews();
        holders.clear();
        final Context app = getActivity().getApplicationContext();
        for (Person p : people) {
            Holder h = buildCard(p);
            holders.put(p.login, h);
            container.addView(h.card, UiKit.cardLp(getActivity(), 10));
            // 先用缓存资料占位；缓存缺失/过期再异步补，不再串行等 12 个请求全回来才渲染
            String cachedProfile = GhCache.peek(app, userUrl(p.login));
            if (cachedProfile != null) applyProfile(h, parseProfile(cachedProfile));
            boolean profileFresh = GhCache.isFresh(app, userUrl(p.login));
            if (!profileFresh) fetchProfile(p.login, h, token);
            loadAvatar(p.avatar, h.avatar);
        }
    }

    private String userUrl(String login) {
        return "https://api.github.com/users/" + login;
    }

    private Person parseProfile(String json) {
        Person extra = new Person();
        try {
            JSONObject u = new JSONObject(json);
            extra.name = u.optString("name", "");
            extra.bio = u.optString("bio", "");
            extra.avatar = u.optString("avatar_url", "");
        } catch (Throwable t) {
            Diag.w("ContributorsFragment.profile", t);
        }
        return extra;
    }

    /** 并行异步拉取用户资料：每个回来就更新自己那张卡，不阻塞列表首屏。 */
    private void fetchProfile(final String login, final Holder holder, final int token) {
        final Activity act = getActivity();
        if (act == null) return;
        final Context app = act.getApplicationContext();
        final String url = userUrl(login);
        Request req = new Request.Builder().url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", USER_AGENT)
                .build();
        Call call = NetworkClient.http(app).newCall(req);
        calls.add(call);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(Call c, IOException e) {
                // 资料失败不影响卡片展示（仍然有 login / 贡献次数 / 头像）
                if (!c.isCanceled()) Diag.w("ContributorsFragment.profile", e);
            }

            @Override
            public void onResponse(Call c, Response response) {
                try (Response r = response) {
                    if (!r.isSuccessful() || r.body() == null) return;
                    String body = r.body().string();
                    GhCache.put(app, url, body);
                    final Person extra = parseProfile(body);
                    if (extra.name == null && extra.bio == null) return;
                    post(act, token, () -> {
                        Holder current = holders.get(login);
                        if (current != null) applyProfile(current, extra);
                    });
                } catch (Throwable t) {
                    Diag.w("ContributorsFragment.profile", t);
                }
            }
        });
    }

    private void applyProfile(Holder h, Person extra) {
        if (h == null || extra == null) return;
        if (extra.name != null && !extra.name.trim().isEmpty()) {
            h.person.name = extra.name.trim();
            h.name.setText(h.person.name);
        }
        if (extra.bio != null) {
            h.person.bio = extra.bio;
            String bio = extra.bio.trim();
            if (bio.isEmpty()) {
                h.bio.setVisibility(View.GONE);
            } else {
                h.bio.setText(bio);
                h.bio.setVisibility(View.VISIBLE);
            }
        }
        if ((h.person.avatar == null || h.person.avatar.isEmpty())
                && extra.avatar != null && !extra.avatar.isEmpty()) {
            h.person.avatar = extra.avatar;
            loadAvatar(extra.avatar, h.avatar);
        }
    }

    private Holder buildCard(final Person p) {
        Activity act = getActivity();
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 14),
                UiKit.dp(act, 14), UiKit.dp(act, 14));
        card.setBackgroundResource(R.drawable.bg_card_balance);

        ImageView avatar = new ImageView(act);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatar.setBackgroundResource(R.drawable.bg_avatar_ring);
        avatar.setClipToOutline(true);
        avatar.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        avatar.setImageResource(R.drawable.ic_person);
        avatar.setColorFilter(ThemeUtils.textDisabled(act));
        int size = UiKit.dp(act, 54);
        card.addView(avatar, new LinearLayout.LayoutParams(size, size));

        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(UiKit.dp(act, 14), 0, 0, 0);
        card.addView(info, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView name = new TextView(act);
        name.setText(p.login);
        name.setTextColor(ThemeUtils.textPrimary(act));
        name.setTextSize(16f);
        name.setTypeface(null, Typeface.BOLD);
        info.addView(name);

        TextView login = new TextView(act);
        login.setText("@" + p.login);
        login.setTextColor(ThemePrefs.getColor(act));
        login.setTextSize(12f);
        info.addView(login);

        TextView bio = new TextView(act);
        bio.setTextColor(ThemeUtils.textSecondary(act));
        bio.setTextSize(12.5f);
        bio.setMaxLines(3);
        bio.setLineSpacing(UiKit.dp(act, 2), 1.15f);
        bio.setPadding(0, UiKit.dp(act, 4), 0, 0);
        bio.setVisibility(View.GONE);
        info.addView(bio);

        TextView count = new TextView(act);
        count.setText(getString(R.string.contrib_count, p.contributions));
        count.setTextColor(ThemeUtils.textSecondary(act));
        count.setTextSize(12f);
        count.setPadding(0, UiKit.dp(act, 4), 0, 0);
        info.addView(count);

        final Holder h = new Holder(card, avatar, name, bio, p);
        UiKit.clickable(card, v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(p.url)));
            } catch (Throwable t) {
                Toast.makeText(getActivity(), getString(R.string.contrib_error),
                        Toast.LENGTH_SHORT).show();
            }
        });
        // 动态卡片在根布局 apply 之后创建，单独套用主题（卡片底色/文字/图标随深浅主题变化）
        ThemeUtils.apply(card);
        return h;
    }

    private void loadAvatar(final String url, final ImageView iv) {
        if (url == null || url.isEmpty() || iv == null) return;
        Bitmap cached = AVATAR_CACHE.get(url);
        if (cached != null) {
            showAvatar(iv, cached);
            return;
        }
        Activity act = getActivity();
        if (act == null) return;
        final Context app = act.getApplicationContext();
        Request req = new Request.Builder().url(url)
                .header("User-Agent", USER_AGENT)
                .build();
        Call call = NetworkClient.http(app).newCall(req);
        calls.add(call);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(Call c, IOException e) {
                if (!c.isCanceled()) Diag.w("ContributorsFragment.avatar", e);
            }

            @Override
            public void onResponse(Call c, Response response) {
                try (Response r = response) {
                    if (!r.isSuccessful() || r.body() == null) return;
                    // GitHub 头像原图可能 460px+，在 Android 6 低内存设备上按 54dp 显示尺寸降采样，避免解码峰值 OOM
                    byte[] bytes = r.body().bytes();
                    Bitmap bm = decodeAvatar(bytes);
                    if (bm == null) return;
                    AVATAR_CACHE.put(url, bm);
                    Activity host = getActivity();
                    if (host == null) return;
                    host.runOnUiThread(() -> {
                        if (iv.getParent() != null) showAvatar(iv, bm);
                    });
                } catch (Throwable t) {
                    Diag.w("ContributorsFragment.avatar", t);
                }
            }
        });
    }

    /** 按目标显示大小做 2 的幂次降采样（约 162px），使用 BitmapFactory.Options 不必整张解码。 */
    private Bitmap decodeAvatar(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        int sample = 1;
        int target = 162;
        while (bounds.outWidth / (sample * 2) >= target
                && bounds.outHeight / (sample * 2) >= target) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try {
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
        } catch (Throwable t) {
            Diag.w("ContributorsFragment.avatarDecode", t);
            return null;
        }
    }

    private void showAvatar(ImageView iv, Bitmap bm) {
        iv.setColorFilter(null);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setImageBitmap(bm);
    }

    private void showError() {
        if (container == null || getActivity() == null) return;
        container.removeAllViews();
        View card = UiKit.stateCard(getActivity(), R.drawable.ic_n_globe, UiKit.PALETTE[3],
                getString(R.string.contrib_error), null,
                getString(R.string.onb_retry), v -> {
                    showSkeleton();
                    load(true);
                });
        ThemeUtils.apply(card);
        container.addView(card, UiKit.cardLp(getActivity(), 10));
    }

    private void showEmpty() {
        if (container == null || getActivity() == null) return;
        container.removeAllViews();
        View card = UiKit.stateCard(getActivity(), R.drawable.ic_person, UiKit.PALETTE[0],
                getString(R.string.contrib_empty), null, null, null);
        ThemeUtils.apply(card);
        container.addView(card, UiKit.cardLp(getActivity(), 10));
    }

    private static final class Holder {
        final LinearLayout card;
        final ImageView avatar;
        final TextView name;
        final TextView bio;
        final Person person;

        Holder(LinearLayout card, ImageView avatar, TextView name, TextView bio, Person person) {
            this.card = card;
            this.avatar = avatar;
            this.name = name;
            this.bio = bio;
            this.person = person;
        }
    }

    private static final class Person {
        String login, name, bio, avatar, url;
        int contributions;
    }
}
