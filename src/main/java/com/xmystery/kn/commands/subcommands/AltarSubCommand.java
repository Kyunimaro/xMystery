package com.xmystery.kn.commands.subcommands;

import com.xmystery.kn.xMystery;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class AltarSubCommand implements SubCommand {

    private final xMystery plugin;

    public AltarSubCommand(xMystery plugin) {
        this.plugin = plugin;
    }

    @Override public String name()        { return "altar"; }
    @Override public String permission()  { return "xmystery.command.altar"; }
    @Override public boolean playerOnly() { return true; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        Player p = (Player) sender;
        plugin.altarListener().open(p);
    }
}
