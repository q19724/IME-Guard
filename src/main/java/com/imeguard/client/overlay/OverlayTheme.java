package com.imeguard.client.overlay;

import java.util.function.ToIntFunction;

/** Snapshot of all colours used to draw the candidate panel and mode badge. */
public record OverlayTheme(
        int panelBackground,
        int panelBorder,
        int preeditText,
        int candidateText,
        int selectedBackground,
        int selectedText,
        int badgeChineseBackground,
        int badgeChineseBorder,
        int badgeEnglishBackground,
        int badgeEnglishBorder,
        int badgeText) {
    /** The original 0.1.x dark appearance; also the target of "restore defaults". */
    public static final OverlayTheme DEFAULT = from(OverlayColor::defaultArgb);

    public static OverlayTheme from(ToIntFunction<OverlayColor> valueFor) {
        return new OverlayTheme(
                valueFor.applyAsInt(OverlayColor.PANEL_BACKGROUND),
                valueFor.applyAsInt(OverlayColor.PANEL_BORDER),
                valueFor.applyAsInt(OverlayColor.PREEDIT_TEXT),
                valueFor.applyAsInt(OverlayColor.CANDIDATE_TEXT),
                valueFor.applyAsInt(OverlayColor.SELECTED_BACKGROUND),
                valueFor.applyAsInt(OverlayColor.SELECTED_TEXT),
                valueFor.applyAsInt(OverlayColor.BADGE_CHINESE_BACKGROUND),
                valueFor.applyAsInt(OverlayColor.BADGE_CHINESE_BORDER),
                valueFor.applyAsInt(OverlayColor.BADGE_ENGLISH_BACKGROUND),
                valueFor.applyAsInt(OverlayColor.BADGE_ENGLISH_BORDER),
                valueFor.applyAsInt(OverlayColor.BADGE_TEXT));
    }

    public int value(OverlayColor color) {
        return switch (color) {
            case PANEL_BACKGROUND -> panelBackground;
            case PANEL_BORDER -> panelBorder;
            case PREEDIT_TEXT -> preeditText;
            case CANDIDATE_TEXT -> candidateText;
            case SELECTED_BACKGROUND -> selectedBackground;
            case SELECTED_TEXT -> selectedText;
            case BADGE_CHINESE_BACKGROUND -> badgeChineseBackground;
            case BADGE_CHINESE_BORDER -> badgeChineseBorder;
            case BADGE_ENGLISH_BACKGROUND -> badgeEnglishBackground;
            case BADGE_ENGLISH_BORDER -> badgeEnglishBorder;
            case BADGE_TEXT -> badgeText;
        };
    }
}
