package com.imeguard.nativebridge;

import com.imeguard.ImeGuardMod;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;

/**
 * Loads the bundled Windows x64 bridge and exposes a small, safe facade.
 * No global Windows setting is read or written by this class.
 */
public final class WindowsImeBridge {
    private static final Logger LOGGER = ImeGuardMod.LOGGER;
    private static final String RESOURCE = "/imeguard/native/windows-x64/imeguard_ime.dll";
    private static final String NATIVE_VERSION = "0.3.0";

    private static boolean initializationStarted;
    private static boolean available;

    private WindowsImeBridge() {
    }

    public static synchronized boolean initialize() {
        if (initializationStarted) {
            return available;
        }
        initializationStarted = true;

        if (!isSupportedPlatform()) {
            LOGGER.warn("IME Guard only supports 64-bit Windows; the native bridge is disabled on {} / {}.",
                    System.getProperty("os.name"), System.getProperty("os.arch"));
            return false;
        }

        try {
            byte[] bytes = readResource();
            Path directory = Path.of(System.getProperty("java.io.tmpdir"),
                    "imeguard-native-" + NATIVE_VERSION);
            Files.createDirectories(directory);
            Path dll = directory.resolve("imeguard_ime.dll");

            // Reuse the versioned temp file between launches, but replace it if
            // a damaged/older build happens to share the same path.
            if (!Files.isRegularFile(dll) || !Arrays.equals(Files.readAllBytes(dll), bytes)) {
                Path temporary = Files.createTempFile(directory, "imeguard_ime-", ".tmp");
                try {
                    Files.write(temporary, bytes);
                    try {
                        Files.move(temporary, dll, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                    } catch (IOException atomicMoveUnavailable) {
                        Files.move(temporary, dll, StandardCopyOption.REPLACE_EXISTING);
                    }
                } finally {
                    Files.deleteIfExists(temporary);
                }
            }

            System.load(dll.toAbsolutePath().toString());
            available = true;
            LOGGER.info("Loaded IME Guard Windows native bridge from {}", dll);
        } catch (Throwable throwable) {
            LOGGER.error("Unable to load the bundled IME Guard Windows native bridge; input-method integration is disabled.",
                    throwable);
            available = false;
        }
        return available;
    }

    private static byte[] readResource() throws IOException {
        try (InputStream stream = WindowsImeBridge.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                throw new IOException("Missing native resource " + RESOURCE);
            }
            return stream.readAllBytes();
        }
    }

    private static boolean isSupportedPlatform() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        return os.contains("windows") && (arch.equals("amd64") || arch.equals("x86_64"));
    }

    public static boolean isAvailable() {
        return available;
    }

    public static boolean attach(long hwnd) {
        boolean attached = WindowsImeNative.nativeAttach(hwnd);
        if (!attached) {
            LOGGER.error("Could not attach to the Minecraft window's Windows IME context: {}", lastError());
        }
        return attached;
    }

    public static void detach() {
        WindowsImeNative.nativeDetach();
    }

    public static boolean setTextInputActive(boolean active) {
        boolean ok = WindowsImeNative.nativeSetTextInputActive(active);
        if (!ok) {
            LOGGER.error("Could not change the Minecraft window's IME context (active={}): {}", active, lastError());
        }
        return ok;
    }

    /**
     * @return 1 for Chinese/native mode, 0 for English/alphanumeric mode, or -1
     *         when no active text-input context exists or the query fails.
     */
    public static int conversionMode() {
        try {
            return WindowsImeNative.nativeGetConversionMode();
        } catch (Throwable throwable) {
            return -1;
        }
    }

    public static void setCandidateNavigation(boolean horizontal) {
        boolean ok = WindowsImeNative.nativeSetCandidateNavigation(horizontal);
        if (!ok) {
            LOGGER.error("Could not install IME Guard's candidate arrow remapping: {}", lastError());
        }
    }

    /** Toggle state of Caps Lock (independent of the IME bridge attachment). */
    public static boolean capsLockOn() {
        try {
            return WindowsImeNative.nativeIsCapsLockOn();
        } catch (Throwable throwable) {
            return false;
        }
    }

    /** Raw native error text; empty when the bridge has no recorded error. */
    public static String lastErrorRaw() {
        try {
            String error = WindowsImeNative.nativeGetLastError();
            return error == null ? "" : error;
        } catch (Throwable throwable) {
            return throwable.toString();
        }
    }

    public static String lastError() {
        String error = lastErrorRaw();
        return error.isEmpty() ? "unknown native error" : error;
    }

    /**
     * Reads one coherent snapshot. The revision check makes sure a message
     * processed while we copy the fields cannot leave us with an inconsistent
     * preedit/candidate pair.
     */
    public static com.imeguard.client.ImeSnapshot snapshot() {
        long revision = WindowsImeNative.nativeGetRevision();
        for (int attempt = 0; attempt < 3; attempt++) {
            boolean composing = WindowsImeNative.nativeIsComposing();
            String preedit = WindowsImeNative.nativeGetPreedit();
            int cursor = WindowsImeNative.nativeGetCursor();
            String[] candidates = WindowsImeNative.nativeGetCandidates();
            int selectedIndex = WindowsImeNative.nativeGetSelectedIndex();
            long after = WindowsImeNative.nativeGetRevision();

            String safePreedit = preedit == null ? "" : preedit;
            List<String> safeCandidates = candidates == null ? List.of() : List.copyOf(Arrays.asList(candidates));
            if (after == revision) {
                return new com.imeguard.client.ImeSnapshot(revision, composing, safePreedit, cursor,
                        safeCandidates, selectedIndex);
            }
            revision = after;
        }
        return new com.imeguard.client.ImeSnapshot(revision, false, "", 0, List.of(), 0);
    }
}
