package com.xmystery.kn.commands.subcommands;

import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * Contract for /xmystery sub-commands. Each implementation handles
 * one verb and provides tab-completion suggestions.
 */
public interface SubCommand {

    /** Verb (lowercase, no spaces). */
    String name();

    /** Permission node, or {@code null} for none. */
    String permission();

    /** Whether the sender must be a Player. */
    boolean playerOnly();

    /** Execute the command. {@code args} excludes the verb itself. */
    void execute(CommandSender sender, String[] args);

    /** Tab-complete suggestions for {@code args} after the verb. */
    default List<String> tab(CommandSender sender, String[] args) {
        return List.of();
    }
}
