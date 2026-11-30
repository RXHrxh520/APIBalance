package asia.rxh.apibalance;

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

/**
 * 自定义服务商表单：把原来五个连续输入框合成一页，避免配置到一半找不到上一步。
 * 校验、存储仍然走 ProviderConfig.validateCustom / AppPrefs，不引入新模型。
 */
public class CustomProviderActivity extends Activity {

    private ThemeSpec spec;
    private EditText etName, etUrl, etPath;
    private Spinner spAuth, spCurrency;
    private TextView tvError;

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
        tvError = findViewById(R.id.cp_error);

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

    private void save() {
        String name = etName.getText().toString().trim();
        String url = etUrl.getText().toString().trim();
        String path = etPath.getText().toString().trim();
        int auth = spAuth.getSelectedItemPosition() == 1
                ? ProviderConfig.AUTH_X_API_KEY : ProviderConfig.AUTH_BEARER;
        String currency = spCurrency.getSelectedItemPosition() == 1 ? "USD" : "CNY";

        String error = ProviderConfig.validateCustom(this, name, url, auth, path, currency);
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
        android.widget.Toast.makeText(this,
                getString(R.string.custom_saved) + name,
                android.widget.Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK, new Intent());
        finish();
    }
}
