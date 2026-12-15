package top.rongmc.skyspawn.spawn;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;

/**
 * Blocks with no/full collision that cannot float need a solid pad underneath.
 */
public final class SupportPad {
    private SupportPad() {}

    public static boolean needsSupport(Material type) {
        if (type == null || type.isAir()) {
            return false;
        }
        // Full solid collidable cubes are fine alone on the magic cell
        if (type.isSolid() && isCollidableSafe(type) && !isFragileSolid(type)) {
            return false;
        }
        return true;
    }

    private static boolean isCollidableSafe(Material type) {
        try {
            return type.isCollidable();
        } catch (NoSuchMethodError | AbstractMethodError e) {
            return type.isSolid();
        }
    }

    private static boolean isFragileSolid(Material type) {
        // Leaves / glass / etc. can float; carpets/snow layers are "solid" in some checks but need support
        String n = type.name();
        return n.endsWith("_CARPET")
                || type == Material.SNOW
                || type == Material.MOSS_CARPET
                || Tag.WOOL_CARPETS.isTagged(type)
                || Tag.FLOWERS.isTagged(type)
                || Tag.SAPLINGS.isTagged(type)
                || Tag.CROPS.isTagged(type)
                || Tag.REPLACEABLE.isTagged(type);
    }

    /** Place GRASS_BLOCK under the magic cell when the placed type needs it. */
    public static void ensureUnder(Block magicCell) {
        if (magicCell == null) {
            return;
        }
        Material type = magicCell.getType();
        if (!needsSupport(type)) {
            // Still keep underlay if under is air (void) so the magic cell itself has footing when elevated
            Block under = magicCell.getRelative(BlockFace.DOWN);
            if (under.getType().isAir()) {
                under.setType(Material.GRASS_BLOCK, false);
            }
            return;
        }
        Block under = magicCell.getRelative(BlockFace.DOWN);
        if (!under.getType().isSolid()) {
            under.setType(Material.GRASS_BLOCK, false);
        }
    }

    public static void ensureUnderAfterPlace(Block magicCell, Material placed) {
        if (magicCell == null) {
            return;
        }
        if (needsSupport(placed) || magicCell.getRelative(BlockFace.DOWN).getType().isAir()) {
            Block under = magicCell.getRelative(BlockFace.DOWN);
            if (!under.getType().isSolid()) {
                under.setType(Material.GRASS_BLOCK, false);
            }
        }
        // Re-apply waterlogged plants etc. if somehow cleared — no-op for most
        BlockData data = magicCell.getBlockData();
        if (data instanceof Waterlogged) {
            magicCell.setBlockData(data, false);
        }
    }
}
