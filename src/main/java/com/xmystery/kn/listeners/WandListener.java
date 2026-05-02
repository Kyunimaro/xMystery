package com.xmystery.kn.listeners;

import com.xmystery.kn.models.MagicBook;
import com.xmystery.kn.models.UserData;
import com.xmystery.kn.xMystery;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Locale;

/**
 * Handles the wand interaction:
 *  1. detect a configured click on the wand item
 *  2. resolve the player's equipped magic book
 *  3. check mana + cooldown
 *  4. ray-trace through blocks and entities up to {@code book.rayDistance()}
 *  5. spawn particles along the path and an explosion circle at the impact
 *  6. damage / apply effects to LivingEntities inside the explosion radius,
 *     respecting WorldGuard / Lands PvP flags at the impact point
 */
public final class WandListener implements Listener {

    public static final NamespacedKey WAND_KEY = new NamespacedKey("xmystery", "wand");

    private final xMystery plugin;

    public WandListener(xMystery plugin) {
        this.plugin = plugin;
    }

    /** Marks an ItemStack as the xMystery wand (used by isWand below). */
    public static void tagWand(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        meta.getPersistentDataContainer().set(WAND_KEY, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
    }

    public static boolean isWand(ItemStack item) {
        if (item == null) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer()
                .has(WAND_KEY, PersistentDataType.BYTE);
    }

    @EventHandler
    public void onClick(PlayerInteractEvent e) {
        Player player = e.getPlayer();
        ItemStack item = e.getItem();
        if (!isWand(item)) return;

        if (!matchesConfiguredClick(e)) return;

        UserData ud = plugin.mana().getOrCreate(player.getUniqueId());
        String bookId = ud.equippedBookId();
        if (bookId == null) {
            player.sendMessage(plugin.config().message("no-magic-equipped"));
            return;
        }
        var maybeBook = plugin.magic().getBook(bookId);
        if (maybeBook.isEmpty()) {
            player.sendMessage(plugin.config().message("unknown-magic", "book", bookId));
            return;
        }
        MagicBook book = maybeBook.get();

        // permission
        if (book.permission() != null && !book.permission().isEmpty()
                && !player.hasPermission(book.permission())) {
            player.sendMessage(plugin.config().message("no-permission"));
            return;
        }

        // cooldown
        long remaining = plugin.magic().remainingCooldown(player.getUniqueId(), book.id());
        if (remaining > 0) {
            player.sendMessage(plugin.config().message("on-cooldown", "seconds", remaining));
            return;
        }

        // mana
        if (!plugin.mana().spend(player.getUniqueId(), book.manaCost())) {
            player.sendMessage(plugin.config().message("not-enough-mana"));
            return;
        }

        plugin.magic().applyCooldown(player.getUniqueId(), book);

        if (book.castSound() != null) {
            player.playSound(player.getLocation(), book.castSound(), 1.0f, 1.0f);
        }

        cast(player, book);
    }

    private boolean matchesConfiguredClick(PlayerInteractEvent e) {
        String type = plugin.config().wand().clickType().toUpperCase(Locale.ROOT);
        return switch (type) {
            case "ALL" -> true;
            case "RIGHT_CLICK" -> e.getAction().toString().startsWith("RIGHT_CLICK");
            case "LEFT_CLICK"  -> e.getAction().toString().startsWith("LEFT_CLICK");
            case "RIGHT_CLICK_AIR" -> e.getAction().toString().equals("RIGHT_CLICK_AIR");
            case "LEFT_CLICK_AIR"  -> e.getAction().toString().equals("LEFT_CLICK_AIR");
            default -> e.getAction().toString().startsWith("RIGHT_CLICK");
        };
    }

    /**
     * Cast logic: ray-trace, animate the projectile, then resolve impact.
     * The animation is split across ticks so the spell "shouldn't go too fast"
     * (per the design spec).
     */
    private void cast(Player player, MagicBook book) {
        Location origin = player.getEyeLocation();
        Vector direction = origin.getDirection().normalize();

        // Ray-trace once with full distance to find impact point
        RayTraceResult hit = player.getWorld().rayTrace(
                origin,
                direction,
                book.rayDistance(),
                org.bukkit.FluidCollisionMode.NEVER,
                true,
                0.5,
                entity -> entity != player && entity instanceof LivingEntity
        );

        Location impact;
        if (hit != null && hit.getHitPosition() != null) {
            impact = hit.getHitPosition().toLocation(origin.getWorld());
        } else {
            impact = origin.clone().add(direction.clone().multiply(book.rayDistance()));
        }

        // Animate the beam (one particle per 0.5 block, two ticks per step → slow projectile)
        animateBeam(player, book, origin, impact);
    }

    private void animateBeam(Player caster, MagicBook book, Location from, Location to) {
        Vector path = to.clone().subtract(from).toVector();
        double length = path.length();
        if (length < 0.001) {
            triggerExplosion(caster, book, to);
            return;
        }
        Vector step = path.clone().normalize().multiply(0.5);
        int totalSteps = (int) Math.ceil(length / 0.5);

        new org.bukkit.scheduler.BukkitRunnable() {
            int i = 0;
            final Location pointer = from.clone();

            @Override
            public void run() {
                if (i >= totalSteps) {
                    triggerExplosion(caster, book, to);
                    cancel();
                    return;
                }
                pointer.add(step);
                pointer.getWorld().spawnParticle(book.particle(), pointer, 1, 0, 0, 0, 0);
                i++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    private void triggerExplosion(Player caster, MagicBook book, Location center) {
        // Particle circle at the impact (radius = explosion-radius)
        int points = Math.max(12, book.explosionRadius() * 8);
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2) * i / points;
            double dx = Math.cos(angle) * book.explosionRadius();
            double dz = Math.sin(angle) * book.explosionRadius();
            Location p = center.clone().add(dx, 0, dz);
            center.getWorld().spawnParticle(book.particle(), p, 1, 0, 0, 0, 0);
        }

        // Region check at the IMPACT point only (per spec)
        boolean wgOk    = plugin.worldGuardHook() == null || plugin.worldGuardHook().canPvp(caster, center);
        boolean landsOk = plugin.landsHook()      == null || plugin.landsHook().canPvp(caster, center);
        boolean canDamage = wgOk && landsOk;

        if (!canDamage) {
            caster.sendMessage(plugin.config().message("pvp-disabled"));
            return;
        }

        // Damage + effects on LivingEntities in radius
        for (Entity e : center.getWorld().getNearbyEntities(center,
                book.explosionRadius(), book.explosionRadius(), book.explosionRadius())) {
            if (!(e instanceof LivingEntity living)) continue;
            if (living.equals(caster)) continue;

            living.damage(book.attackDamage(), caster);
            for (MagicBook.MagicEffect eff : book.effects()) {
                PotionEffectType type = effectByName(eff.type());
                if (type == null) continue;
                living.addPotionEffect(new PotionEffect(
                        type, eff.durationSeconds() * 20, eff.amplifier(), false, true, true));
            }
        }
    }

    private PotionEffectType effectByName(String name) {
        if (name == null) return null;
        // 1.21 prefers Registry lookups over PotionEffectType.getByName, but the legacy method
        // still works for vanilla types and is widely used in configs.
        try {
            return PotionEffectType.getByName(name.toUpperCase(Locale.ROOT));
        } catch (Throwable ignored) {
            return null;
        }
    }
}
