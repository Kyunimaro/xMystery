package com.xmystery.kn.commands.subcommands;

import com.xmystery.kn.xMystery;
import org.bukkit.command.CommandSender;

import java.util.stream.Collectors;

public final class ListSubCommand implements SubCommand {

    private final xMystery plugin;

    public ListSubCommand(xMystery plugin) {
        this.plugin = plugin;
    }

    @Override public String name()        { return "list"; }
    @Override public String permission()  { return "xmystery.command.list"; }
    @Override public boolean playerOnly() { return false; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        String list = plugin.magic().books().keySet().stream()
                .sorted()
                .collect(Collectors.joining(", "));
        if (list.isEmpty()) list = "—";
        sender.sendMessage(plugin.config().message("book-list", "book_list", list));
    }
}
