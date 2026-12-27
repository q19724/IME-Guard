package com.imeguard.client.overlay;

import java.util.Optional;
import java.util.function.ToIntFunction;

/**
 * Pure geometry for the Chinese/English mode badge.
 *
 * <p>The badge is anchored to the caret and placed wholly above or below the
 * text line. Horizontal alignment compares the same-side <em>visible outer
 * boundary</em> (including the one-pixel border): LEFT aligns the badge's left
 * border with the caret's left edge, RIGHT aligns the badge's right border
 * with the caret's right edge, CENTRE centres the badge on the caret. It never
 * chooses a left/right-side position at the text line itself. If the chosen
 * vertical side would run off-screen, the other side is tried. If a candidate
 * panel would overlap it, the badge moves to the outside of that panel while
 * staying on the chosen vertical side.</p>
 */
public record ModeBadgeLayout(int x, int y, int width, int height, String label, boolean above) {
    private static final int SCREEN_MARGIN = 4;
    /**
     * Blank pixel rows between the visible EditBox cursor and the badge's
     * outer border. The previous value of 2 made the drawn border touch the
     * one-pixel cursor extension above the glyph line; 3 gives one clean
     * pixel on both sides.
     */
    private static final int LINE_GAP = 3;

    public static ModeBadgeLayout compute(int screenWidth, int screenHeight, int cursorX, int cursorY,
                                           int lineHeight, ToIntFunction<String> measure, boolean chineseMode,
                                           BadgePosition position, OverlayLayout candidateOverlay) {
        return compute(screenWidth, screenHeight, cursorX, cursorY, lineHeight, measure, chineseMode,
                false, position, candidateOverlay);
    }

    /**
     * @param capsLockOn adds a trailing " A" to the mode label. The "A" is
     *                   part of the same badge, so alignment, screen-edge
     *                   clamping and candidate-panel avoidance automatically
     *                   account for the extra width.
     */
    public static ModeBadgeLayout compute(int screenWidth, int screenHeight, int cursorX, int cursorY,
                                           int lineHeight, ToIntFunction<String> measure, boolean chineseMode,
                                           boolean capsLockOn, BadgePosition position,
                                           OverlayLayout candidateOverlay) {
        int rowHeight = Math.max(1, lineHeight);
        String label = (chineseMode ? "中文" : "英文") + (capsLockOn ? " A" : "");
        int textWidth = measure.applyAsInt(label);
        int width = Math.max(20, textWidth + 8);
        int height = rowHeight + 4;

        // The caret is a one-pixel-wide bar spanning [cursorX, cursorX + 1).
        // The badge's outer border spans [x - 1, x + width + 1), so these
        // layout offsets make the visible borders meet the caret edges.
        // (0.4.0 aligned the inner fill to the left caret edge, leaving the
        // border one pixel to its left; the definitions here use the outer
        // border on both sides.)
        int x;
        int rawX = switch (position.alignment()) {
            case LEFT -> cursorX + 1;
            case CENTER -> cursorX - width / 2;
            case RIGHT -> cursorX - width;
        };
        int maxX = Math.max(SCREEN_MARGIN, screenWidth - SCREEN_MARGIN - width);
        x = clamp(rawX, SCREEN_MARGIN, maxX);

        Integer y = placeOnSide(position.isAbove(), cursorY, rowHeight, height, screenHeight, candidateOverlay);
        boolean placedAbove = position.isAbove();
        if (y == null) {
            y = placeOnSide(!position.isAbove(), cursorY, rowHeight, height, screenHeight, candidateOverlay);
            placedAbove = !position.isAbove();
        }
        if (y == null) {
            int maxY = Math.max(SCREEN_MARGIN, screenHeight - SCREEN_MARGIN - height);
            int fallback = position.isAbove()
                    ? cursorY - height - LINE_GAP
                    : cursorY + rowHeight + LINE_GAP;
            y = clamp(fallback, SCREEN_MARGIN, maxY);
            placedAbove = position.isAbove();
        }

        return new ModeBadgeLayout(x, y, width, height, label, placedAbove);
    }

    public static BadgePosition parse(String value) {
        return BadgePosition.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
    }

    private static Integer placeOnSide(boolean above, int cursorY, int rowHeight, int badgeHeight,
                                       int screenHeight, OverlayLayout candidateOverlay) {
        int y = above ? cursorY - badgeHeight - LINE_GAP : cursorY + rowHeight + LINE_GAP;
        if (candidateOverlay != null
                && y < candidateOverlay.panelY() + candidateOverlay.panelHeight()
                && y + badgeHeight > candidateOverlay.panelY()) {
            y = above
                    ? candidateOverlay.panelY() - badgeHeight - LINE_GAP
                    : candidateOverlay.panelY() + candidateOverlay.panelHeight() + LINE_GAP;
        }
        if (y < SCREEN_MARGIN || y + badgeHeight > screenHeight - SCREEN_MARGIN) {
            return null;
        }
        return y;
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
