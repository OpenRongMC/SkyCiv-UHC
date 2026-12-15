package top.rongmc.skyciv.team;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import top.rongmc.skyciv.SkyCivPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Safe respawn near the team OneBlock within a random radius of 3.
 * Guarantees solid ground + non-suffocating feet/head space.
 */
public final class SafeIslandSpawn {
    private static final int RADIUS = 3;

    private SafeIslandSpawn() {}

    public static Location find(SkyCivPlugin plugin, World world, SkyTeam team) {
        if (world == null || team == null) {
            return null;
        }
        int cx = team.islandX();
        int cz = team.islandZ();
        int magicY = magicY(plugin, team.id()).orElse(team.islandY());

        List<Location> candidates = new ArrayList<>();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                collectColumn(world, x, z, magicY, candidates);
            }
        }
        if (!candidates.isEmpty()) {
            return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
        }

        // Guarantee: clear 2-high air + place solid pad at a random offset within r=3
        int dx = ThreadLocalRandom.current().nextInt(-RADIUS, RADIUS + 1);
        int dz = ThreadLocalRandom.current().nextInt(-RADIUS, RADIUS + 1);
        int x = cx + dx;
        int z = cz + dz;
        int padY = Math.min(world.getMaxHeight() - 3, Math.max(magicY + 2, team.islandY() + 2));
        world.getBlockAt(x, padY - 1, z).setType(Material.GLASS, false);
        world.getBlockAt(x, padY, z).setType(Material.AIR, false);
        world.getBlockAt(x, padY + 1, z).setType(Material.AIR, false);
        return new Location(world, x + 0.5, padY, z + 0.5);
    }

    private static void collectColumn(World world, int x, int z, int magicY, List<Location> out) {
        int lo = Math.max(world.getMinHeight() + 1, magicY - 16);
        int hi = Math.min(world.getMaxHeight() - 2, magicY + 24);
        for (int y = lo; y <= hi; y++) {
            if (isSafe(world, x, y, z)) {
                out.add(new Location(world, x + 0.5, y, z + 0.5));
            }
        }
    }

    public static Location spectatorPerch(World world, SkyTeam team) {
        if (world == null || team == null) {
            return null;
        }
        int magic = magicY(null, team.id()).orElse(team.islandY());
        int y = Math.min(world.getMaxHeight() - 4, Math.max(team.islandY() + 40, magic + 40));
        return new Location(world, team.islandX() + 0.5, y, team.islandZ() + 0.5);
    }

    public static boolean isSafeFeet(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return false;
        }
        return isSafe(loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    /**
     * Solid block under feet; feet + head must not suffocate (air / passable, not solid).
     */
    public static boolean isSafe(World world, int x, int y, int z) {
        if (y <= world.getMinHeight() || y >= world.getMaxHeight() - 1) {
            return false;
        }
        Block feet = world.getBlockAt(x, y, z);
        Block head = world.getBlockAt(x, y + 1, z);
        Block ground = world.getBlockAt(x, y - 1, z);
        if (!bodyClear(feet) || !bodyClear(head)) {
            return false;
        }
        if (!ground.getType().isSolid() || ground.isLiquid()) {
            return false;
        }
        Material g = ground.getType();
        String n = g.name();
        if (n.contains("LAVA") || n.contains("FIRE") || n.contains("MAGMA")
                || g == Material.CACTUS
                || g == Material.SWEET_BERRY_BUSH
                || g == Material.POINTED_DRIPSTONE
                || g == Material.COBWEB) {
            return false;
        }
        // Avoid slabs/carpet edge cases as "ground" that clip the player
        if (!g.isOccluding() && g != Material.GLASS && g != Material.TINTED_GLASS
                && !n.endsWith("_GLASS") && !n.contains("LEAVES")) {
            // allow full glass / leaves as platform; reject non-full solids like carpet
            if (n.contains("CARPET") || n.contains("SLAB") || n.contains("PRESSURE")
                    || n.contains("TRAPDOOR") || n.equals("SOUL_SAND") || n.equals("HONEY_BLOCK")) {
                return false;
            }
        }
        return true;
    }

    private static boolean bodyClear(Block b) {
        Material t = b.getType();
        if (t.isAir()) {
            return true;
        }
        // Must not be a solid that would suffocate; liquids OK only if water (swim)
        if (t == Material.LAVA || t == Material.FIRE || t == Material.SOUL_FIRE) {
            return false;
        }
        if (t.isSolid()) {
            return false;
        }
        // Cobweb / berry etc. hurt or trap
        String n = t.name();
        return !n.contains("COBWEB") && !n.contains("BERRY") && !n.contains("POWDER_SNOW");
    }

    public static Optional<Integer> magicY(SkyCivPlugin plugin, String teamId) {
        var spawner = Bukkit.getPluginManager().getPlugin("SkyCivSpawner");
        if (spawner == null || !spawner.isEnabled() || teamId == null) {
            return Optional.empty();
        }
        try {
            Object islands = spawner.getClass().getMethod("islands").invoke(spawner);
            @SuppressWarnings("unchecked")
            Optional<Object> islandOpt = (Optional<Object>) islands.getClass()
                    .getMethod("get", String.class)
                    .invoke(islands, teamId);
            Object island = islandOpt.orElse(null);
            if (island == null) {
                return Optional.empty();
            }
            int y = ((Number) island.getClass().getMethod("magicY").invoke(island)).intValue();
            return Optional.of(y);
        } catch (ReflectiveOperationException e) {
            return Optional.empty();
        }
    }

    public static boolean teamBeaconDestroyed(String teamId) {
        var beacon = Bukkit.getPluginManager().getPlugin("SkyCivBeacon");
        if (beacon == null || !beacon.isEnabled() || teamId == null) {
            return false;
        }
        try {
            Object mgr = beacon.getClass().getMethod("beacons").invoke(beacon);
            @SuppressWarnings("unchecked")
            Optional<Object> opt = (Optional<Object>) mgr.getClass()
                    .getMethod("get", String.class)
                    .invoke(mgr, teamId);
            Object b = opt.orElse(null);
            if (b == null) {
                return false;
            }
            boolean spawned = Boolean.TRUE.equals(b.getClass().getMethod("spawned").invoke(b));
            boolean destroyed = Boolean.TRUE.equals(b.getClass().getMethod("destroyed").invoke(b));
            return spawned && destroyed;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    public static void applyVanillaRespawnPoint(Player player, Location spawn) {
        if (player == null || spawn == null) {
            return;
        }
        try {
            player.setRespawnLocation(spawn, true);
        } catch (NoSuchMethodError e) {
            player.setBedSpawnLocation(spawn, true);
        }
    }
}
