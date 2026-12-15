package top.rongmc.skybeacon.beacon;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import top.rongmc.skybeacon.SkyCivBeaconPlugin;

import java.util.List;

public final class BeaconListener implements Listener {
    private final SkyCivBeaconPlugin plugin;
    private final BeaconManager manager;

    public BeaconListener(SkyCivBeaconPlugin plugin, BeaconManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        TeamBeacon beacon = manager.findByBlock(block.getLocation()).orElse(null);
        if (beacon == null) {
            return;
        }
        Player player = event.getPlayer();
        String deny = manager.canBreak(player, beacon, block);
        if (deny != null) {
            event.setCancelled(true);
            player.sendMessage(deny);
            return;
        }
        manager.onBroken(beacon, block);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        String worldName = block.getWorld().getName();
        for (TeamBeacon b : manager.all()) {
            if (!b.spawned() || b.destroyed()) {
                continue;
            }
            if (!worldName.equals(b.worldName())) {
                continue;
            }
            if (!manager.isPartOfBeacon(b, block.getX(), block.getY(), block.getZ())
                    && !wouldBePyramidCell(b, block.getX(), block.getY(), block.getZ())) {
                continue;
            }
            String team = manager.teamOf(event.getPlayer());
            if (team == null || !team.equals(b.id())) {
                event.setCancelled(true);
                event.getPlayer().sendMessage("§c不能在敌方信标区域放置方块");
                return;
            } else {
                if (!manager.isRepairMaterial(block.getType()) && block.getType() != Material.BEACON) {
                    event.setCancelled(true);
                    event.getPlayer().sendMessage("§c只能用合法信标底座方块修补");
                    return;
                }
                if (b.destroyed() && block.getType() == Material.BEACON) {
                    event.setCancelled(true);
                    event.getPlayer().sendMessage("§c信标已摧毁，不可恢复");
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> manager.findByBlock(b.getLocation()).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> manager.findByBlock(b.getLocation()).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (affectsAnyBeacon(event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (affectsAnyBeacon(event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (manager.findByBlock(event.getBlock().getLocation()).isPresent()) {
            event.setCancelled(true);
        }
    }

    private boolean affectsAnyBeacon(List<Block> blocks, BlockFace direction) {
        for (Block block : blocks) {
            if (manager.findByBlock(block.getLocation()).isPresent()) {
                return true;
            }
            if (isAnyBeaconZone(block.getRelative(direction))) {
                return true;
            }
        }
        return false;
    }

    private boolean isAnyBeaconZone(Block block) {
        String worldName = block.getWorld().getName();
        for (TeamBeacon b : manager.all()) {
            if (!b.spawned() || b.destroyed()) {
                continue;
            }
            if (!worldName.equals(b.worldName())) {
                continue;
            }
            if (wouldBePyramidCell(b, block.getX(), block.getY(), block.getZ())) {
                return true;
            }
        }
        return false;
    }

    private boolean wouldBePyramidCell(TeamBeacon b, int x, int y, int z) {
        return manager.isPartOfBeacon(b, x, y, z)
                || (y >= b.baseY() && y <= b.baseY() + 4
                && Math.abs(x - b.centerX()) <= 4 && Math.abs(z - b.centerZ()) <= 4);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!isEliminated(player)) {
            return;
        }
        event.setKeepInventory(false);
        event.setKeepLevel(false);
        // Mark eliminated immediately; respawn handler locks spectator
        player.setGameMode(GameMode.SPECTATOR);
        player.sendMessage("§c你的队伍信标已毁——死亡后无法重生，已进入旁观。");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (!isEliminated(player)) {
            return;
        }
        // Force spectator the same tick — do not allow survival respawn
        plugin.getServer().getScheduler().runTask(plugin, () -> lockSpectator(player));
        // Also schedule a couple of re-asserts in case other plugins flip mode
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> lockSpectator(player), 2L);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> lockSpectator(player), 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (isEliminated(player)) {
                lockSpectator(player);
                player.sendMessage("§c你的队伍信标已毁，仍为旁观状态。");
            }
        }, 10L);
    }

    private boolean isEliminated(Player player) {
        String team = manager.teamOf(player);
        if (team == null) {
            return false;
        }
        TeamBeacon b = manager.get(team).orElse(null);
        return b != null && b.spawned() && b.destroyed();
    }

    private void lockSpectator(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (player.getGameMode() != GameMode.SPECTATOR) {
            player.setGameMode(GameMode.SPECTATOR);
        }
        try {
            player.setRespawnLocation(null);
        } catch (Throwable ignored) {
            try {
                player.setBedSpawnLocation(null, true);
            } catch (Throwable ignored2) {
            }
        }
    }
}
