package com.bloodlines.util;

import java.lang.reflect.Method;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Floodgate / Bedrock detection via reflection so the plugin runs with or
 * without Floodgate installed (soft-depend, no hard class dependency).
 *
 * <p>Uses {@code org.geysermc.floodgate.api.FloodgateApi} reflectively.
 * If Floodgate is absent, every method safely returns false.
 */
public final class GeyserUtil {

    private GeyserUtil() {
    }

    /** True if the Floodgate plugin is present and enabled. */
    public static boolean isFloodgatePresent() {
        return Bukkit.getPluginManager().getPlugin("Floodgate") != null
                && Bukkit.getPluginManager().getPlugin("Floodgate").isEnabled();
    }

    /** True if the given player is a Bedrock (Floodgate) player. */
    public static boolean isBedrockPlayer(UUID uuid) {
        if (!isFloodgatePresent()) {
            return false;
        }
        try {
            Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Method getInstance = apiClass.getMethod("getInstance");
            Object api = getInstance.invoke(null);
            Method isFloodgatePlayer = apiClass.getMethod("isFloodgatePlayer", UUID.class);
            Object result = isFloodgatePlayer.invoke(api, uuid);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isBedrockPlayer(Player player) {
        return player != null && isBedrockPlayer(player.getUniqueId());
    }

    /**
     * XUID for Bedrock players (for tablist / prefix display), or null.
     */
    public static String getXuid(UUID uuid) {
        if (!isFloodgatePresent()) {
            return null;
        }
        try {
            Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object api = apiClass.getMethod("getInstance").invoke(null);
            Method getXuid = apiClass.getMethod("getXuid", UUID.class);
            Object result = getXuid.invoke(api, uuid);
            return result == null ? null : result.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
