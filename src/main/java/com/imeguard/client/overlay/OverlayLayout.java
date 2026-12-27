package com.imeguard.client.overlay;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;

/**
 * Pure geometry for the in-game candidate panel. Keeping this independent of
 * Minecraft's rendering classes lets the edge cases (cursor insertion, pixel
 * width truncation and above/below flipping) be checked with a plain Java test.
 */
public record OverlayLayout(int panelX, int panelY, int panelWidth, int panelHeight, List<Item> items) {
    public static final int SCREEN_MARGIN = 4;
    public static final int PANEL_PADDING_X = 5;
    public static final int PANEL_PADDING_Y = 4;
    public static final int ROW_GAP = 2;
    public static final int ITEM_GAP = 5;
    public static final int CARET_GAP = 4;
    public static final int MAX_PANEL_WIDTH = 360;

    public enum Style {
        PREEDIT,
        CANDIDATE,
        SELECTED_CANDIDATE
    }

    public record Item(String text, int x, int y, int width, int height, Style style) {
    }

    private record Draft(String text, int x, int y, int width, int height, Style style) {
    }

    public static Optional<OverlayLayout> compute(int screenWidth, int screenHeight, int anchorX, int anchorY,
                                                   int lineHeight, ToIntFunction<String> measure,
                                                   String preedit, int cursorPosition,
                                                   List<String> candidates, int selectedIndex) {
        String safePreedit = preedit == null ? "" : preedit;
        List<String> safeCandidates = candidates == null ? List.of() : candidates;
        if (safePreedit.isEmpty() && safeCandidates.isEmpty()) {
            return Optional.empty();
        }

        int rowHeight = Math.max(1, lineHeight);
        int maxPanelWidth = Math.max(24, Math.min(MAX_PANEL_WIDTH, screenWidth - 2 * SCREEN_MARGIN));
        int contentLimit = Math.max(1, maxPanelWidth - 2 * PANEL_PADDING_X);

        List<Draft> drafts = new ArrayList<>();
        int lastRowY = -1;
        int maxUsedWidth = 0;
        int y = 0;

        if (!safePreedit.isEmpty()) {
            String display = fitToWidth(withCursor(safePreedit, cursorPosition), contentLimit, measure);
            if (!display.isEmpty()) {
                drafts.add(new Draft(display, 0, y, measure.applyAsInt(display), rowHeight, Style.PREEDIT));
                maxUsedWidth = Math.max(maxUsedWidth, measure.applyAsInt(display));
                lastRowY = y;
                y += rowHeight;
                if (!safeCandidates.isEmpty()) {
                    y += ROW_GAP;
                }
            }
        }

        int x = 0;
        boolean rowHasItem = false;
        for (int index = 0; index < safeCandidates.size(); index++) {
            String candidate = safeCandidates.get(index);
            if (candidate == null || candidate.isEmpty()) {
                continue;
            }
            String label = candidateLabel(index + 1, candidate, contentLimit, measure);
            if (label.isEmpty()) {
                continue;
            }
            int width = measure.applyAsInt(label);
            if (rowHasItem && x + width > contentLimit) {
                x = 0;
                y += rowHeight + ROW_GAP;
                rowHasItem = false;
            }
            Style style = index == selectedIndex ? Style.SELECTED_CANDIDATE : Style.CANDIDATE;
            drafts.add(new Draft(label, x, y, width, rowHeight, style));
            lastRowY = y;
            x += width + ITEM_GAP;
            rowHasItem = true;
            maxUsedWidth = Math.max(maxUsedWidth, x - ITEM_GAP);
        }

        if (drafts.isEmpty()) {
            return Optional.empty();
        }

        int panelWidth = Math.min(maxPanelWidth, maxUsedWidth + 2 * PANEL_PADDING_X);
        int panelHeight = lastRowY + rowHeight + 2 * PANEL_PADDING_Y;

        int maxPanelX = Math.max(SCREEN_MARGIN, screenWidth - SCREEN_MARGIN - panelWidth);
        int panelX = clamp(anchorX - 2, SCREEN_MARGIN, maxPanelX);

        int maxPanelY = Math.max(SCREEN_MARGIN, screenHeight - SCREEN_MARGIN - panelHeight);
        int below = anchorY + rowHeight + CARET_GAP;
        int panelY = below;
        if (panelY > maxPanelY) {
            panelY = anchorY - panelHeight - CARET_GAP;
        }
        panelY = clamp(panelY, SCREEN_MARGIN, maxPanelY);

        List<Item> items = new ArrayList<>(drafts.size());
        for (Draft draft : drafts) {
            items.add(new Item(draft.text(), panelX + PANEL_PADDING_X + draft.x(),
                    panelY + PANEL_PADDING_Y + draft.y(), draft.width(), draft.height(), draft.style()));
        }
        return Optional.of(new OverlayLayout(panelX, panelY, panelWidth, panelHeight, List.copyOf(items)));
    }

    public static String withCursor(String preedit, int cursorPosition) {
        int cursor = Math.max(0, Math.min(cursorPosition, preedit.length()));
        if (cursor > 0 && cursor < preedit.length()
                && Character.isLowSurrogate(preedit.charAt(cursor))
                && Character.isHighSurrogate(preedit.charAt(cursor - 1))) {
            cursor--;
        }
        return preedit.substring(0, cursor) + "|" + preedit.substring(cursor);
    }

    private static String candidateLabel(int number, String candidate, int limit, ToIntFunction<String> measure) {
        String prefix = number + " ";
        int available = limit - measure.applyAsInt(prefix);
        if (available <= 0) {
            return "";
        }
        String fitted = fitToWidth(candidate, available, measure);
        return fitted.isEmpty() ? "" : prefix + fitted;
    }

    /** Truncates by code point and appends an ellipsis if the text exceeds the pixel budget. */
    static String fitToWidth(String text, int maxWidth, ToIntFunction<String> measure) {
        if (text.isEmpty()) {
            return text;
        }
        if (measure.applyAsInt(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        if (measure.applyAsInt(ellipsis) > maxWidth) {
            return "";
        }
        int codePoints = text.codePointCount(0, text.length());
        for (int count = codePoints - 1; count >= 0; count--) {
            int end = text.offsetByCodePoints(0, count);
            String candidate = text.substring(0, end) + ellipsis;
            if (measure.applyAsInt(candidate) <= maxWidth) {
                return candidate;
            }
        }
        return ellipsis;
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
