package top.rongmc.skyspawn.spawn;

import org.bukkit.Material;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Ambient;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Monster;
import org.bukkit.entity.WaterMob;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Spawn-egg creatures (except ender dragon), split by day danger / friendliness.
 */
public final class MobCatalog {
    private MobCatalog() {}

    /** High-threat: only from D2 (deep+) onward. */
    public static final Set<EntityType> DANGEROUS = EnumSet.of(
            EntityType.VINDICATOR,
            EntityType.EVOKER,
            EntityType.PILLAGER,
            EntityType.RAVAGER,
            EntityType.PIGLIN_BRUTE,
            EntityType.WITHER_SKELETON,
            EntityType.BLAZE,
            EntityType.GHAST,
            EntityType.HOGLIN,
            EntityType.ZOGLIN,
            EntityType.ELDER_GUARDIAN,
            EntityType.WARDEN,
            EntityType.WITHER,
            EntityType.ILLUSIONER
    );

    /** D3+ only, capped per island. */
    public static final Set<EntityType> LIMITED_BOSSES = EnumSet.of(
            EntityType.WARDEN,
            EntityType.WITHER
    );

    private static final List<EntityType> ALL_EGG_MOBS = new ArrayList<>();

    static {
        for (EntityType type : EntityType.values()) {
            if (type == EntityType.ENDER_DRAGON) {
                continue;
            }
            if (!type.isSpawnable() || !type.isAlive()) {
                continue;
            }
            Material egg = Material.matchMaterial(type.name() + "_SPAWN_EGG", false);
            if (egg == null) {
                egg = Material.matchMaterial(type.name().toLowerCase(Locale.ROOT) + "_spawn_egg");
            }
            if (egg != null) {
                ALL_EGG_MOBS.add(type);
            }
        }
    }

    public static List<EntityType> allEggMobs() {
        return List.copyOf(ALL_EGG_MOBS);
    }

    public static boolean isDangerous(EntityType type) {
        return type != null && DANGEROUS.contains(type);
    }

    public static boolean isLimitedBoss(EntityType type) {
        return type != null && LIMITED_BOSSES.contains(type);
    }

    /** Farm animals / villagers / water ambience — D1 early pool. */
    public static boolean isFriendly(EntityType type) {
        if (type == null || !type.isAlive() || !type.isSpawnable()) {
            return false;
        }
        if (type == EntityType.ENDER_DRAGON || type == EntityType.WITHER) {
            return false;
        }
        Class<?> cls = type.getEntityClass();
        if (cls == null) {
            return false;
        }
        if (Monster.class.isAssignableFrom(cls)
                || Boss.class.isAssignableFrom(cls)
                || Enemy.class.isAssignableFrom(cls)) {
            return false;
        }
        return Animals.class.isAssignableFrom(cls)
                || AbstractVillager.class.isAssignableFrom(cls)
                || WaterMob.class.isAssignableFrom(cls)
                || Ambient.class.isAssignableFrom(cls)
                || type == EntityType.ALLAY
                || type == EntityType.ARMADILLO
                || type == EntityType.SNIFFER;
    }

    public static boolean isHostile(EntityType type) {
        if (type == null) {
            return false;
        }
        Class<?> cls = type.getEntityClass();
        if (cls == null) {
            return !isFriendly(type);
        }
        return Monster.class.isAssignableFrom(cls)
                || Enemy.class.isAssignableFrom(cls)
                || Boss.class.isAssignableFrom(cls);
    }
}
