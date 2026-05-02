package com.xmystery.kn.api;

import com.xmystery.kn.xMystery;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Soft-depend hook for WorldGuard. We use reflection so the plugin still
 * loads when WorldGuard is missing.
 *
 * Returns {@code true} if PvP is allowed at the given location.
 */
public final class WorldGuardHook {

    private final xMystery plugin;
    private boolean available;

    // Cached reflective handles
    private Object worldGuardInstance;
    private Object pvpFlag;
    private java.lang.reflect.Method getPlatform;
    private java.lang.reflect.Method getRegionContainer;
    private java.lang.reflect.Method createQuery;
    private java.lang.reflect.Method queryState;
    private java.lang.reflect.Method bukkitAdaptLocation;

    public WorldGuardHook(xMystery plugin) {
        this.plugin = plugin;
        try {
            Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
            Class<?> flagsClass = Class.forName("com.sk89q.worldguard.protection.flags.Flags");
            Class<?> bukkitAdapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");

            this.worldGuardInstance = wgClass.getMethod("getInstance").invoke(null);
            this.getPlatform = wgClass.getMethod("getPlatform");
            Object platform = getPlatform.invoke(worldGuardInstance);
            this.getRegionContainer = platform.getClass().getMethod("getRegionContainer");
            Object container = getRegionContainer.invoke(platform);
            this.createQuery = container.getClass().getMethod("createQuery");

            // Build the StateFlag query method lazily
            this.queryState = Class.forName("com.sk89q.worldguard.protection.regions.RegionQuery")
                    .getMethod("queryState",
                            Class.forName("com.sk89q.worldedit.util.Location"),
                            Class.forName("com.sk89q.worldguard.LocalPlayer"),
                            Class.forName("[Lcom.sk89q.worldguard.protection.flags.StateFlag;"));

            this.pvpFlag = flagsClass.getField("PVP").get(null);
            this.bukkitAdaptLocation = bukkitAdapter.getMethod("adapt", org.bukkit.Location.class);
            this.available = true;
        } catch (Throwable ignored) {
            this.available = false;
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * @return true if PvP is allowed at {@code loc} (or WorldGuard is unavailable)
     */
    public boolean canPvp(Player attacker, Location loc) {
        if (!available) return true;
        try {
            // Run a fresh query for the location ignoring player flags (we only check PVP region flag).
            Object container = getRegionContainer.invoke(getPlatform.invoke(worldGuardInstance));
            Object query = container.getClass().getMethod("createQuery").invoke(container);
            Object weLocation = bukkitAdaptLocation.invoke(null, loc);
            // queryState(Location, LocalPlayer, StateFlag...) — we pass null player.
            Object[] flagArr = (Object[]) java.lang.reflect.Array.newInstance(
                    Class.forName("com.sk89q.worldguard.protection.flags.StateFlag"), 1);
            flagArr[0] = pvpFlag;
            Object state = queryState.invoke(query, weLocation, null, flagArr);
            if (state == null) return true; // no region → vanilla rules
            return state.toString().equalsIgnoreCase("ALLOW");
        } catch (Throwable t) {
            plugin.getLogger().fine("WorldGuard query failed: " + t.getMessage());
            return true; // fail-open: don't block legitimate combat on a hook error
        }
    }
}
