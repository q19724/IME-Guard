package com.imeguard.client.overlay;

import java.util.ArrayList;
import java.util.List;

/**
 * Non-blocking readability hints for user-edited colours.
 *
 * <p>Contrast is computed with the WCAG 2.x relative-luminance formula and
 * the 4.5:1 threshold for normal-sized text (Success Criterion 1.4.3, AA):
 * (L1 + 0.05) / (L2 + 0.05). Because some colours are translucent, both the
 * layer colour and the text are composited over the fixed dark preview
 * backdrop first, exactly as they appear in the config preview.</p>
 */
public final class ThemeContrast {
    public static final double MIN_TEXT_CONTRAST = 4.5;
    // Must match ImeOverlayRenderer.PREVIEW_BACKDROP.
    private static final int PREVIEW_BACKDROP = 0xFF10141B;

    public record Issue(String label, double ratio) {
    }

    private ThemeContrast() {
    }

    public static List<Issue> issues(OverlayTheme theme) {
        List<Issue> issues = new ArrayList<>();
        int panel = over(theme.panelBackground(), PREVIEW_BACKDROP);
        add(issues, "组字拼音", theme.preeditText(), panel);
        add(issues, "普通候选", theme.candidateText(), panel);
        int selected = over(theme.selectedBackground(), panel);
        add(issues, "选中候选", theme.selectedText(), selected);
        int chineseBadge = over(theme.badgeChineseBackground(), PREVIEW_BACKDROP);
        add(issues, "中文徽标", theme.badgeText(), chineseBadge);
        int englishBadge = over(theme.badgeEnglishBackground(), PREVIEW_BACKDROP);
        add(issues, "英文徽标", theme.badgeText(), englishBadge);
        return List.copyOf(issues);
    }

    private static void add(List<Issue> issues, String label, int text, int background) {
        int effectiveText = over(text, background);
        double ratio = contrastRatio(effectiveText, background);
        if (ratio < MIN_TEXT_CONTRAST) {
            issues.add(new Issue(label, ratio));
        }
    }

    /** Straight-alpha compositing of an ARGB colour over an opaque background. */
    private static int over(int argb, int opaqueBackground) {
        double alpha = ((argb >>> 24) & 0xFF) / 255.0;
        int r = blend((argb >>> 16) & 0xFF, (opaqueBackground >>> 16) & 0xFF, alpha);
        int g = blend((argb >>> 8) & 0xFF, (opaqueBackground >>> 8) & 0xFF, alpha);
        int b = blend(argb & 0xFF, opaqueBackground & 0xFF, alpha);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int blend(int top, int bottom, double alpha) {
        return (int)Math.round(top * alpha + bottom * (1.0 - alpha));
    }

    /** Contrast ratio of two opaque ARGB colours; alpha channels are ignored here. */
    public static double contrastRatio(int argbA, int argbB) {
        double lighter = Math.max(luminance(argbA), luminance(argbB));
        double darker = Math.min(luminance(argbA), luminance(argbB));
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double luminance(int argb) {
        return 0.2126 * linear((argb >>> 16) & 0xFF)
                + 0.7152 * linear((argb >>> 8) & 0xFF)
                + 0.0722 * linear(argb & 0xFF);
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
