package com.xmystery.kn.manager;

import com.xmystery.kn.models.WandData;
import com.xmystery.kn.utils.ColorUtils;
import com.xmystery.kn.xMystery;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.List;

/**
 * Loads, caches, and reloads {@code config.yml} and {@code messages.yml}.
 *
 * The plugin reads everything once at startup; calling {@link #reload()} re-reads
 * the file and rebuilds cached records. Other managers should also be reloaded
 * after this — see {@link xMystery#reloadAll()}.
 */
public final class ConfigManager {

    private final xMystery plugin;

    // raw file handles
    private FileConfiguration config;
    private FileConfiguration messages;

    // cached structured data
    private WandData wandData;

    public ConfigManager(xMystery plugin) {
        this.plugin = plugin;
    }

    public void loadAll() {
        plugin.saveDefaultConfig();
        saveResourceIfMissing("messages.yml");
        saveResourceIfMissing("magics.yml");

        plugin.reloadConfig();
        this.config = plugin.getConfig();
        this.messages = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "messages.yml"));

        this.wandData = readWandData();
    }

    public void reload() {
        loadAll();
    }

    private void saveResourceIfMissing(String name) {
        File f = new File(plugin.getDataFolder(), name);
        if (!f.exists()) {
            plugin.saveResource(name, false);
        }
    }

    private WandData readWandData() {
        return new WandData(
                config.getString("wand.item", "STICK"),
                config.getString("wand.name", "<gold>Bastone"),
                config.getStringList("wand.lore"),
                config.getBoolean("wand.locked", false),
                config.getBoolean("wand.unbreaking", true),
                config.getInt("wand.default-slot", 0),
                config.getBoolean("wand.drop-on-death", false),
                config.getString("wand.click-type", "RIGHT_CLICK")
        );
    }

    // ── Getters ─────────────────────────────────────────────────────

    public FileConfiguration config() {
        return config;
    }

    public FileConfiguration messages() {
        return messages;
    }

    public WandData wand() {
        return wandData;
    }

    // ── Database ────────────────────────────────────────────────────

    public boolean databaseEnabled() {
        return config.getBoolean("database.enabled", false);
    }

    public String databaseType() {
        return config.getString("database.type", "sqlite").toLowerCase();
    }

    public int autoSaveInterval() {
        return config.getInt("database.auto-save-interval", 300);
    }

    // ── Mana ────────────────────────────────────────────────────────

    public int manaMax() {
        return config.getInt("mana.max", 20);
    }

    public int manaRegenInterval() {
        return config.getInt("mana.regen-interval", 3);
    }

    public int manaRegenAmount() {
        return config.getInt("mana.regen-amount", 1);
    }

    public String manaBarChar() {
        return config.getString("mana.bar-char", "𓀌");
    }

    public int manaBarLength() {
        return config.getInt("mana.bar-length", 10);
    }

    public boolean actionbarEnabled() {
        return config.getBoolean("mana.actionbar.enabled", true);
    }

    public String actionbarText() {
        return config.getString("mana.actionbar.text",
                "<aqua>Mana: %xmystery_mana_bar% %xmystery_mana%/%xmystery_max_mana%");
    }

    // ── Altar ───────────────────────────────────────────────────────

    public String altarTitle() {
        return config.getString("altar.title", "<dark_gray>✦ Altare Arcano ✦");
    }

    public int altarSize() {
        int s = config.getInt("altar.size", 27);
        if (s % 9 != 0 || s < 9 || s > 54) s = 27;
        return s;
    }

    public int altarMagicSlot() {
        return config.getInt("altar.magic-slot", 13);
    }

    public String altarDecorationMaterial() {
        return config.getString("altar.decoration.material", "BLACK_STAINED_GLASS_PANE");
    }

    public String altarDecorationName() {
        return config.getString("altar.decoration.name", " ");
    }

    public List<Integer> altarDecorationSlots() {
        return config.getIntegerList("altar.decoration.slots");
    }

    // ── Messages ────────────────────────────────────────────────────

    public Component message(String key, Object... placeholders) {
        String raw = messages.getString("messages." + key);
        if (raw == null) raw = "<red>Missing message: " + key;
        return ColorUtils.parse(ColorUtils.replace(raw, placeholders));
    }

    public List<String> messageList(String key) {
        return messages.getStringList("messages." + key);
    }
}
