package asia.rxh.apibalance.data;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 备份 extra.txt 白名单：纯展示偏好可迁移，行为/安全开关绝不能被伪造备份写回。 */
public class BackupExtrasTest {

    @Test
    public void allowsOnlyWhitelistedDisplayPrefs() {
        assertTrue(BackupExtras.isAllowedPref("settings", "nickname", 's'));
        assertTrue(BackupExtras.isAllowedPref("settings", "language", 'i'));
        assertTrue(BackupExtras.isAllowedPref("theme", "style_index", 'i'));
        assertTrue(BackupExtras.isAllowedPref("theme", "color_index", 'i'));
    }

    @Test
    public void rejectsSecurityAndBehaviorSwitches() {
        assertFalse(BackupExtras.isAllowedPref("settings", "lock_enabled", 'i'));
        assertFalse(BackupExtras.isAllowedPref("settings", "hide_balance", 'i'));
        assertFalse(BackupExtras.isAllowedPref("settings", "priv_noscreenshot", 'i'));
        assertFalse(BackupExtras.isAllowedPref("settings", "proxy_enabled", 'i'));
        assertFalse(BackupExtras.isAllowedPref("settings", "pro_mode", 'i'));
        assertFalse(BackupExtras.isAllowedPref("settings", "exp_emergency_backup", 'i'));
        assertFalse(BackupExtras.isAllowedPref("other", "nickname", 's'));
    }

    @Test
    public void rejectsWrongValueType() {
        assertFalse(BackupExtras.isAllowedPref("settings", "nickname", 'i'));
        assertFalse(BackupExtras.isAllowedPref("settings", "language", 's'));
    }
}
