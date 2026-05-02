package com.xmystery.kn;

import com.xmystery.kn.api.LandsHook;
import com.xmystery.kn.api.PlaceholderAPIHook;
import com.xmystery.kn.api.WorldGuardHook;
import com.xmystery.kn.commands.CommandManager;
import com.xmystery.kn.database.DatabaseManager;
import com.xmystery.kn.listeners.AltarListener;
import com.xmystery.kn.listeners.PlayerListener;
import com.xmystery.kn.listeners.WandListener;
import com.xmystery.kn.manager.ConfigManager;
import com.xmystery.kn.manager.MagicManager;
import com.xmystery.kn.manager.ManaManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * xMystery — main plugin class.
 *
 * Lifecycle:
 *   onEnable:
 *     1. Load configs (config.yml, messages.yml, magics.yml)
 *     2. Spin up DatabaseManager + HikariCP pool
 *     3. Start ManaManager regen task
 *     4. Register listeners + commands
 *     5. Hook PlaceholderAPI / WorldGuard / Lands if installed
 *
 *   onDisable:
 *     • cancel tasks, save dirty users, close pool.
 */
public final class xMystery extends JavaPlugin {

    private ConfigManager configManager;
    private MagicManager magicManager;
    private ManaManager manaManager;
    private DatabaseManager databaseManager;
    private CommandManager commandManager;

    private AltarListener altarListener;

    private WorldGuardHook worldGuardHook;
    private LandsHook landsHook;
    private PlaceholderAPIHook placeholderHook;

    @Override
    public void onEnable() {
        // 1) Configs
        this.configManager = new ConfigManager(this);
        this.configManager.loadAll();

        this.magicManager = new MagicManager(this);
        this.magicManager.load();

        // 2) Database
        this.databaseManager = new DatabaseManager(this);
        this.databaseManager.init();

        // 3) Mana
        this.manaManager = new ManaManager(this);
        this.manaManager.start();

        // 4) Listeners
        this.altarListener = new AltarListener(this);
        Bukkit.getPluginManager().registerEvents(new WandListener(this), this);
        Bukkit.getPluginManager().registerEvents(this.altarListener, this);
        Bukkit.getPluginManager().registerEvents(new PlayerListener(this), this);

        // 5) Commands
        this.commandManager = new CommandManager(this);
        this.commandManager.registerWithBukkit();

        // 6) Soft-depend hooks
        if (Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            this.worldGuardHook = new WorldGuardHook(this);
            getLogger().info("WorldGuard hook " + (worldGuardHook.isAvailable() ? "ready." : "FAILED."));
        }
        if (Bukkit.getPluginManager().isPluginEnabled("Lands")) {
            this.landsHook = new LandsHook(this);
            getLogger().info("Lands hook " + (landsHook.isAvailable() ? "ready." : "FAILED."));
        }
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            this.placeholderHook = new PlaceholderAPIHook(this);
            this.placeholderHook.register();
            getLogger().info("PlaceholderAPI hook registered.");
        }

        // Already-online players (e.g. on /reload)
        for (Player online : Bukkit.getOnlinePlayers()) {
            databaseManager.loadAsync(online.getUniqueId(), data -> {
                manaManager.put(data);
                // ensureWand requires a PlayerListener instance — easier to just rebuild it here
                new PlayerListener(this).ensureWand(online);
            });
        }

        getLogger().info("xMystery enabled.");
    }

    @Override
    public void onDisable() {
        if (manaManager != null) manaManager.stop();
        if (databaseManager != null) databaseManager.shutdown();
        if (placeholderHook != null) placeholderHook.unregister();
        getLogger().info("xMystery disabled.");
    }

    /** Re-read configs and rebuild caches without unregistering listeners. */
    public void reloadAll() {
        configManager.reload();
        magicManager.reload();
        manaManager.start(); // restart with new interval
    }

    // ── Accessors ───────────────────────────────────────────────────

    public ConfigManager   config()        { return configManager;   }
    public MagicManager    magic()         { return magicManager;    }
    public ManaManager     mana()          { return manaManager;     }
    public DatabaseManager database()      { return databaseManager; }
    public AltarListener   altarListener() { return altarListener;   }
    public WorldGuardHook  worldGuardHook(){ return worldGuardHook;  }
    public LandsHook       landsHook()     { return landsHook;       }
}
