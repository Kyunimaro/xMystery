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
 * Internally we first translate legacy & codes into proper section codes via
 * {@link LegacyComponentSerializer}, then parse the result with {@link MiniMessage}.
 */
public final class ColorUtils {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY_AMP =
            LegacyComponentSerializer.legacyAmpersand();

    private ColorUtils() {
        // utility
    }

    /**
     * Parse a string that may mix MiniMessage tags and legacy {@code &} codes.
     *
     * @param input raw string from a config file
     * @return Adventure component, never null (empty if input is null)
     */
    public static Component parse(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        // 1) translate &x codes into a Component first
        Component legacyParsed = LEGACY_AMP.deserialize(input);
        // 2) re-serialize as MiniMessage and re-parse so MiniMessage tags work too
        String mmReady = MiniMessage.miniMessage().serialize(legacyParsed);
        try {
            return MM.deserialize(mmReady);
        } catch (Exception e) {
            // Fall back to the legacy-only parse if MiniMessage chokes
            return legacyParsed;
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
