package com.imeguard.client;

/**
 * Immutable snapshot rendered by the in-game status page. All values are
 * read-only; producing one never changes controller or IME state.
 */
public record ImeDiagnostics(
        String version,
        boolean nativeAvailable,
        boolean attached,
        boolean windowActive,
        boolean inputActive,
        boolean composing,
        int candidateCount,
        boolean modeKnown,
        boolean chineseMode,
        boolean capsLockOn,
        int attachAttempts,
        String lastAttachError,
        String nativeError,
        String currentScreen,
        String currentTarget,
        String lastTarget) {

    /** First non-empty error from the latest attach or the native bridge, or empty. */
    public String latestError() {
        if (lastAttachError != null && !lastAttachError.isEmpty()) {
            return lastAttachError;
        }
        return nativeError == null ? "" : nativeError;
    }
}
