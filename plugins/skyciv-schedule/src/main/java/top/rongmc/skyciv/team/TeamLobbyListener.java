package top.rongmc.skyciv.team;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import top.rongmc.skyciv.SkyCivPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Untamed players: tutorial gate → team-select GUI + glass under feet.
 */
public final class TeamLobbyListener implements Listener {
    private final SkyCivPlugin plugin;
    private final TeamService teams;
    private final Map<UUID, Block> glassPads = new HashMap<>();

    public TeamLobbyListener(SkyCivPlugin plugin, TeamService teams) {
        this.plugin = plugin;
        this.teams = teams;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> handleUntamed(player, true), 5L);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (plugin.isStreamObserver(player)) {
            return;
        }
        SkyTeam team = teams.teamOf(player).orElse(null);
        if (team == null) {
            World world = Bukkit.getWorld(plugin.getConfig().getString("world", "world"));
            if (world != null) {
                event.setRespawnLocation(teams.holdingLocation(world));
            }
            Bukkit.getScheduler().runTaskLater(plugin, () -> handleUntamed(player, true), 5L);
            return;
        }

        if (SafeIslandSpawn.teamBeaconDestroyed(team.id())) {
            Location perch = SafeIslandSpawn.spectatorPerch(player.getWorld(), team);
            if (perch != null) {
                event.setRespawnLocation(perch);
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    player.setGameMode(org.bukkit.GameMode.SPECTATOR);
                    player.sendMessage("§c队伍信标已毁——无法重生，已进入旁观。");
                }
            });
            return;
        }

        if (event.isBedSpawn() || event.isAnchorSpawn()) {
            Location bed = event.getRespawnLocation();
            if (bed != null && bed.getWorld() != null
                    && team.contains(bed.getX(), bed.getZ())
                    && SafeIslandSpawn.isSafeFeet(bed)) {
                SafeIslandSpawn.applyVanillaRespawnPoint(player, bed);
                return;
            }
        }

        Location safe = SafeIslandSpawn.find(plugin, player.getWorld(), team);
        if (safe != null) {
            event.setRespawnLocation(safe);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    SafeIslandSpawn.applyVanillaRespawnPoint(player, safe);
                }
            });
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clearGlass(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null) {
            return;
        }
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }
        Player player = event.getPlayer();
        if (plugin.isStreamObserver(player) || teams.teamOf(player).isPresent()) {
            return;
        }
        ensureGlassUnder(player);
    }

    private void handleUntamed(Player player, boolean openUi) {
        if (!player.isOnline()) {
            return;
        }
        if (plugin.isStreamObserver(player)) {
            clearGlass(player);
            return;
        }
        SkyTeam team = teams.teamOf(player).orElse(null);
        if (team != null) {
            clearGlass(player);
            if (SafeIslandSpawn.teamBeaconDestroyed(team.id())) {
                player.setGameMode(org.bukkit.GameMode.SPECTATOR);
                Location perch = SafeIslandSpawn.spectatorPerch(player.getWorld(), team);
                if (perch != null) {
                    player.teleport(perch);
                }
                return;
            }
            player.setGameMode(org.bukkit.GameMode.SURVIVAL);
            teams.applyIslandSpawn(player, team);
            return;
        }
        player.setGameMode(org.bukkit.GameMode.SURVIVAL);
        World world = Bukkit.getWorld(plugin.getConfig().getString("world", "world"));
        if (world == null) {
            return;
        }
        player.teleport(teams.holdingLocation(world));
        ensureGlassUnder(player);
        if (!openUi) {
            return;
        }
        if (!plugin.tutorial().hasCompleted(player)) {
            plugin.tutorial().openGate(player);
            return;
        }
        TeamSelectGUI.open(player, plugin);
        player.sendMessage("§e请点击对应颜色的混凝土加入队伍（加入后不可自行更换）");
    }

    public void ensureGlassUnder(Player player) {
        Block under = player.getLocation().getBlock().getRelative(BlockFace.DOWN);
        Block previous = glassPads.get(player.getUniqueId());
        if (previous != null && !previous.equals(under) && previous.getType() == Material.GLASS) {
            previous.setType(Material.AIR, false);
        }
        if (under.getType().isAir() || under.getType() == Material.GLASS) {
            under.setType(Material.GLASS, false);
        }
        glassPads.put(player.getUniqueId(), under);
    }

    public void clearGlass(Player player) {
        Block pad = glassPads.remove(player.getUniqueId());
        if (pad != null && pad.getType() == Material.GLASS) {
            pad.setType(Material.AIR, false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof TeamSelectGUI)) {
            return;
        }
        if (teams.teamOf(player).isPresent() || plugin.isStreamObserver(player)) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || teams.teamOf(player).isPresent() || plugin.isStreamObserver(player)) {
                return;
            }
            ensureGlassUnder(player);
            if (!plugin.tutorial().hasCompleted(player)) {
                plugin.tutorial().openGate(player);
            } else {
                TeamSelectGUI.open(player, plugin);
            }
        }, 2L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof TeamSelectGUI gui)) {
            return;
        }
        event.setCancelled(true);
        if (!plugin.tutorial().hasCompleted(player) && !player.hasPermission("skyciv.admin")) {
            player.closeInventory();
            plugin.tutorial().openGate(player);
            player.sendMessage("§c请先读完说明书再选队。");
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        ItemStack item = event.getCurrentItem();
        if (item == null || !item.hasItemMeta()) {
            return;
        }
        String id = item.getItemMeta().getPersistentDataContainer().get(gui.teamKey(), PersistentDataType.STRING);
        if (id == null) {
            return;
        }
        SkyTeam team = SkyTeam.byId(id);
        if (team == null) {
            return;
        }
        if (!teams.join(player, team, false)) {
            return;
        }
        player.closeInventory();
        TeamSelectGUI.refreshAllOpen(plugin);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof TeamSelectGUI) {
            event.setCancelled(true);
        }
    }
}
