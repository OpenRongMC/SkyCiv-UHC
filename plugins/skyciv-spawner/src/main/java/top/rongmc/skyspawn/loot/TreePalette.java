package top.rongmc.skyspawn.loot;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.TreeType;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Leaves;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Rolls a random tree species and grows a full vanilla tree at the magic-block cell.
 */
public final class TreePalette {
    public record Species(
            String id,
            TreeType treeType,
            Material log,
            Material ground /* block under trunk for generateTree */
    ) {}

    /** Prefer single-stem trees that work on a OneBlock footprint. */
    private static final List<Species> ALL = List.of(
            new Species("oak", TreeType.TREE, Material.OAK_LOG, Material.DIRT),
            new Species("oak_big", TreeType.BIG_TREE, Material.OAK_LOG, Material.DIRT),
            new Species("spruce", TreeType.REDWOOD, Material.SPRUCE_LOG, Material.DIRT),
            new Species("spruce_tall", TreeType.TALL_REDWOOD, Material.SPRUCE_LOG, Material.DIRT),
            new Species("birch", TreeType.BIRCH, Material.BIRCH_LOG, Material.DIRT),
            new Species("birch_tall", TreeType.TALL_BIRCH, Material.BIRCH_LOG, Material.DIRT),
            new Species("jungle", TreeType.SMALL_JUNGLE, Material.JUNGLE_LOG, Material.DIRT),
            new Species("jungle_bush", TreeType.JUNGLE_BUSH, Material.JUNGLE_LOG, Material.DIRT),
            new Species("acacia", TreeType.ACACIA, Material.ACACIA_LOG, Material.DIRT),
            new Species("dark_oak", TreeType.DARK_OAK, Material.DARK_OAK_LOG, Material.DIRT),
            new Species("mangrove", TreeType.MANGROVE, Material.MANGROVE_LOG, Material.MUD),
            new Species("mangrove_tall", TreeType.TALL_MANGROVE, Material.MANGROVE_LOG, Material.MUD),
            new Species("cherry", TreeType.CHERRY, Material.CHERRY_LOG, Material.DIRT),
            new Species("pale_oak", TreeType.PALE_OAK, Material.PALE_OAK_LOG, Material.DIRT),
            new Species("azalea", TreeType.AZALEA, Material.OAK_LOG, Material.ROOTED_DIRT),
            new Species("crimson", TreeType.CRIMSON_FUNGUS, Material.CRIMSON_STEM, Material.CRIMSON_NYLIUM),
            new Species("warped", TreeType.WARPED_FUNGUS, Material.WARPED_STEM, Material.WARPED_NYLIUM)
    );

    private TreePalette() {}

    public static Species rollSpecies() {
        return ALL.get(ThreadLocalRandom.current().nextInt(ALL.size()));
    }

    /**
     * Grow a full tree with trunk base at {@code magic}. Ensures the magic cell ends as a diggable log.
     *
     * @return true if a tree (or fallback mini-tree) was placed
     */
    public static boolean growAt(Block magic) {
        if (magic == null || magic.getWorld() == null) {
            return false;
        }
        Species species = rollSpecies();
        World world = magic.getWorld();
        Location base = magic.getLocation();

        // Clear a column of air for canopy (void islands often fail otherwise)
        clearCanopySpace(world, base.getBlockX(), base.getBlockY(), base.getBlockZ(), 12);

        // Soil under trunk
        Block under = magic.getRelative(BlockFace.DOWN);
        Material oldUnder = under.getType();
        under.setType(species.ground(), false);

        // Dark oak wants a 2x2 sapling footprint — pad three extra dirt + try
        if (species.treeType() == TreeType.DARK_OAK || species.treeType() == TreeType.PALE_OAK) {
            prepare2x2(world, base.getBlockX(), base.getBlockY(), base.getBlockZ(), species.ground());
        }

        magic.setType(Material.AIR, false);
        boolean ok = world.generateTree(base, species.treeType());
        if (!ok) {
            // Retry once with plain oak after ensuring dirt pad
            under.setType(Material.DIRT, false);
            clearCanopySpace(world, base.getBlockX(), base.getBlockY(), base.getBlockZ(), 10);
            magic.setType(Material.AIR, false);
            ok = world.generateTree(base, TreeType.TREE);
        }
        if (!ok) {
            // Manual small fallback tree so the player still gets wood+leaves
            placeFallbackTree(magic, species);
            ok = true;
        }

        // Magic cell must remain a solid log to dig again
        Block cell = world.getBlockAt(base.getBlockX(), base.getBlockY(), base.getBlockZ());
        if (cell.getType().isAir() || !cell.getType().isSolid()) {
            cell.setType(species.log(), false);
        }

        // Restore under-block only if it was void air and we don't need it — keep soil for realism
        if (oldUnder.isAir() && under.getType() == species.ground()) {
            // leave dirt/nylium so floating tree has roots
        }

        // Persist leaves so they don't decay instantly on tiny islands
        persistNearbyLeaves(world, base.getBlockX(), base.getBlockY(), base.getBlockZ(), 6);
        return ok;
    }

    private static void prepare2x2(World world, int x, int y, int z, Material ground) {
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                world.getBlockAt(x + dx, y - 1, z + dz).setType(ground, false);
                world.getBlockAt(x + dx, y, z + dz).setType(Material.AIR, false);
            }
        }
    }

    private static void clearCanopySpace(World world, int x, int y, int z, int height) {
        for (int dy = 0; dy <= height; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx == 0 && dz == 0 && dy == 0) {
                        continue;
                    }
                    Block b = world.getBlockAt(x + dx, y + dy, z + dz);
                    // Don't wipe existing solid island builds far away — only air / replaceable
                    if (b.getType().isAir() || isReplaceableFoliage(b.getType())) {
                        b.setType(Material.AIR, false);
                    }
                }
            }
        }
    }

    private static boolean isReplaceableFoliage(Material m) {
        return m.name().contains("LEAVES") || m == Material.VINE || m == Material.SHORT_GRASS
                || m == Material.FERN || m == Material.MOSS_CARPET;
    }

    private static void placeFallbackTree(Block magic, Species species) {
        int x = magic.getX();
        int y = magic.getY();
        int z = magic.getZ();
        World w = magic.getWorld();
        w.getBlockAt(x, y - 1, z).setType(species.ground(), false);
        int trunk = 4 + ThreadLocalRandom.current().nextInt(3);
        for (int i = 0; i < trunk; i++) {
            w.getBlockAt(x, y + i, z).setType(species.log(), false);
        }
        int top = y + trunk;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    if (dx == 0 && dz == 0 && dy <= 0) {
                        continue;
                    }
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2 && dy != 1) {
                        continue;
                    }
                    Block leaf = w.getBlockAt(x + dx, top + dy, z + dz);
                    if (leaf.getType().isAir()) {
                        Material leaves = leavesFor(species);
                        leaf.setType(leaves, false);
                        if (leaf.getBlockData() instanceof Leaves data) {
                            data.setPersistent(true);
                            leaf.setBlockData(data, false);
                        }
                    }
                }
            }
        }
    }

    private static Material leavesFor(Species species) {
        return switch (species.id()) {
            case "spruce", "spruce_tall" -> Material.SPRUCE_LEAVES;
            case "birch", "birch_tall" -> Material.BIRCH_LEAVES;
            case "jungle", "jungle_bush" -> Material.JUNGLE_LEAVES;
            case "acacia" -> Material.ACACIA_LEAVES;
            case "dark_oak" -> Material.DARK_OAK_LEAVES;
            case "mangrove", "mangrove_tall" -> Material.MANGROVE_LEAVES;
            case "cherry" -> Material.CHERRY_LEAVES;
            case "pale_oak" -> Material.PALE_OAK_LEAVES;
            case "azalea" -> Material.AZALEA_LEAVES;
            case "crimson" -> Material.NETHER_WART_BLOCK;
            case "warped" -> Material.WARPED_WART_BLOCK;
            default -> Material.OAK_LEAVES;
        };
    }

    private static void persistNearbyLeaves(World world, int x, int y, int z, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = 0; dy <= r + 4; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    Block b = world.getBlockAt(x + dx, y + dy, z + dz);
                    if (b.getBlockData() instanceof Leaves data) {
                        data.setPersistent(true);
                        b.setBlockData(data, false);
                    }
                }
            }
        }
    }

    public static List<Species> all() {
        return ALL;
    }
}
