package top.rongmc.skyciv.team;

import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;

import java.util.Locale;

/**
 * Four quadrant teams around world origin (0,0). Map ±256 (512×512). Cross walls on x=0 and z=0.
 * Island magic at ±128; beacons sit 20 blocks toward center (configured in SkyCivBeacon).
 */
public enum SkyTeam {
    RED("red", "红队", ChatColor.RED, Color.RED, 128, 64, 128, 1, 256, 1, 256),
    BLUE("blue", "蓝队", ChatColor.BLUE, Color.BLUE, -128, 64, 128, -256, -1, 1, 256),
    GREEN("green", "绿队", ChatColor.GREEN, Color.LIME, -128, 64, -128, -256, -1, -256, -1),
    YELLOW("yellow", "黄队", ChatColor.YELLOW, Color.YELLOW, 128, 64, -128, 1, 256, -256, -1);

    private final String id;
    private final String display;
    private final ChatColor chatColor;
    private final Color particleColor;
    private final int islandX;
    private final int islandY;
    private final int islandZ;
    private final int minX;
    private final int maxX;
    private final int minZ;
    private final int maxZ;

    SkyTeam(
            String id,
            String display,
            ChatColor chatColor,
            Color particleColor,
            int islandX,
            int islandY,
            int islandZ,
            int minX,
            int maxX,
            int minZ,
            int maxZ
    ) {
        this.id = id;
        this.display = display;
        this.chatColor = chatColor;
        this.particleColor = particleColor;
        this.islandX = islandX;
        this.islandY = islandY;
        this.islandZ = islandZ;
        this.minX = minX;
        this.maxX = maxX;
        this.minZ = minZ;
        this.maxZ = maxZ;
    }

    public String id() {
        return id;
    }

    public String display() {
        return display;
    }

    public ChatColor chatColor() {
        return chatColor;
    }

    public Color particleColor() {
        return particleColor;
    }

    public int islandX() {
        return islandX;
    }

    public int islandY() {
        return islandY;
    }

    public int islandZ() {
        return islandZ;
    }

    public Location islandSpawn(org.bukkit.World world) {
        return new Location(world, islandX + 0.5, islandY + 1, islandZ + 0.5);
    }

    public Location clamp(Location loc) {
        double x = loc.getX();
        double z = loc.getZ();
        if (x < minX) {
            x = minX + 0.5;
        }
        if (x > maxX) {
            x = maxX - 0.5;
        }
        if (z < minZ) {
            z = minZ + 0.5;
        }
        if (z > maxZ) {
            z = maxZ - 0.5;
        }
        Location out = loc.clone();
        out.setX(x);
        out.setZ(z);
        return out;
    }

    /** Strict open quadrant (axes x=0 / z=0 are walls, not walkable). */
    public boolean contains(double x, double z) {
        return switch (this) {
            case RED -> x > 0 && z > 0 && x <= maxX && z <= maxZ;
            case BLUE -> x < 0 && z > 0 && x >= minX && z <= maxZ;
            case GREEN -> x < 0 && z < 0 && x >= minX && z >= minZ;
            case YELLOW -> x > 0 && z < 0 && x <= maxX && z >= minZ;
        };
    }

    public static SkyTeam byId(String raw) {
        if (raw == null) {
            return null;
        }
        String k = raw.trim().toLowerCase(Locale.ROOT);
        for (SkyTeam t : values()) {
            if (t.id.equals(k) || t.name().equalsIgnoreCase(k) || t.display.equals(raw)) {
                return t;
            }
        }
        return switch (k) {
            case "r", "hong" -> RED;
            case "b", "lan" -> BLUE;
            case "g", "lv" -> GREEN;
            case "y", "huang" -> YELLOW;
            default -> null;
        };
    }
}
