package com.imeguard.client;

/**
 * Screen-space anchors in GUI coordinates. (anchorX, anchorY) positions the
 * candidate panel; (cursorX, cursorY) is the top of the caret's text line and
 * is used to place the mode badge around the caret. They differ for signs,
 * where the candidate panel sits below the whole sign block.
 */
public record TextTarget(int anchorX, int anchorY, int cursorX, int cursorY, Kind kind) {
    public TextTarget(int anchorX, int anchorY, Kind kind) {
        this(anchorX, anchorY, anchorX, anchorY, kind);
    }

    public enum Kind {
        EDIT_BOX,
        MULTILINE,
        SIGN,
        BOOK_PAGE,
        BOOK_TITLE
    }
}
