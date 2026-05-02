package com.xmystery.kn.listeners;

import com.xmystery.kn.models.UserData;
import com.xmystery.kn.models.WandData;
import com.xmystery.kn.utils.ColorUtils;
import com.xmystery.kn.xMystery;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Iterator;
import java.util.List;

/**
 * Player lifecycle:
 *  • On join → load user data from DB and ensure the wand is in the configured slot.
 *  • On quit → save data and unload the in-memory entry.
 *  • On death → remove the wand from drops if {@code wand.drop-on-death: false}.
 *  • On respawn → re-give the wand at the configured slot.
 */
public final class PlayerListener implements Listener {

    private final xMystery plugin;

    public PlayerListener(xMystery plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.database().loadAsync(p.getUniqueId(), data -> {
            plugin.mana().put(data);
            ensureWand(p);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        UserData ud = plugin.mana().get(p.getUniqueId());
        if (ud != null) {
            plugin.database().saveAsync(ud);
        }
        plugin.mana().remove(p.getUniqueId());
        plugin.magic().clearCooldowns(p.getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (plugin.config().wand().dropOnDeath()) return;
        Iterator<ItemStack> it = e.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack drop = it.next();
            if (WandListener.isWand(drop)) {
                it.remove();
            }
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        plugin.getServer().getScheduler().runTask(plugin, () -> ensureWand(e.getPlayer()));
    }

    /**
     * Make sure the player owns one wand and that it sits in the default slot
     * (only when their inventory doesn't already contain a wand).
     */
    public void ensureWand(Player p) {
        PlayerInventory inv = p.getInventory();
        for (ItemStack item : inv.getContents()) {
            if (WandListener.isWand(item)) return; // already has one
        }
        WandData wd = plugin.config().wand();
        ItemStack wand = createWandItem(wd);
        int slot = Math.max(0, Math.min(8, wd.defaultSlot()));
        if (inv.getItem(slot) == null || inv.getItem(slot).getType() == Material.AIR) {
            inv.setItem(slot, wand);
        } else {
            inv.addItem(wand);
        }
    }

    public ItemStack createWandItem(WandData wd) {
        Material m = matchMaterial(wd.item());
        ItemStack stack = new ItemStack(m);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(ColorUtils.parse(wd.displayName()));
            // Compose lore with current placeholders left as-is — they'll be re-resolved
            // when the wand is regenerated via /xmystery refresh in the future.
            List<String> lore = wd.lore().stream().map(line -> ColorUtils.replace(line,
                    "book_name", "—",
                    "book_cost", "—",
                    "book_cooldown", "—",
                    "book_damage", "—",
                    "ray_distance", "—",
                    "explosion_radius", "—"
            )).toList();
            meta.lore(ColorUtils.parseList(lore));
            if (wd.unbreaking()) {
                meta.setUnbreakable(true);
                meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
            }
            // Hide vanilla attributes so the lore stays clean
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            stack.setItemMeta(meta);
        }
        WandListener.tagWand(stack);
        return stack;
    }

    private Material matchMaterial(String raw) {
        if (raw == null) return Material.STICK;
        if (raw.contains(":")) {
            return Material.STICK; // ItemsAdder namespace will override visually
        }
        try {
            return Material.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException e) {
            return Material.STICK;
        }
    }
}
