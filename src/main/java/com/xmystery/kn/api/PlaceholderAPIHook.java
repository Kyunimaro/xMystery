package com.xmystery.kn.api;

import com.xmystery.kn.models.UserData;
import com.xmystery.kn.xMystery;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Registers PlaceholderAPI placeholders:
 *   %xmystery_mana%       — current mana (rounded down)
 *   %xmystery_max_mana%   — configured max mana
 *   %xmystery_mana_bar%   — pre-rendered MiniMessage mana bar
 *   %xmystery_book%       — currently equipped book id ("none" if none)
 */
public final class PlaceholderAPIHook extends PlaceholderExpansion {

    private final xMystery plugin;

    public PlaceholderAPIHook(xMystery plugin) {
        this.plugin = plugin;
    }

    @Override public @NotNull String getIdentifier() { return "xmystery"; }
    @Override public @NotNull String getAuthor()     { return "Kyunimaro"; }
    @Override public @NotNull String getVersion()    { return plugin.getPluginMeta().getVersion(); }
    @Override public boolean persist()               { return true; }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return "";
        UserData ud = plugin.mana().getOrCreate(player.getUniqueId());
        int max = plugin.config().manaMax();

        return switch (params.toLowerCase()) {
            case "mana"      -> String.valueOf((int) Math.floor(ud.mana()));
            case "max_mana"  -> String.valueOf(max);
            case "mana_bar"  -> plugin.mana().buildBar(ud.mana(), max);
            case "book"      -> ud.equippedBookId() != null ? ud.equippedBookId() : "none";
            default          -> null;
        };
    }
}
