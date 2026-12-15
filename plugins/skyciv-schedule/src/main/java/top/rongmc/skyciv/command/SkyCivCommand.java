package top.rongmc.skyciv.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.rongmc.skyciv.SkyCivPlugin;
import top.rongmc.skyciv.phase.PhaseDefinition;
import top.rongmc.skyciv.phase.PhaseManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class SkyCivCommand implements CommandExecutor, TabCompleter {
    private final SkyCivPlugin plugin;
    private final PhaseManager phaseManager;

    public SkyCivCommand(SkyCivPlugin plugin, PhaseManager phaseManager) {
        this.plugin = plugin;
        this.phaseManager = phaseManager;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if (!sender.hasPermission("skyciv.admin")) {
            sender.sendMessage("§c没有权限 (skyciv.admin)");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§e/skyciv <status|start|next|force|setday|reload>");
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "status" -> sender.sendMessage(phaseManager.statusText());
            case "start" -> {
                phaseManager.startEventNow();
                sender.sendMessage("§a活动已开始。将按 phases.yml 的 day/time 自动推进。");
                sender.sendMessage(phaseManager.statusText());
            }
            case "next" -> {
                if (!phaseManager.forceNext()) {
                    sender.sendMessage("§c没有下一阶段。");
                } else {
                    sender.sendMessage("§a已强制进入下一阶段。");
                }
            }
            case "force" -> {
                if (args.length < 2) {
                    sender.sendMessage("§e/skyciv force <phase-id>");
                    return true;
                }
                if (!phaseManager.forcePhase(args[1])) {
                    sender.sendMessage("§c未知阶段 id: " + args[1]);
                } else {
                    sender.sendMessage("§a已强制进入阶段: " + args[1]);
                }
            }
            case "setday", "day" -> {
                if (args.length < 2) {
                    sender.sendMessage("§e/skyciv setday <1-5|d1-d5|end> [reset]");
                    sender.sendMessage("§7例: §f/skyciv setday 2 §7切到 D2 刷块表；加 §freset §7会清各岛挖块计数");
                    return true;
                }
                boolean reset = args.length >= 3 && args[2].equalsIgnoreCase("reset");
                if (!phaseManager.setDay(args[1], reset)) {
                    sender.sendMessage("§c无法解析天数: " + args[1]
                            + " §7(可用 1-5 / d1-d5 / end / day1_basic …)");
                } else {
                    sender.sendMessage("§a已切换到流程日: §f" + args[1]
                            + (reset ? " §7(+ 重置挖块计数)" : ""));
                    sender.sendMessage(phaseManager.statusText());
                }
            }
            case "reload" -> {
                plugin.reloadAll();
                sender.sendMessage("§a已重载 config.yml 与 phases.yml");
            }
            default -> sender.sendMessage("§e/skyciv <status|start|next|force|setday|reload>");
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
        if (!sender.hasPermission("skyciv.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(Arrays.asList("status", "start", "next", "force", "setday", "reload"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("force")) {
            return filter(
                    phaseManager.phases().stream().map(PhaseDefinition::id).collect(Collectors.toList()),
                    args[1]
            );
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("setday") || args[0].equalsIgnoreCase("day"))) {
            return filter(Arrays.asList("1", "2", "3", "4", "5", "d1", "d2", "d3", "d4", "d5", "end"), args[1]);
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("setday") || args[0].equalsIgnoreCase("day"))) {
            return filter(List.of("reset"), args[2]);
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
