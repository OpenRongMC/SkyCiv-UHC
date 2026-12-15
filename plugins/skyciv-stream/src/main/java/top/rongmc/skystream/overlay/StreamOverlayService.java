package top.rongmc.skystream.overlay;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.scheduler.BukkitTask;
import top.rongmc.skystream.net.StreamLockChannel;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import top.rongmc.skystream.SkyCivStreamPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Livestream observer: stable sidebar (no flicker) + optional auto-spectate cycle.
 * Does NOT join red/blue/green/yellow — no conflict with team select.
 */
public final class StreamOverlayService implements Listener {
    private static final String[] TEAM_IDS = {"red", "blue", "green", "yellow"};
    private static final String[] TEAM_LABELS = {"§c红", "§9蓝", "§a绿", "§e黄"};
    /** Fixed unique entries — never resetScores wipe; update via team prefix. */
    private static final String[] LINE_KEYS = {
            "§0§r", "§1§r", "§2§r", "§3§r", "§4§r", "§5§r", "§6§r",
            "§7§r", "§8§r", "§9§r", "§a§r", "§b§r", "§c§r", "§d§r", "§e§r"
    };

    private final SkyCivStreamPlugin plugin;
    private final Set<UUID> observers = new HashSet<>();
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private final Map<UUID, String> lastFingerprint = new HashMap<>();
    private BukkitTask boardTask;
    private BukkitTask cycleTask;
    private BukkitTask followTask;
    private Set<String> autoNames = new HashSet<>();
    private int cycleIndex;
    private boolean cycleEnabled = true;
    private int cycleSeconds = 12;
    private String sidebarQq = "1084295885";
    private String sidebarAddress = "frp-web.com:24592";
    /** Locked spectate target for all observers (shoulder-cam friendly). */
    private UUID lockedTargetId;

    public StreamOverlayService(SkyCivStreamPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        autoNames = new HashSet<>();
        List<String> list = plugin.getConfig().getStringList("auto-observers");
        for (String n : list) {
            if (n != null && !n.isBlank()) {
                autoNames.add(n.toLowerCase(Locale.ROOT));
            }
        }
        cycleEnabled = plugin.getConfig().getBoolean("auto-cycle-players", true);
        cycleSeconds = Math.max(5, plugin.getConfig().getInt("cycle-seconds", 12));
        sidebarQq = plugin.getConfig().getString("sidebar-qq", "1084295885");
        sidebarAddress = plugin.getConfig().getString("sidebar-address", "frp-web.com:24592");
        if (sidebarQq == null) {
            sidebarQq = "";
        }
        if (sidebarAddress == null) {
            sidebarAddress = "";
        }
    }

    public void start() {
        stop();
        long period = Math.max(20L, plugin.getConfig().getLong("update-ticks", 40L));
        boardTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickBoard, 40L, period);
        long cycleTicks = cycleSeconds * 20L;
        cycleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickCycle, 40L, cycleTicks);
        // Only re-bind when detached — spamming setSpectatorTarget desyncs the native camera
        followTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickFollowLock, 40L, 5L);
    }

    public void stop() {
        if (boardTask != null) {
            boardTask.cancel();
            boardTask = null;
        }
        if (cycleTask != null) {
            cycleTask.cancel();
            cycleTask = null;
        }
        if (followTask != null) {
            followTask.cancel();
            followTask = null;
        }
        lockedTargetId = null;
        for (UUID id : new HashSet<>(observers)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                disable(p);
            }
        }
        observers.clear();
        boards.clear();
        lastFingerprint.clear();
    }

    public boolean isObserver(Player player) {
        if (player == null) {
            return false;
        }
        if (observers.contains(player.getUniqueId())) {
            return true;
        }
        if (player.hasPermission("skyciv.stream.bypass")) {
            return true;
        }
        return autoNames.contains(player.getName().toLowerCase(Locale.ROOT));
    }

    public void enable(Player player) {
        boolean first = observers.add(player.getUniqueId());
        leaveAllScoreboardTeams(player);
        player.setGameMode(GameMode.SPECTATOR);
        if (first) {
            player.sendMessage("§6[SkyCivStream] §f直播旁观：原生旁观绑定视角（Shift 退出会被拦）。");
            player.sendMessage("§7轮播 §e/skystream cycle on|off §7｜指定 §e/skystream follow <玩家>");
            player.sendMessage("§7建议装客户端模组 §eSkyCivStreamLock §7防止视角被解开。");
            if (lockedTargetId == null) {
                List<Player> targets = cycleTargets();
                if (!targets.isEmpty()) {
                    lockOnto(targets.get(0), false);
                } else {
                    perch(player);
                }
            }
        }
        // Delay bind: entity tracking / gamemode transition need a few ticks
        scheduleBind(player, 2L);
        scheduleBind(player, 5L);
        scheduleBind(player, 10L);
        lastFingerprint.remove(player.getUniqueId());
        updateBoard(player, true);
    }

    public void disable(Player player) {
        observers.remove(player.getUniqueId());
        boards.remove(player.getUniqueId());
        lastFingerprint.remove(player.getUniqueId());
        player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        StreamLockChannel.send(plugin, player, null);
        try {
            player.setSpectatorTarget(null);
        } catch (Throwable ignored) {
        }
        if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(GameMode.ADVENTURE);
        }
    }

    private void perch(Player player) {
        World world = Bukkit.getWorld(plugin.getConfig().getString("world", "world"));
        if (world != null) {
            int y = plugin.getConfig().getInt("perch-y", 120);
            player.teleport(new Location(world, 0.5, y, 0.5));
        }
    }

    private void scheduleBind(Player player, long delayTicks) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && observers.contains(player.getUniqueId())) {
                applyLock(player, true);
            }
        }, delayTicks);
    }

    /** Admin / streamer: lock all observers onto a specific player. */
    public boolean followPlayer(String name) {
        Player target = Bukkit.getPlayerExact(name);
        if (target == null || isObserver(target)) {
            return false;
        }
        lockOnto(target, true);
        return true;
    }

    public String lockedTargetName() {
        if (lockedTargetId == null) {
            return "无";
        }
        Player p = Bukkit.getPlayer(lockedTargetId);
        return p == null ? lockedTargetId.toString() : p.getName();
    }

    private void lockOnto(Player target, boolean announce) {
        if (target == null) {
            return;
        }
        lockedTargetId = target.getUniqueId();
        for (UUID id : observers) {
            Player obs = Bukkit.getPlayer(id);
            if (obs != null && obs.isOnline()) {
                // Force rebind when switching targets
                applyLock(obs, true);
                if (announce) {
                    obs.sendActionBar(Component.text(
                            "旁观绑定 " + teamTag(target) + target.getName(),
                            NamedTextColor.AQUA));
                }
            }
        }
    }

    /**
     * Native spectator bind: {@link Player#setSpectatorTarget(Entity)} only.
     * Do NOT teleport manually — that detaches the camera (Paper desync).
     */
    private void applyLock(Player obs, boolean force) {
        if (obs == null || !obs.isOnline()) {
            return;
        }
        if (obs.getGameMode() != GameMode.SPECTATOR) {
            obs.setGameMode(GameMode.SPECTATOR);
            // Gamemode change: bind next tick so client finishes transition
            Bukkit.getScheduler().runTask(plugin, () -> applyLock(obs, true));
            return;
        }
        Player target = lockedTargetId == null ? null : Bukkit.getPlayer(lockedTargetId);
        if (target == null || !target.isOnline() || isObserver(target)) {
            StreamLockChannel.send(plugin, obs, null);
            return;
        }
        Entity current = null;
        try {
            current = obs.getSpectatorTarget();
        } catch (Throwable ignored) {
        }
        boolean already = current != null && current.getUniqueId().equals(target.getUniqueId());
        if (already && !force) {
            // Still tell client mod the target (idempotent)
            StreamLockChannel.send(plugin, obs, target.getUniqueId());
            return;
        }
        try {
            // Native bind: Paper teleports via SPECTATE cause + sends Camera packet
            obs.setSpectatorTarget(target);
        } catch (Throwable t) {
            plugin.getLogger().warning("setSpectatorTarget failed for " + obs.getName() + ": " + t.getMessage());
        }
        StreamLockChannel.send(plugin, obs, target.getUniqueId());
    }

    /** Re-bind only if client left the camera (Shift / desync). */
    private void tickFollowLock() {
        if (observers.isEmpty()) {
            return;
        }
        Player target = lockedTargetId == null ? null : Bukkit.getPlayer(lockedTargetId);
        if (target == null || !target.isOnline() || isObserver(target) || target.getGameMode() == GameMode.SPECTATOR) {
            if (cycleEnabled) {
                List<Player> targets = cycleTargets();
                if (!targets.isEmpty()) {
                    lockOnto(targets.get(cycleIndex % targets.size()), false);
                } else {
                    lockedTargetId = null;
                }
            } else {
                lockedTargetId = null;
            }
            return;
        }
        for (UUID id : observers) {
            Player obs = Bukkit.getPlayer(id);
            if (obs != null && obs.isOnline()) {
                applyLock(obs, false);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        if (!observers.contains(player.getUniqueId()) || lockedTargetId == null) {
            return;
        }
        // Block Shift-leave camera; re-assert native bind next tick
        if (event.isSneaking()) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin, () -> applyLock(player, true));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (!observers.contains(player.getUniqueId()) || lockedTargetId == null) {
            return;
        }
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        // Allow the teleport that setSpectatorTarget itself performs
        if (cause == PlayerTeleportEvent.TeleportCause.SPECTATE) {
            return;
        }
        // Any other teleport detaches native camera — cancel & rebind
        event.setCancelled(true);
        Bukkit.getScheduler().runTask(plugin, () -> applyLock(player, true));
    }

    private void tickCycle() {
        if (!cycleEnabled) {
            return;
        }
        List<Player> targets = cycleTargets();
        if (targets.isEmpty()) {
            return;
        }
        // Advance to next player and lock
        if (lockedTargetId != null) {
            for (int i = 0; i < targets.size(); i++) {
                if (targets.get(i).getUniqueId().equals(lockedTargetId)) {
                    cycleIndex = (i + 1) % targets.size();
                    lockOnto(targets.get(cycleIndex), true);
                    return;
                }
            }
        }
        cycleIndex = cycleIndex % targets.size();
        lockOnto(targets.get(cycleIndex), true);
        cycleIndex = (cycleIndex + 1) % targets.size();
    }

    public void setCycleEnabled(boolean on) {
        this.cycleEnabled = on;
        plugin.getConfig().set("auto-cycle-players", on);
        plugin.saveConfig();
    }

    public boolean cycleEnabled() {
        return cycleEnabled;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (autoNames.contains(player.getName().toLowerCase(Locale.ROOT))
                    || player.hasPermission("skyciv.stream.bypass")) {
                enable(player);
            }
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        observers.remove(id);
        boards.remove(id);
        lastFingerprint.remove(id);
        if (id.equals(lockedTargetId)) {
            lockedTargetId = null;
        }
    }

    private void tickBoard() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!isObserver(player)) {
                continue;
            }
            if (!observers.contains(player.getUniqueId())) {
                enable(player);
            } else {
                updateBoard(player, false);
            }
        }
    }

    private List<Player> cycleTargets() {
        List<Player> out = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (isObserver(p)) {
                continue;
            }
            if (p.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            out.add(p);
        }
        return out;
    }

    private String teamTag(Player player) {
        Team t = Bukkit.getScoreboardManager().getMainScoreboard().getPlayerTeam(player);
        if (t == null) {
            return "§7";
        }
        return switch (t.getName().toLowerCase(Locale.ROOT)) {
            case "red" -> "§c";
            case "blue" -> "§9";
            case "green" -> "§a";
            case "yellow" -> "§e";
            default -> "§7";
        };
    }

    private void updateBoard(Player player, boolean force) {
        List<String> lines = buildLines();
        String fp = String.join("\n", lines);
        if (!force && fp.equals(lastFingerprint.get(player.getUniqueId()))) {
            return;
        }
        lastFingerprint.put(player.getUniqueId(), fp);

        Scoreboard board = boards.computeIfAbsent(player.getUniqueId(), id -> newBoard());
        Objective obj = board.getObjective("skyciv_stream");
        if (obj == null) {
            boards.remove(player.getUniqueId());
            board = newBoard();
            boards.put(player.getUniqueId(), board);
            obj = board.getObjective("skyciv_stream");
        }

        int max = Math.min(lines.size(), LINE_KEYS.length);
        for (int i = 0; i < max; i++) {
            String key = LINE_KEYS[i];
            String teamName = "s" + i;
            Team team = board.getTeam(teamName);
            if (team == null) {
                team = board.registerNewTeam(teamName);
                team.addEntry(key);
                obj.getScore(key).setScore(15 - i);
            }
            String text = lines.get(i);
            if (text.length() > 64) {
                text = text.substring(0, 64);
            }
            // Split across prefix/suffix if needed (legacy 16-char, Paper allows longer)
            if (!text.equals(team.getPrefix())) {
                team.setPrefix(text);
            }
            if (!team.getSuffix().isEmpty()) {
                team.setSuffix("");
            }
        }
        // Hide unused lines
        for (int i = max; i < LINE_KEYS.length; i++) {
            Team team = board.getTeam("s" + i);
            if (team != null && !team.getPrefix().isEmpty()) {
                team.setPrefix("");
            }
        }

        if (player.getScoreboard() != board) {
            player.setScoreboard(board);
        }
        // Always ensure sidebar is ours (in case another plugin swapped boards)
        if (obj.getDisplaySlot() != DisplaySlot.SIDEBAR) {
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        }
    }

    private Scoreboard newBoard() {
        Scoreboard sb = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = sb.registerNewObjective(
                "skyciv_stream",
                Criteria.DUMMY,
                Component.text("直播看板", NamedTextColor.GOLD, TextDecoration.BOLD)
        );
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        return sb;
    }

    private List<String> buildLines() {
        List<String> lines = new ArrayList<>();
        lines.add("§8────────");
        lines.add("§7阶段 §f" + phaseName());
        lines.add("§7档位 §f" + lootTier());
        lines.add("§8────────§r");
        for (int i = 0; i < TEAM_IDS.length; i++) {
            TeamSnap snap = snapshot(TEAM_IDS[i]);
            String beacon = snap.beaconDestroyed ? "§c灭" : (snap.beaconSpawned ? "§a标" : "§8—");
            lines.add(TEAM_LABELS[i] + " §f" + snap.online + "人 " + beacon + " §7挖§f" + snap.digs);
        }
        lines.add("§8─ §7在线 §f" + Bukkit.getOnlinePlayers().size()
                + (cycleEnabled ? " §8轮播开" : " §8轮播关"));
        if (!sidebarQq.isBlank()) {
            lines.add("§7群 §e" + sidebarQq);
        }
        if (!sidebarAddress.isBlank()) {
            lines.add("§7IP §a" + sidebarAddress);
        }
        return lines;
    }

    private void leaveAllScoreboardTeams(Player player) {
        org.bukkit.scoreboard.Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team t : main.getTeams()) {
            String n = t.getName().toLowerCase(Locale.ROOT);
            if (n.equals("red") || n.equals("blue") || n.equals("green") || n.equals("yellow")) {
                t.removePlayer(player);
            }
        }
    }

    private String phaseName() {
        var schedule = Bukkit.getPluginManager().getPlugin("SkyCivSchedule");
        if (schedule == null || !schedule.isEnabled()) {
            return "—";
        }
        try {
            Object pm = schedule.getClass().getMethod("getPhaseManager").invoke(schedule);
            @SuppressWarnings("unchecked")
            Optional<Object> cur = (Optional<Object>) pm.getClass().getMethod("currentPhase").invoke(pm);
            if (cur.isEmpty()) {
                return "未开始";
            }
            return String.valueOf(cur.get().getClass().getMethod("name").invoke(cur.get()));
        } catch (ReflectiveOperationException e) {
            return "?";
        }
    }

    private String lootTier() {
        var spawner = Bukkit.getPluginManager().getPlugin("SkyCivSpawner");
        if (spawner == null || !spawner.isEnabled()) {
            return "—";
        }
        try {
            Object svc = spawner.getClass().getMethod("spawner").invoke(spawner);
            return String.valueOf(svc.getClass().getMethod("currentTierId").invoke(svc));
        } catch (ReflectiveOperationException e) {
            return "?";
        }
    }

    private TeamSnap snapshot(String teamId) {
        TeamSnap s = new TeamSnap();
        org.bukkit.scoreboard.Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        Team t = main.getTeam(teamId);
        if (t != null) {
            for (String entry : t.getEntries()) {
                Player online = Bukkit.getPlayerExact(entry);
                if (online == null) {
                    try {
                        online = Bukkit.getPlayer(java.util.UUID.fromString(entry));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (online != null && online.isOnline()) {
                    s.online++;
                }
            }
        }
        var spawner = Bukkit.getPluginManager().getPlugin("SkyCivSpawner");
        if (spawner != null && spawner.isEnabled()) {
            try {
                Object islands = spawner.getClass().getMethod("islands").invoke(spawner);
                @SuppressWarnings("unchecked")
                Optional<Object> islandOpt = (Optional<Object>) islands.getClass()
                        .getMethod("get", String.class).invoke(islands, teamId);
                Object island = islandOpt.orElse(null);
                if (island != null) {
                    s.digs = ((Number) island.getClass().getMethod("spawnCount").invoke(island)).intValue();
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        var beacon = Bukkit.getPluginManager().getPlugin("SkyCivBeacon");
        if (beacon != null && beacon.isEnabled()) {
            try {
                Object mgr = beacon.getClass().getMethod("beacons").invoke(beacon);
                @SuppressWarnings("unchecked")
                Optional<Object> opt = (Optional<Object>) mgr.getClass()
                        .getMethod("get", String.class).invoke(mgr, teamId);
                Object b = opt.orElse(null);
                if (b != null) {
                    s.beaconSpawned = Boolean.TRUE.equals(b.getClass().getMethod("spawned").invoke(b));
                    s.beaconDestroyed = Boolean.TRUE.equals(b.getClass().getMethod("destroyed").invoke(b));
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return s;
    }

    public String statusText() {
        StringBuilder sb = new StringBuilder("§6=== SkyCivStream ===\n");
        sb.append("§7自动号: §f").append(autoNames).append('\n');
        sb.append("§7轮播玩家: §f").append(cycleEnabled ? "开 (" + cycleSeconds + "s)" : "关").append('\n');
        sb.append("§7当前锁定: §f").append(lockedTargetName()).append('\n');
        sb.append("§7当前旁观: §f").append(observers.size()).append('\n');
        for (UUID id : observers) {
            Player p = Bukkit.getPlayer(id);
            sb.append("  §8- §f").append(p == null ? id : p.getName()).append('\n');
        }
        return sb.toString().trim();
    }

    private static final class TeamSnap {
        int online;
        int digs;
        boolean beaconSpawned;
        boolean beaconDestroyed;
    }
}
