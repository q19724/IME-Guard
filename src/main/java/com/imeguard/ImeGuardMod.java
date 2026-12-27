package com.imeguard;

import com.imeguard.client.ImeGuardClient;
import com.imeguard.client.ImeGuardConfig;
import com.imeguard.client.gui.ImeGuardConfigScreen;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.slf4j.Logger;

/**
 * Client-only entry point. No server classes, network payloads or registry
 * entries are needed for IME Guard.
 */
@Mod(value = ImeGuardMod.MOD_ID, dist = Dist.CLIENT)
public final class ImeGuardMod {
    public static final String MOD_ID = "imeguard";
    public static final String VERSION = "1.0.0";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ImeGuardMod(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ImeGuardConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (modContainer, parent) -> new ImeGuardConfigScreen(parent));
        ImeGuardClient.initialize(VERSION);
    }
}
