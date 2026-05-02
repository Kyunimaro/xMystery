package com.xmystery.kn.commands;

import com.xmystery.kn.commands.subcommands.AltarSubCommand;
import com.xmystery.kn.commands.subcommands.GiveSubCommand;
import com.xmystery.kn.commands.subcommands.ListSubCommand;
import com.xmystery.kn.commands.subcommands.ReloadSubCommand;
import com.xmystery.kn.commands.subcommands.ResetSubCommand;
import com.xmystery.kn.commands.subcommands.SubCommand;
import com.xmystery.kn.utils.ColorUtils;
import com.xmystery.kn.xMystery;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Wires the {@code /xmystery} root command and all its sub-commands.
 *
 * Sub-Command pattern: each verb implements {@link SubCommand}.
 * The manager dispatches by name and provides combined tab completion.
 */
public final class CommandManager implements CommandExecutor, TabCompleter {

    private final xMystery plugin;
    private final Map<String, SubCommand> subCommands = new LinkedHashMap<>();

    public CommandManager(xMystery plugin) {
        this.plugin = plugin;
        register(new ReloadSubCommand(plugin));
        register(new ListSubCommand(plugin));
        register(new AltarSubCommand(plugin));
        register(new GiveSubCommand(plugin));
        register(new ResetSubCommand(plugin));
    }

    public void registerWithBukkit() {
        PluginCommand cmd = plugin.getCommand("xmystery");
        if (cmd == null) {
            plugin.getLogger().severe("Command 'xmystery' is not declared in plugin.yml");
            return;
        }
        cmd.setExecutor(this);
        cmd.setTabCompleter(this);
    }

    private void register(SubCommand sc) {
        subCommands.put(sc.name().toLowerCase(Locale.ROOT), sc);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }
        SubCommand sc = subCommands.get(args[0].toLowerCase(Locale.ROOT));
        if (sc == null) {
            sendHelp(sender);
            return true;
        }
        if (sc.permission() != null && !sender.hasPermission(sc.permission())) {
            sender.sendMessage(plugin.config().message("no-permission"));
            return true;
        }
        if (sc.playerOnly() && !(sender instanceof Player)) {
            sender.sendMessage(plugin.config().message("player-only"));
            return true;
        }
        String[] rest = new String[args.length - 1];
        System.arraycopy(args, 1, rest, 0, rest.length);
        sc.execute(sender, rest);
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return subCommands.values().stream()
                    .filter(sc -> sc.permission() == null || sender.hasPermission(sc.permission()))
                    .map(SubCommand::name)
                    .filter(n -> n.startsWith(prefix))
                    .collect(Collectors.toList());
        }
        if (args.length >= 2) {
            SubCommand sc = subCommands.get(args[0].toLowerCase(Locale.ROOT));
            if (sc == null) return List.of();
            String[] rest = new String[args.length - 1];
            System.arraycopy(args, 1, rest, 0, rest.length);
            return sc.tab(sender, rest);
        }
        return List.of();
    }

    private void sendHelp(CommandSender sender) {
        List<String> lines = plugin.config().messageList("help");
        if (lines == null || lines.isEmpty()) return;
        for (String l : lines) {
            sender.sendMessage(ColorUtils.parse(l));
        }
    }
}
