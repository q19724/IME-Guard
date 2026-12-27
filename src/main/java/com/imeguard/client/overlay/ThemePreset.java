package com.imeguard.client.overlay;

import java.util.Optional;

/**
 * Built-in colour styles. A preset only writes the eleven colour values; the
 * current preset is detected by comparing the configured theme with these
 * values, so editing any colour turns the theme into "custom".
 *
 * <p>Beyond the original IME Guard dark palette, the colour families take
 * inspiration from Nord (https://www.nordtheme.com/docs/colors-and-palettes),
 * Catppuccin Mocha (https://github.com/catppuccin/catppuccin) and
 * Solarized Light (https://github.com/altercation/solarized). Some role
 * colours are adapted to keep small UI text readable.</p>
 */
public enum ThemePreset {
    DARK_DEFAULT("深色默认", "最初的深色外观。", OverlayTheme.DEFAULT),
    AURORA("极光蓝", "Nord 色卡灵感的冰蓝极光风。", new OverlayTheme(
            0xF32E3440, // panelBackground (Nord polar night)
            0xFF5E81AC, // panelBorder
            0xFFEBCB8B, // preeditText (Nord aurora yellow)
            0xFFECEFF4, // candidateText (Nord snow storm)
            0xFF88C0D0, // selectedBackground (Nord frost)
            0xFF2E3440, // selectedText
            0xFF88C0D0, // badgeChineseBackground
            0xFFBFD9E2, // badgeChineseBorder
            0xFFA3BE8C, // badgeEnglishBackground (Nord aurora green)
            0xFFCBDFB7, // badgeEnglishBorder
            0xFF2E3440  // badgeText
    )),
    MIST_PURPLE("薄雾紫", "Catppuccin Mocha 灵感的暗紫夜色。", new OverlayTheme(
            0xF31E1E2E, // panelBackground (Catppuccin Mocha base)
            0xFF585B70, // panelBorder (surface2)
            0xFFF9E2AF, // preeditText (yellow)
            0xFFCDD6F4, // candidateText (text)
            0xFF89B4FA, // selectedBackground (blue)
            0xFF11111B, // selectedText (crust)
            0xFF89B4FA, // badgeChineseBackground
            0xFFB4BEFE, // badgeChineseBorder (lavender)
            0xFFCBA6F7, // badgeEnglishBackground (mauve)
            0xFFE5C9FF, // badgeEnglishBorder (lightened mauve)
            0xFF11111B  // badgeText
    )),
    DAYLIGHT("日光浅色", "Solarized Light 灵感的暖色纸张风。", new OverlayTheme(
            0xFFFDF6E3, // panelBackground (Solarized base3)
            0xFF93A1A1, // panelBorder (base1)
            0xFF9A4F00, // preeditText (darkened orange for small-text contrast)
            0xFF073642, // candidateText (base02, dark teal)
            0xFFA8C7D8, // selectedBackground (lightened blue)
            0xFF073642, // selectedText
            0xFF8CCBC4, // badgeChineseBackground (lightened cyan)
            0xFF2AA198, // badgeChineseBorder (cyan)
            0xFFE6C27A, // badgeEnglishBackground (lightened yellow)
            0xFFB58900, // badgeEnglishBorder (yellow)
            0xFF073642  // badgeText
    )),
    HIGH_CONTRAST("高对比", "黑底配高亮黄/青，优先保证可读性。", new OverlayTheme(
            0xFF000000, // panelBackground
            0xFFFFFFFF, // panelBorder
            0xFFFFE600, // preeditText
            0xFFFFFFFF, // candidateText
            0xFFFFE600, // selectedBackground
            0xFF000000, // selectedText
            0xFFFFE600, // badgeChineseBackground
            0xFFFFFFFF, // badgeChineseBorder
            0xFF00E5FF, // badgeEnglishBackground
            0xFFFFFFFF, // badgeEnglishBorder
            0xFF000000  // badgeText
    ));

    private final String label;
    private final String description;
    private final OverlayTheme theme;

    ThemePreset(String label, String description, OverlayTheme theme) {
        this.label = label;
        this.description = description;
        this.theme = theme;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    public OverlayTheme theme() {
        return theme;
    }

    public static Optional<ThemePreset> match(OverlayTheme theme) {
        for (ThemePreset preset : values()) {
            if (preset.theme.equals(theme)) {
                return Optional.of(preset);
            }
        }
        return Optional.empty();
    }
}
