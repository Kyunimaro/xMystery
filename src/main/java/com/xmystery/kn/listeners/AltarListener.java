package com.xmystery.kn.listeners;

import com.xmystery.kn.models.MagicBook;
import com.xmystery.kn.utils.ColorUtils;
import com.xmystery.kn.xMystery;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Inventory-based "Arcane Altar" GUI.
 *
 * Layout: every slot in {@code altar.decoration.slots} is filled with the
 * decoration item; the {@code altar.magic-slot} is the only interactive
 * slot — the player drops a magic book there to equip it, or removes it
 * to un-equip.
 */
public final class AltarListener implements Listener {

    public static final NamespacedKey BOOK_ID_KEY = new NamespacedKey("xmystery", "book_id");

    private final xMystery plugin;
    private final Set<java.util.UUID> openAltars = new HashSet<>();

    public AltarListener(xMystery plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(
                player,
                plugin.config().altarSize(),
                ColorUtils.parse(plugin.config().altarTitle())
        );
        ItemStack deco = decorationItem();
        for (int slot : plugin.config().altarDecorationSlots()) {
            if (slot >= 0 && slot < inv.getSize() && slot != plugin.config().altarMagicSlot()) {
                inv.setItem(slot, deco);
            }
        }

        // Pre-fill the magic slot with the player's currently equipped book, if any.
        var ud = plugin.mana().getOrCreate(player.getUniqueId());
        if (ud.equippedBookId() != null) {
            plugin.magic().getBook(ud.equippedBookId()).ifPresent(book ->
                    inv.setItem(plugin.config().altarMagicSlot(), buildBookItem(book)));
        }

        openAltars.add(player.getUniqueId());
        player.openInventory(inv);
    }

    private ItemStack decorationItem() {
        Material m;
        try {
            m = Material.valueOf(plugin.config().altarDecorationMaterial().toUpperCase());
        } catch (IllegalArgumentException e) {
            m = Material.BLACK_STAINED_GLASS_PANE;
        }
        ItemStack stack = new ItemStack(m);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(ColorUtils.parse(plugin.config().altarDecorationName()));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /** Build the visible item for a magic book (used by /give and the altar pre-fill). */
    public ItemStack buildBookItem(MagicBook book) {
        Material material = matchMaterial(book.item());
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            String name = ColorUtils.replace(book.displayName());
            meta.displayName(ColorUtils.parse(name));
            List<String> rawLore = book.lore().stream().map(line -> ColorUtils.replace(line,
                    "book_damage", book.attackDamage(),
                    "ray_distance", book.rayDistance(),
                    "explosion_radius", book.explosionRadius(),
                    "book_cost", book.manaCost(),
                    "book_cooldown", book.cooldownSeconds()
            )).toList();
            meta.lore(ColorUtils.parseList(rawLore));
            meta.getPersistentDataContainer().set(BOOK_ID_KEY, PersistentDataType.STRING, book.id());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Material matchMaterial(String raw) {
        if (raw == null) return Material.BOOK;
        if (raw.contains(":")) {
            // ItemsAdder namespace:id — fallback to BOOK at the Bukkit layer;
            // a real ItemsAdder plugin install will override the visual via custom model data.
            return Material.BOOK;
        }
        try {
            return Material.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException e) {
            return Material.BOOK;
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        if (!openAltars.contains(player.getUniqueId())) return;
        if (e.getView().getTopInventory() != e.getClickedInventory()
                && e.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            // Clicking in the player's own inventory — allow.
            return;
        }
        int magicSlot = plugin.config().altarMagicSlot();

        // Block all decoration interactions
        if (e.getRawSlot() != magicSlot && e.getRawSlot() < e.getView().getTopInventory().getSize()) {
            e.setCancelled(true);
            return;
        }

        // Magic slot: only accept actual magic books
        if (e.getRawSlot() == magicSlot) {
            ItemStack cursor = e.getCursor();
            if (cursor != null && cursor.getType() != Material.AIR) {
                String bookId = readBookId(cursor);
                if (bookId == null || plugin.magic().getBook(bookId).isEmpty()) {
                    e.setCancelled(true);
                    return;
                }
                MagicBook book = plugin.magic().getBook(bookId).get();
                if (!book.permission().isEmpty() && !player.hasPermission(book.permission())) {
                    e.setCancelled(true);
                    player.sendMessage(plugin.config().message("no-permission"));
                    return;
                }
            }
        }

        // Block shift-clicks from main inventory unless target is the magic slot
        if (e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                && e.getClickedInventory() != e.getView().getTopInventory()) {
            ItemStack source = e.getCurrentItem();
            String bookId = readBookId(source);
            if (bookId == null) {
                e.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        if (!openAltars.contains(player.getUniqueId())) return;
        int magicSlot = plugin.config().altarMagicSlot();
        for (int slot : e.getRawSlots()) {
            if (slot < e.getView().getTopInventory().getSize() && slot != magicSlot) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player player)) return;
        if (!openAltars.remove(player.getUniqueId())) return;

        Inventory inv = e.getInventory();
        ItemStack inSlot = inv.getItem(plugin.config().altarMagicSlot());
        var ud = plugin.mana().getOrCreate(player.getUniqueId());

        String previous = ud.equippedBookId();
        String now = readBookId(inSlot);
        ud.setEquippedBookId(now);

        if (now != null && !now.equals(previous)) {
            player.sendMessage(plugin.config().message("altar-add", "book", now));
        } else if (now == null && previous != null) {
            player.sendMessage(plugin.config().message("altar-remove", "book", previous));
        }

        // Return the book to the player so it isn't lost — only if we had something there
        if (inSlot != null && inSlot.getType() != Material.AIR) {
            // Drop into inventory; if full, drop on ground at the player's feet
            var leftover = player.getInventory().addItem(inSlot.clone());
            leftover.values().forEach(left ->
                    player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
    }

    public static String readBookId(ItemStack item) {
        if (item == null) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return null;
        return meta.getPersistentDataContainer().get(BOOK_ID_KEY, PersistentDataType.STRING);
    }
}
