package com.imeguard.client;

import java.util.List;

/**
 * Immutable view of what Windows' IME is currently composing for the game.
 *
 * @param revision        native snapshot revision
 * @param composing       whether an IME composition is active
 * @param preedit         current uncommitted text (usually pinyin)
 * @param cursorPosition  cursor offset in UTF-16 code units within preedit
 * @param candidates      candidate strings for the current page
 * @param selectedIndex   zero-based selected candidate within that page, or 0
 */
public record ImeSnapshot(long revision, boolean composing, String preedit, int cursorPosition,
                          List<String> candidates, int selectedIndex) {
    public static final ImeSnapshot EMPTY = new ImeSnapshot(-1, false, "", 0, List.of(), 0);

    public ImeSnapshot {
        preedit = preedit == null ? "" : preedit;
        candidates = candidates == null ? List.of() : List.copyOf(candidates);
        cursorPosition = Math.max(0, Math.min(cursorPosition, preedit.length()));
        selectedIndex = candidates.isEmpty() ? 0 : Math.max(0, Math.min(selectedIndex, candidates.size() - 1));
    }

    public boolean hasVisibleContent() {
        return composing || !preedit.isEmpty() || !candidates.isEmpty();
    }
}
