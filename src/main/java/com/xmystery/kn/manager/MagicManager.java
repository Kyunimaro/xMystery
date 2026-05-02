package com.xmystery.kn.manager;

import com.xmystery.kn.models.MagicBook;
import com.xmystery.kn.xMystery;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Loads {@code magics.yml} into immutable {@link MagicBook} records and
 * tracks per-player cooldowns in memory.
 *
 * Cooldown storage is intentionally non-persistent: cooldowns only matter
 * while the player is online and combat is active.
 */
public final class MagicManager {

    private final xMystery plugin;
    private final Map<String, MagicBook> books = new HashMap<>();

    /** Cooldowns: playerUUID → bookId → epoch-millis when they may cast again. */
    private final Map<UUID, Map<String, Long>> cooldowns = new java.util.concurrent.ConcurrentHashMap<>();

    public MagicManager(xMystery plugin) {
        this.plugin = plugin;
    }

    public void load() {
        books.clear();
        File f = new File(plugin.getDataFolder(), "magics.yml");
        if (!f.exists()) {
            plugin.saveResource("magics.yml", false);
        }
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        ConfigurationSection root = cfg.getConfigurationSection("magics");
        if (root == null) {
            plugin.getLogger().warning("magics.yml: no 'magics:' root section found.");
            return;
        }

        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;
            try {
                books.put(id.toLowerCase(Locale.ROOT), parseBook(id.toLowerCase(Locale.ROOT), s));
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Failed to load magic '" + id + "': " + e.getMessage(), e);
            }
        }
        plugin.getLogger().info("Loaded " + books.size() + " magic book(s).");
    }

    public void reload() {
        load();
    }

    private MagicBook parseBook(String id, ConfigurationSection s) {
        Particle particle = parseEnum(Particle.class, s.getString("particle", "FLAME"), Particle.FLAME);
        ConfigurationSection settings = s.getConfigurationSection("settings");
        ConfigurationSection sounds   = s.getConfigurationSection("sounds");

        Sound castSound = null;
        if (sounds != null) {
            String castName = sounds.getString("cast");
            if (castName != null) {
                castSound = parseSound(castName);
            }
        }

        List<MagicBook.MagicEffect> effects = new ArrayList<>();
        for (Map<?, ?> raw : s.getMapList("effects")) {
            Object t = raw.get("type");
            Object d = raw.get("duration");
            Object a = raw.get("amplifier");
            if (t == null) continue;
            int duration  = d instanceof Number n ? n.intValue() : 0;
            int amplifier = a instanceof Number n ? n.intValue() : 0;
            effects.add(new MagicBook.MagicEffect(t.toString(), duration, amplifier));
        }

        return new MagicBook(
                id,
                s.getString("item", "BOOK"),
                s.getString("permission", ""),
                s.getString("name", "<white>" + id),
                s.getStringList("lore"),
                particle,
                s.getDouble("attack-damage", 1.0),
                s.getInt("ray-distance", 12),
                s.getInt("explosion-radius", 3),
                settings == null ? 1 : settings.getInt("mana-cost", 1),
                settings == null ? 0 : settings.getInt("cooldown", 0),
                castSound,
                Collections.unmodifiableList(effects)
        );
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String name, E fallback) {
        if (name == null) return fallback;
        try {
            return Enum.valueOf(type, name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    /**
     * Sound enum name → Sound. Tolerates both 1.21 enum names and namespaced keys.
     */
    private static Sound parseSound(String name) {
        try {
            return Sound.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    // ── Public API ──────────────────────────────────────────────────

    public Optional<MagicBook> getBook(String id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(books.get(id.toLowerCase(Locale.ROOT)));
    }

    public Map<String, MagicBook> books() {
        return Collections.unmodifiableMap(books);
    }

    // ── Cooldown handling ───────────────────────────────────────────

    /**
     * @return remaining cooldown in seconds, or 0 if the player can cast
     */
    public long remainingCooldown(UUID player, String bookId) {
        Map<String, Long> map = cooldowns.get(player);
        if (map == null) return 0;
        Long until = map.get(bookId);
        if (until == null) return 0;
        long now = System.currentTimeMillis();
        if (until <= now) {
            map.remove(bookId);
            return 0;
        }
        return (until - now + 999) / 1000L; // ceil to seconds
    }

    public void applyCooldown(UUID player, MagicBook book) {
        if (book.cooldownSeconds() <= 0) return;
        long until = System.currentTimeMillis() + (long) book.cooldownSeconds() * 1000L;
        cooldowns.computeIfAbsent(player, k -> new HashMap<>()).put(book.id(), until);
    }

    public void clearCooldowns(UUID player) {
        cooldowns.remove(player);
    }
}
