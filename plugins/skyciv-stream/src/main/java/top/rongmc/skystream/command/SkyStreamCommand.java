package top.rongmc.skystream.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.rongmc.skystream.SkyCivStreamPlugin;
import top.rongmc.skystream.overlay.StreamOverlayService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class SkyStreamCommand implements CommandExecutor, TabCompleter {
    private final SkyCivStreamPlugin plugin;
    private final StreamOverlayService overlay;

    public SkyStreamCommand(SkyCivStreamPlugin plugin, StreamOverlayService overlay) {
        this.plugin = plugin;
        this.overlay = overlay;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if (!sender.hasPermission("skyciv.stream")) {
            sender.sendMessage("§c需要 skyciv.stream");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§e/skystream <on|off|cycle|follow|status|reload>");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "on" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§c玩家专用（或把名字写进 config auto-observers）");
                    return true;
                }
                overlay.enable(player);
                sender.sendMessage("§a已开启直播旁观（看板 + 玩家轮播）");
            }
            case "off" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§c玩家专用");
                    return true;
                }
                overlay.disable(player);
                sender.sendMessage("§e已关闭直播旁观");
            }
            case "cycle" -> {
                if (args.length < 2) {
                    sender.sendMessage("§e/skystream cycle <on|off> §7当前: "
                            + (overlay.cycleEnabled() ? "§a开" : "§c关"));
                    return true;
                }
                boolean on = args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("true");
                boolean off = args[1].equalsIgnoreCase("off") || args[1].equalsIgnoreCase("false");
                if (!on && !off) {
                    sender.sendMessage("§e/skystream cycle <on|off>");
                    return true;
                }
                overlay.setCycleEnabled(on);
                sender.sendMessage(on ? "§a已开启玩家轮播旁观" : "§e已关闭玩家轮播（视角仍锁定当前玩家）");
            }
            case "follow" -> {
                if (args.length < 2) {
                    sender.sendMessage("§e/skystream follow <玩家> §7当前锁定: §f" + overlay.lockedTargetName());
                    return true;
                }
                if (!overlay.followPlayer(args[1])) {
                    sender.sendMessage("§c找不到可锁定的玩家: §f" + args[1]);
                    return true;
                }
                sender.sendMessage("§a已锁定旁观 §f" + args[1]);
            }
            case "status" -> sender.sendMessage(overlay.statusText());
            case "reload" -> {
                plugin.reloadAll();
                sender.sendMessage("§aSkyCivStream 已重载");
            }
            default -> sender.sendMessage("§e/skystream <on|off|cycle|follow|status|reload>");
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
            for (String o : Arrays.asList("on", "off", "cycle", "follow", "status", "reload")) {
                if (o.startsWith(p)) {
                    out.add(o);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("cycle")) {
            String p = args[1].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (String o : Arrays.asList("on", "off")) {
                if (o.startsWith(p)) {
                    out.add(o);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("follow")) {
            String p = args[1].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (Player pl : org.bukkit.Bukkit.getOnlinePlayers()) {
                if (pl.getName().toLowerCase(Locale.ROOT).startsWith(p)) {
                    out.add(pl.getName());
                }
            }
            return out;
        }
        return List.of();
    }
}
