package top.rongmc.skyciv.barrier;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import top.rongmc.skyciv.SkyCivPlugin;
import top.rongmc.skyciv.team.SkyTeam;
import top.rongmc.skyciv.team.TeamService;

/**
 * Cross particle walls on x=0 and z=0. Soft barrier: pull back into team quadrant.
 * After trial chamber unlock: center ±64 is a shared PvP arena open to all teams.
 * Outer map edge is vanilla {@link org.bukkit.WorldBorder} only.
 */
public final class CrossBarrierService implements Listener {
    public static final int HALF = 256;
    public static final int SHARED_HALF = 64;
    private static final double WALL_PAD = 0.6;

    private final SkyCivPlugin plugin;
    private final TeamService teams;
    private boolean enabled = true;
    private boolean sharedPvpZone = false;
    private String worldName = "world";
    private BukkitTask particleTask;
    private BukkitTask enforceTask;

    public CrossBarrierService(SkyCivPlugin plugin, TeamService teams) {
        this.plugin = plugin;
        this.teams = teams;
    }

    public void setWorldName(String worldName) {
        this.worldName = worldName;
    }

    public boolean enabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        setEnabled(enabled, true);
    }

    public void setEnabled(boolean enabled, boolean announce) {
        this.enabled = enabled;
        if (!announce) {
            return;
        }
        if (enabled) {
            Bukkit.broadcastMessage("§6[SkyCiv] §f队际十字屏障已§a启用§f（不可越界）");
        } else {
            Bukkit.broadcastMessage("§6[SkyCiv] §f队际十字屏障已§c解除§f！");
        }
    }

    public boolean sharedPvpZone() {
        return sharedPvpZone;
    }

    public void setSharedPvpZone(boolean sharedPvpZone) {
        this.sharedPvpZone = sharedPvpZone;
        if (sharedPvpZone) {
            Bukkit.broadcastMessage("§6[SkyCiv] §a中央共享 PvP 区已开启 §7(±" + SHARED_HALF + ")");
        }
    }

    public static boolean inSharedZone(double x, double z) {
        return Math.abs(x) <= SHARED_HALF && Math.abs(z) <= SHARED_HALF;
    }

    public void startParticles() {
        stopParticles();
        particleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickParticles, 10L, 10L);
        enforceTask = Bukkit.getScheduler().runTaskTimer(plugin, this::enforceAll, 20L, 5L);
    }

    public void stopParticles() {
        if (particleTask != null) {
            particleTask.cancel();
            particleTask = null;
        }
        if (enforceTask != null) {
            enforceTask.cancel();
            enforceTask = null;
        }
    }

    private void tickParticles() {
        if (!enabled && !sharedPvpZone) {
            return;
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return;
        }
        Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(180, 220, 255), 1.2f);
        Particle.DustOptions arena = new Particle.DustOptions(Color.fromRGB(255, 120, 80), 1.0f);
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.getWorld().equals(world)) {
                continue;
            }
            Location eye = player.getLocation();
            int px = eye.getBlockX();
            int pz = eye.getBlockZ();
            int py = eye.getBlockY();
            if (enabled) {
                for (int d = -24; d <= 24; d += 2) {
                    int z1 = pz + d;
                    if (z1 >= -HALF && z1 <= HALF) {
                        world.spawnParticle(Particle.DUST, 0.0, py + (d % 3), z1 + 0.5, 2, 0, 1.5, 0, 0, dust);
                    }
                    int x1 = px + d;
                    if (x1 >= -HALF && x1 <= HALF) {
                        world.spawnParticle(Particle.DUST, x1 + 0.5, py + (d % 3), 0.0, 2, 0, 1.5, 0, 0, dust);
                    }
                }
            }
            if (sharedPvpZone) {
                for (int d = -16; d <= 16; d += 2) {
                    world.spawnParticle(Particle.DUST, SHARED_HALF + 0.0, py, pz + d + 0.5, 1, 0, 0.3, 0, 0, arena);
                    world.spawnParticle(Particle.DUST, -SHARED_HALF + 0.0, py, pz + d + 0.5, 1, 0, 0.3, 0, 0, arena);
                    world.spawnParticle(Particle.DUST, px + d + 0.5, py, SHARED_HALF + 0.0, 1, 0, 0.3, 0, 0, arena);
                    world.spawnParticle(Particle.DUST, px + d + 0.5, py, -SHARED_HALF + 0.0, 1, 0, 0.3, 0, 0, arena);
                }
            }
        }
    }

    private void enforceAll() {
        if (!enabled) {
            return;
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.getWorld().equals(world) || canBypass(player)) {
                continue;
            }
            SkyTeam team = teams.teamOf(player).orElse(null);
            if (team == null) {
                continue;
            }
            Location loc = player.getLocation();
            if (isAllowed(team, loc.getX(), loc.getZ())) {
                continue;
            }
            pullBack(player, team, loc, true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!enabled) {
            return;
        }
        Location to = event.getTo();
        Location from = event.getFrom();
        if (to == null || (from.getX() == to.getX() && from.getZ() == to.getZ())) {
            return;
        }
        Player player = event.getPlayer();
        if (canBypass(player)) {
            return;
        }
        SkyTeam team = teams.teamOf(player).orElse(null);
        if (team == null) {
            return;
        }
        if (isAllowed(team, to.getX(), to.getZ())) {
            return;
        }
        Location clamped;
        if (sharedPvpZone && inSharedZone(from.getX(), from.getZ())) {
            clamped = exitSharedTowardHome(team, to);
        } else {
            clamped = padOffWall(team, team.clamp(to));
        }
        clamped.setYaw(to.getYaw());
        clamped.setPitch(to.getPitch());
        event.setTo(clamped);
        player.setVelocity(new Vector(0, 0, 0));
        player.sendActionBar(net.kyori.adventure.text.Component.text("§c只能返回本队区域，不能进入其他队伍岛屿"));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (!enabled) {
            return;
        }
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        Player player = event.getPlayer();
        if (canBypass(player)) {
            return;
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null || to.getWorld() == null || !to.getWorld().equals(world)) {
            return;
        }
        SkyTeam team = teams.teamOf(player).orElse(null);
        if (team == null) {
            return;
        }
        if (isAllowed(team, to.getX(), to.getZ())) {
            return;
        }
        Location clamped = padOffWall(team, team.clamp(to));
        clamped.setYaw(to.getYaw());
        clamped.setPitch(to.getPitch());
        event.setTo(clamped);
        player.sendActionBar(net.kyori.adventure.text.Component.text("§c只能返回本队区域，不能进入其他队伍岛屿"));
    }

    /** Force PvP inside the shared ±64 arena even when world PvP is off. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onPvp(EntityDamageByEntityEvent event) {
        if (!sharedPvpZone) {
            return;
        }
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = damagerPlayer(event.getDamager());
        if (attacker == null) {
            return;
        }
        if (!inSharedZone(victim.getLocation().getX(), victim.getLocation().getZ())) {
            return;
        }
        if (!inSharedZone(attacker.getLocation().getX(), attacker.getLocation().getZ())) {
            return;
        }
        event.setCancelled(false);
    }

    private static Player damagerPlayer(Entity damager) {
        if (damager instanceof Player p) {
            return p;
        }
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            return p;
        }
        return null;
    }

    private boolean isAllowed(SkyTeam team, double x, double z) {
        if (sharedPvpZone && inSharedZone(x, z)) {
            return true;
        }
        if (!team.contains(x, z)) {
            return false;
        }
        return !nearWall(x, z);
    }

    private void pullBack(Player player, SkyTeam team, Location from, boolean message) {
        Location clamped = padOffWall(team, team.clamp(from));
        if (sharedPvpZone && inSharedZone(from.getX(), from.getZ())) {
            clamped = exitSharedTowardHome(team, from);
        }
        clamped.setYaw(from.getYaw());
        clamped.setPitch(from.getPitch());
        player.setVelocity(new Vector(0, 0, 0));
        player.teleport(clamped);
        if (message) {
            player.sendActionBar(net.kyori.adventure.text.Component.text("§c只能返回本队区域，不能进入其他队伍岛屿"));
        }
    }

    private static Location exitSharedTowardHome(SkyTeam team, Location to) {
        double edge = SHARED_HALF + WALL_PAD;
        Location out = to.clone();
        switch (team) {
            case RED -> {
                out.setX(edge);
                out.setZ(edge);
            }
            case BLUE -> {
                out.setX(-edge);
                out.setZ(edge);
            }
            case GREEN -> {
                out.setX(-edge);
                out.setZ(-edge);
            }
            case YELLOW -> {
                out.setX(edge);
                out.setZ(-edge);
            }
        }
        return padOffWall(team, team.clamp(out));
    }

    private static boolean nearWall(double x, double z) {
        return Math.abs(x) < WALL_PAD || Math.abs(z) < WALL_PAD;
    }

    private static Location padOffWall(SkyTeam team, Location loc) {
        Location out = loc.clone();
        double x = out.getX();
        double z = out.getZ();
        switch (team) {
            case RED -> {
                if (x < WALL_PAD) {
                    x = WALL_PAD;
                }
                if (z < WALL_PAD) {
                    z = WALL_PAD;
                }
            }
            case BLUE -> {
                if (x > -WALL_PAD) {
                    x = -WALL_PAD;
                }
                if (z < WALL_PAD) {
                    z = WALL_PAD;
                }
            }
            case GREEN -> {
                if (x > -WALL_PAD) {
                    x = -WALL_PAD;
                }
                if (z > -WALL_PAD) {
                    z = -WALL_PAD;
                }
            }
            case YELLOW -> {
                if (x < WALL_PAD) {
                    x = WALL_PAD;
                }
                if (z > -WALL_PAD) {
                    z = -WALL_PAD;
                }
            }
        }
        out.setX(x);
        out.setZ(z);
        return out;
    }

    private static boolean canBypass(Player player) {
        if (player.hasPermission("skyciv.bypass.barrier")) {
            return true;
        }
        return player.getGameMode() == GameMode.SPECTATOR;
    }
}
