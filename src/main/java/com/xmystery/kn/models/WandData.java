package com.xmystery.kn.models;

import java.util.List;

/**
 * Static configuration of the magic wand (loaded once from config.yml).
 *
 * @param item          ItemsAdder namespace:id or vanilla material
 * @param displayName   MiniMessage / legacy name
 * @param lore          MiniMessage / legacy lore lines (with placeholders)
 * @param locked        cannot be moved out of inventory
 * @param unbreaking    item never loses durability
 * @param defaultSlot   hotbar slot at respawn (0-8)
 * @param dropOnDeath   whether the wand drops on death
 * @param clickType     RIGHT_CLICK | LEFT_CLICK | RIGHT_CLICK_AIR | ALL
 */
public record WandData(
        String item,
        String displayName,
        List<String> lore,
        boolean locked,
        boolean unbreaking,
        int defaultSlot,
        boolean dropOnDeath,
        String clickType
) {}
