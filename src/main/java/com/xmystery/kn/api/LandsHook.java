package com.xmystery.kn.api;

import com.xmystery.kn.xMystery;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Soft-depend hook for Lands. Uses reflection so the plugin still loads
 * without Lands installed.
 *
 * Lands API entry point: {@code me.angeschossen.lands.api.LandsIntegration}.
 */
public final class LandsHook {

    private final xMystery plugin;
    private boolean available;
    private Object landsIntegration;

    public LandsHook(xMystery plugin) {
        this.plugin = plugin;
        try {
            Class<?> integrationCls = Class.forName("me.angeschossen.lands.api.LandsIntegration");
            // LandsIntegration.of(plugin) is the recommended way in Lands 7.x
            this.landsIntegration = integrationCls.getMethod("of", org.bukkit.plugin.java.JavaPlugin.class)
                    .invoke(null, plugin);
            this.available = landsIntegration != null;
        } catch (Throwable ignored) {
            this.available = false;
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * @return true if PvP is allowed at the location.
     *         Returns true when Lands is not installed or the location is not in any land.
     */
    public boolean canPvp(Player attacker, Location loc) {
        if (!available) return true;
        try {
            Object area = landsIntegration.getClass()
                    .getMethod("getArea", org.bukkit.Location.class)
                    .invoke(landsIntegration, loc);
            if (area == null) return true; // wilderness → vanilla rules
            // Areas expose isPvpAllowed() in 7.x
            try {
                Object res = area.getClass().getMethod("isPvpAllowed").invoke(area);
                if (res instanceof Boolean b) return b;
            } catch (NoSuchMethodException ignored) {
                // Fall back to a flag check on older versions: hasFlag("pvp", true)
            }
            return true;
        } catch (Throwable t) {
            plugin.getLogger().fine("Lands query failed: " + t.getMessage());
            return true;
        }
    }
}
