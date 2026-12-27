package com.imeguard.client.overlay;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * All configurable colours of the in-game candidate panel and mode badge.
 * Values are stored as #AARRGGBB strings; #RRGGBB is also accepted as opaque.
 */
public enum OverlayColor {
    PANEL_BACKGROUND("panelBackground", "候选栏背景", 0xF3151A22, Group.CANDIDATE),
    PANEL_BORDER("panelBorder", "候选栏边框", 0xFF3B4B60, Group.CANDIDATE),
    PREEDIT_TEXT("preeditText", "组字拼音文字", 0xFFFFD58A, Group.CANDIDATE),
    CANDIDATE_TEXT("candidateText", "普通候选文字", 0xFFE7ECF3, Group.CANDIDATE),
    SELECTED_BACKGROUND("selectedBackground", "选中项背景", 0xFF355B82, Group.CANDIDATE),
    SELECTED_TEXT("selectedText", "选中项文字", 0xFFFFFFFF, Group.CANDIDATE),
    BADGE_CHINESE_BACKGROUND("badgeChineseBackground", "中文徽标背景", 0xFF284D72, Group.BADGE),
    BADGE_CHINESE_BORDER("badgeChineseBorder", "中文徽标边框", 0xFF89B2D9, Group.BADGE),
    BADGE_ENGLISH_BACKGROUND("badgeEnglishBackground", "英文徽标背景", 0xFF3B4048, Group.BADGE),
    BADGE_ENGLISH_BORDER("badgeEnglishBorder", "英文徽标边框", 0xFF87919E, Group.BADGE),
    BADGE_TEXT("badgeText", "徽标文字", 0xFFF5F7FA, Group.BADGE);

    public enum Group {
        CANDIDATE("候选栏"),
        BADGE("状态徽标");

        private final String label;

        Group(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private static final Pattern HEX_COLOUR = Pattern.compile("[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8}");

    private final String configKey;
    private final String label;
    private final int defaultArgb;
    private final Group group;

    OverlayColor(String configKey, String label, int defaultArgb, Group group) {
        this.configKey = configKey;
        this.label = label;
        this.defaultArgb = defaultArgb;
        this.group = group;
    }

    public String configKey() {
        return configKey;
    }

    public String label() {
        return label;
    }

    public int defaultArgb() {
        return defaultArgb;
    }

    public Group group() {
        return group;
    }

    public String defaultHex() {
        return format(defaultArgb);
    }

    /** Returns the ARGB value, or null if the text is not #RRGGBB / #AARRGGBB. */
    public static Integer parse(String text) {
        if (text == null) {
            return null;
        }
        String hex = text.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (!HEX_COLOUR.matcher(hex).matches()) {
            return null;
        }
        long value = Long.parseLong(hex, 16);
        if (hex.length() == 6) {
            value |= 0xFF000000L;
        }
        return (int)value;
    }

    public static String format(int argb) {
        return String.format(Locale.ROOT, "#%08X", argb);
    }
}
