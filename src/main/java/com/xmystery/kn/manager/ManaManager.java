package com.xmystery.kn.manager;

import com.xmystery.kn.models.UserData;
import com.xmystery.kn.utils.ColorUtils;
import com.xmystery.kn.xMystery;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Owns the in-memory player state (mana, equipped book, unlocked books)
 * and runs the regeneration / actionbar task.
 */
public final class ManaManager {

    private final xMystery plugin;
    private final Map<UUID, UserData> users = new ConcurrentHashMap<>();

    private BukkitTask regenTask;

    public ManaManager(xMystery plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        ConfigManager cfg = plugin.config();
        long periodTicks = Math.max(1L, cfg.manaRegenInterval()) * 20L;
        this.regenTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, periodTicks, periodTicks);
    }

    public void stop() {
        if (regenTask != null) {
            regenTask.cancel();
            regenTask = null;
        }
    }

    private void tick() {
        ConfigManager cfg = plugin.config();
        int max = cfg.manaMax();
        int regen = cfg.manaRegenAmount();
        boolean abEnabled = cfg.actionbarEnabled();
        String abText = cfg.actionbarText();

        for (Player online : Bukkit.getOnlinePlayers()) {
            UserData ud = getOrCreate(online.getUniqueId());
            // 1) Regen
            if (ud.mana() < max) {
                double newMana = Math.min(max, ud.mana() + regen);
                ud.setMana(newMana);
            }
            // 2) Actionbar
            if (abEnabled) {
                String resolved = abText
                        .replace("%xmystery_mana%", String.valueOf((int) Math.floor(ud.mana())))
                        .replace("%xmystery_max_mana%", String.valueOf(max))
                        .replace("%xmystery_mana_bar%", buildBar(ud.mana(), max));
                Component comp = ColorUtils.parse(resolved);
                online.sendActionBar(comp);
            }
        }
    }

    /** Build the unicode mana bar with current/max ratio. */
    public String buildBar(double current, int max) {
        ConfigManager cfg = plugin.config();
        int len = Math.max(1, cfg.manaBarLength());
        String unit = cfg.manaBarChar();
        int filled = (int) Math.round((current / Math.max(1, max)) * len);
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < len; i++) {
            sb.append(i < filled ? "<aqua>" : "<dark_gray>");
            sb.append(unit);
        }
        sb.append("<reset>]");
        return sb.toString();
    }

    // ── User access ─────────────────────────────────────────────────

    public UserData getOrCreate(UUID uuid) {
        return users.computeIfAbsent(uuid, u ->
                new UserData(u, plugin.config().manaMax(), null));
    }

    public UserData get(UUID uuid) {
        return users.get(uuid);
    }

    public void put(UserData data) {
        users.put(data.uuid(), data);
    }

    public void remove(UUID uuid) {
        users.remove(uuid);
    }

    public Map<UUID, UserData> all() {
        return users;
    }

    // ── Mana operations ─────────────────────────────────────────────

    public boolean spend(UUID uuid, int amount) {
        UserData ud = getOrCreate(uuid);
        if (ud.mana() < amount) return false;
        ud.setMana(ud.mana() - amount);
        return true;
    }

    public void reset(UUID uuid) {
        UserData ud = users.get(uuid);
        if (ud != null) {
            ud.setMana(plugin.config().manaMax());
            ud.setEquippedBookId(null);
            ud.unlockedBooks().clear();
        }
    }
}
