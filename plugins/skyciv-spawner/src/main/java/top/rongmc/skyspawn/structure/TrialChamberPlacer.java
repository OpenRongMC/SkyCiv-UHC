package top.rongmc.skyspawn.structure;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;

/**
 * Void-friendly trial chambers:
 * fill stone → vanilla {@code /place structure minecraft:trial_chambers} → strip leftover stone.
 * Does not teleport players; announces coordinates only.
 */
public final class TrialChamberPlacer {
    private static final int FILL_HALF = 48;
    private static final int FILL_Y_MIN = 0;
    private static final int FILL_Y_MAX = 72;

    private TrialChamberPlacer() {}

    public static boolean place(SkyCivSpawnerPlugin plugin, World world, int placeY) {
        if (world == null) {
            return false;
        }
        String dim = world.getKey().toString();
        plugin.getLogger().info("Trial chambers: preload + fill stone in " + dim);

        int chunkR = (FILL_HALF >> 4) + 2;
        for (int cx = -chunkR; cx <= chunkR; cx++) {
            for (int cz = -chunkR; cz <= chunkR; cz++) {
                world.getChunkAt(cx, cz).load(true);
            }
        }

        String fillCmd = String.format(
                "execute in %s run fill %d %d %d %d %d %d stone",
                dim, -FILL_HALF, FILL_Y_MIN, -FILL_HALF, FILL_HALF, FILL_Y_MAX, FILL_HALF
        );
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), fillCmd);

        int y = Math.max(FILL_Y_MIN + 8, Math.min(placeY, FILL_Y_MAX - 16));
        String placeCmd = String.format(
                "execute in %s run place structure minecraft:trial_chambers 0 %d 0",
                dim, y
        );
        plugin.getLogger().info("Running: " + placeCmd);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), placeCmd);

        int removed = stripLeftoverStone(world);
        boolean ok = looksLikeTrialChamber(world);
        plugin.getLogger().info("Trial chambers: removed " + removed + " leftover stone; ok=" + ok);

        if (ok) {
            Bukkit.broadcastMessage("§6§l[SkyCiv] §e试炼密室已生成！");
            Bukkit.broadcastMessage("§6[SkyCiv] §f坐标 §e0 " + y + " 0 §7（主世界原点附近）");
            Bukkit.broadcastMessage("§6[SkyCiv] §7请自行搭路前往。中央 §e±64 §7为共享 PvP；离开后只能回本队象限。");
        } else {
            Bukkit.broadcastMessage("§c[SkyCiv] 未检测到试炼密室结构，请管理员重试 §e/skyspawn trial");
        }
        return ok;
    }

    private static int stripLeftoverStone(World world) {
        int removed = 0;
        for (int x = -FILL_HALF; x <= FILL_HALF; x++) {
            for (int z = -FILL_HALF; z <= FILL_HALF; z++) {
                for (int y = FILL_Y_MIN; y <= FILL_Y_MAX; y++) {
                    Block b = world.getBlockAt(x, y, z);
                    if (b.getType() == Material.STONE) {
                        b.setType(Material.AIR, false);
                        removed++;
                    }
                }
            }
        }
        return removed;
    }

    private static boolean looksLikeTrialChamber(World world) {
        int hits = 0;
        for (int x = -FILL_HALF; x <= FILL_HALF; x += 2) {
            for (int z = -FILL_HALF; z <= FILL_HALF; z += 2) {
                for (int y = FILL_Y_MIN; y <= FILL_Y_MAX; y += 2) {
                    if (isTrialRelated(world.getBlockAt(x, y, z).getType())) {
                        hits++;
                        if (hits >= 8) {
                            return true;
                        }
                    }
                }
            }
        }
        return hits >= 3;
    }

    private static boolean isTrialRelated(Material m) {
        if (m == null || m.isAir()) {
            return false;
        }
        String n = m.name();
        return n.contains("COPPER")
                || n.contains("TUFF")
                || n.contains("TRIAL")
                || n.contains("VAULT");
    }
}
