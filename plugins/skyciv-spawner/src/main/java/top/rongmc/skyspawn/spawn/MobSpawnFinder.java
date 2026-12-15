package top.rongmc.skyspawn.spawn;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.util.BoundingBox;

/**
 * Safe foot position within 2 blocks horizontally of the magic cell:
 * lowest suitable Y, then nearest — for both hostile mobs and animals,
 * so they are not embedded in walls / leaves / the magic block.
 */
public final class MobSpawnFinder {
    private MobSpawnFinder() {}

    public static Location find(Block magic, EntityType type) {
        if (magic == null || magic.getWorld() == null || type == null) {
            return null;
        }
        World world = magic.getWorld();
        int mx = magic.getX();
        int my = magic.getY();
        int mz = magic.getZ();
        int height = bodyHeight(type);
        int width = bodyWidth(type);

        Location best = null;
        int bestY = Integer.MAX_VALUE;
        int bestDist = Integer.MAX_VALUE;

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                // Skip footprints that would stick out of the search disk too far
                if (dx * dx + dz * dz > 8) {
                    continue;
                }
                int dist = dx * dx + dz * dz;
                int foundY = Integer.MIN_VALUE;
                int top = Math.min(world.getMaxHeight() - height - 1, my + 32);
                int bottom = world.getMinHeight() + 1;
                for (int y = bottom; y <= top; y++) {
                    if (canFit(world, mx + dx, y, mz + dz, height, width)) {
                        foundY = y;
                        break;
                    }
                }
                if (foundY == Integer.MIN_VALUE) {
                    continue;
                }
                // Prefer lower Y, then closer; slightly prefer not standing on the magic cell itself
                boolean better = foundY < bestY
                        || (foundY == bestY && dist < bestDist)
                        || (foundY == bestY && dist == bestDist && best != null
                        && best.getBlockX() == mx && best.getBlockZ() == mz && (dx != 0 || dz != 0));
                if (better) {
                    bestY = foundY;
                    bestDist = dist;
                    double ox = width >= 2 ? 1.0 : 0.5;
                    double oz = width >= 2 ? 1.0 : 0.5;
                    best = new Location(world, mx + dx + ox, foundY, mz + dz + oz);
                }
            }
        }
        return best;
    }

    /**
     * If the entity's bounding box intersects solid blocks, try nearby safe spots.
     */
    public static void unstickIfNeeded(Entity entity, Block magic) {
        if (entity == null || !entity.isValid() || magic == null) {
            return;
        }
        if (!isEmbedded(entity)) {
            return;
        }
        Location alt = find(magic, entity.getType());
        if (alt != null) {
            alt.setYaw(entity.getLocation().getYaw());
            alt.setPitch(entity.getLocation().getPitch());
            entity.teleport(alt);
            if (!isEmbedded(entity)) {
                return;
            }
        }
        // Last resort: on top of magic cell
        Location top = magic.getLocation().add(0.5, 1.01, 0.5);
        entity.teleport(top);
    }

    private static boolean isEmbedded(Entity entity) {
        BoundingBox box = entity.getBoundingBox().expand(-0.05);
        World world = entity.getWorld();
        int minX = (int) Math.floor(box.getMinX());
        int maxX = (int) Math.floor(box.getMaxX());
        int minY = (int) Math.floor(box.getMinY());
        int maxY = (int) Math.floor(box.getMaxY());
        int minZ = (int) Math.floor(box.getMinZ());
        int maxZ = (int) Math.floor(box.getMaxZ());
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Material m = world.getBlockAt(x, y, z).getType();
                    if (!isBodyClear(m)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static int bodyHeight(EntityType type) {
        return switch (type) {
            case ENDERMAN, WARDEN, IRON_GOLEM, RAVAGER, CAMEL, WITHER -> 3;
            case SPIDER, CAVE_SPIDER, SILVERFISH, ENDERMITE,
                 CHICKEN, BAT, BEE, ALLAY, FROG, RABBIT, CAT, OCELOT,
                 PARROT, COD, SALMON, TROPICAL_FISH, PUFFERFISH -> 1;
            default -> 2;
        };
    }

    /** Horizontal footprint in blocks (1 = single column, 2 = 2×2). */
    private static int bodyWidth(EntityType type) {
        return switch (type) {
            case HORSE, DONKEY, MULE, SKELETON_HORSE, ZOMBIE_HORSE,
                 LLAMA, TRADER_LLAMA, CAMEL, RAVAGER, IRON_GOLEM, SNIFFER -> 2;
            default -> 1;
        };
    }

    private static boolean canFit(World world, int x, int footY, int z, int height, int width) {
        for (int wx = 0; wx < width; wx++) {
            for (int wz = 0; wz < width; wz++) {
                Block floor = world.getBlockAt(x + wx, footY - 1, z + wz);
                if (!isStandableFloor(floor.getType())) {
                    return false;
                }
                for (int i = 0; i < height; i++) {
                    Material space = world.getBlockAt(x + wx, footY + i, z + wz).getType();
                    if (!isBodyClear(space)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isStandableFloor(Material m) {
        if (m.isAir() || !m.isSolid()) {
            return false;
        }
        try {
            return m.isCollidable();
        } catch (NoSuchMethodError e) {
            return true;
        }
    }

    /** Body cells must be truly empty — not leaves, glass, slabs, etc. */
    private static boolean isBodyClear(Material m) {
        if (m.isAir() || m == Material.LIGHT || m == Material.STRUCTURE_VOID) {
            return true;
        }
        if (Tag.LEAVES.isTagged(m) || Tag.FLOWERS.isTagged(m) || Tag.SAPLINGS.isTagged(m)) {
            return false;
        }
        String n = m.name();
        if (n.contains("GLASS") || n.endsWith("_CARPET") || n.endsWith("_SLAB")
                || n.endsWith("_FENCE") || n.endsWith("_WALL") || n.endsWith("_PANE")
                || n.contains("TRAPDOOR") || n.contains("DOOR") || n.contains("SIGN")) {
            return false;
        }
        try {
            return !m.isCollidable();
        } catch (NoSuchMethodError e) {
            return !m.isSolid();
        }
    }
}
