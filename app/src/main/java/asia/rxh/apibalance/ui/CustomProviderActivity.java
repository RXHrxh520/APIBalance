package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.model.ThemeSpec;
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

    private ThemeSpec spec;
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

        setupSpinners();
        etName.setText(AppPrefs.getCustomProviderName(this));
        etUrl.setText(AppPrefs.getCustomProviderUrl(this));
        etPath.setText(AppPrefs.getCustomProviderPath(this));

        View save = findViewById(R.id.cp_save);
        if (save != null) save.setOnClickListener(v -> save());

        ThemeUtils.apply(root);
        ThemeUtils.applySystemBars(this);
    }

    private void setupSpinners() {
        String[] auths = new String[]{
                getString(R.string.custom_auth_bearer),
                getString(R.string.custom_auth_xkey)
        };
        spAuth.setAdapter(tintedAdapter(auths));
        spAuth.setSelection(AppPrefs.getCustomProviderAuth(this) == ProviderConfig.AUTH_X_API_KEY ? 1 : 0);

        spMode.setAdapter(tintedAdapter(new String[]{
                getString(R.string.custom_mode_single), getString(R.string.custom_mode_oneapi)}));
        spMode.setSelection(AppPrefs.getCustomProviderMode(this) == AppPrefs.CUSTOM_MODE_ONEAPI ? 1 : 0);
        spMode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                updateModeFields(position == 1);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        updateModeFields(AppPrefs.getCustomProviderMode(this) == AppPrefs.CUSTOM_MODE_ONEAPI);

        spCurrency.setAdapter(tintedAdapter(new String[]{"CNY", "USD"}));
        spCurrency.setSelection("USD".equals(AppPrefs.getCustomProviderCurrency(this)) ? 1 : 0);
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
        if (tvOneApiHint != null) tvOneApiHint.setVisibility(oneApi ? View.VISIBLE : View.GONE);
        if (tvCurrencyLabel != null) tvCurrencyLabel.setVisibility(oneApi ? View.GONE : View.VISIBLE);
        if (spCurrency != null) spCurrency.setVisibility(oneApi ? View.GONE : View.VISIBLE);
    }

    private void save() {
        String name = etName.getText().toString().trim();
        String url = etUrl.getText().toString().trim();
        String path = etPath.getText().toString().trim();
        int auth = spAuth.getSelectedItemPosition() == 1
                ? ProviderConfig.AUTH_X_API_KEY : ProviderConfig.AUTH_BEARER;
        int mode = spMode.getSelectedItemPosition() == 1
                ? AppPrefs.CUSTOM_MODE_ONEAPI : AppPrefs.CUSTOM_MODE_SINGLE;
        // One-API 的 hard_limit_usd / total_usage 固定美元，避免表单里显示一个无效的 CNY。
        String currency = mode == AppPrefs.CUSTOM_MODE_ONEAPI
                ? "USD" : (spCurrency.getSelectedItemPosition() == 1 ? "USD" : "CNY");
        String error = ProviderConfig.validateCustom(this, name, url, auth, path, currency, mode);
        if (error != null) {
            tvError.setText(error);
            tvError.setVisibility(View.VISIBLE);
            return;
        }

        AppPrefs.setCustomProviderName(this, name);
        AppPrefs.setCustomProviderUrl(this, url);
        AppPrefs.setCustomProviderAuth(this, auth);
        AppPrefs.setCustomProviderCurrency(this, currency);
        AppPrefs.setCustomProviderPath(this, path);
        AppPrefs.setCustomProviderMode(this, mode);
        android.widget.Toast.makeText(this,
                getString(R.string.custom_saved) + name,
                android.widget.Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK, new Intent());
        finish();
    }
}
