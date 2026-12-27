package com.imeguard.client;

/**
 * Pure retry gate for the one-shot window attach attempt.
 *
 * <p>The first call always allows an attempt. After a failed attempt the gate
 * stays closed while the window remains focused and opens again when focus is
 * regained (or when the user explicitly asks for a retry from the status
 * screen). This removes the "must have Microsoft Pinyin ready before launch"
 * one-shot failure without polling the native context every tick.</p>
 */
public final class AttachRetryGate {
    private boolean attempted;
    private boolean windowWasFocused;
    private boolean manualRequested;

    /**
     * Accounts for one tick and says whether the controller should attempt to
     * attach now. Call this only while not attached.
     */
    public boolean shouldAttempt(boolean windowFocused) {
        boolean focusGained = windowFocused && !this.windowWasFocused;
        this.windowWasFocused = windowFocused;
        boolean attempt = !this.attempted || focusGained || this.manualRequested;
        this.manualRequested = false;
        if (attempt) {
            this.attempted = true;
        }
        return attempt;
    }

    public void requestManualRetry() {
        this.manualRequested = true;
    }

    public boolean attempted() {
        return this.attempted;
    }
}
