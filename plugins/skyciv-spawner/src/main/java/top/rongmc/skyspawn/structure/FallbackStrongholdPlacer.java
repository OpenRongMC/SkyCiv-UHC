package top.rongmc.skyspawn.structure;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.EndPortalFrame;
import org.bukkit.entity.EntityType;

import java.util.concurrent.ThreadLocalRandom;

/** Handmade approximation used only if vanilla StrongholdPieces placement fails. */
final class FallbackStrongholdPlacer {
    private FallbackStrongholdPlacer() {}

    static boolean place(World world, int ox, int oy, int oz) {
        placePortalRoom(world, ox, oy, oz);
        placeLibrary(world, ox, oy, oz - 12);
        return true;
    }

    private static void placePortalRoom(World world, int ox, int oy, int oz) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int minX = ox - 5;
        int maxX = ox + 5;
        int minZ = oz - 6;
        int maxZ = oz + 6;
        int floorY = oy;
        int ceilY = oy + 7;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = floorY - 1; y <= ceilY; y++) {
                    boolean edge = x == minX || x == maxX || z == minZ || z == maxZ;
                    boolean floor = y == floorY - 1 || y == floorY;
                    boolean ceil = y == ceilY;
                    Block b = world.getBlockAt(x, y, z);
                    if (floor || ceil) {
                        b.setType(brick(rng), false);
                    } else if (edge) {
                        if (y >= floorY + 2 && y <= floorY + 4 && isWindowSlot(x, z, minX, maxX, minZ, maxZ)) {
                            b.setType(Material.IRON_BARS, false);
                        } else {
                            b.setType(brick(rng), false);
                        }
                    } else {
                        b.setType(Material.AIR, false);
                    }
                }
            }
        }

        for (int y = floorY + 1; y <= floorY + 3; y++) {
            for (int x = ox - 1; x <= ox + 1; x++) {
                world.getBlockAt(x, y, maxZ).setType(Material.AIR, false);
                world.getBlockAt(x, y, minZ).setType(Material.AIR, false);
            }
        }

        for (int x = ox - 1; x <= ox + 1; x++) {
            for (int z = oz - 1; z <= oz + 1; z++) {
                world.getBlockAt(x, floorY, z).setType(Material.LAVA, false);
            }
        }

        placeFrame(world, ox - 1, floorY + 1, oz - 2, org.bukkit.block.BlockFace.SOUTH);
        placeFrame(world, ox, floorY + 1, oz - 2, org.bukkit.block.BlockFace.SOUTH);
        placeFrame(world, ox + 1, floorY + 1, oz - 2, org.bukkit.block.BlockFace.SOUTH);
        placeFrame(world, ox - 1, floorY + 1, oz + 2, org.bukkit.block.BlockFace.NORTH);
        placeFrame(world, ox, floorY + 1, oz + 2, org.bukkit.block.BlockFace.NORTH);
        placeFrame(world, ox + 1, floorY + 1, oz + 2, org.bukkit.block.BlockFace.NORTH);
        placeFrame(world, ox - 2, floorY + 1, oz - 1, org.bukkit.block.BlockFace.EAST);
        placeFrame(world, ox - 2, floorY + 1, oz, org.bukkit.block.BlockFace.EAST);
        placeFrame(world, ox - 2, floorY + 1, oz + 1, org.bukkit.block.BlockFace.EAST);
        placeFrame(world, ox + 2, floorY + 1, oz - 1, org.bukkit.block.BlockFace.WEST);
        placeFrame(world, ox + 2, floorY + 1, oz, org.bukkit.block.BlockFace.WEST);
        placeFrame(world, ox + 2, floorY + 1, oz + 1, org.bukkit.block.BlockFace.WEST);

        Block spawnerBlock = world.getBlockAt(ox, floorY + 1, oz - 4);
        spawnerBlock.setType(Material.SPAWNER, false);
        if (spawnerBlock.getState() instanceof CreatureSpawner spawner) {
            spawner.setSpawnedType(EntityType.SILVERFISH);
            spawner.update(true, false);
        }
    }

    private static void placeLibrary(World world, int ox, int oy, int oz) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int minX = ox - 4;
        int maxX = ox + 4;
        int minZ = oz - 4;
        int maxZ = oz + 4;
        int floorY = oy;
        int ceilY = oy + 6;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = floorY - 1; y <= ceilY; y++) {
                    boolean edge = x == minX || x == maxX || z == minZ || z == maxZ;
                    boolean floor = y <= floorY;
                    boolean ceil = y == ceilY;
                    Block b = world.getBlockAt(x, y, z);
                    if (floor || ceil || edge) {
                        b.setType(brick(rng), false);
                    } else {
                        b.setType(Material.AIR, false);
                    }
                }
            }
        }

        for (int y = floorY + 1; y <= floorY + 3; y++) {
            for (int x = ox - 1; x <= ox + 1; x++) {
                world.getBlockAt(x, y, maxZ).setType(Material.AIR, false);
            }
        }

        for (int x = minX + 1; x <= maxX - 1; x++) {
            for (int z = minZ + 1; z <= maxZ - 1; z++) {
                boolean wallAdj = x == minX + 1 || x == maxX - 1 || z == minZ + 1 || z == maxZ - 1;
                if (!wallAdj) {
                    continue;
                }
                if (z == maxZ - 1 && x >= ox - 1 && x <= ox + 1) {
                    continue;
                }
                world.getBlockAt(x, floorY + 1, z).setType(Material.BOOKSHELF, false);
                world.getBlockAt(x, floorY + 2, z).setType(Material.BOOKSHELF, false);
            }
        }

        world.getBlockAt(ox, floorY + 1, oz).setType(Material.ENCHANTING_TABLE, false);
        world.getBlockAt(ox + 2, floorY + 1, oz).setType(Material.CHEST, false);
        world.getBlockAt(ox - 2, floorY + 1, oz).setType(Material.LECTERN, false);
    }

    private static void placeFrame(World world, int x, int y, int z, org.bukkit.block.BlockFace facing) {
        Block b = world.getBlockAt(x, y, z);
        b.setType(Material.END_PORTAL_FRAME, false);
        BlockData data = b.getBlockData();
        if (data instanceof EndPortalFrame frame) {
            frame.setFacing(facing);
            frame.setEye(false);
            b.setBlockData(frame, false);
        }
    }

    private static boolean isWindowSlot(int x, int z, int minX, int maxX, int minZ, int maxZ) {
        if (x == minX || x == maxX) {
            return z > minZ + 1 && z < maxZ - 1 && (z - minZ) % 2 == 0;
        }
        if (z == minZ || z == maxZ) {
            return x > minX + 1 && x < maxX - 1 && (x - minX) % 2 == 0;
        }
        return false;
    }

    private static Material brick(ThreadLocalRandom rng) {
        int r = rng.nextInt(10);
        if (r == 0) {
            return Material.MOSSY_STONE_BRICKS;
        }
        if (r == 1) {
            return Material.CRACKED_STONE_BRICKS;
        }
        return Material.STONE_BRICKS;
    }
}
