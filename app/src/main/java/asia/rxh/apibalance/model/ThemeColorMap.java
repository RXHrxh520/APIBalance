package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

/** 颜色 → 语义角色。 */
public final class ThemeColorMap {

    public static final int NONE = -1;
    public static final int BG = 0;
    public static final int SURFACE = 1;
    public static final int SURFACE_VARIANT = 2;
    public static final int CARD = 3;
    public static final int INPUT = 4;
    public static final int SECTION = 5;
    public static final int PRIMARY = 6;
    public static final int ACCENT = 7;
    public static final int ACCENT_CONTAINER = 8;
    public static final int TEXT_PRIMARY = 9;
    public static final int TEXT_SECONDARY = 10;
    public static final int TEXT_DISABLED = 11;
    public static final int ON_PRIMARY = 12;
    public static final int DIVIDER = 13;
    public static final int ERROR = 14;
    public static final int ERROR_CONTAINER = 15;
    public static final int WARNING = 16;
    public static final int SUCCESS = 17;
    public static final int ON_SECTION = 18;
    public static final int BANNER = 19;
    public static final int OUTLINE = 20;
    public static final int FOOTER = 21;

    private ThemeColorMap() {
    }

    /** 背景色 → 角色：先按当前主题的色板认，认不出再退回历史色表。 */
    public static int backgroundRole(int color, ThemeSpec s) {
        int r = specBackgroundRole(color, s);
        return r != NONE ? r : legacyBackgroundRole(color);
    }

    /** 无主题上下文时的兼容入口。 */
    public static int backgroundRole(int color) {
        return legacyBackgroundRole(color);
    }

    /** 用当前主题自己的色值比对，新增主题不必再登记颜色表。 */
    private static int specBackgroundRole(int color, ThemeSpec s) {
        if (s == null || (color >>> 24) == 0) return NONE;
        if (color == s.bg) return BG;
        if (color == s.section) return SECTION;
        if (color == s.input) return INPUT;
        if (color == s.card) return CARD;
        if (color == s.surfaceVariant) return SURFACE_VARIANT;
        if (color == s.surface) return SURFACE;
        if (color == s.accent) return PRIMARY;
        if (color == s.accentContainer) return BANNER;
        if (color == s.divider) return DIVIDER;
        if (color == s.outline) return OUTLINE;
        if (color == s.error) return ERROR;
        if (color == s.errorContainer) return ERROR_CONTAINER;
        if (color == s.warning) return WARNING;
        if (color == s.success) return SUCCESS;
        return NONE;
    }

    private static int legacyBackgroundRole(int color) {
        if ((color >>> 24) == 0) return NONE;
        switch (color) {
            case 0xFFF6F3FA: // background
            case 0xFFFFF0F6: // 粉色主题 background
            case 0xFF141218: // values-night background
            case 0xFF000000:
            case 0xFF121212:
                return BG;
            case 0xFF000080: // 复古 2000 标题栏/分节
            case 0xFFFFE3EF: // 粉色主题 section
                return SECTION;
            case 0xFFFFFBFE: // surface / md_surface
                return SURFACE;
            case 0xFFF5F3FA: // surface_variant
            case 0xFFE7E0EC: // md_surface_variant
            case 0xFF2B2930:
            case 0xFF49454F:
                return SURFACE_VARIANT;
            case 0xFFFFFFFF:
            case 0xFF211F26: // values-night card_bg
            case 0xFF1C1C1C:
            case 0xFF212121:
            case 0xFF303030:
            case 0xFF424242:
            case 0xFF263238:
            case 0xFF37474F:
                return CARD;
            case 0xFFEEF0F5: // input_bg
            case 0xFFF2ECF8:
            case 0xFFFFE9F2: // 粉色主题 input
                return INPUT;
            case 0xFFE8DEF8: // banner_bg
            case 0xFF4A4458:
            case 0xFFFFD6E7: // 粉色主题 accentContainer
                return BANNER;
            case 0xFF6750A4:
            case 0xFFD0BCFF:
            case 0xFF4F378B:
            case 0xFFC2185B: // 粉色主题 accent
            case 0xFFFF4F97: // 隐藏粉色默认 accent
            case 0xFFD81B60:
            case 0xFF1565C0:
            case 0xFF00838F:
            case 0xFFF9A825:
            case 0xFF33B5E5:
            case 0xFF26A69A:
            case 0xFF008577:
            case 0xFF0000EE:
            case 0xFF00E676:
            case 0xFFFF2E9E:
                return PRIMARY;
            case 0xFF00D4AA:
                return ACCENT;
            case 0xFFCAC4D0:
            case 0xFFE0E0E0:
            case 0xFFCCCCCC:
            case 0xFFF3C6D8: // 粉色主题 divider
                return DIVIDER;
            case 0xFFF9DEDC:
            case 0xFF8C1D18:
            case 0xFFFFCDD2: // 粉色主题 errorContainer
                return ERROR_CONTAINER;
            case 0xFFB3261E:
            case 0xFFF2B8B5:
            case 0xFFC62828:
            case 0xFFCC0000:
            case 0xFFB00020: // 粉色主题 error
            case 0xFFEF5350: // 崩坏主题 accent
                return ERROR;
            case 0xFFF59E0B:
            case 0xFFFFB74D:
                return WARNING;
            case 0xFF10B981:
            case 0xFF2E7D32:
            case 0xFF006600:
            case 0xFF81C784:
                return SUCCESS;
            case 0xFFFAFAFA:
            case 0xFFF7F8F9:
                return BG;
            case 0xFFF5F5F5:
            case 0xFFF1F3F4:
                return SURFACE;
            case 0xFFE8E8E8:
            case 0xFFEDE6F4:
                return SURFACE_VARIANT;
            case 0xFF9CA3AF:
                return FOOTER;
            case 0xFF79747E:
            case 0xFF938F99:
            case 0xFF808080:
            case 0xFF9E9E9E:
            case 0xFF757575:
            case 0xFFB3B3B3:
            case 0xFFD48AA6: // 粉色主题 outline
                return OUTLINE;
            default:
                break;
        }
        if ((color >>> 24) != 0xFF) return NONE;
        int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
        if (Math.abs(r - g) < 8 && Math.abs(g - b) < 8) {
            int lum = (r * 29 + g * 59 + b * 12) / 100;
            if (lum >= 245) return CARD;
            if (lum >= 225) return BG;
            if (lum >= 200) return SURFACE;
            if (lum >= 170) return DIVIDER;
            if (lum >= 110) return OUTLINE;
            if (lum >= 45) return CARD;
            return BG;
        }
        return NONE;
    }

    /** 文字色 → 角色：先按当前主题的色板认，再看历史色表。 */
    public static int textRole(int color, ThemeSpec s, int bgRole) {
        int r = specTextRole(color, s, bgRole);
        return r != NONE ? r : legacyTextRole(color, bgRole);
    }

    /** 兼容旧签名。 */
    public static int textRole(int color, int bgRole) {
        return legacyTextRole(color, bgRole);
    }

    private static int specTextRole(int color, ThemeSpec s, int bgRole) {
        if (s == null || (color >>> 24) == 0) return NONE;
        if (color == s.textPrimary) return TEXT_PRIMARY;
        if (color == s.textSecondary) return TEXT_SECONDARY;
        if (color == s.textDisabled) return TEXT_DISABLED;
        if (color == 0xFFFFFFFF || color == s.onAccent) {
            if (bgRole == PRIMARY || bgRole == ACCENT || bgRole == ERROR) return ON_PRIMARY;
            if (bgRole == SECTION) return ON_SECTION;
            if (color == 0xFFFFFFFF) return TEXT_PRIMARY;
        }
        if (bgRole == SECTION && color == s.sectionText) return ON_SECTION;
        if (color == s.accent) return ACCENT;
        if (color == s.error) return ERROR;
        if (color == s.warning) return WARNING;
        if (color == s.success) return SUCCESS;
        return NONE;
    }

    private static int legacyTextRole(int color, int bgRole) {
        if ((color >>> 24) == 0) return NONE;
        switch (color) {
            case 0xFFFFFFFF:
            case 0xFFFFFBFE:
                if (bgRole == PRIMARY || bgRole == ACCENT || bgRole == ERROR) return ON_PRIMARY;
                if (bgRole == SECTION) return ON_SECTION;
                return TEXT_PRIMARY;
            case 0xFF000000:
            case 0xFF1C1B1F:
            case 0xFF212121:
            case 0xFFE6E1E5:
            case 0xFF4A1F33: // 粉色主题 textPrimary
                return TEXT_PRIMARY;
            case 0xFF49454F:
            case 0xFF5F6368:
            case 0xFF333333:
            case 0xFFCAC4D0:
            case 0xFF8A4B68: // 粉色主题 textSecondary
                return TEXT_SECONDARY;
            case 0xFF79747E:
            case 0xFF938F99:
            case 0xFF9AA0A6:
            case 0xFFB3B3B3:
            case 0xFF808080:
            case 0xFF666666:
            case 0xFFB08A9C: // 粉色主题 textDisabled
                return TEXT_DISABLED;
            case 0xFF6750A4:
            case 0xFFD0BCFF:
            case 0xFF4F378B:
            case 0xFF000080:
            case 0xFF0000EE:
            case 0xFF008577:
            case 0xFF26A69A:
            case 0xFF33B5E5:
            case 0xFF00E676:
            case 0xFFC2185B:
            case 0xFFD81B60:
            case 0xFF1565C0:
            case 0xFF00838F:
            case 0xFFF9A825:
            case 0xFFFF4F97:
            case 0xFFFF2E9E:
                return ACCENT;
            case 0xFFB3261E:
            case 0xFFF2B8B5:
            case 0xFFC62828:
            case 0xFFCC0000:
            case 0xFFEF5350:
            case 0xFFB00020:
                return ERROR;
            case 0xFFF59E0B:
            case 0xFFE65100:
            case 0xFFCC6600:
            case 0xFFFFB74D:
                return WARNING;
            case 0xFF10B981:
            case 0xFF2E7D32:
            case 0xFF006600:
            case 0xFF81C784:
                return SUCCESS;
            case 0xFF9CA3AF:
            case 0xFFD48AA6:
                return FOOTER;
            default:
                break;
        }
        int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
        if (Math.abs(r - g) < 8 && Math.abs(g - b) < 8) {
            int lum = (r * 29 + g * 59 + b * 12) / 100;
            if (lum >= 220) return TEXT_PRIMARY;
            if (lum >= 140) return TEXT_SECONDARY;
            if (lum >= 60) return TEXT_SECONDARY;
            return TEXT_PRIMARY;
        }
        return NONE;
    }

    /** 角色 → 当前主题里的实际颜色。 */
    public static int colorFor(ThemeSpec s, int role) {
        switch (role) {
            case BG: return s.bg;
            case SURFACE: return s.surface;
            case SURFACE_VARIANT: return s.surfaceVariant;
            case CARD: return s.card;
            case INPUT: return s.input;
            case SECTION: return s.section;
            case PRIMARY: return s.accent;
            case ACCENT: return s.accent;
            case ACCENT_CONTAINER: return s.accentContainer;
            case BANNER: return s.accentContainer;
            case TEXT_PRIMARY: return s.textPrimary;
            case TEXT_SECONDARY: return s.textSecondary;
            case TEXT_DISABLED: return s.textDisabled;
            case ON_PRIMARY: return s.onAccent;
            case ON_SECTION: return s.sectionText;
            case DIVIDER: return s.divider;
            case OUTLINE: return s.outline;
            case ERROR: return s.error;
            case ERROR_CONTAINER: return s.errorContainer;
            case WARNING: return s.warning;
            case SUCCESS: return s.success;
            case FOOTER: return s.textDisabled;
            default: return 0;
        }
    }
}
