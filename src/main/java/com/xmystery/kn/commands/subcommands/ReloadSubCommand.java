package com.xmystery.kn.commands.subcommands;

import com.xmystery.kn.xMystery;
import org.bukkit.command.CommandSender;

public final class ReloadSubCommand implements SubCommand {

    private final xMystery plugin;

    public ReloadSubCommand(xMystery plugin) {
        this.plugin = plugin;
    }

    @Override public String name()       { return "reload"; }
    @Override public String permission() { return "xmystery.command.reload"; }
    @Override public boolean playerOnly(){ return false; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.reloadAll();
        sender.sendMessage(plugin.config().message("reload-success"));
    }
}
