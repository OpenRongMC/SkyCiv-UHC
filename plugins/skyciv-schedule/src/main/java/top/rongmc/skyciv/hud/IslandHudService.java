package top.rongmc.skyciv.hud;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scheduler.BukkitTask;
import top.rongmc.skyciv.SkyCivPlugin;
import top.rongmc.skyciv.team.SkyTeam;
import top.rongmc.skyciv.team.TeamService;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Per-player sidebar HUD: team + island dig progress + phase.
 */
public final class IslandHudService {
    private final SkyCivPlugin plugin;
    private final TeamService teams;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private BukkitTask task;

    public IslandHudService(SkyCivPlugin plugin, TeamService teams) {
        this.plugin = plugin;
        this.teams = teams;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 5L, 5L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            clear(p);
        }
        boards.clear();
    }

    public void clear(Player player) {
        boards.remove(player.getUniqueId());
        player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            // Never touch livestream observers' scoreboard (SkyCivStream owns it)
            if (plugin.isStreamObserver(player)) {
                boards.remove(player.getUniqueId());
                continue;
            }
            Optional<SkyTeam> teamOpt = teams.teamOf(player);
            if (teamOpt.isEmpty()) {
                clear(player);
                continue;
            }
            update(player, teamOpt.get());
        }
    }

    private void update(Player player, SkyTeam team) {
        Scoreboard board = boards.computeIfAbsent(player.getUniqueId(), id -> {
            Scoreboard sb = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective obj = sb.registerNewObjective("skyciv_hud", Criteria.DUMMY, Component.text("空岛", NamedTextColor.GOLD, TextDecoration.BOLD));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            return sb;
        });

        Objective obj = board.getObjective("skyciv_hud");
        if (obj == null) {
            return;
        }

        // Wipe old scores
        for (String entry : board.getEntries()) {
            board.resetScores(entry);
        }

        IslandSnapshot snap = snapshot(team.id());
        String tier = snap.tier == null ? "—" : snap.tier;

        int line = 15;
        set(obj, "§8────────", line--);
        set(obj, team.chatColor() + "队伍 §f" + team.display(), line--);
        set(obj, "§7物资 §f" + tier, line--);
        set(obj, "§8────────§r", line--);
        set(obj, "§7挖掘 §f" + snap.digs + (snap.elevateAfter > 0 ? "§8/§f" + snap.elevateAfter : ""), line--);
        if (snap.elevated) {
            set(obj, "§7抬高后 §f" + snap.postElevate + (snap.portalAfter > 0 ? "§8/§f" + snap.portalAfter : ""), line--);
            set(obj, "§a已抬高 §7Y§f" + snap.magicY, line--);
        } else {
            set(obj, "§7魔法块 Y §f" + snap.magicY, line--);
            set(obj, snap.elevateEnabled ? "§e尚未抬高" : "§8抬高未开启", line--);
        }
        set(obj, snap.portal ? "§d要塞已生成" : "§8要塞未生成", line--);
        var loc = player.getLocation();
        set(obj, "§7坐标 §f" + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ(), line--);
        set(obj, "§8─ §7岛 " + team.islandX() + "," + team.islandY() + "," + team.islandZ(), line);

        if (player.getScoreboard() != board) {
            player.setScoreboard(board);
        }
    }

    private static void set(Objective obj, String text, int score) {
        // Unique entry per line (scoreboard forbids duplicate names)
        String entry = text;
        if (entry.length() > 38) {
            entry = entry.substring(0, 38);
        }
        entry = entry + "§" + Integer.toHexString(score % 16);
        obj.getScore(entry).setScore(score);
    }

    private IslandSnapshot snapshot(String teamId) {
        IslandSnapshot snap = new IslandSnapshot();
        var spawner = Bukkit.getPluginManager().getPlugin("SkyCivSpawner");
        if (spawner == null || !spawner.isEnabled()) {
            return snap;
        }
        try {
            Object islands = spawner.getClass().getMethod("islands").invoke(spawner);
            @SuppressWarnings("unchecked")
            Optional<Object> islandOpt = (Optional<Object>) islands.getClass()
                    .getMethod("get", String.class)
                    .invoke(islands, teamId);
            Object island = islandOpt.orElse(null);
            Object svc = spawner.getClass().getMethod("spawner").invoke(spawner);
            snap.tier = String.valueOf(svc.getClass().getMethod("currentTierId").invoke(svc));
            snap.elevateAfter = ((Number) svc.getClass().getMethod("elevateAfter").invoke(svc)).intValue();
            snap.elevateEnabled = Boolean.TRUE.equals(svc.getClass().getMethod("elevateEnabled").invoke(svc));
            try {
                snap.portalAfter = ((Number) svc.getClass().getMethod("portalAfterElevated").invoke(svc)).intValue();
            } catch (NoSuchMethodException e) {
                snap.portalAfter = 100;
            }
            if (island != null) {
                snap.digs = ((Number) island.getClass().getMethod("spawnCount").invoke(island)).intValue();
                snap.postElevate = ((Number) island.getClass().getMethod("postElevateCount").invoke(island)).intValue();
                snap.magicY = ((Number) island.getClass().getMethod("magicY").invoke(island)).intValue();
                snap.elevated = Boolean.TRUE.equals(island.getClass().getMethod("hasElevatedPhysically").invoke(island));
                snap.portal = Boolean.TRUE.equals(island.getClass().getMethod("portalRoomPlaced").invoke(island));
            }
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().fine("HUD island snapshot failed: " + e.getMessage());
        }
        return snap;
    }

    private static final class IslandSnapshot {
        String tier;
        int digs;
        int postElevate;
        int magicY = 64;
        int elevateAfter;
        int portalAfter = 100;
        boolean elevated;
        boolean elevateEnabled;
        boolean portal;
    }
}
