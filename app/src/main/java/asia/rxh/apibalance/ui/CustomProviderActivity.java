package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.model.CustomProviderStore;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.ThemeSpec;
import asia.rxh.apibalance.util.LocalNetworkPermission;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;

/** 自定义服务商表单：把原来五个连续输入框合成一页，避免配置到一半找不到上一步。 */
public class CustomProviderActivity extends Activity {

    /** 传 0 或不传 = 新建；传已有 id = 编辑那一条。 */
    public static final String EXTRA_ID = "custom_id";
    /** 保存成功回传的 id，调用方据此选中新条目。 */
    public static final String EXTRA_SAVED_ID = "custom_saved_id";

    private ThemeSpec spec;
    private int editingId;
    private EditText etName, etUrl, etPath;
    private Spinner spAuth, spCurrency, spMode;
    private TextView tvError, tvOneApiHint, tvPathLabel, tvCurrencyLabel;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        spec = ThemeManager.spec(this);
        setTheme(ThemeManager.themeRes(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_custom_provider);
        Adaptive.applyRootPageWidth(this);

        View root = findViewById(R.id.cp_root);
        if (root != null) root.setBackgroundColor(spec.bg);
        View top = findViewById(R.id.cp_top);
        if (top != null) top.setBackgroundColor(spec.bg);
        WindowInsetsUtil.applyTopInset(top);
        TextView title = findViewById(R.id.cp_title);
        if (title != null) title.setTextColor(spec.textPrimary);
        View back = findViewById(R.id.cp_back);
        if (back != null) {
            back.setOnClickListener(v -> finish());
            ImageView icon = back.findViewById(R.id.cp_back_icon);
            if (icon != null) icon.setColorFilter(spec.textSecondary);
        }

        etName = findViewById(R.id.cp_name);
        etUrl = findViewById(R.id.cp_url);
        etPath = findViewById(R.id.cp_path);
        spAuth = findViewById(R.id.cp_auth);
        spCurrency = findViewById(R.id.cp_currency);
        spMode = findViewById(R.id.cp_mode);
        tvError = findViewById(R.id.cp_error);
        tvOneApiHint = findViewById(R.id.cp_oneapi_hint);
        tvPathLabel = findViewById(R.id.cp_path_label);
        tvCurrencyLabel = findViewById(R.id.cp_currency_label);

        editingId = getIntent() == null ? 0 : getIntent().getIntExtra(EXTRA_ID, 0);
        CustomProviderStore.Item editing = editingId > 0
                ? CustomProviderStore.get(this, editingId) : null;
        setupSpinners(editing);
        if (editing != null) {
            etName.setText(editing.name);
            etUrl.setText(editing.url);
            etPath.setText(editing.path);
            if (title != null) title.setText(R.string.custom_edit_title);
        }

        View save = findViewById(R.id.cp_save);
        if (save != null) save.setOnClickListener(v -> save());

        ThemeUtils.apply(root);
        ThemeUtils.applySystemBars(this);
    }

    private void setupSpinners(CustomProviderStore.Item editing) {
        int auth = editing == null ? ProviderConfig.AUTH_BEARER : editing.auth;
        int mode = editing == null ? AppPrefs.CUSTOM_MODE_SINGLE : editing.mode;
        String currency = editing == null ? "CNY" : editing.currency;
        String[] auths = new String[]{
                getString(R.string.custom_auth_bearer),
                getString(R.string.custom_auth_xkey),
                getString(R.string.custom_auth_cookie)
        };
        spAuth.setAdapter(tintedAdapter(auths));
        spAuth.setSelection(auth == ProviderConfig.AUTH_X_API_KEY ? 1
                : auth == ProviderConfig.AUTH_COOKIE ? 2 : 0);
        spAuth.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                updateHint();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });

        spMode.setAdapter(tintedAdapter(new String[]{
                getString(R.string.custom_mode_single), getString(R.string.custom_mode_oneapi)}));
        spMode.setSelection(mode == AppPrefs.CUSTOM_MODE_ONEAPI ? 1 : 0);
        spMode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                updateModeFields(position == 1);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        updateModeFields(mode == AppPrefs.CUSTOM_MODE_ONEAPI);

        spCurrency.setAdapter(tintedAdapter(new String[]{"CNY", "USD"}));
        spCurrency.setSelection("USD".equals(currency) ? 1 : 0);
    }

    private ArrayAdapter<String> tintedAdapter(String[] values) {
        return new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, values) {
            @Override
            public View getView(int position, View convertView, android.view.ViewGroup parent) {
                TextView v = (TextView) super.getView(position, convertView, parent);
                v.setTextColor(spec.textPrimary);
                v.setTextSize(14);
                return v;
            }

            @Override
            public View getDropDownView(int position, View convertView, android.view.ViewGroup parent) {
                TextView v = (TextView) super.getDropDownView(position, convertView, parent);
                v.setTextColor(spec.textPrimary);
                v.setBackgroundColor(spec.card);
                v.setTextSize(14);
                return v;
            }
        };
    }

    /** One-API 模式不需要 JSON 字段路径，避免用户被必填项卡住。 */
    private void updateModeFields(boolean oneApi) {
        int pathVisibility = oneApi ? View.GONE : View.VISIBLE;
        if (etPath != null) etPath.setVisibility(pathVisibility);
        if (tvPathLabel != null) tvPathLabel.setVisibility(pathVisibility);
        // 币种在两种模式下都要能选：同是 One-API 站点，有的按美元算、有的按人民币算。
        if (tvCurrencyLabel != null) tvCurrencyLabel.setVisibility(View.VISIBLE);
        if (spCurrency != null) spCurrency.setVisibility(View.VISIBLE);
        updateHint();
    }

    /**
     * 同一个提示位按当前选择换内容：选 One-API 讲站点规则，选 Cookie 讲怎么粘。
     * 两段文案都在 strings 里，不在这里拼。
     */
    private void updateHint() {
        if (tvOneApiHint == null) return;
        boolean cookie = spAuth.getSelectedItemPosition() == 2;
        boolean oneApi = spMode.getSelectedItemPosition() == 1;
        if (tvOneApiHint.getTag() == null) tvOneApiHint.setTag(tvOneApiHint.getText().toString());
        if (cookie) {
            tvOneApiHint.setText(R.string.custom_cookie_hint);
            tvOneApiHint.setVisibility(View.VISIBLE);
        } else {
            tvOneApiHint.setText(String.valueOf(tvOneApiHint.getTag()));
            tvOneApiHint.setVisibility(oneApi ? View.VISIBLE : View.GONE);
        }
    }

    private void save() {
        String name = etName.getText().toString().trim();
        String url = etUrl.getText().toString().trim();
        String path = etPath.getText().toString().trim();
        int authPos = spAuth.getSelectedItemPosition();
        int auth = authPos == 1 ? ProviderConfig.AUTH_X_API_KEY
                : authPos == 2 ? ProviderConfig.AUTH_COOKIE : ProviderConfig.AUTH_BEARER;
        int mode = spMode.getSelectedItemPosition() == 1
                ? AppPrefs.CUSTOM_MODE_ONEAPI : AppPrefs.CUSTOM_MODE_SINGLE;
        // One-API 站点的金额币种取决于站点自己的「显示类型」，这里照用户选的原样保存。
        String currency = spCurrency.getSelectedItemPosition() == 1 ? "USD" : "CNY";
        String error = ProviderConfig.validateCustom(this, name, url, auth, path, currency, mode);
        if (error != null) {
            tvError.setText(error);
            tvError.setVisibility(View.VISIBLE);
            return;
        }

        // 同名单会让人分不清谁是谁，直接拦掉。
        for (CustomProviderStore.Item other : CustomProviderStore.list(this)) {
            if (other.id != editingId && name.equalsIgnoreCase(other.name.trim())) {
                tvError.setText(getString(R.string.custom_name_exists));
                tvError.setVisibility(View.VISIBLE);
                return;
            }
        }

        CustomProviderStore.Item item = new CustomProviderStore.Item();
        item.id = editingId;
        item.name = name;
        item.url = url;
        item.auth = auth;
        item.currency = currency;
        item.path = path;
        item.mode = mode;

        int savedId;
        if (editingId > 0) {
            if (!CustomProviderStore.update(this, item)) {
                tvError.setText(getString(R.string.custom_save_failed));
                tvError.setVisibility(View.VISIBLE);
                return;
            }
            savedId = editingId;
        } else {
            savedId = CustomProviderStore.add(this, item);
            if (savedId < 0) {
                tvError.setText(getString(R.string.custom_limit_reached));
                tvError.setVisibility(View.VISIBLE);
                return;
            }
        }
        android.widget.Toast.makeText(this,
                getString(R.string.custom_saved) + name,
                android.widget.Toast.LENGTH_SHORT).show();
        LocalNetworkPermission.onConfigChanged(this);
        setResult(RESULT_OK, new Intent().putExtra(EXTRA_SAVED_ID, savedId));
        finish();
    }
}
