package top.rongmc.skyciv.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.rongmc.skyciv.SkyCivPlugin;
import top.rongmc.skyciv.team.SkyTeam;
import top.rongmc.skyciv.team.TeamSelectGUI;
import top.rongmc.skyciv.team.TeamService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class SkyTeamCommand implements CommandExecutor, TabCompleter {
    private final SkyCivPlugin plugin;
    private final TeamService teams;

    public SkyTeamCommand(SkyCivPlugin plugin, TeamService teams) {
        this.plugin = plugin;
        this.teams = teams;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if (args.length == 0) {
            sender.sendMessage("§e/skyteam <gui|join|leave|list|set> …");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list", "status" -> sender.sendMessage(teams.statusText());
            case "gui", "menu" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§c玩家专用");
                    return true;
                }
                if (plugin.isStreamObserver(player)) {
                    sender.sendMessage("§c直播旁观号不能选队");
                    return true;
                }
                if (teams.teamOf(player).isPresent() && !player.hasPermission("skyciv.admin")) {
                    sender.sendMessage("§c你已有队伍，不能再选");
                    return true;
                }
                if (!plugin.tutorial().hasCompleted(player) && !player.hasPermission("skyciv.admin")) {
                    plugin.tutorial().openGate(player);
                    sender.sendMessage("§e请先读完说明书");
                    return true;
                }
                TeamSelectGUI.open(player, plugin);
            }
            case "join" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§c玩家专用");
                    return true;
                }
                if (plugin.isStreamObserver(player)) {
                    sender.sendMessage("§c直播旁观号不能加入队伍");
                    return true;
                }
                if (!plugin.tutorial().hasCompleted(player) && !player.hasPermission("skyciv.admin")) {
                    plugin.tutorial().openGate(player);
                    sender.sendMessage("§e请先读完说明书再选队");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("§e/skyteam join <red|blue|green|yellow>");
                    return true;
                }
                SkyTeam team = TeamService.fromArgs(args[1]);
                if (team == null) {
                    sender.sendMessage("§c未知队伍");
                    return true;
                }
                teams.join(player, team, false);
            }
            case "leave" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§c玩家专用");
                    return true;
                }
                boolean admin = player.hasPermission("skyciv.admin");
                teams.leave(player, admin);
            }
            case "set" -> {
                if (!sender.hasPermission("skyciv.admin")) {
                    sender.sendMessage("§c需要 skyciv.admin");
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage("§e/skyteam set <player> <red|blue|green|yellow>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage("§c玩家不在线");
                    return true;
                }
                SkyTeam team = TeamService.fromArgs(args[2]);
                if (team == null) {
                    sender.sendMessage("§c未知队伍");
                    return true;
                }
                teams.join(target, team, true);
                sender.sendMessage("§a已将 §f" + target.getName() + " §a设为 " + team.chatColor() + team.display());
                TeamSelectGUI.refreshAllOpen(plugin);
            }
            case "kick" -> {
                if (!sender.hasPermission("skyciv.admin")) {
                    sender.sendMessage("§c需要 skyciv.admin");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("§e/skyteam kick <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage("§c玩家不在线");
                    return true;
                }
                teams.leave(target, true);
                if (!plugin.tutorial().hasCompleted(target)) {
                    plugin.tutorial().openGate(target);
                } else {
                    TeamSelectGUI.open(target, plugin);
                }
                sender.sendMessage("§a已将 §f" + target.getName() + " §a移出队伍并送回大厅");
                TeamSelectGUI.refreshAllOpen(plugin);
            }
            default -> sender.sendMessage("§e/skyteam <gui|join|leave|list|set|kick>");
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
            return filter(Arrays.asList("gui", "join", "leave", "list", "set", "kick"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("join")) {
            return filter(Arrays.stream(SkyTeam.values()).map(SkyTeam::id).collect(Collectors.toList()), args[1]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("kick"))) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            return filter(Arrays.stream(SkyTeam.values()).map(SkyTeam::id).collect(Collectors.toList()), args[2]);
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
