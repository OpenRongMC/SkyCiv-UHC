package top.rongmc.skyspawn.spawn;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.PistonMoveReaction;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;
import top.rongmc.skyspawn.island.TeamIsland;

import java.util.ArrayList;
import java.util.List;

/**
 * Magic cell follows vanilla blast/piston rules. When emptied (TNT / push / fall),
 * regenerate via the normal OneBlock loot roll.
 */
public final class MagicBlockProtect implements Listener {
    private final SkyCivSpawnerPlugin plugin;

    public MagicBlockProtect(SkyCivSpawnerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        scheduleRegenForDestroyed(event.blockList());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        scheduleRegenForDestroyed(event.blockList());
    }

    /** Do not strip magic blocks from the list — vanilla blast resistance already decided. */
    private void scheduleRegenForDestroyed(List<Block> blocks) {
        List<TeamIsland> hit = new ArrayList<>();
        for (Block b : blocks) {
            plugin.islands().findByMagicBlock(b.getLocation()).ifPresent(hit::add);
        }
        if (hit.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (TeamIsland island : hit) {
                plugin.spawner().regenAfterExternalClear(island);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block b : event.getBlocks()) {
            if (!isMagic(b)) {
                continue;
            }
            // Immovable materials (obsidian, etc.): cancel this piston like vanilla would for the piece
            if (b.getPistonMoveReaction() == PistonMoveReaction.BLOCK
                    || b.getPistonMoveReaction() == PistonMoveReaction.IGNORE) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtendDone(BlockPistonExtendEvent event) {
        for (Block b : event.getBlocks()) {
            var island = plugin.islands().findByMagicBlock(b.getLocation());
            if (island.isEmpty()) {
                continue;
            }
            TeamIsland isl = island.get();
            Bukkit.getScheduler().runTask(plugin, () -> plugin.spawner().regenAfterExternalClear(isl));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block b : event.getBlocks()) {
            if (!isMagic(b)) {
                continue;
            }
            if (b.getPistonMoveReaction() == PistonMoveReaction.BLOCK
                    || b.getPistonMoveReaction() == PistonMoveReaction.IGNORE) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetractDone(BlockPistonRetractEvent event) {
        for (Block b : event.getBlocks()) {
            var island = plugin.islands().findByMagicBlock(b.getLocation());
            if (island.isEmpty()) {
                continue;
            }
            TeamIsland isl = island.get();
            Bukkit.getScheduler().runTask(plugin, () -> plugin.spawner().regenAfterExternalClear(isl));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        if (!isMagic(event.getBlock())) {
            return;
        }
        // Allow falling blocks to fall; other entities (enderman) cannot steal the cell
        if (event.getEntityType().name().equals("FALLING_BLOCK")) {
            TeamIsland island = plugin.islands().findByMagicBlock(event.getBlock().getLocation()).orElse(null);
            if (island != null) {
                Bukkit.getScheduler().runTask(plugin, () -> plugin.spawner().regenAfterExternalClear(island));
            }
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLiquid(BlockFromToEvent event) {
        if (isMagic(event.getToBlock())) {
            event.setCancelled(true);
        }
    }

    /** Safety net: if magic cell is air, roll a new block. */
    public void repairAirMagicBlocks() {
        for (TeamIsland island : plugin.islands().all()) {
            var loc = island.magicLocation();
            if (loc == null) {
                continue;
            }
            if (loc.getBlock().getType().isAir()) {
                plugin.spawner().regenAfterExternalClear(island);
            }
        }
    }

    private boolean isMagic(Block block) {
        return plugin.islands().findByMagicBlock(block.getLocation()).isPresent();
    }
}
