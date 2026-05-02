package com.xmystery.kn.commands.subcommands;

import com.xmystery.kn.xMystery;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

public final class ResetSubCommand implements SubCommand {

    private final xMystery plugin;

    public ResetSubCommand(xMystery plugin) {
        this.plugin = plugin;
    }

    @Override public String name()        { return "reset"; }
    @Override public String permission()  { return "xmystery.command.reset"; }
    @Override public boolean playerOnly() { return false; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(plugin.config().message("help"));
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[0]);
        if (target == null || (!target.hasPlayedBefore() && !target.isOnline())) {
            sender.sendMessage(plugin.config().message("player-not-found", "player", args[0]));
            return;
        }
        // Clear in-memory + DB
        plugin.mana().reset(target.getUniqueId());
        plugin.magic().clearCooldowns(target.getUniqueId());
        plugin.database().resetAsync(target.getUniqueId());

        sender.sendMessage(plugin.config().message("data-reset",
                "player", target.getName() != null ? target.getName() : args[0]));
    }

    @Override
    public List<String> tab(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return List.of();
    }
}
