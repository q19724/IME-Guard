package com.imeguard.client.overlay;

import java.util.Locale;

/**
 * How IME Guard draws the text shadow of candidate-bar text.
 *
 * <p>Minecraft renders the shadow by drawing the same glyph again at (+1,+1)
 * with the RGB channels multiplied by 0.25. That looks fine for light text on
 * a dark panel, but a dark text colour and its even darker shadow are nearly
 * indistinguishable on a light panel (a visible ghost). {@link #AUTO} keeps
 * the shadow only when the text/shadow luminance contrast is at least 3:1;
 * otherwise it draws the text without a shadow. The 3:1 threshold is our
 * heuristic (the WCAG non-text threshold), not a game setting.</p>
 */
public enum FontShadowMode {
    AUTO("自动", "自动：浅色文字保留立体阴影；深色文字与阴影太接近时自动关闭阴影，避免浅色背景上的重影。"),
    ON("开启", "开启：始终使用 Minecraft 默认字体阴影（深色文字在浅色背景上可能出现重影）。"),
    OFF("关闭", "关闭：始终不绘制字体阴影。");

    /** AUTO keeps the shadow when text and its 25% shadow reach this ratio. */
    public static final double AUTO_MIN_CONTRAST = 3.0;

    private final String label;
    private final String description;

    FontShadowMode(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    /** Whether candidate-bar text of this ARGB colour should be drawn with a drop shadow. */
    public boolean useShadow(int textArgb) {
        if (this == ON) {
            return true;
        }
        if (this == OFF) {
            return false;
        }
        int opaqueText = 0xFF000000 | (textArgb & 0xFFFFFF);
        return ThemeContrast.contrastRatio(opaqueText, shadowArgb(opaqueText)) >= AUTO_MIN_CONTRAST;
    }

    /** Mirrors Minecraft's shadow calculation closely enough for the heuristic. */
    private static int shadowArgb(int textArgb) {
        int r = (int)(((textArgb >>> 16) & 0xFF) * 0.25F);
        int g = (int)(((textArgb >>> 8) & 0xFF) * 0.25F);
        int b = (int)((textArgb & 0xFF) * 0.25F);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Case-insensitive config parser; invalid or missing text falls back to AUTO. */
    public static FontShadowMode parse(String value) {
        if (value != null) {
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // fall through to the default
            }
        }
        return AUTO;
    }
}
