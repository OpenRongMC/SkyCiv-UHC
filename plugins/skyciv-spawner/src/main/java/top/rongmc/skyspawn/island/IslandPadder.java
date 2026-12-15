package top.rongmc.skyspawn.island;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;

/**
 * Places the starter single magic grass block (true OneBlock start).
 * On restart, leaves an existing magic cell alone so dig progress isn't wiped.
 */
public final class IslandPadder {
    private IslandPadder() {}

    public static int padAll(SkyCivSpawnerPlugin plugin, IslandManager islands) {
        int done = 0;
        for (TeamIsland island : islands.all()) {
            if (padOne(plugin, island)) {
                done++;
            } else {
                plugin.getLogger().warning("Cannot place magic block for island " + island.id());
            }
        }
        return done;
    }

    public static boolean padOne(SkyCivSpawnerPlugin plugin, TeamIsland island) {
        World world = Bukkit.getWorld(island.worldName());
        if (world == null) {
            return false;
        }
        int x = island.magicBlockX();
        int y = island.magicY();
        int z = island.magicBlockZ();

        Block magic = world.getBlockAt(x, y, z);
        if (!magic.getType().isAir() && magic.getType() != Material.BEDROCK) {
            return true;
        }

        Material starter = Material.matchMaterial(
                plugin.getConfig().getString("starter-block", "GRASS_BLOCK"));
        if (starter == null || !starter.isBlock()) {
            starter = Material.GRASS_BLOCK;
        }

        if (plugin.getConfig().getBoolean("starter-underlay", true) && y - 1 >= world.getMinHeight()) {
            Block under = world.getBlockAt(x, y - 1, z);
            if (under.getType().isAir() || under.getType() == Material.BEDROCK) {
                under.setType(Material.DIRT, false);
            }
        }

        magic.setType(starter, false);
        return true;
    }
}
