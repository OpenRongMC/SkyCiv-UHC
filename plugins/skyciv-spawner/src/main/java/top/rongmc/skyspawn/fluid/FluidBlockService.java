package top.rongmc.skyspawn.fluid;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import top.rongmc.skyspawn.SkyCivSpawnerPlugin;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WATER → ICE (tagged), LAVA → MAGMA_BLOCK (tagged).
 * Tagged items place back as the fluid. PDC is for resource-pack CustomModelData hooks.
 */
public final class FluidBlockService {
    public static final String KIND_WATER = "water";
    public static final String KIND_LAVA = "lava";

    private final SkyCivSpawnerPlugin plugin;
    private final NamespacedKey kindKey;
    private final NamespacedKey blockMarkKey;
    /** World|x|y|z → kind */
    private final Set<String> marked = ConcurrentHashMap.newKeySet();

    public FluidBlockService(SkyCivSpawnerPlugin plugin) {
        this.plugin = plugin;
        this.kindKey = new NamespacedKey(plugin, "fluid_kind");
        this.blockMarkKey = new NamespacedKey(plugin, "fluid_block");
    }

    public NamespacedKey kindKey() {
        return kindKey;
    }

    /** If loot rolled a fluid, return the solid stand-in to place in-world. */
    public Material solidForLoot(Material rolled) {
        if (rolled == Material.WATER || rolled == Material.WATER_CAULDRON) {
            return Material.ICE;
        }
        if (rolled == Material.LAVA || rolled == Material.LAVA_CAULDRON) {
            return Material.MAGMA_BLOCK;
        }
        return rolled;
    }

    public String kindForLoot(Material rolled) {
        if (rolled == Material.WATER || rolled == Material.WATER_CAULDRON) {
            return KIND_WATER;
        }
        if (rolled == Material.LAVA || rolled == Material.LAVA_CAULDRON) {
            return KIND_LAVA;
        }
        return null;
    }

    public void mark(Block block, String kind) {
        if (block == null || kind == null) {
            return;
        }
        marked.add(key(block));
        // Also stamp chunk PDC lightly via config save on disable; in-memory is enough for session
    }

    public boolean isMarked(Block block) {
        return block != null && marked.contains(key(block));
    }

    public String kindAt(Block block) {
        if (!isMarked(block)) {
            return null;
        }
        Material t = block.getType();
        if (t == Material.ICE || t == Material.PACKED_ICE || t == Material.BLUE_ICE) {
            return KIND_WATER;
        }
        if (t == Material.MAGMA_BLOCK) {
            return KIND_LAVA;
        }
        return null;
    }

    public void unmark(Block block) {
        if (block != null) {
            marked.remove(key(block));
        }
    }

    public ItemStack createDrop(String kind) {
        Material mat = KIND_LAVA.equals(kind) ? Material.MAGMA_BLOCK : Material.ICE;
        ItemStack stack = new ItemStack(mat, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(kindKey, PersistentDataType.STRING, kind);
            int cmd = KIND_LAVA.equals(kind)
                    ? plugin.getConfig().getInt("fluid.lava-custom-model-data", 1002)
                    : plugin.getConfig().getInt("fluid.water-custom-model-data", 1001);
            meta.setCustomModelData(cmd);
            if (KIND_LAVA.equals(kind)) {
                meta.setDisplayName("§6岩浆源 §8(放置→岩浆)");
                meta.setLore(List.of("§7带 SkyCiv 流体标签", "§7放下后变为岩浆"));
            } else {
                meta.setDisplayName("§b水源冰 §8(放置→水)");
                meta.setLore(List.of("§7带 SkyCiv 流体标签", "§7放下后变为水"));
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public String kindOfItem(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        return stack.getItemMeta().getPersistentDataContainer().get(kindKey, PersistentDataType.STRING);
    }

    public Material fluidMaterial(String kind) {
        if (KIND_LAVA.equalsIgnoreCase(kind)) {
            return Material.LAVA;
        }
        return Material.WATER;
    }

    public void placeSolidFromLoot(Block block, Material lootMaterial) {
        String kind = kindForLoot(lootMaterial);
        Material solid = solidForLoot(lootMaterial);
        block.setType(solid, false);
        if (kind != null) {
            mark(block, kind);
        }
    }

    private static String key(Block b) {
        return b.getWorld().getName() + '|' + b.getX() + '|' + b.getY() + '|' + b.getZ();
    }

    public void loadMarks(Map<String, Object> raw) {
        marked.clear();
        if (raw == null) {
            return;
        }
        for (String k : raw.keySet()) {
            marked.add(k);
        }
    }

    public Map<String, Boolean> exportMarks() {
        Map<String, Boolean> out = new ConcurrentHashMap<>();
        for (String k : marked) {
            out.put(k, true);
        }
        return out;
    }
}
