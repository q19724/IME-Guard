package com.imeguard.client;

import com.imeguard.ImeGuardMod;
import com.imeguard.nativebridge.WindowsImeBridge;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

/**
 * Registers the game-bus hooks. Only client-bus events are used so the mod is
 * a no-op on dedicated servers (and its @Mod entry is Dist.CLIENT only).
 */
public final class ImeGuardClient {
    private static final ImeController CONTROLLER = new ImeController();
    private static boolean initialized;

    private ImeGuardClient() {
    }

    public static void initialize(String version) {
        if (initialized) {
            return;
        }
        initialized = true;

        if (!WindowsImeBridge.initialize()) {
            ImeGuardMod.LOGGER.warn("IME Guard {} is installed, but its Windows input-method integration is not active.", version);
            return;
        }

        NeoForge.EVENT_BUS.addListener(ImeGuardClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(ImeGuardClient::onScreenClosing);
        NeoForge.EVENT_BUS.addListener(ImeGuardClient::onScreenRenderPost);
        NeoForge.EVENT_BUS.addListener(ImeGuardClient::onGameShuttingDown);
        Runtime.getRuntime().addShutdownHook(new Thread(CONTROLLER::shutdown, "imeguard-shutdown"));
        ImeGuardMod.LOGGER.info("IME Guard {} initialized: Microsoft Pinyin context control is armed.", version);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        CONTROLLER.tick();
    }

    private static void onScreenClosing(ScreenEvent.Closing event) {
        CONTROLLER.beforeScreenChange();
    }

    private static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        // ScreenEvent.Render.Post runs after the screen's widgets and tooltips.
        // Only paint once for the top-level screen; layered screens also fire
        // this event and are shifted upward by vanilla's 10,000-unit steps.
        if (event.getScreen() != Minecraft.getInstance().screen) {
            return;
        }
        CONTROLLER.render(event.getGuiGraphics());
    }

    private static void onGameShuttingDown(GameShuttingDownEvent event) {
        CONTROLLER.shutdown();
    }

    /** Read-only view used by the in-game status page. */
    public static ImeDiagnostics diagnostics() {
        return CONTROLLER.diagnostics();
    }

    /** Called from the status page's retry button. */
    public static void requestAttachRetry() {
        CONTROLLER.requestAttachRetry();
    }
}
