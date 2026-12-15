package top.rongmc.skybeacon.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.rongmc.skybeacon.SkyCivBeaconPlugin;
import top.rongmc.skybeacon.beacon.BeaconManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class SkyBeaconCommand implements CommandExecutor, TabCompleter {
    private final SkyCivBeaconPlugin plugin;
    private final BeaconManager manager;

    public SkyBeaconCommand(SkyCivBeaconPlugin plugin, BeaconManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if (!sender.hasPermission("skybeacon.admin")) {
            sender.sendMessage("§c没有权限");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§e/skybeacon <status|spawn|team|reload>");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "status" -> sender.sendMessage(manager.statusText());
            case "spawn" -> {
                manager.spawnAll();
                sender.sendMessage("§a已生成/刷新四队信标");
            }
            case "team" -> {
                if (args.length < 3) {
                    sender.sendMessage("§e/skybeacon team <player> <red|blue|green|yellow>");
                    return true;
                }
                Player p = Bukkit.getPlayerExact(args[1]);
                if (p == null) {
                    sender.sendMessage("§c玩家不在线");
                    return true;
                }
                try {
                    manager.assignTeam(p, args[2]);
                    sender.sendMessage("§a已将 §f" + p.getName() + " §a加入 §e" + args[2]);
                    p.sendMessage("§6你已加入队伍 §e" + args[2]);
                } catch (IllegalArgumentException e) {
                    sender.sendMessage("§c未知队伍");
                }
            }
            case "reload" -> {
                plugin.reloadAll();
                sender.sendMessage("§a已重载");
            }
            default -> sender.sendMessage("§e/skybeacon <status|spawn|team|reload>");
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
        if (!sender.hasPermission("skybeacon.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(Arrays.asList("status", "spawn", "team", "reload"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("team")) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("team")) {
            return filter(manager.teamIds(), args[2]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(p)) {
                out.add(o);
            }
        }
        return out;
    }
}
