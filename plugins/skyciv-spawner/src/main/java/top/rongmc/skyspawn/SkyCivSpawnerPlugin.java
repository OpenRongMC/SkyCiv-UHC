package top.rongmc.skyspawn;

import org.bukkit.plugin.java.JavaPlugin;
import top.rongmc.skyspawn.command.SkySpawnCommand;
import top.rongmc.skyspawn.fluid.FluidBlockListener;
import top.rongmc.skyspawn.fluid.FluidBlockService;
import top.rongmc.skyspawn.island.IslandManager;
import top.rongmc.skyspawn.island.IslandPadder;
import top.rongmc.skyspawn.loot.LootTableManager;
import top.rongmc.skyspawn.spawn.MagicBlockListener;
import top.rongmc.skyspawn.spawn.MagicBlockProtect;
import top.rongmc.skyspawn.spawn.SpawnService;

public final class SkyCivSpawnerPlugin extends JavaPlugin {
    private IslandManager islandManager;
    private LootTableManager lootTableManager;
    private SpawnService spawnService;
    private FluidBlockService fluidBlockService;
    private MagicBlockProtect protect;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("islands.yml", false);
        saveResource("tiers/basic.yml", false);
        saveResource("tiers/deep.yml", false);
        saveResource("tiers/war.yml", false);

        islandManager = new IslandManager(this);
        lootTableManager = new LootTableManager(this);
        spawnService = new SpawnService(this, islandManager, lootTableManager);
        fluidBlockService = new FluidBlockService(this);
        protect = new MagicBlockProtect(this);

        islandManager.load();
        islandManager.loadFluidMarks();
        lootTableManager.load();
        spawnService.loadFromConfig();
        islandManager.loadSpawnerRuntime();

        getServer().getPluginManager().registerEvents(new MagicBlockListener(this), this);
        getServer().getPluginManager().registerEvents(protect, this);
        getServer().getPluginManager().registerEvents(new FluidBlockListener(this, fluidBlockService), this);

        var cmd = getCommand("skyspawn");
        if (cmd != null) {
            var executor = new SkySpawnCommand(this);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        getServer().getScheduler().runTaskLater(this, () -> {
            if (getConfig().getBoolean("auto-place-magic-blocks", true)) {
                int n = IslandPadder.padAll(this, islandManager);
                getLogger().info("Placed " + n + " OneBlock magic cells");
            } else {
                spawnService.ensureMagicBlocks();
            }
        }, 40L);

        getServer().getScheduler().runTaskTimer(this, () -> protect.repairAirMagicBlocks(), 100L, 100L);
        getLogger().info("SkyCivSpawner enabled (AOneBlock). Tier=" + spawnService.currentTierId());
    }

    @Override
    public void onDisable() {
        if (islandManager != null) {
            islandManager.saveState();
        }
    }

    public void reloadAll() {
        reloadConfig();
        islandManager.load();
        islandManager.loadFluidMarks();
        lootTableManager.load();
        spawnService.loadFromConfig();
        islandManager.loadSpawnerRuntime();
        spawnService.ensureMagicBlocks();
        getLogger().info("Reloaded SkyCivSpawner");
    }

    public IslandManager islands() {
        return islandManager;
    }

    public LootTableManager loot() {
        return lootTableManager;
    }

    public SpawnService spawner() {
        return spawnService;
    }

    public FluidBlockService fluids() {
        return fluidBlockService;
    }

    public void applyScheduleHints(String lootTier, Integer elevateAfter, Integer elevateYOffset, Boolean elevateEnabled) {
        applyScheduleHints(lootTier, elevateAfter, elevateYOffset, elevateEnabled, true);
    }

    public void applyScheduleHints(
            String lootTier,
            Integer elevateAfter,
            Integer elevateYOffset,
            Boolean elevateEnabled,
            boolean announce
    ) {
        if (lootTier != null && !lootTier.isBlank()) {
            spawnService.setTier(lootTier, announce);
        }
        if (elevateAfter != null) {
            spawnService.setElevateAfter(elevateAfter);
        }
        if (elevateYOffset != null) {
            spawnService.setElevateYOffset(elevateYOffset);
        }
        if (elevateEnabled != null) {
            spawnService.setElevateEnabled(elevateEnabled, announce);
        }
        int portalAfter = getConfig().getInt("portal-after-elevated-spawns", 100);
        spawnService.setPortalAfterElevated(portalAfter);
        islandManager.saveState();
    }
}
