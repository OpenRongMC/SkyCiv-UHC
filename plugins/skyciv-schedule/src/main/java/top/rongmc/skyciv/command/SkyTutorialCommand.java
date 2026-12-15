package top.rongmc.skyciv.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.rongmc.skyciv.tutorial.TutorialService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class SkyTutorialCommand implements CommandExecutor, TabCompleter {
    private final TutorialService tutorial;

    public SkyTutorialCommand(TutorialService tutorial) {
        this.tutorial = tutorial;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§c玩家专用");
            return true;
        }
        if (args.length == 0) {
            tutorial.openBook(player);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> tutorial.giveBook(player);
            case "confirm", "done", "ok" -> tutorial.confirmAndSelectTeam(player);
            case "gate", "force" -> tutorial.openGate(player);
            default -> {
                sender.sendMessage("§e/skytutorial [give|confirm]");
                tutorial.openBook(player);
            }
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String alias,
            @NotNull String[] args
    ) {
        if (args.length == 1) {
            String p = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (String o : Arrays.asList("give", "confirm")) {
                if (o.startsWith(p)) {
                    out.add(o);
                }
            }
            return out;
        }
        return List.of();
    }
}
