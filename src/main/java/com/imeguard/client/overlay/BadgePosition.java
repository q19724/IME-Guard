package com.imeguard.client.overlay;

/**
 * Allowed positions for the Chinese/English mode badge relative to the text
 * caret. LEFT/CENTER/RIGHT describe horizontal boundary alignment while the
 * badge itself remains wholly above or below the text line. LEFT aligns the
 * visible left boundaries (badge border and caret edge) and RIGHT aligns the
 * visible right boundaries; neither places the badge beside the caret, where
 * it would cover already typed text.
 */
public enum BadgePosition {
    ABOVE_LEFT(true, Alignment.LEFT),
    ABOVE_CENTER(true, Alignment.CENTER),
    ABOVE_RIGHT(true, Alignment.RIGHT),
    BELOW_LEFT(false, Alignment.LEFT),
    BELOW_CENTER(false, Alignment.CENTER),
    BELOW_RIGHT(false, Alignment.RIGHT);

    public enum Alignment {
        LEFT,
        CENTER,
        RIGHT
    }

    private final boolean above;
    private final Alignment alignment;

    BadgePosition(boolean above, Alignment alignment) {
        this.above = above;
        this.alignment = alignment;
    }

    public boolean isAbove() {
        return above;
    }

    public Alignment alignment() {
        return alignment;
    }
}
