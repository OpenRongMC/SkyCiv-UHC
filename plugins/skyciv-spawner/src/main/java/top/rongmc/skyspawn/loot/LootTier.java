package top.rongmc.skyspawn.loot;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Weighted pool: blocks + TREE + mobs + chests + structures.
 */
public final class LootTier {
    public enum Kind { BLOCK, TREE, MOB, CHEST, STRUCTURE }

    public record Entry(Kind kind, Material block, EntityType mob, String chestId, String structureId, int weight) {
        public static Entry block(Material mat, int weight) {
            return new Entry(Kind.BLOCK, mat, null, null, null, weight);
        }

        public static Entry tree(int weight) {
            return new Entry(Kind.TREE, Material.OAK_LOG, null, null, null, weight);
        }

        public static Entry mob(EntityType type, int weight) {
            return new Entry(Kind.MOB, Material.STONE, type, null, null, weight);
        }

        public static Entry chest(int weight) {
            return new Entry(Kind.CHEST, Material.CHEST, null, "pool", null, weight);
        }

        public static Entry structure(String id, int weight) {
            return new Entry(Kind.STRUCTURE, Material.END_PORTAL_FRAME, null, null, id, weight);
        }
    }

    public record ChestItem(Material material, int minAmount, int maxAmount) {}

    public record ChestTemplate(String id, List<ChestItem> items, int slots) {}

    private final String id;
    private final String name;
    private final List<Entry> entries;
    private final List<ChestTemplate> chests;
    private final int totalWeight;
    private final Integer intervalTicksOverride;

    public LootTier(String id, String name, List<Entry> entries, List<ChestTemplate> chests, Integer intervalTicksOverride) {
        this.id = id;
        this.name = name;
        this.entries = List.copyOf(entries);
        this.chests = List.copyOf(chests);
        this.intervalTicksOverride = intervalTicksOverride;
        int sum = 0;
        for (Entry e : entries) {
            sum += Math.max(0, e.weight());
        }
        this.totalWeight = sum;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public int totalWeight() {
        return totalWeight;
    }

    public List<ChestTemplate> chests() {
        return chests;
    }

    public Integer intervalTicksOverride() {
        return intervalTicksOverride;
    }

    public Entry roll() {
        if (entries.isEmpty() || totalWeight <= 0) {
            return Entry.block(Material.GRASS_BLOCK, 1);
        }
        int ticket = ThreadLocalRandom.current().nextInt(totalWeight);
        int acc = 0;
        for (Entry e : entries) {
            acc += Math.max(0, e.weight());
            if (ticket < acc) {
                return e;
            }
        }
        return entries.getLast();
    }

    /** Dig loot without mobs — mobs are granted on a separate dig cadence. */
    public Entry rollNonMob() {
        int sum = 0;
        for (Entry e : entries) {
            if (e.kind() != Kind.MOB) {
                sum += Math.max(0, e.weight());
            }
        }
        if (sum <= 0) {
            return Entry.block(Material.GRASS_BLOCK, 1);
        }
        int ticket = ThreadLocalRandom.current().nextInt(sum);
        int acc = 0;
        for (Entry e : entries) {
            if (e.kind() == Kind.MOB) {
                continue;
            }
            acc += Math.max(0, e.weight());
            if (ticket < acc) {
                return e;
            }
        }
        return Entry.block(Material.STONE, 1);
    }

    public List<Entry> mobEntries() {
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries) {
            if (e.kind() == Kind.MOB && e.mob() != null && e.weight() > 0) {
                out.add(e);
            }
        }
        return out;
    }

    /** Resolve TREE is unused for placement — full trees go through TreePalette.growAt. */
    public static Material resolveBlock(Entry entry) {
        if (entry.kind() == Kind.TREE) {
            return TreePalette.rollSpecies().log();
        }
        return entry.block() == null ? Material.STONE : entry.block();
    }

    public ChestTemplate rollChest() {
        if (chests.isEmpty()) {
            return new ChestTemplate("empty", List.of(new ChestItem(Material.BREAD, 1, 3)), 9);
        }
        return chests.get(ThreadLocalRandom.current().nextInt(chests.size()));
    }

    public List<Entry> entriesView() {
        return Collections.unmodifiableList(entries);
    }

    public static List<Entry> mutableEntries() {
        return new ArrayList<>();
    }

    public static List<ChestTemplate> mutableChests() {
        return new ArrayList<>();
    }
}
