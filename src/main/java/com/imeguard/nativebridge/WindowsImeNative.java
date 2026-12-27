package com.imeguard.nativebridge;

/**
 * JNI surface implemented by src/main/native/windows/imeguard_ime.c.
 * Only the Java wrapper is allowed to call these methods.
 */
final class WindowsImeNative {
    private WindowsImeNative() {
    }

    static native boolean nativeAttach(long hwnd);

    static native void nativeDetach();

    static native boolean nativeSetTextInputActive(boolean active);

    static native boolean nativeSetCandidateNavigation(boolean horizontal);

    static native long nativeGetRevision();

    static native boolean nativeIsComposing();

    static native String nativeGetPreedit();

    static native int nativeGetCursor();

    static native String[] nativeGetCandidates();

    static native int nativeGetSelectedIndex();

    static native int nativeGetConversionMode();

    static native boolean nativeIsCapsLockOn();

    static native String nativeGetLastError();
}
