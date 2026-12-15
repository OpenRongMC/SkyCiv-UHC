package top.rongmc.skyspawn.island;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

public final class IslandManager {
    private final SkyCivSpawnerPlugin plugin;
    private final Map<String, TeamIsland> islands = new LinkedHashMap<>();
    private File stateFile;

    public IslandManager(SkyCivSpawnerPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        islands.clear();
        File file = new File(plugin.getDataFolder(), "islands.yml");
        FileConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("islands");
        if (root == null) {
            plugin.getLogger().warning("islands.yml has no islands section");
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection sec = root.getConfigurationSection(id);
            if (sec == null) {
                continue;
            }
            String world = sec.getString("world", "world");
            double x = sec.getDouble("center.x", 0);
            double y = sec.getDouble("center.y", 64);
            double z = sec.getDouble("center.z", 0);
            int radius = sec.getInt("radius", 32);
            int baseY = sec.getInt("base-y", (int) y);
            islands.put(id, new TeamIsland(id, world, x, y, z, radius, baseY));
        }

        stateFile = new File(plugin.getDataFolder(), "island-state.yml");
        loadIslandProgress();
        plugin.getLogger().info("Loaded " + islands.size() + " team islands");
    }

    /** Dig counts / magic Y / portals — safe anytime after islands exist. */
    private void loadIslandProgress() {
        if (stateFile == null || !stateFile.exists()) {
            return;
        }
        FileConfiguration state = YamlConfiguration.loadConfiguration(stateFile);
        ConfigurationSection counts = state.getConfigurationSection("counts");
        if (counts != null) {
            for (String id : counts.getKeys(false)) {
                TeamIsland island = islands.get(id);
                if (island != null) {
                    island.setSpawnCount(counts.getInt(id, 0));
                }
            }
        }
        ConfigurationSection post = state.getConfigurationSection("post-elevate-counts");
        if (post != null) {
            for (String id : post.getKeys(false)) {
                TeamIsland island = islands.get(id);
                if (island != null) {
                    island.setPostElevateCount(post.getInt(id, 0));
                }
            }
        }
        ConfigurationSection d4 = state.getConfigurationSection("d4-counts");
        if (d4 != null) {
            for (String id : d4.getKeys(false)) {
                TeamIsland island = islands.get(id);
                if (island != null && island.postElevateCount() == 0) {
                    island.setPostElevateCount(d4.getInt(id, 0));
                }
            }
        }
        ConfigurationSection portals = state.getConfigurationSection("portal-room-placed");
        if (portals != null) {
            for (String id : portals.getKeys(false)) {
                TeamIsland island = islands.get(id);
                if (island != null) {
                    island.setPortalRoomPlaced(portals.getBoolean(id, false));
                }
            }
        }
        ConfigurationSection magicYs = state.getConfigurationSection("magic-y");
        if (magicYs != null) {
            for (String id : magicYs.getKeys(false)) {
                TeamIsland island = islands.get(id);
                if (island != null) {
                    island.setMagicY(magicYs.getInt(id, island.baseY()));
                }
            }
        }
        ConfigurationSection wardens = state.getConfigurationSection("warden-spawns");
        if (wardens != null) {
            for (String id : wardens.getKeys(false)) {
                TeamIsland island = islands.get(id);
                if (island != null) {
                    island.setWardenSpawns(wardens.getInt(id, 0));
                }
            }
        }
        ConfigurationSection withers = state.getConfigurationSection("wither-spawns");
        if (withers != null) {
            for (String id : withers.getKeys(false)) {
                TeamIsland island = islands.get(id);
                if (island != null) {
                    island.setWitherSpawns(withers.getInt(id, 0));
                }
            }
        }
        ConfigurationSection nextMobs = state.getConfigurationSection("next-mob-at-dig");
        if (nextMobs != null) {
            for (String id : nextMobs.getKeys(false)) {
                TeamIsland island = islands.get(id);
                if (island != null) {
                    island.setNextMobAtDig(nextMobs.getInt(id, 0));
                }
            }
        }
    }

    /**
     * Tier / elevate / trial flags — must run AFTER {@code SpawnService.loadFromConfig()}.
     */
    public void loadSpawnerRuntime() {
        if (stateFile == null) {
            stateFile = new File(plugin.getDataFolder(), "island-state.yml");
        }
        if (!stateFile.exists() || plugin.spawner() == null) {
            return;
        }
        FileConfiguration state = YamlConfiguration.loadConfiguration(stateFile);
        plugin.spawner().loadRuntimeProgress(
                state.getInt("collective-digs", 0),
                state.getBoolean("trial-chamber-placed", false),
                state.getString("current-tier"),
                state.contains("elevate-enabled") ? state.getBoolean("elevate-enabled") : null,
                state.contains("elevate-after") ? state.getInt("elevate-after") : null,
                state.contains("elevate-y-offset") ? state.getInt("elevate-y-offset") : null,
                state.contains("portal-after-elevated") ? state.getInt("portal-after-elevated") : null
        );
        plugin.getLogger().info("Restored spawner runtime: tier=" + plugin.spawner().currentTierId()
                + " elevate=" + plugin.spawner().elevateEnabled()
                + " digs=" + plugin.spawner().collectiveDigs()
                + " trial=" + plugin.spawner().trialChamberPlaced());
    }

    public void saveState() {
        if (stateFile == null) {
            stateFile = new File(plugin.getDataFolder(), "island-state.yml");
        }
        FileConfiguration state = new YamlConfiguration();
        for (TeamIsland island : islands.values()) {
            state.set("counts." + island.id(), island.spawnCount());
            state.set("post-elevate-counts." + island.id(), island.postElevateCount());
            state.set("portal-room-placed." + island.id(), island.portalRoomPlaced());
            state.set("magic-y." + island.id(), island.magicY());
            state.set("warden-spawns." + island.id(), island.wardenSpawns());
            state.set("wither-spawns." + island.id(), island.witherSpawns());
            state.set("next-mob-at-dig." + island.id(), island.nextMobAtDig());
        }
        if (plugin.spawner() != null) {
            state.set("collective-digs", plugin.spawner().collectiveDigs());
            state.set("trial-chamber-placed", plugin.spawner().trialChamberPlaced());
            state.set("current-tier", plugin.spawner().currentTierId());
            state.set("elevate-enabled", plugin.spawner().elevateEnabled());
            state.set("elevate-after", plugin.spawner().elevateAfter());
            state.set("elevate-y-offset", plugin.spawner().elevateYOffset());
            state.set("portal-after-elevated", plugin.spawner().portalAfterElevated());
        }
        if (plugin.fluids() != null) {
            for (var e : plugin.fluids().exportMarks().entrySet()) {
                state.set("fluid-marks." + e.getKey(), e.getValue());
            }
        }
        try {
            state.save(stateFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save island-state.yml", e);
        }
    }

    public void loadFluidMarks() {
        if (stateFile == null || !stateFile.exists() || plugin.fluids() == null) {
            return;
        }
        FileConfiguration state = YamlConfiguration.loadConfiguration(stateFile);
        ConfigurationSection sec = state.getConfigurationSection("fluid-marks");
        if (sec != null) {
            plugin.fluids().loadMarks(sec.getValues(false));
        }
    }

    public Collection<TeamIsland> all() {
        return Collections.unmodifiableCollection(islands.values());
    }

    public Optional<TeamIsland> get(String id) {
        return Optional.ofNullable(islands.get(id));
    }

    public Optional<TeamIsland> findByMagicBlock(Location loc) {
        if (loc == null) {
            return Optional.empty();
        }
        for (TeamIsland island : islands.values()) {
            if (island.isMagicBlock(loc)) {
                return Optional.of(island);
            }
        }
        return Optional.empty();
    }

    public Optional<Location> randomIslandBlock(TeamIsland island) {
        World world = Bukkit.getWorld(island.worldName());
        if (world == null) {
            return Optional.empty();
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double angle = rng.nextDouble(0, Math.PI * 2);
        double dist = Math.sqrt(rng.nextDouble()) * Math.max(1, island.radius());
        int x = (int) Math.floor(island.centerX() + Math.cos(angle) * dist);
        int z = (int) Math.floor(island.centerZ() + Math.sin(angle) * dist);
        int y = island.magicY();
        for (int dy = 8; dy >= -16; dy--) {
            int ty = y + dy;
            if (ty < world.getMinHeight() + 1 || ty >= world.getMaxHeight() - 1) {
                continue;
            }
            if (world.getBlockAt(x, ty, z).getType().isSolid()) {
                return Optional.of(new Location(world, x, ty, z));
            }
        }
        return Optional.of(new Location(world, x, island.magicY(), z));
    }
}
