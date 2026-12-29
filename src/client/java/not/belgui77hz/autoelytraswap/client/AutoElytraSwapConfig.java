// Copyright (C) 2026 belgui77hz
package not.belgui77hz.autoelytraswap.client;

import eu.midnightdust.lib.config.MidnightConfig;

public final class AutoElytraSwapConfig extends MidnightConfig {
    @Entry(category = "general")
    public static boolean enabled = true;

    @Entry(category = "general")
    public static boolean chatMessages = true;

    @Entry(category = "general")
    public static boolean totemAnimation = true;
}
