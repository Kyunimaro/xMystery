package com.xmystery.kn.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.ArrayList;
import java.util.List;

/**
 * Utility for parsing color strings.
 *
 * Both MiniMessage (e.g. {@code <red>Hi}, {@code <gradient:#ff0000:#0000ff>...</gradient>})
 * and legacy section / ampersand codes (e.g. {@code &cHi}, {@code §cHi}) are supported.
 *
 * The parser first attempts MiniMessage parsing directly, and only falls back to legacy
 * ampersand conversion if needed.
 */
public final class ColorUtils {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY_AMP =
            LegacyComponentSerializer.legacyAmpersand();

    private ColorUtils() {
        // utility
    }

    /**
     * Parse a string that may contain MiniMessage tags and/or legacy {@code &} codes.
     *
     * Strategy:
     * 1. Try parsing as MiniMessage first (handles gradients, colors, decorations, etc.)
     * 2. If that fails or input only has legacy codes, convert & codes to § and try again
     * 3. If all else fails, return empty component
     *
     * @param input raw string from a config file
     * @return Adventure component, never null (empty if input is null)
     */
    public static Component parse(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }

        // Try 1: Direct MiniMessage parsing (handles <gradient>, <color>, etc.)
        try {
            return MM.deserialize(input);
        } catch (Exception e1) {
            // MiniMessage parsing failed, try legacy format
        }

        // Try 2: Convert legacy & codes to § and parse
        try {
            Component legacyParsed = LEGACY_AMP.deserialize(input);
            // Re-serialize to apply legacy colors, then try MiniMessage once more
            String serialized = LEGACY_AMP.serialize(legacyParsed);
            try {
                return MM.deserialize(serialized);
            } catch (Exception e2) {
                // If MiniMessage fails after legacy conversion, return legacy parse
                return legacyParsed;
            }
        } catch (Exception e3) {
            // Legacy parsing also failed
            return Component.empty();
        }
    }

    /**
     * Convenience for lore lists.
     */
    public static List<Component> parseList(List<String> input) {
        if (input == null || input.isEmpty()) {
            return List.of();
        }
        List<Component> out = new ArrayList<>(input.size());
        for (String s : input) out.add(parse(s));
        return out;
    }

    /**
     * Replace {placeholder} tokens in a raw string before color parsing.
     * Keys/values are alternated: replace("Hi {who}", "who", "Bob").
     */
    public static String replace(String input, Object... kv) {
        if (input == null) return "";
        String out = input;
        for (int i = 0; i + 1 < kv.length; i += 2) {
            String key = "{" + kv[i] + "}";
            out = out.replace(key, String.valueOf(kv[i + 1]));
        }
        return out;
    }
}