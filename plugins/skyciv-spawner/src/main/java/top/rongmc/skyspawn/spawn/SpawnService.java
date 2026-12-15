package top.rongmc.skyspawn.spawn;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;
import top.rongmc.skyspawn.island.IslandManager;
import top.rongmc.skyspawn.island.TeamIsland;
import top.rongmc.skyspawn.loot.LootTableManager;
import top.rongmc.skyspawn.loot.LootTier;
import top.rongmc.skyspawn.loot.TreePalette;
import top.rongmc.skyspawn.structure.EndPortalRoomPlacer;
import top.rongmc.skyspawn.structure.TrialChamberPlacer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * AOneBlock-style magic block: break → regen at the same cell.
 * D3: dig N → elevate; dig another N at elevated → portal+library once.
 */
public final class SpawnService {
    private final SkyCivSpawnerPlugin plugin;
    private final IslandManager islands;
    private final LootTableManager loot;

    private String currentTierId = "basic";
    private int elevateAfter = 100;
    private int elevateYOffset = 40;
    private int portalAfterElevated = 100;
    private boolean elevateEnabled = false;
    private boolean enabled = true;
    private int collectiveDigs = 0;
    private int trialDigThreshold = 200;
    private boolean trialChamberPlaced = false;
    private double villagerChanceDeep = 0.05;
    private int mobEveryMin = 10;
    private int mobEveryMax = 20;
    private int day1HostileAfterDigs = 100;

    public SpawnService(SkyCivSpawnerPlugin plugin, IslandManager islands, LootTableManager loot) {
        this.plugin = plugin;
        this.islands = islands;
        this.loot = loot;
    }

    public void loadFromConfig() {
        currentTierId = plugin.getConfig().getString("default-tier", "basic");
        elevateAfter = plugin.getConfig().getInt("elevate-after-spawns", 100);
        elevateYOffset = plugin.getConfig().getInt("elevate-y-offset", 40);
        portalAfterElevated = plugin.getConfig().getInt("portal-after-elevated-spawns", 100);
        elevateEnabled = plugin.getConfig().getBoolean("elevate-enabled", false);
        enabled = plugin.getConfig().getBoolean("enabled", true);
        trialDigThreshold = plugin.getConfig().getInt("trial-chamber-collective-digs", 200);
        villagerChanceDeep = plugin.getConfig().getDouble("deep-villager-chance", 0.05);
        mobEveryMin = Math.max(1, plugin.getConfig().getInt("mob-every-digs-min", 10));
        mobEveryMax = Math.max(mobEveryMin, plugin.getConfig().getInt("mob-every-digs-max", 20));
        day1HostileAfterDigs = Math.max(0, plugin.getConfig().getInt("day1-hostile-after-digs", 100));
    }

    /** Restore digs / trial / tier / elevate flags from island-state.yml (after loadFromConfig). */
    public void loadRuntimeProgress(
            int collectiveDigs,
            boolean trialPlaced,
            String tierId,
            Boolean elevateEnabledSaved,
            Integer elevateAfterSaved,
            Integer elevateYOffsetSaved,
            Integer portalAfterSaved
    ) {
        this.collectiveDigs = Math.max(0, collectiveDigs);
        this.trialChamberPlaced = trialPlaced;
        if (tierId != null && !tierId.isBlank() && loot.get(tierId).isPresent()) {
            this.currentTierId = tierId;
        }
        if (elevateEnabledSaved != null) {
            this.elevateEnabled = elevateEnabledSaved;
        }
        if (elevateAfterSaved != null) {
            this.elevateAfter = Math.max(1, elevateAfterSaved);
        }
        if (elevateYOffsetSaved != null) {
            this.elevateYOffset = Math.max(0, elevateYOffsetSaved);
        }
        if (portalAfterSaved != null) {
            this.portalAfterElevated = Math.max(1, portalAfterSaved);
        }
    }

    public int collectiveDigs() {
        return collectiveDigs;
    }

    public boolean trialChamberPlaced() {
        return trialChamberPlaced;
    }

    public String currentTierId() {
        return currentTierId;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int elevateAfter() {
        return elevateAfter;
    }

    public int elevateYOffset() {
        return elevateYOffset;
    }

    public boolean elevateEnabled() {
        return elevateEnabled;
    }

    public void setTier(String tierId) {
        setTier(tierId, true);
    }

    public void setTier(String tierId, boolean announce) {
        if (loot.get(tierId).isEmpty()) {
            plugin.getLogger().warning("Unknown loot tier: " + tierId);
            return;
        }
        boolean changed = !tierId.equalsIgnoreCase(this.currentTierId);
        this.currentTierId = tierId;
        if (changed) {
            islands.saveState();
        }
        if (announce && changed) {
            Bukkit.broadcastMessage("§6[SkyCivSpawner] §f刷块档切换为 §e" + tierId);
        }
    }

    public void setElevateAfter(int elevateAfter) {
        this.elevateAfter = Math.max(1, elevateAfter);
    }

    public void setElevateYOffset(int elevateYOffset) {
        this.elevateYOffset = Math.max(0, elevateYOffset);
    }

    public void setPortalAfterElevated(int n) {
        this.portalAfterElevated = Math.max(1, n);
    }

    public int portalAfterElevated() {
        return portalAfterElevated;
    }

    public void setElevateEnabled(boolean elevateEnabled) {
        setElevateEnabled(elevateEnabled, true);
    }

    public void setElevateEnabled(boolean elevateEnabled, boolean announce) {
        boolean was = this.elevateEnabled;
        this.elevateEnabled = elevateEnabled;
        if (elevateEnabled) {
            if (announce && !was) {
                Bukkit.broadcastMessage("§6[SkyCivSpawner] §fD3 规则：挖满 " + elevateAfter
                        + " → 抬高 Y+" + elevateYOffset + "；再挖 " + portalAfterElevated
                        + " → 传送门+图书馆（每岛一次）");
            }
            for (TeamIsland island : islands.all()) {
                maybeElevate(island);
                tryPlacePortalLibrary(island);
            }
        }
        islands.saveState();
    }

    public void ensureMagicBlocks() {
        Material starter = Material.matchMaterial(
                plugin.getConfig().getString("starter-block", "GRASS_BLOCK"));
        if (starter == null || !starter.isBlock()) {
            starter = Material.GRASS_BLOCK;
        }
        for (TeamIsland island : islands.all()) {
            Location loc = island.magicLocation();
            if (loc == null) {
                continue;
            }
            Block block = loc.getBlock();
            if (block.getType().isAir() || block.getType() == Material.BEDROCK) {
                block.setType(starter, false);
            }
        }
    }

    public boolean forceSpawn(String islandId) {
        TeamIsland island = islands.get(islandId).orElse(null);
        if (island == null || !enabled) {
            return false;
        }
        Location loc = island.magicLocation();
        if (loc == null) {
            return false;
        }
        processBreak(island, loc.getBlock(), null, true);
        return true;
    }

    public void resetAllProgress() {
        for (TeamIsland island : islands.all()) {
            Location old = island.magicLocation();
            if (old != null && island.magicY() != island.baseY()) {
                old.getBlock().setType(Material.AIR, false);
            }
            island.resetProgress(island.baseY());
        }
        ensureMagicBlocks();
        islands.saveState();
        Bukkit.broadcastMessage("§6[SkyCivSpawner] §f各岛计数与魔法块已重置");
    }

    public BreakResult processBreak(TeamIsland island, Block block, Player player, boolean adminForce) {
        if (!enabled && !adminForce) {
            return BreakResult.ignored();
        }
        LootTier tier = loot.get(currentTierId).orElse(null);
        if (tier == null) {
            return BreakResult.ignored();
        }

        // Fluid solid dig on magic cell → tagged drop
        String fluidKind = plugin.fluids() != null ? plugin.fluids().kindAt(block) : null;
        if (fluidKind != null && player != null) {
            // cancel vanilla ice/magma drops; we'll drop tagged item via listener or here
        }

        // Cadence: one mob every N digs (default 10–20), not every weighted roll
        ensureMobSchedule(island);
        int upcoming = island.spawnCount() + 1;
        if (upcoming >= island.nextMobAtDig()) {
            EntityType mob = rollEligibleMob(island);
            island.setNextMobAtDig(upcoming + ThreadLocalRandom.current().nextInt(mobEveryMin, mobEveryMax + 1));
            if (mob != null) {
                afterSuccessfulBreak(island);
                return BreakResult.mob(mob);
            }
        }

        // D2 (deep, pre-elevate): 5% villager (still rare, outside cadence)
        if ("deep".equalsIgnoreCase(currentTierId) && !elevateEnabled
                && ThreadLocalRandom.current().nextDouble() < villagerChanceDeep) {
            afterSuccessfulBreak(island);
            return BreakResult.mob(EntityType.VILLAGER);
        }

        LootTier.Entry entry = tier.rollNonMob();
        switch (entry.kind()) {
            case MOB -> {
                // should not happen from rollNonMob
                scheduleRegen(island, block, player, Material.COBBLESTONE, null, null);
                afterSuccessfulBreak(island);
                return BreakResult.regen(fluidKind);
            }
            case TREE -> {
                scheduleTree(island, block, player);
                afterSuccessfulBreak(island);
                return BreakResult.regen(fluidKind);
            }
            case BLOCK -> {
                Material mat = entry.block() == null ? Material.STONE : entry.block();
                scheduleRegen(island, block, player, mat, null, null);
                afterSuccessfulBreak(island);
                return BreakResult.regen(fluidKind);
            }
            case CHEST -> {
                scheduleRegen(island, block, player, Material.CHEST, tier.rollChest(), null);
                afterSuccessfulBreak(island);
                return BreakResult.regen(fluidKind);
            }
            case STRUCTURE -> {
                scheduleRegen(island, block, player, Material.STONE, null, entry.structureId());
                afterSuccessfulBreak(island);
                return BreakResult.regen(fluidKind);
            }
            default -> {
                scheduleRegen(island, block, player, Material.GRASS_BLOCK, null, null);
                afterSuccessfulBreak(island);
                return BreakResult.regen(fluidKind);
            }
        }
    }

    /** After TNT / piston / fall emptied the magic cell — roll next loot into it. */
    public void regenAfterExternalClear(TeamIsland island) {
        if (island == null || !enabled) {
            return;
        }
        Location loc = island.magicLocation();
        if (loc == null) {
            return;
        }
        Block block = loc.getBlock();
        if (!block.getType().isAir()) {
            return; // still occupied (push failed / not destroyed)
        }
        BreakResult result = processBreak(island, block, null, true);
        if (result.isMob()) {
            if (block.getType().isAir()) {
                block.setType(Material.STONE, false);
                SupportPad.ensureUnderAfterPlace(block, Material.STONE);
            }
            spawnMobAbove(island, block, result.mob());
        }
    }

    public void spawnMobAbove(Block magicBlock, EntityType type) {
        TeamIsland island = islands.findByMagicBlock(magicBlock.getLocation()).orElse(null);
        spawnMobAbove(island, magicBlock, type);
    }

    public void spawnMobAbove(TeamIsland island, Block magicBlock, EntityType type) {
        if (type == null || !type.isSpawnable() || type == EntityType.ENDER_DRAGON) {
            return;
        }
        if (island != null && !maySpawnMob(island, type)) {
            return;
        }
        Location at = MobSpawnFinder.find(magicBlock, type);
        if (at == null) {
            if (magicBlock.getType().isAir()) {
                magicBlock.setType(Material.STONE, false);
                SupportPad.ensureUnderAfterPlace(magicBlock, Material.STONE);
            }
            at = magicBlock.getLocation().add(0.5, 1.01, 0.5);
        }
        var entity = at.getWorld().spawnEntity(at, type);
        MobSpawnFinder.unstickIfNeeded(entity, magicBlock);
        if (island != null) {
            noteBossSpawn(island, type);
        }
    }

    /**
     * D1: first N digs friendly only; then hostiles ok (dangerous still D2+).
     * D2+: dangerous ok. D3+/war: warden/wither with per-island cap 2.
     */
    public boolean maySpawnMob(TeamIsland island, EntityType type) {
        if (type == null || type == EntityType.ENDER_DRAGON) {
            return false;
        }
        boolean day1 = "basic".equalsIgnoreCase(currentTierId);
        if (day1 && MobCatalog.isDangerous(type)) {
            return false;
        }
        if (day1 && island != null && island.spawnCount() < day1HostileAfterDigs) {
            if (!MobCatalog.isFriendly(type)) {
                return false;
            }
        }
        if (MobCatalog.isLimitedBoss(type)) {
            if (!elevateEnabled && !"war".equalsIgnoreCase(currentTierId)) {
                return false;
            }
            if (island == null) {
                return false;
            }
            if (type == EntityType.WARDEN && island.wardenSpawns() >= 2) {
                return false;
            }
            if (type == EntityType.WITHER && island.witherSpawns() >= 2) {
                return false;
            }
        }
        return true;
    }

    private void ensureMobSchedule(TeamIsland island) {
        if (island.nextMobAtDig() > island.spawnCount()) {
            return;
        }
        int gap = ThreadLocalRandom.current().nextInt(mobEveryMin, mobEveryMax + 1);
        island.setNextMobAtDig(island.spawnCount() + gap);
    }

    private EntityType rollEligibleMob(TeamIsland island) {
        LootTier tier = loot.get(currentTierId).orElse(null);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (tier != null) {
            List<LootTier.Entry> pool = new ArrayList<>();
            int sum = 0;
            for (LootTier.Entry e : tier.mobEntries()) {
                if (maySpawnMob(island, e.mob())) {
                    pool.add(e);
                    sum += e.weight();
                }
            }
            if (sum > 0) {
                int ticket = rng.nextInt(sum);
                int acc = 0;
                for (LootTier.Entry e : pool) {
                    acc += e.weight();
                    if (ticket < acc) {
                        return e.mob();
                    }
                }
                return pool.getLast().mob();
            }
        }
        List<EntityType> fallback = new ArrayList<>();
        for (EntityType type : MobCatalog.allEggMobs()) {
            if (maySpawnMob(island, type)) {
                fallback.add(type);
            }
        }
        if (fallback.isEmpty()) {
            return null;
        }
        return fallback.get(rng.nextInt(fallback.size()));
    }

    private void noteBossSpawn(TeamIsland island, EntityType type) {
        if (type == EntityType.WARDEN) {
            island.incrementWardenSpawns();
            islands.saveState();
            Bukkit.broadcastMessage("§6[SkyCiv] §e" + island.id()
                    + " §f刷出坚守者 §7(" + island.wardenSpawns() + "/2)");
        } else if (type == EntityType.WITHER) {
            island.incrementWitherSpawns();
            islands.saveState();
            Bukkit.broadcastMessage("§6[SkyCiv] §e" + island.id()
                    + " §f刷出凋零 §7(" + island.witherSpawns() + "/2)");
        }
    }

    private void afterSuccessfulBreak(TeamIsland island) {
        boolean wasElevated = island.hasElevatedPhysically();
        island.incrementSpawnCount();
        if (elevateEnabled && wasElevated) {
            island.incrementPostElevateCount();
        }
        maybeElevate(island);
        if (elevateEnabled) {
            tryPlacePortalLibrary(island);
        }
        maybeTrialChamber();
        islands.saveState();
    }

    /** D2: all teams together dig N times → trial chambers at 0,0 + shared PvP. */
    private void maybeTrialChamber() {
        if (trialChamberPlaced) {
            return;
        }
        if (!"deep".equalsIgnoreCase(currentTierId) || elevateEnabled) {
            return;
        }
        collectiveDigs++;
        if (collectiveDigs < trialDigThreshold) {
            if (collectiveDigs == trialDigThreshold / 2 || collectiveDigs % 50 == 0) {
                Bukkit.broadcastMessage("§6[SkyCiv] §f全队合计挖掘 §e" + collectiveDigs
                        + "§8/§e" + trialDigThreshold + " §f— 达标后生成试炼密室");
            }
            return;
        }
        forcePlaceTrialChamber(false);
    }

    /** Admin / auto: fill stone → place → strip stone. Only marks placed on success. */
    public boolean forcePlaceTrialChamber(boolean force) {
        if (trialChamberPlaced && !force) {
            return false;
        }
        World world = Bukkit.getWorld(plugin.getConfig().getString("world", "world"));
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().getFirst();
        }
        int y = plugin.getConfig().getInt("trial-chamber-y", 24);
        boolean ok = TrialChamberPlacer.place(plugin, world, y);
        if (ok) {
            trialChamberPlaced = true;
            notifySharedPvpArena();
            islands.saveState();
        } else {
            plugin.getLogger().warning("Trial chamber place failed — flag not set, can retry");
        }
        return ok;
    }

    private void notifySharedPvpArena() {
        var schedule = Bukkit.getPluginManager().getPlugin("SkyCivSchedule");
        if (schedule == null || !schedule.isEnabled()) {
            return;
        }
        try {
            schedule.getClass().getMethod("enableSharedPvpArena").invoke(schedule);
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().warning("Failed to enable shared PvP arena: " + e.getMessage());
        }
    }

    private void maybeElevate(TeamIsland island) {
        if (!elevateEnabled || !island.isElevated(elevateAfter)) {
            return;
        }
        int targetY = island.baseY() + elevateYOffset;
        if (island.magicY() == targetY) {
            return;
        }
        Location oldLoc = island.magicLocation();
        Material carry = Material.GRASS_BLOCK;
        if (oldLoc != null) {
            Block old = oldLoc.getBlock();
            if (!old.getType().isAir()) {
                carry = old.getType();
            }
            if (plugin.fluids() != null) {
                plugin.fluids().unmark(old);
            }
            old.setType(Material.AIR, false);
        }
        island.setMagicY(targetY);
        Location neu = island.magicLocation();
        if (neu != null) {
            neu.getBlock().setType(carry.isAir() ? Material.GRASS_BLOCK : carry, false);
            SupportPad.ensureUnderAfterPlace(neu.getBlock(), neu.getBlock().getType());
        }
        Bukkit.broadcastMessage("§6[SkyCivSpawner] §e" + island.id()
                + " §f已挖满 " + elevateAfter + " 次，魔法块抬高至 Y=" + targetY
                + " §7（再挖 " + portalAfterElevated + " 次生成要塞）");
        notifyRespawnRefresh(island.id());
    }

    private void notifyRespawnRefresh(String teamId) {
        var schedule = Bukkit.getPluginManager().getPlugin("SkyCivSchedule");
        if (schedule == null || !schedule.isEnabled()) {
            return;
        }
        try {
            schedule.getClass().getMethod("refreshTeamRespawns", String.class).invoke(schedule, teamId);
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().fine("refreshTeamRespawns: " + e.getMessage());
        }
    }

    private void tryPlacePortalLibrary(TeamIsland island) {
        if (!elevateEnabled || island.portalRoomPlaced()) {
            return;
        }
        if (!island.hasElevatedPhysically()) {
            return;
        }
        if (island.postElevateCount() < portalAfterElevated) {
            return;
        }
        var anchorOpt = islands.randomIslandBlock(island);
        if (anchorOpt.isEmpty()) {
            return;
        }
        Location anchor = anchorOpt.get();
        int yOffset = plugin.getConfig().getInt("portal-y-offset", 40);
        int px = anchor.getBlockX();
        int py = anchor.getBlockY() + yOffset;
        int pz = anchor.getBlockZ();
        boolean ok = EndPortalRoomPlacer.place(anchor.getWorld(), px, py, pz);
        if (!ok) {
            plugin.getLogger().warning("Failed portal+library on " + island.id());
            return;
        }
        island.setPortalRoomPlaced(true);
        Bukkit.broadcastMessage("§6[SkyCivSpawner] §e" + island.id()
                + " §f抬高后再挖满 " + portalAfterElevated
                + " 次：传送门房间 + 图书馆 已生成（每岛一次）。");
    }

    private void scheduleTree(TeamIsland island, Block block, Player player) {
        liftPlayer(player, block);
        if (plugin.fluids() != null) {
            plugin.fluids().unmark(block);
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            Location magic = island.magicLocation();
            Block target = magic != null ? magic.getBlock() : block;
            // Lift standing players again before big generateTree
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getWorld().equals(target.getWorld())
                        && p.getLocation().distanceSquared(target.getLocation()) < 16) {
                    liftPlayer(p, target);
                }
            }
            TreePalette.growAt(target);
        });
    }

    private void scheduleRegen(
            TeamIsland island,
            Block block,
            Player player,
            Material material,
            LootTier.ChestTemplate chest,
            String structureId
    ) {
        liftPlayer(player, block);
        if (plugin.fluids() != null) {
            plugin.fluids().unmark(block);
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            Location magic = island.magicLocation();
            Block target = magic != null ? magic.getBlock() : block;
            if (structureId != null && !structureId.isBlank()) {
                placeStructure(target.getLocation(), structureId);
                if (target.getType().isAir()) {
                    target.setType(Material.STONE, false);
                }
                return;
            }
            if (plugin.fluids() != null && plugin.fluids().kindForLoot(material) != null) {
                plugin.fluids().placeSolidFromLoot(target, material);
            } else {
                target.setType(material == null ? Material.STONE : material, false);
                if (Tag.LEAVES.isTagged(target.getType()) && target.getBlockData() instanceof Leaves leaves) {
                    leaves.setPersistent(true);
                    target.setBlockData(leaves, false);
                }
            }
            SupportPad.ensureUnderAfterPlace(target, target.getType());
            if (chest != null && target.getType() == Material.CHEST) {
                fillChest(target, chest);
            }
        });
    }

    private void liftPlayer(Player player, Block block) {
        if (player == null) {
            return;
        }
        Location playerLoc = player.getLocation();
        if (playerLoc.getBlock().equals(block)) {
            double delta = 1 - (playerLoc.getY() - block.getY());
            player.teleport(playerLoc.add(new Vector(0, Math.max(delta, 0.1), 0)));
            player.setVelocity(new Vector(0, 0, 0));
        } else if (playerLoc.getBlock().equals(block.getRelative(BlockFace.UP))) {
            player.teleport(playerLoc);
            player.setVelocity(new Vector(0, 0, 0));
        }
    }

    private void placeStructure(Location loc, String structureId) {
        if (structureId == null) {
            return;
        }
        if (structureId.equals("end_portal_room") || structureId.equals("portal_room")
                || structureId.equals("stronghold")) {
            EndPortalRoomPlacer.place(loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
            return;
        }
        plugin.getLogger().warning("Unknown structure id: " + structureId);
    }

    private void fillChest(Block block, LootTier.ChestTemplate template) {
        if (!(block.getState() instanceof Chest chest)) {
            return;
        }
        Inventory inv = chest.getBlockInventory();
        inv.clear();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (LootTier.ChestItem item : template.items()) {
            int amount = rng.nextInt(item.minAmount(), item.maxAmount() + 1);
            int slot = rng.nextInt(Math.min(template.slots(), inv.getSize()));
            ItemStack stack = new ItemStack(item.material(), amount);
            if (inv.getItem(slot) == null) {
                inv.setItem(slot, stack);
            } else {
                inv.addItem(stack);
            }
        }
    }

    public void resyncClient(Player player, Block block) {
        if (player == null) {
            return;
        }
        BlockData data = block.getBlockData();
        player.sendBlockChange(block.getLocation(), data);
    }

    public String statusText() {
        StringBuilder sb = new StringBuilder();
        sb.append("§6=== SkyCivSpawner (OneBlock) ===\n");
        sb.append("§7启用: ").append(enabled ? "§a是" : "§c否").append('\n');
        sb.append("§7档位: §f").append(currentTierId).append('\n');
        sb.append("§7D3: ").append(elevateEnabled ? "§a开" : "§c关")
                .append(" §8(挖").append(elevateAfter).append("↑Y+")
                .append(elevateYOffset).append(" 再挖").append(portalAfterElevated).append("→要塞)\n");
        for (TeamIsland island : islands.all()) {
            sb.append("§8· §f").append(island.id())
                    .append(" §7dig=§f").append(island.spawnCount())
                    .append(" §7post↑=§f").append(island.postElevateCount())
                    .append(" §7Y=§f").append(island.magicY())
                    .append(island.hasElevatedPhysically() ? " §a[抬高]" : " §7[地面]")
                    .append(island.portalRoomPlaced() ? " §d[要塞已生成]" : "")
                    .append('\n');
        }
        return sb.toString().trim();
    }

    public record BreakResult(Kind kind, EntityType mob, String brokenFluidKind) {
        public enum Kind { IGNORED, REGEN, MOB }

        public static BreakResult ignored() {
            return new BreakResult(Kind.IGNORED, null, null);
        }

        public static BreakResult regen(String fluidKind) {
            return new BreakResult(Kind.REGEN, null, fluidKind);
        }

        public static BreakResult mob(EntityType type) {
            return new BreakResult(Kind.MOB, type, null);
        }

        public boolean isMob() {
            return kind == Kind.MOB;
        }

        public boolean handled() {
            return kind != Kind.IGNORED;
        }
    }
}
