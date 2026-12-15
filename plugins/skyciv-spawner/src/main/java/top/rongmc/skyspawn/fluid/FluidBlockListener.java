package top.rongmc.skyspawn.fluid;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;

/**
 * Break tagged ice/magma → drop tagged item; place tagged item → fluid.
 */
public final class FluidBlockListener implements Listener {
    private final SkyCivSpawnerPlugin plugin;
    private final FluidBlockService fluids;

    public FluidBlockListener(SkyCivSpawnerPlugin plugin, FluidBlockService fluids) {
        this.plugin = plugin;
        this.fluids = fluids;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        // Also treat unmarked ice/magma that sits on magic-block history? only marked.
        String kind = fluids.kindAt(block);
        if (kind == null) {
            return;
        }
        // Magic-block digs are handled elsewhere; this is for placed/spawned solids elsewhere on island
        if (plugin.islands().findByMagicBlock(block.getLocation()).isPresent()) {
            // Magic cell: SpawnService will regen; still convert drop
            event.setDropItems(false);
            if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
                block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), fluids.createDrop(kind));
            }
            fluids.unmark(block);
            return;
        }
        event.setDropItems(false);
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), fluids.createDrop(kind));
        }
        fluids.unmark(block);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        ItemStack inHand = event.getItemInHand();
        String kind = fluids.kindOfItem(inHand);
        if (kind == null) {
            return;
        }
        Block block = event.getBlockPlaced();
        Material fluid = fluids.fluidMaterial(kind);
        // Place fluid instead of ice/magma
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            block.setType(fluid, true);
            fluids.unmark(block);
        });
    }
}
