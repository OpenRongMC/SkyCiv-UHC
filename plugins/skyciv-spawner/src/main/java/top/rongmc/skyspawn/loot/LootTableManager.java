package top.rongmc.skyspawn.loot;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;
import top.rongmc.skyspawn.spawn.MobCatalog;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;

public final class LootTableManager {
    private final SkyCivSpawnerPlugin plugin;
    private final Map<String, LootTier> tiers = new LinkedHashMap<>();

    public LootTableManager(SkyCivSpawnerPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        tiers.clear();
        File dir = new File(plugin.getDataFolder(), "tiers");
        if (!dir.isDirectory()) {
            plugin.getLogger().warning("tiers/ missing");
            return;
        }
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            try {
                LootTier tier = loadTierFile(file);
                tiers.put(tier.id(), tier);
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Failed to load " + file.getName(), e);
            }
        }
        plugin.getLogger().info("Loaded loot tiers: " + tiers.keySet());
    }

    private LootTier loadTierFile(File file) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String id = yaml.getString("id", file.getName().replace(".yml", ""));
        String name = yaml.getString("name", id);
        Integer intervalOverride = yaml.contains("interval-ticks") ? yaml.getInt("interval-ticks") : null;

        List<LootTier.Entry> entries = new ArrayList<>();
        ConfigurationSection blocks = yaml.getConfigurationSection("blocks");
        if (blocks != null) {
            for (String key : blocks.getKeys(false)) {
                int w = blocks.getInt(key, 0);
                if (w <= 0) {
                    continue;
                }
                if (key.equalsIgnoreCase("TREE") || key.equalsIgnoreCase("TREES")) {
                    entries.add(LootTier.Entry.tree(w));
                    continue;
                }
                Material mat = Material.matchMaterial(key);
                if (mat == null || !mat.isBlock()) {
                    plugin.getLogger().warning("[" + id + "] unknown block: " + key);
                    continue;
                }
                entries.add(LootTier.Entry.block(mat, w));
            }
        }

        ConfigurationSection mobs = yaml.getConfigurationSection("mobs");
        Set<EntityType> listed = new HashSet<>();
        if (mobs != null) {
            for (String key : mobs.getKeys(false)) {
                EntityType type;
                try {
                    type = EntityType.valueOf(key.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    plugin.getLogger().warning("[" + id + "] unknown mob: " + key);
                    continue;
                }
                int w = mobs.getInt(key, 0);
                if (w > 0) {
                    entries.add(LootTier.Entry.mob(type, w));
                    listed.add(type);
                }
            }
        }

        // Auto-include every spawn-egg creature (except dragon) so pools stay rich
        boolean expand = yaml.getBoolean("expand-egg-mobs", true);
        int eggWeight = yaml.getInt("egg-mob-weight", 8);
        if (expand && eggWeight > 0) {
            for (EntityType type : MobCatalog.allEggMobs()) {
                if (listed.contains(type)) {
                    continue;
                }
                entries.add(LootTier.Entry.mob(type, eggWeight));
            }
            plugin.getLogger().info("[" + id + "] expanded egg mobs +"
                    + (MobCatalog.allEggMobs().size() - listed.size()) + " @ weight " + eggWeight);
        }

        ConfigurationSection structures = yaml.getConfigurationSection("structures");
        if (structures != null) {
            for (String key : structures.getKeys(false)) {
                int w = structures.getInt(key, 0);
                if (w > 0) {
                    entries.add(LootTier.Entry.structure(key.toLowerCase(Locale.ROOT), w));
                }
            }
        }

        int chestWeight = yaml.getInt("chest-weight", 0);
        List<LootTier.ChestTemplate> chests = new ArrayList<>();
        ConfigurationSection chestsSec = yaml.getConfigurationSection("chests");
        if (chestsSec != null) {
            for (String chestId : chestsSec.getKeys(false)) {
                ConfigurationSection c = chestsSec.getConfigurationSection(chestId);
                if (c == null) {
                    continue;
                }
                List<LootTier.ChestItem> items = new ArrayList<>();
                List<?> rawItems = c.getList("items");
                if (rawItems != null) {
                    for (Object o : rawItems) {
                        if (!(o instanceof Map<?, ?> map)) {
                            continue;
                        }
                        String matName = String.valueOf(map.get("material"));
                        Material mat = Material.matchMaterial(matName);
                        if (mat == null) {
                            continue;
                        }
                        int min = intFrom(map.get("min"), 1);
                        int max = intFrom(map.get("max"), min);
                        items.add(new LootTier.ChestItem(mat, min, Math.max(min, max)));
                    }
                }
                int slots = c.getInt("slots", 27);
                chests.add(new LootTier.ChestTemplate(chestId, items, slots));
            }
        }
        if (chestWeight > 0 && !chests.isEmpty()) {
            entries.add(LootTier.Entry.chest(chestWeight));
        }

        return new LootTier(id, name, entries, chests, intervalOverride);
    }

    private static int intFrom(Object o, int def) {
        if (o instanceof Number n) {
            return n.intValue();
        }
        if (o == null) {
            return def;
        }
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public Optional<LootTier> get(String id) {
        return Optional.ofNullable(tiers.get(id));
    }

    public Map<String, LootTier> all() {
        return Collections.unmodifiableMap(tiers);
    }
}
