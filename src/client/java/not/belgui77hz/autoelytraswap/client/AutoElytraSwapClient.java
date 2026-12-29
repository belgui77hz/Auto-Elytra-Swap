// Copyright (C) 2026 belgui77hz
package not.belgui77hz.autoelytraswap.client;

import com.mojang.blaze3d.platform.InputConstants;
import eu.midnightdust.lib.config.MidnightConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AutoElytraSwapClient implements ClientModInitializer {
    public static final String MOD_ID = "autoelytraswap";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final KeyMapping.Category KEY_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

    private final ElytraReplacer replacer = new ElytraReplacer();
    private KeyMapping toggleKey;

    @Override
    public void onInitializeClient() {
        MidnightConfig.init(MOD_ID, AutoElytraSwapConfig.class);

        toggleKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.autoelytraswap.toggle", InputConstants.KEY_G, KEY_CATEGORY),
                KeyMappingContext.IN_GAME);

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        LOGGER.info("Auto Elytra Swap initialized (client-side).");
    }

    private void onClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            replacer.toggle(client.player);
        }

        replacer.onClientTick(client);
    }
}
