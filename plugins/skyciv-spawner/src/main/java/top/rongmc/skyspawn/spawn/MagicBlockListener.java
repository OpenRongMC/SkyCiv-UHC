package top.rongmc.skyspawn.spawn;

import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;
import top.rongmc.skyspawn.island.TeamIsland;

public final class MagicBlockListener implements Listener {
    private final SkyCivSpawnerPlugin plugin;

    public MagicBlockListener(SkyCivSpawnerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        handleBreak(event.getBlock(), event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        TeamIsland island = plugin.islands().findByMagicBlock(event.getBlock().getLocation()).orElse(null);
        if (island == null) {
            return;
        }
        SpawnService.BreakResult result = plugin.spawner().processBreak(island, event.getBlock(), event.getPlayer(), false);
        if (result.isMob()) {
            event.setCancelled(true);
            plugin.spawner().spawnMobAbove(island, event.getBlock(), result.mob());
            plugin.spawner().resyncClient(event.getPlayer(), event.getBlock());
        }
    }

    private void handleBreak(Block block, Player player, BlockBreakEvent event) {
        TeamIsland island = plugin.islands().findByMagicBlock(block.getLocation()).orElse(null);
        if (island == null) {
            return;
        }
        SpawnService.BreakResult result = plugin.spawner().processBreak(island, block, player, false);
        if (!result.handled()) {
            return;
        }
        if (result.isMob()) {
            event.setCancelled(true);
            plugin.spawner().spawnMobAbove(island, block, result.mob());
            plugin.spawner().resyncClient(player, block);
            return;
        }
        // Tagged fluid solid → custom drop
        if (result.brokenFluidKind() != null) {
            event.setDropItems(false);
            if (player.getGameMode() != GameMode.CREATIVE && plugin.fluids() != null) {
                block.getWorld().dropItemNaturally(
                        block.getLocation().add(0.5, 0.5, 0.5),
                        plugin.fluids().createDrop(result.brokenFluidKind())
                );
            }
        }
    }
}
