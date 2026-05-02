package com.xmystery.kn.models;

import org.bukkit.Particle;
import org.bukkit.Sound;

import java.util.List;

/**
 * Immutable representation of a magic book defined in magics.yml.
 *
 * @param id                internal id (lowercase, no spaces)
 * @param item              ItemsAdder namespace:id or vanilla material name
 * @param permission        permission required to equip the book ("" = none)
 * @param displayName       MiniMessage / legacy display name
 * @param lore              MiniMessage / legacy lore lines
 * @param particle          particle used for the ray and explosion
 * @param attackDamage      explosion damage in HP
 * @param rayDistance       maximum ray travel distance (blocks)
 * @param explosionRadius   explosion circle radius (blocks)
 * @param manaCost          mana consumed per cast
 * @param cooldownSeconds   per-player cooldown in seconds
 * @param castSound         sound played to the caster
 * @param effects           potion effects applied to entities in the explosion
 */
public record MagicBook(
        String id,
        String item,
        String permission,
        String displayName,
        List<String> lore,
        Particle particle,
        double attackDamage,
        int rayDistance,
        int explosionRadius,
        int manaCost,
        int cooldownSeconds,
        Sound castSound,
        List<MagicEffect> effects
) {

    /**
     * Potion effect to apply when caught in the explosion.
     */
    public record MagicEffect(String type, int durationSeconds, int amplifier) {}
}
