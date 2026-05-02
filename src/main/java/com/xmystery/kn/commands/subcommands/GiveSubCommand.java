package com.xmystery.kn.commands.subcommands;

import com.xmystery.kn.models.MagicBook;
import com.xmystery.kn.xMystery;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

public final class GiveSubCommand implements SubCommand {

    private final xMystery plugin;

    public GiveSubCommand(xMystery plugin) {
        this.plugin = plugin;
    }

    @Override public String name()        { return "give"; }
    @Override public String permission()  { return "xmystery.command.give"; }
    @Override public boolean playerOnly() { return false; }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(plugin.config().message("help"));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(plugin.config().message("player-not-found", "player", args[0]));
            return;
        }
        var maybe = plugin.magic().getBook(args[1]);
        if (maybe.isEmpty()) {
            sender.sendMessage(plugin.config().message("unknown-magic", "book", args[1]));
            return;
        }
        MagicBook book = maybe.get();
        var stack = plugin.altarListener().buildBookItem(book);
        var leftover = target.getInventory().addItem(stack);
        leftover.values().forEach(left ->
                target.getWorld().dropItemNaturally(target.getLocation(), left));

        // Mark as unlocked so the player keeps it across resets
        plugin.mana().getOrCreate(target.getUniqueId()).unlock(book.id());

        sender.sendMessage(plugin.config().message("book-given",
                "book", book.id(), "player", target.getName()));
        target.sendMessage(plugin.config().message("book-received"));
    }

    @Override
    public List<String> tab(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 2) {
            return plugin.magic().books().keySet().stream()
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return List.of();
    }
}
