package top.rongmc.skyciv.team;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import top.rongmc.skyciv.SkyCivPlugin;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Central roster: main scoreboard teams red/blue/green/yellow (shared with SkyCivBeacon).
 * First join locks permanently unless admin force-set.
 */
public final class TeamService {
    private final SkyCivPlugin plugin;
    private String worldName = "world";
    /** Soft holding Y for unteamed (glass pad placed under feet). */
    private int holdY = 64;
    private Consumer<Player> onJoined;
    private Consumer<Player> onLeftTeam;

    public TeamService(SkyCivPlugin plugin) {
        this.plugin = plugin;
    }

    public void setWorldName(String worldName) {
        this.worldName = worldName == null ? "world" : worldName;
    }

    public void setJoinHooks(Consumer<Player> onJoined, Consumer<Player> onLeftTeam) {
        this.onJoined = onJoined;
        this.onLeftTeam = onLeftTeam;
    }

    public void loadHoldFromConfig() {
        holdY = plugin.getConfig().getInt("holding-y", 64);
    }

    /** Temporary float point near origin for unteamed players. */
    public Location holdingLocation(World world) {
        return new Location(world, 0.5, holdY, 0.5);
    }

    public void ensureTeams() {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (SkyTeam sky : SkyTeam.values()) {
            Team team = board.getTeam(sky.id());
            if (team == null) {
                team = board.registerNewTeam(sky.id());
            }
            team.setDisplayName(sky.display());
            team.setColor(sky.chatColor());
            team.setPrefix(sky.chatColor() + "[" + sky.display() + "] ");
            team.setAllowFriendlyFire(false);
            team.setCanSeeFriendlyInvisibles(true);
            team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.FOR_OWN_TEAM);
        }
    }

    public Optional<SkyTeam> teamOf(Player player) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = board.getPlayerTeam(player);
        if (team == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(SkyTeam.byId(team.getName()));
    }

    public boolean join(Player player, SkyTeam sky) {
        return join(player, sky, false);
    }

    public boolean join(Player player, SkyTeam sky, boolean force) {
        if (sky == null) {
            return false;
        }
        Optional<SkyTeam> current = teamOf(player);
        if (current.isPresent() && !force) {
            player.sendMessage("§c你已加入 " + current.get().chatColor() + current.get().display()
                    + " §c，不能自行更换。请联系管理员使用 §e/skyteam set");
            return false;
        }
        ensureTeams();
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team t : board.getTeams()) {
            t.removePlayer(player);
        }
        Team assigned = board.getTeam(sky.id());
        if (assigned != null) {
            assigned.addPlayer(player);
        }
        notifyBeaconAssign(player, sky.id());
        if (onJoined != null) {
            onJoined.accept(player);
        }
        applyIslandSpawn(player, sky);
        player.setGameMode(org.bukkit.GameMode.SURVIVAL);
        World world = Bukkit.getWorld(worldName);
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().getFirst();
        }
        if (world != null) {
            Location spawn = SafeIslandSpawn.find(plugin, world, sky);
            if (spawn != null) {
                player.teleport(spawn);
            } else {
                player.teleport(sky.islandSpawn(world));
            }
        }
        player.sendMessage("§a已加入 " + sky.chatColor() + sky.display()
                + " §a— 出生点已设在本队空岛附近（跟随魔法块高度）");
        return true;
    }

    public void applyIslandSpawn(Player player, SkyTeam sky) {
        World world = Bukkit.getWorld(worldName);
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().getFirst();
        }
        if (world == null) {
            return;
        }
        Location spawn = SafeIslandSpawn.find(plugin, world, sky);
        if (spawn == null) {
            spawn = sky.islandSpawn(world);
        }
        SafeIslandSpawn.applyVanillaRespawnPoint(player, spawn);
    }

    /** Refresh safe vanilla respawn for every online member of a team (e.g. after elevate). */
    public void refreshTeamRespawns(SkyTeam sky) {
        if (sky == null) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (teamOf(player).orElse(null) == sky) {
                if (SafeIslandSpawn.teamBeaconDestroyed(sky.id())) {
                    continue;
                }
                applyIslandSpawn(player, sky);
            }
        }
    }

    public boolean leave(Player player, boolean admin) {
        if (!admin) {
            player.sendMessage("§c加入后不能自行退队，请联系管理员");
            return false;
        }
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team t : board.getTeams()) {
            t.removePlayer(player);
        }
        player.sendMessage("§e已离开队伍（管理员操作）");
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            player.teleport(holdingLocation(world));
            try {
                player.setRespawnLocation(holdingLocation(world), true);
            } catch (NoSuchMethodError e) {
                player.setBedSpawnLocation(holdingLocation(world), true);
            }
        }
        if (onLeftTeam != null) {
            onLeftTeam.accept(player);
        }
        return true;
    }

    private void notifyBeaconAssign(Player player, String teamId) {
        var beacon = Bukkit.getPluginManager().getPlugin("SkyCivBeacon");
        if (beacon == null || !beacon.isEnabled()) {
            return;
        }
        try {
            Object mgr = beacon.getClass().getMethod("beacons").invoke(beacon);
            mgr.getClass().getMethod("assignTeam", Player.class, String.class).invoke(mgr, player, teamId);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    public String statusText() {
        ensureTeams();
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        StringBuilder sb = new StringBuilder("§6=== 队伍 ===\n");
        for (SkyTeam sky : SkyTeam.values()) {
            Team t = board.getTeam(sky.id());
            int n = t == null ? 0 : t.getEntries().size();
            sb.append(sky.chatColor()).append("· ").append(sky.display())
                    .append(" §7(").append(sky.id()).append(") §f")
                    .append(n).append(" 人 §8@ §f")
                    .append(sky.islandX()).append(',').append(sky.islandY()).append(',').append(sky.islandZ())
                    .append('\n');
            if (t != null) {
                for (String e : t.getEntries()) {
                    String name = e;
                    try {
                        var offline = Bukkit.getOfflinePlayer(java.util.UUID.fromString(e));
                        if (offline.getName() != null) {
                            name = offline.getName();
                        }
                    } catch (IllegalArgumentException ignored) {
                    }
                    sb.append("  §8- §f").append(name).append('\n');
                }
            }
        }
        return sb.toString().trim();
    }

    public static SkyTeam fromArgs(String raw) {
        return SkyTeam.byId(raw == null ? "" : raw.toLowerCase(Locale.ROOT));
    }

    public boolean isSpectatorLocked(Player player) {
        return player.getGameMode() == GameMode.SPECTATOR;
    }
}
