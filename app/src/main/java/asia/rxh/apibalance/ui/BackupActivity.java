package asia.rxh.apibalance.ui;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.data.AppPrefs;
import asia.rxh.apibalance.model.AccountManager;
import asia.rxh.apibalance.model.CustomProviderStore;
import asia.rxh.apibalance.model.ProviderConfig;
import asia.rxh.apibalance.util.AppExecutors;
import asia.rxh.apibalance.util.CryptoManager;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.util.EnvChecker;
import asia.rxh.apibalance.util.ThemeManager;
import asia.rxh.apibalance.util.ThemeUtils;
import asia.rxh.apibalance.util.WindowInsetsUtil;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.SecureRandom;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** 备份与恢复：把 shared_prefs、databases 和 API Key 打包后用口令加密。 */
public class BackupActivity extends Activity {

    private static final int REQ_RESTORE = 8101;
    /** v3 格式头；v1/v2 已不再产出，也不再在 App 内解密，统一引导到网页转换工具。 */
    private static final byte[] MAGIC = {'R', 'X', 'H', 'B', 'K', '3'};
    private static final byte[] MAGIC_V2 = {'R', 'X', 'H', 'B', 'K', '2'};
    private static final int PBKDF2_ITERATIONS = 600000; // 每次备份 60 万次 PBKDF2-SHA256
    private static final String CONVERTER_URL =
            "https://rxhrxh520.github.io/APIBalance/backup-convert.html";
    private static final int MAX_ENTRY_BYTES = 64 * 1024 * 1024;
    private static final int MAX_TOTAL_BYTES = 256 * 1024 * 1024;

    private int format = 0;
    private Uri pendingRestore;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppPrefs.wrapLocale(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(ThemeManager.themeRes(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_backup);
        ThemeUtils.applySystemBars(this);
        View root = findViewById(R.id.bk_root);
        PageScaffold.install(this, root, getString(R.string.backup_row_title), v -> finish());
        buildRows();
        ThemeUtils.apply(root);
    }

    /** 两张操作卡走统一列表行组件：彩色图标底座、可换行文字、按压缩放反馈。 */
    private void buildRows() {
        LinearLayout box = findViewById(R.id.bk_rows);
        if (box == null) return;
        box.removeAllViews();

        UiKit.Row backup = UiKit.row(this, R.drawable.ic_repo, UiKit.PALETTE[0],
                getString(R.string.backup_do),
                getString(format == 0 ? R.string.backup_export_bin : R.string.backup_export_zip),
                null, true);
        backup.view.setId(R.id.bk_do_backup);
        backup.desc.setId(R.id.bk_backup_desc);
        UiKit.clickable(backup.view, v -> pickFormat());
        box.addView(backup.view, UiKit.cardLp(this, 10));

        UiKit.Row restore = UiKit.row(this, R.drawable.ic_autorenew, UiKit.PALETTE[2],
                getString(R.string.backup_restore),
                getString(R.string.backup_restore_desc), null, true);
        restore.view.setId(R.id.bk_do_restore);
        UiKit.clickable(restore.view, v -> pickBackupFile());
        box.addView(restore.view, UiKit.cardLp(this, 10));
    }

    private void pickFormat() {
        UiDialog.showActions(this, getString(R.string.backup_pick_format), null,
                new String[]{getString(R.string.backup_export_bin), getString(R.string.backup_export_zip)},
                i -> {
                    format = i;
                    TextView desc = findViewById(R.id.bk_backup_desc);
                    if (desc != null) desc.setText(i == 0 ? R.string.backup_export_bin : R.string.backup_export_zip);
                    askPasswordThenBackup();
                });
    }

    /** 口令不落盘，每次备份都重新输入。 */
    private void askPasswordThenBackup() {
        UiDialog.showPasswordWithDesc(this, getString(R.string.backup_need_pwd),
                getString(R.string.backup_need_pwd_desc), getString(R.string.backup_pwd_hint), "", text -> {
                    if (text == null || text.trim().length() < 4) {
                        toast(getString(R.string.backup_pwd_short));
                        return;
                    }
                    doBackup(text.trim());
                });
    }

    private void doBackup(final String pwd) {
        toast(getString(R.string.backup_starting));
        AppExecutors.io().execute(() -> {
            try {
                byte[] zip = collectIntoZip();
                byte[] blob = encrypt(signZip(zip, pwd), pwd);
                byte[] payload = blob;
                String ext = ".bin";
                if (format == 1) {
                    ByteArrayOutputStream zb = new ByteArrayOutputStream();
                    ZipOutputStream z = new ZipOutputStream(zb);
                    z.putNextEntry(new ZipEntry("backup.enc"));
                    z.write(blob);
                    z.closeEntry();
                    z.finish();
                    z.close();
                    payload = zb.toByteArray();
                    ext = ".zip";
                }
                String name = "APIBalance_backup_" + System.currentTimeMillis() + ext;
                String where = saveToDownloads(payload, name);
                runOnUiThread(() -> {
                    android.widget.Toast.makeText(this,
                            getString(R.string.backup_saved) + "\n" + where,
                            android.widget.Toast.LENGTH_LONG).show();
                });
            } catch (Throwable t) {
                runOnUiThread(() -> toast(getString(R.string.backup_failed)));
            }
        });
    }

    private String saveToDownloads(byte[] data, String name) throws Throwable {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream");
            cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_DOWNLOADS);
            Uri uri = getContentResolver()
                    .insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri != null) {
                java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                if (os != null) {
                    os.write(data);
                    os.flush();
                    os.close();
                }
                return "Download/" + name;
            }
        }
        File dir = android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS);
        // Android 8/9 写公共目录要 WRITE_EXTERNAL_STORAGE；没授权就落到应用私有外部目录，避免直接失败
        boolean canPublic = android.os.Build.VERSION.SDK_INT < 29
                && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (android.os.Build.VERSION.SDK_INT >= 29) canPublic = true; // 走 MediaStore
        if (canPublic && dir != null && (dir.exists() || dir.mkdirs())) {
            File f = new File(dir, name);
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(data);
            }
            return f.getAbsolutePath();
        }
        File f2 = new File(getExternalFilesDir(null), name);
        try (FileOutputStream fos = new FileOutputStream(f2)) {
            fos.write(data);
        }
        return f2.getAbsolutePath();
    }

    private byte[] collectIntoZip() throws Throwable {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ZipOutputStream zos = new ZipOutputStream(bos);
        // keys.txt 保持旧格式（C/P/A 凭据），旧版本 App 也能照常恢复；
        // extra.txt 携带新版数据（历史、用量与白名单展示偏好），旧版本会忽略该条目。
        addKeys(zos);
        addExtras(zos);
        zos.finish();
        zos.close();
        return bos.toByteArray();
    }

    /** 主 Key 和多账户 Key 都写入 keys.txt；账户名用 Base64，避免分隔符冲突。 */
    private void addKeys(ZipOutputStream zos) throws Throwable {
        StringBuilder sb = new StringBuilder();
        // 自定义配置也带上，否则恢复后 Key 找不到对应条目。
        for (CustomProviderStore.Item it : CustomProviderStore.list(this)) {
            sb.append("C\t").append(it.id).append('\t')
                    .append(b64(CustomProviderStore.encode(it))).append('\n');
        }
        for (int pid = 0; pid <= ProviderConfig.PROVIDER_MAX; pid++) {
            String v = safeRead("provider_" + pid + "_api_key");
            if (v == null || v.isEmpty()) continue;
            sb.append("P\t").append(pid).append('\t').append(b64(v)).append('\n');
        }
        for (int pid = 0; pid <= ProviderConfig.PROVIDER_MAX; pid++) {
            List<AccountManager.Account> accounts = AccountManager.getAccounts(this, pid);
            for (AccountManager.Account a : accounts) {
                if (a == null || a.key == null || a.key.isEmpty()) continue;
                sb.append("A\t").append(pid).append('\t')
                        .append(b64(a.name == null ? "" : a.name)).append('\t')
                        .append(b64(a.key)).append('\n');
            }
        }
        if (sb.length() == 0) return;
        zos.putNextEntry(new ZipEntry("keys.txt"));
        zos.write(sb.toString().getBytes("UTF-8"));
        zos.closeEntry();
    }

    /** 新版数据扩展：写入单独条目，不改 keys.txt 的字段顺序，旧备份/旧版客户端都兼容。 */
    private void addExtras(ZipOutputStream zos) throws Throwable {
        String extra = asia.rxh.apibalance.data.BackupExtras.collect(this);
        if (extra == null || extra.isEmpty()) return;
        byte[] data = extra.getBytes("UTF-8");
        if (data.length > asia.rxh.apibalance.data.BackupExtras.MAX_SIZE_BYTES) return;
        zos.putNextEntry(new ZipEntry(asia.rxh.apibalance.data.BackupExtras.ENTRY));
        zos.write(data);
        zos.closeEntry();
    }

    private String safeRead(String key) {
        try {
            return CryptoManager.read(this, key);
        } catch (Throwable t) {
            return null;
        }
    }

    private void addDir(ZipOutputStream zos, File dir, String prefix) throws Throwable {
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f == null || !f.isFile()) continue;
            String n = f.getName();
            if (n.endsWith("-journal") || n.endsWith("-wal")) continue;
            // 旧备份口令和本机 Keystore 密文没有恢复价值，不带走
            if ("backup_prefs.xml".equals(n) || "secure_prefs.xml".equals(n)
                    || "ds_backup_prefs.xml".equals(n) || "ds_secure_prefs.xml".equals(n)) continue;
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (InputStream in = new java.io.FileInputStream(f)) {
                byte[] buf = new byte[8192];
                int c;
                while ((c = in.read(buf)) > 0) {
                    b.write(buf, 0, c);
                    if (b.size() > MAX_ENTRY_BYTES) throw new java.io.IOException("entry too large");
                }
            }
            zos.putNextEntry(new ZipEntry(prefix + n));
            zos.write(b.toByteArray());
            zos.closeEntry();
        }
    }

    private void pickBackupFile() {
        try {
            Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            it.addCategory(Intent.CATEGORY_OPENABLE);
            it.setType("*/*");
            startActivityForResult(it, REQ_RESTORE);
        } catch (Throwable t) {
            toast(getString(R.string.backup_restore_failed));
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_RESTORE || res != RESULT_OK || data == null || data.getData() == null) return;
        pendingRestore = data.getData();
        UiDialog.showPasswordWithDesc(this, getString(R.string.backup_need_pwd),
                getString(R.string.backup_need_pwd_desc), getString(R.string.backup_pwd_hint), "", text -> {
                    if (text == null || text.trim().length() < 4) {
                        toast(getString(R.string.backup_pwd_short));
                        return;
                    }
                    doRestore(pendingRestore, text.trim());
                });
    }

    private void doRestore(final Uri uri, final String pwd) {
        toast(getString(R.string.backup_restoring));
        AppExecutors.io().execute(() -> {
            try {
                byte[] raw = readAll(uri);
                if (raw.length > 4 && raw[0] == 0x50 && raw[1] == 0x4B) {
                    ZipInputStream z0 = new ZipInputStream(new ByteArrayInputStream(raw));
                    ZipEntry e0 = z0.getNextEntry();
                    if (e0 != null) raw = readEntry(z0, MAX_ENTRY_BYTES);
                    z0.close();
                }
                byte[] zip = decrypt(raw, pwd);
                // 先验签再落盘：签名不对或没有签名，直接拒绝，避免恶意备份注入偏好
                zip = verifyAndStrip(zip, pwd);
                final int failed = unpackZip(zip);
                final String doneText = failed > 0
                        ? getString(R.string.backup_restored) + "\n\n"
                                + getString(R.string.backup_restored_partial, failed)
                        : getString(R.string.backup_restored);
                runOnUiThread(() -> UiDialog.showConfirm(this, getString(R.string.backup_row_title),
                        doneText, getString(R.string.h_004), null,
                        () -> {
                            Intent it = new Intent(BackupActivity.this, MainActivity.class);
                            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(it);
                            android.os.Process.killProcess(android.os.Process.myPid());
                        }, null));
            } catch (Throwable t) {
                if (t instanceof LegacyBackupException) {
                    runOnUiThread(this::showLegacyConverter);
                    return;
                }
                final boolean sigBad = t instanceof SecurityException;
                runOnUiThread(() -> toast(getString(sigBad
                        ? R.string.backup_sig_bad : R.string.backup_restore_failed)));
            }
        });
    }

    /** 旧格式备份：不猜、不勉强解，直接说清楚去哪里转换（转换在浏览器里完成，文件不出本机）。 */
    private void showLegacyConverter() {
        UiDialog.showConfirm(this, getString(R.string.backup_legacy_title),
                getString(R.string.backup_legacy_msg, CONVERTER_URL),
                getString(R.string.backup_legacy_open), getString(R.string.dlg_cancel),
                () -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(CONVERTER_URL)));
                    } catch (Throwable t) {
                        toast(CONVERTER_URL);
                    }
                }, null);
    }

    private byte[] readAll(Uri uri) throws Throwable {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new java.io.IOException("no stream");
        try (InputStream is = in) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                b.write(buf, 0, n);
                if (b.size() > MAX_TOTAL_BYTES) throw new java.io.IOException("too large");
            }
            return b.toByteArray();
        }
    }

    private static byte[] readEntry(ZipInputStream zis, int limit) throws Throwable {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = zis.read(buf)) > 0) {
            b.write(buf, 0, n);
            if (b.size() > limit) throw new java.io.IOException("entry too large");
        }
        return b.toByteArray();
    }

    /**
     * 解包恢复。返回未能写入的记录条数：恢复是“尽力而为”，但失败条数必须回传给用户，
     * 不能恢复完一半还提示“已恢复”。
     */
    private int unpackZip(byte[] zip) throws Throwable {
        int failed = 0;
        ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zip));
        try {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                String name = e.getName().replace('\\', '/');
                // 恢复白名单：keys.txt 与新版 extra.txt。其余 shared_prefs / databases 一律不写，
                // 否则伪造备份可以塞 lock_enabled、hide_balance 这类行为开关；
                // extra.txt 内部也只按固定白名单校验键名和类型。
                if ("keys.txt".equals(name)) {
                    failed += readKeysInto(zis);
                } else if (asia.rxh.apibalance.data.BackupExtras.ENTRY.equals(name)) {
                    byte[] raw = readEntry(zis, asia.rxh.apibalance.data.BackupExtras.MAX_SIZE_BYTES);
                    String txt = new String(raw, "UTF-8");
                    failed += asia.rxh.apibalance.data.BackupExtras.restore(this, txt);
                }
                // 其余条目直接跳过，不落盘
            }
        } finally {
            zis.close();
        }
        return failed;
    }

    /** 内置服务商或已恢复的自定义服务商，其它 id 一律丢弃。 */
    private static boolean isKnownProvider(int pid) {
        return pid >= 0 && (pid <= ProviderConfig.PROVIDER_MAX || ProviderConfig.isCustomId(pid));
    }

    /** keys.txt：P=主 Key，A=多账户；同时兼容旧版“pid\tBase64”格式。返回写失败的条数。 */
    private int readKeysInto(ZipInputStream zis) throws Throwable {
        int failed = 0;
        String txt = new String(readEntry(zis, 4 * 1024 * 1024), "UTF-8");
        for (String line : txt.split("\n")) {
            if (line.trim().isEmpty()) continue;
            String[] parts = line.split("\t");
            try {
                boolean ok;
                if ("C".equals(parts[0]) && parts.length >= 3) {
                    CustomProviderStore.Item it = CustomProviderStore.decode(unb64(parts[2]));
                    ok = it != null && CustomProviderStore.restore(this, it);
                } else if ("P".equals(parts[0]) && parts.length >= 3) {
                    int pid = Integer.parseInt(parts[1]);
                    if (!isKnownProvider(pid)) continue;
                    ok = CryptoManager.save(this, "provider_" + pid + "_api_key", unb64(parts[2]));
                } else if ("A".equals(parts[0]) && parts.length >= 4) {
                    int pid = Integer.parseInt(parts[1]);
                    if (!isKnownProvider(pid)) continue;
                    ok = AccountManager.saveAccount(this, pid, unb64(parts[2]), unb64(parts[3]));
                } else if (parts.length >= 2) {
                    int pid = Integer.parseInt(parts[0]);
                    if (!isKnownProvider(pid)) continue;
                    ok = CryptoManager.save(this, "provider_" + pid + "_api_key", unb64(parts[1]));
                } else {
                    ok = false;
                }
                if (!ok) failed++;
            } catch (Throwable t) {
                failed++;
                Diag.w("BackupActivity.readKeys", t);
            }
        }
        return failed;
    }

    // ---------- 崩溃页紧急导出 ----------

    /** 崩溃页使用：导出与普通备份相同格式的加密文件，返回保存位置。 */
    public static String emergencyExport(android.content.Context ctx, String pwd) throws Throwable {
        byte[] zip = collectZipStatic(ctx);
        byte[] blob = encrypt(signZip(zip, pwd), pwd);
        String name = "APIBalance_emergency_" + System.currentTimeMillis() + ".bin";
        return saveToDownloadsStatic(ctx, blob, name);
    }

    private static byte[] collectZipStatic(android.content.Context ctx) throws Throwable {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ZipOutputStream zos = new ZipOutputStream(bos);
        // 同上：keys.txt（旧格式凭据）+ extra.txt（新版数据，旧版忽略）
        addKeysStatic(ctx, zos);
        String extra = asia.rxh.apibalance.data.BackupExtras.collect(ctx);
        if (extra != null && !extra.isEmpty()) {
            byte[] data = extra.getBytes("UTF-8");
            if (data.length <= asia.rxh.apibalance.data.BackupExtras.MAX_SIZE_BYTES) {
                zos.putNextEntry(new ZipEntry(asia.rxh.apibalance.data.BackupExtras.ENTRY));
                zos.write(data);
                zos.closeEntry();
            }
        }
        zos.finish();
        zos.close();
        return bos.toByteArray();
    }

    private static void addKeysStatic(android.content.Context ctx, ZipOutputStream zos) throws Throwable {
        StringBuilder sb = new StringBuilder();
        for (CustomProviderStore.Item it : CustomProviderStore.list(ctx)) {
            sb.append("C\t").append(it.id).append('\t')
                    .append(b64(CustomProviderStore.encode(it))).append('\n');
        }
        for (int pid = 0; pid <= ProviderConfig.PROVIDER_MAX; pid++) {
            String v = safeReadStatic(ctx, "provider_" + pid + "_api_key");
            if (v == null || v.isEmpty()) continue;
            sb.append("P\t").append(pid).append('\t').append(b64(v)).append('\n');
        }
        for (int pid = 0; pid <= ProviderConfig.PROVIDER_MAX; pid++) {
            List<AccountManager.Account> accounts = AccountManager.getAccounts(ctx, pid);
            for (AccountManager.Account a : accounts) {
                if (a == null || a.key == null || a.key.isEmpty()) continue;
                sb.append("A\t").append(pid).append('\t')
                        .append(b64(a.name == null ? "" : a.name)).append('\t')
                        .append(b64(a.key)).append('\n');
            }
        }
        if (sb.length() == 0) return;
        zos.putNextEntry(new ZipEntry("keys.txt"));
        zos.write(sb.toString().getBytes("UTF-8"));
        zos.closeEntry();
    }

    private static String safeReadStatic(android.content.Context ctx, String key) {
        try {
            return CryptoManager.read(ctx, key);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void addDirStatic(ZipOutputStream zos, File dir, String prefix) throws Throwable {
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f == null || !f.isFile()) continue;
            String n = f.getName();
            if (n.endsWith("-journal") || n.endsWith("-wal")) continue;
            if ("backup_prefs.xml".equals(n) || "secure_prefs.xml".equals(n)
                    || "ds_backup_prefs.xml".equals(n) || "ds_secure_prefs.xml".equals(n)) continue;
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (InputStream in = new java.io.FileInputStream(f)) {
                byte[] buf = new byte[8192];
                int c;
                while ((c = in.read(buf)) > 0) {
                    b.write(buf, 0, c);
                    if (b.size() > MAX_ENTRY_BYTES) throw new java.io.IOException("entry too large");
                }
            }
            zos.putNextEntry(new ZipEntry(prefix + n));
            zos.write(b.toByteArray());
            zos.closeEntry();
        }
    }

    private static String saveToDownloadsStatic(android.content.Context ctx, byte[] data, String name)
            throws Throwable {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream");
            cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_DOWNLOADS);
            Uri uri = ctx.getContentResolver()
                    .insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri != null) {
                java.io.OutputStream os = ctx.getContentResolver().openOutputStream(uri);
                if (os != null) {
                    os.write(data);
                    os.flush();
                    os.close();
                }
                return "Download/" + name;
            }
        }
        File dir = android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS);
        boolean canPublic = android.os.Build.VERSION.SDK_INT >= 29
                || ctx.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (canPublic && dir != null && (dir.exists() || dir.mkdirs())) {
            File f = new File(dir, name);
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(data);
            }
            return f.getAbsolutePath();
        }
        File f2 = new File(ctx.getExternalFilesDir(null), name);
        try (FileOutputStream fos = new FileOutputStream(f2)) {
            fos.write(data);
        }
        return f2.getAbsolutePath();
    }

    // ---------- 加密 ----------

    /** 备份尾部 40 字节：32 字节 HMAC + 8 字节标记；标记用于区分老备份。 */
    private static final byte[] SIG_MAGIC = "APIBAL01".getBytes(java.nio.charset.StandardCharsets.UTF_8);

    /** 签名密钥 = PBKDF2(口令) 再混入应用内置常量。 */
    static byte[] signKey(String pwd) throws Throwable {
        javax.crypto.SecretKeyFactory f = javax.crypto.SecretKeyFactory
                .getInstance("PBKDF2WithHmacSHA256");
        javax.crypto.spec.PBEKeySpec spec = new javax.crypto.spec.PBEKeySpec(
                pwd.toCharArray(), "APIBalance-backup-sign-v2".getBytes("UTF-8"), 10000, 256);
        byte[] pwdKey = f.generateSecret(spec).getEncoded();
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(pwdKey, "HmacSHA256"));
        return mac.doFinal(("APIBalance/" + EnvChecker.OFFICIAL_CERT_SHA256)
                .getBytes("UTF-8"));
    }

    private static byte[] hmac(byte[] data, String pwd) throws Throwable {
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(signKey(pwd), "HmacSHA256"));
        return mac.doFinal(data);
    }

    /** 给 zip 追加签名尾巴，再整体加密。 */
    static byte[] signZip(byte[] zip, String pwd) throws Throwable {
        byte[] tag = hmac(zip, pwd);
        byte[] out = new byte[zip.length + tag.length + SIG_MAGIC.length];
        System.arraycopy(zip, 0, out, 0, zip.length);
        System.arraycopy(tag, 0, out, zip.length, tag.length);
        System.arraycopy(SIG_MAGIC, 0, out, zip.length + tag.length, SIG_MAGIC.length);
        return out;
    }

    /** 校验并去掉签名尾巴；老备份（没有标记）一律拒绝，提示重新导出。 */
    static byte[] verifyAndStrip(byte[] blob, String pwd) throws Throwable {
        int tail = 32 + SIG_MAGIC.length;
        if (blob.length <= tail + 64) throw new SecurityException("backup unsigned");
        int n = blob.length - tail;
        for (int i = 0; i < SIG_MAGIC.length; i++) {
            if (blob[n + 32 + i] != SIG_MAGIC[i]) throw new SecurityException("backup unsigned");
        }
        byte[] body = java.util.Arrays.copyOfRange(blob, 0, n);
        byte[] expect = hmac(body, pwd);
        int diff = 0;
        for (int i = 0; i < 32; i++) diff |= expect[i] ^ blob[n + i];
        if (diff != 0) throw new SecurityException("backup tampered");
        return body;
    }

    /**
     * AAD 绑定格式元数据：magic || version || kdfId || 迭代次数(大端) || salt。
     * 换版本、换 KDF、换迭代次数或换 salt 都会让 GCM 直接校验失败，防降级与替换。
     * 网页转换工具 docs/assets/js/backup-convert.js 里的 aadFor() 必须与此处逐字节一致，改这里要同步改那边。
     */
    private static byte[] aad(byte[] salt) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(MAGIC, 0, MAGIC.length);
        out.write(3);
        out.write(1); // 1 = PBKDF2-HMAC-SHA256
        int it = PBKDF2_ITERATIONS;
        out.write(new byte[]{(byte) (it >>> 24), (byte) (it >>> 16), (byte) (it >>> 8), (byte) it}, 0, 4);
        out.write(salt, 0, salt.length);
        return out.toByteArray();
    }

    private static byte[] encrypt(byte[] data, String pwd) throws Throwable {
        byte[] salt = new byte[16];
        byte[] nonce = new byte[12]; // 每次加密重新取随机 nonce，绝不复用
        new SecureRandom().nextBytes(salt);
        new SecureRandom().nextBytes(nonce);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key(pwd, salt), new GCMParameterSpec(128, nonce));
        c.updateAAD(aad(salt));
        byte[] enc = c.doFinal(data);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(MAGIC);
        out.write(salt);
        out.write(nonce);
        out.write(enc);
        return out.toByteArray();
    }

    /** 只认 v3。 */
    private static byte[] decrypt(byte[] blob, String pwd) throws Throwable {
        if (blob == null || !startsWith(blob, MAGIC)) {
            throw new LegacyBackupException(startsWith(blob, MAGIC_V2) ? 2 : 1);
        }
        int off = MAGIC.length;
        if (blob.length < off + 16 + 12 + 16) throw new java.io.IOException("bad");
        byte[] salt = slice(blob, off, 16);
        byte[] nonce = slice(blob, off + 16, 12);
        byte[] enc = slice(blob, off + 28, blob.length - off - 28);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key(pwd, salt), new GCMParameterSpec(128, nonce));
        c.updateAAD(aad(salt));
        return c.doFinal(enc);
    }

    /** 旧格式备份：不再尝试解密，直接提示去网页转换（转换在浏览器本地完成，不上传）。 */
    static final class LegacyBackupException extends Exception {
        final int version;

        LegacyBackupException(int version) {
            super("legacy backup v" + version);
            this.version = version;
        }
    }

    private static SecretKeySpec key(String pwd, byte[] salt) throws Throwable {
        SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] k = f.generateSecret(new PBEKeySpec(pwd.toCharArray(), salt,
                PBKDF2_ITERATIONS, 256)).getEncoded();
        return new SecretKeySpec(k, "AES");
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data == null || data.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) if (data[i] != prefix[i]) return false;
        return true;
    }

    private static byte[] slice(byte[] data, int off, int len) {
        byte[] out = new byte[len];
        System.arraycopy(data, off, out, 0, len);
        return out;
    }

    private static String b64(String s) {
        return android.util.Base64.encodeToString(s.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                android.util.Base64.NO_WRAP);
    }

    private static String unb64(String s) {
        return new String(android.util.Base64.decode(s, android.util.Base64.NO_WRAP),
                java.nio.charset.StandardCharsets.UTF_8);
    }

    private void toast(String msg) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show();
    }
}

