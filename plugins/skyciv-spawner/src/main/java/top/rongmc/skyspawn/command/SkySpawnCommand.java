package top.rongmc.skyspawn.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;
import top.rongmc.skyspawn.island.IslandPadder;
import top.rongmc.skyspawn.island.TeamIsland;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class SkySpawnCommand implements CommandExecutor, TabCompleter {
    private final SkyCivSpawnerPlugin plugin;

    public SkySpawnCommand(SkyCivSpawnerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if (!sender.hasPermission("skyspawn.admin")) {
            sender.sendMessage("§c没有权限 (skyspawn.admin)");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§e/skyspawn <status|on|off|tier|elevate|force|pad|reset|reload>");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "status" -> sender.sendMessage(plugin.spawner().statusText());
            case "on", "start", "enable" -> {
                plugin.spawner().setEnabled(true);
                sender.sendMessage("§a魔法块刷块已启用（挖中心方块刷新）");
            }
            case "off", "stop", "disable" -> {
                plugin.spawner().setEnabled(false);
                sender.sendMessage("§e魔法块刷块已禁用");
            }
            case "tier" -> {
                if (args.length < 2) {
                    sender.sendMessage("§e/skyspawn tier <basic|deep|prep|war>");
                    return true;
                }
                plugin.spawner().setTier(args[1].toLowerCase(Locale.ROOT));
                sender.sendMessage("§a档位 → " + args[1]);
            }
            case "elevate" -> {
                if (args.length < 2) {
                    sender.sendMessage("§e/skyspawn elevate <on|off>");
                    return true;
                }
                boolean on = args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("true");
                plugin.spawner().setElevateEnabled(on);
                sender.sendMessage("§a抬高规则 → " + (on ? "开" : "关"));
            }
            case "force" -> {
                if (args.length < 2) {
                    sender.sendMessage("§e/skyspawn force <island-id>");
                    return true;
                }
                if (!plugin.spawner().forceSpawn(args[1])) {
                    sender.sendMessage("§c失败：检查岛 id / 是否启用");
                } else {
                    sender.sendMessage("§a已对岛 §f" + args[1] + " §a模拟挖一次魔法块");
                }
            }
            case "pad" -> {
                int n = IslandPadder.padAll(plugin, plugin.islands());
                sender.sendMessage("§a已放置 §f" + n + " §a个单方块魔法块。例: /tp 120 101 120");
            }
            case "reset" -> {
                plugin.spawner().resetAllProgress();
                sender.sendMessage("§a已重置各岛挖块计数与魔法块高度");
            }
            case "trial" -> {
                sender.sendMessage("§e正在填石并放置试炼密室…");
                boolean ok = plugin.spawner().forcePlaceTrialChamber(true);
                sender.sendMessage(ok ? "§a试炼密室放置成功" : "§c放置失败，请查看控制台日志");
            }
            case "reload" -> {
                plugin.reloadAll();
                sender.sendMessage("§a已重载");
            }
            default -> sender.sendMessage("§e/skyspawn <status|on|off|tier|elevate|force|pad|reset|trial|reload>");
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
        if (!sender.hasPermission("skyspawn.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(Arrays.asList("status", "on", "off", "tier", "elevate", "force", "pad", "reset", "trial", "reload"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("tier")) {
            return filter(new ArrayList<>(plugin.loot().all().keySet()), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("elevate")) {
            return filter(Arrays.asList("on", "off"), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("force")) {
            return filter(
                    plugin.islands().all().stream().map(TeamIsland::id).collect(Collectors.toList()),
                    args[1]
            );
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
