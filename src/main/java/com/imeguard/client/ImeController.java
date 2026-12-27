package com.imeguard.client;

import com.imeguard.ImeGuardMod;
import com.imeguard.client.overlay.ImeOverlayRenderer;
import com.imeguard.client.overlay.BadgePosition;
import com.imeguard.client.overlay.OverlayLayout;
import com.imeguard.client.overlay.OverlayTheme;
import com.imeguard.nativebridge.WindowsImeBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.slf4j.Logger;

/**
 * Owns the game-window IME context. It is only ever driven from the client
 * (render) thread; GameShuttingDownEvent runs there too. The shutdown hook is a
 * best-effort fallback for abnormal exits.
 */
public final class ImeController {
    private static final Logger LOGGER = ImeGuardMod.LOGGER;

    private final AttachRetryGate attachRetry = new AttachRetryGate();
    private boolean attached;
    private boolean inputActive;
    private boolean stopped;
    private boolean chineseMode = true;
    private boolean modeKnown;
    private boolean capsLockOn;
    private Boolean appliedHorizontalNavigation;
    private ImeSnapshot snapshot = ImeSnapshot.EMPTY;
    private int attachAttempts;
    private String lastAttachError = "";
    private String lastTargetDescription = "";

    public void tick() {
        if (stopped || !WindowsImeBridge.isAvailable()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (!attached) {
            if (minecraft.getWindow() == null) {
                return;
            }
            if (!attachRetry.shouldAttempt(minecraft.isWindowActive()) || !this.tryAttach(minecraft)) {
                return;
            }
        }

        boolean wantHorizontal = ImeGuardConfig.candidateNavigation()
                == ImeGuardConfig.CandidateNavigation.LEFT_RIGHT;
        if (appliedHorizontalNavigation == null || appliedHorizontalNavigation != wantHorizontal) {
            WindowsImeBridge.setCandidateNavigation(wantHorizontal);
            appliedHorizontalNavigation = wantHorizontal;
        }

        TextTarget target = ImeFocusTracker.findTarget(minecraft).orElse(null);
        if (target != null) {
            lastTargetDescription = describeTarget(target, minecraft);
        }
        boolean wantInput = target != null;
        if (wantInput != inputActive) {
            if (WindowsImeBridge.setTextInputActive(wantInput)) {
                inputActive = wantInput;
                LOGGER.debug("IME Guard {} text input{}", inputActive ? "enabled" : "disabled",
                        target == null ? "" : " (" + target.kind() + ")");
            }
        }
        if (!inputActive) {
            modeKnown = false;
        }
        snapshot = WindowsImeBridge.snapshot();
    }

    private boolean tryAttach(Minecraft minecraft) {
        attachAttempts++;
        long handle = minecraft.getWindow().getWindow();
        if (handle == 0L) {
            lastAttachError = "Window handle is not ready yet";
            return false;
        }
        long hwnd = GLFWNativeWin32.glfwGetWin32Window(handle);
        if (hwnd == 0L) {
            lastAttachError = "GLFW did not expose a native Win32 window handle";
            LOGGER.error("GLFW did not expose a native Win32 window handle; IME Guard is inactive until a retry succeeds.");
            return false;
        }
        attached = WindowsImeBridge.attach(hwnd);
        if (!attached) {
            lastAttachError = WindowsImeBridge.lastErrorRaw();
            LOGGER.warn("IME Guard could not attach to the window's IME context (attempt {}). "
                    + "It will retry when the window regains focus; use the status page's retry button to try now.",
                    attachAttempts);
            return false;
        }
        lastAttachError = "";
        LOGGER.info("IME Guard attached to the Minecraft window and paused its IME context for gameplay (attempt {}).",
                attachAttempts);
        return true;
    }

    /** Lets the status page ask the controller to try attaching again without refocusing the window. */
    public void requestAttachRetry() {
        if (!attached) {
            attachRetry.requestManualRetry();
        }
    }

    /** Read-only state snapshot for the diagnostics page. */
    public ImeDiagnostics diagnostics() {
        Minecraft minecraft = Minecraft.getInstance();
        boolean nativeAvailable = WindowsImeBridge.isAvailable();
        String screenName = minecraft.screen == null ? "" : minecraft.screen.getClass().getSimpleName();
        TextTarget target = ImeFocusTracker.findTarget(minecraft).orElse(null);
        String currentTarget = target == null ? "" : target.kind().name();
        return new ImeDiagnostics(
                ImeGuardMod.VERSION,
                nativeAvailable,
                attached,
                minecraft.isWindowActive(),
                inputActive,
                snapshot.composing(),
                snapshot.candidates().size(),
                modeKnown,
                chineseMode,
                nativeAvailable && WindowsImeBridge.capsLockOn(),
                attachAttempts,
                lastAttachError,
                nativeAvailable ? WindowsImeBridge.lastErrorRaw() : "",
                screenName,
                currentTarget,
                lastTargetDescription);
    }

    private static String describeTarget(TextTarget target, Minecraft minecraft) {
        String screenName = minecraft.screen == null ? "" : minecraft.screen.getClass().getSimpleName();
        return screenName.isEmpty() ? target.kind().name() : target.kind().name() + " @ " + screenName;
    }

    /**
     * Called as the old screen is replaced. This cancels any half-finished
     * composition promptly rather than waiting for the next tick.
     */
    public void beforeScreenChange() {
        if (stopped) {
            return;
        }
        if (attached && inputActive) {
            WindowsImeBridge.setTextInputActive(false);
            LOGGER.debug("IME Guard disabled text input while changing screens");
        }
        inputActive = false;
        modeKnown = false;
        snapshot = ImeSnapshot.EMPTY;
    }

    public void render(GuiGraphics graphics) {
        if (stopped || !attached || !inputActive) {
            return;
        }
        snapshot = WindowsImeBridge.snapshot();
        Minecraft minecraft = Minecraft.getInstance();
        TextTarget target = ImeFocusTracker.findTarget(minecraft).orElse(null);
        if (target == null) {
            return;
        }
        refreshConversionMode();
        capsLockOn = WindowsImeBridge.capsLockOn();
        OverlayTheme theme = ImeGuardConfig.theme();
        var fontShadowMode = ImeGuardConfig.fontShadowMode();
        OverlayLayout candidateLayout = ImeOverlayRenderer.render(
                graphics, minecraft.font, graphics.guiWidth(), graphics.guiHeight(), target, snapshot, theme,
                fontShadowMode).orElse(null);
        if (modeKnown) {
            BadgePosition badgePosition = ImeGuardConfig.badgePosition();
            ImeOverlayRenderer.renderModeBadge(graphics, minecraft.font, graphics.guiWidth(), graphics.guiHeight(),
                    target, chineseMode, capsLockOn, badgePosition, candidateLayout, theme);
        }
    }

    private void refreshConversionMode() {
        int mode = WindowsImeBridge.conversionMode();
        if (mode == 0 || mode == 1) {
            chineseMode = mode == 1;
            modeKnown = true;
        } else {
            modeKnown = false;
        }
    }

    public synchronized void shutdown() {
        if (stopped) {
            return;
        }
        stopped = true;
        if (attached) {
            if (inputActive) {
                WindowsImeBridge.setTextInputActive(false);
            }
            WindowsImeBridge.detach();
            attached = false;
            inputActive = false;
            modeKnown = false;
            snapshot = ImeSnapshot.EMPTY;
            LOGGER.info("IME Guard restored the Minecraft window's Windows IME context.");
        }
    }
}
