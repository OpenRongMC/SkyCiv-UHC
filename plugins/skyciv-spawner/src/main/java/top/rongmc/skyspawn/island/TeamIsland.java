package top.rongmc.skyspawn.island;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * One team island = one AOneBlock-style magic block at a fixed cell.
 */
public final class TeamIsland {
    private final String id;
    private final String worldName;
    private final double centerX;
    private final double centerY;
    private final double centerZ;
    private final int radius;
    private final int baseY;
    /** Lifetime dig count (used for D3 elevate). */
    private int spawnCount;
    /** Digs after elevate (D3 second stage → portal+library). */
    private int postElevateCount;
    /** Stronghold portal+library placed. */
    private boolean portalRoomPlaced;
    private int magicY;
    private int wardenSpawns;
    private int witherSpawns;
    /** Absolute dig count at which the next mob should spawn (0 = unset). */
    private int nextMobAtDig;

    public TeamIsland(
            String id,
            String worldName,
            double centerX,
            double centerY,
            double centerZ,
            int radius,
            int baseY
    ) {
        this.id = id;
        this.worldName = worldName;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
        this.radius = radius;
        this.baseY = baseY;
        this.magicY = baseY;
    }

    public String id() {
        return id;
    }

    public String worldName() {
        return worldName;
    }

    public double centerX() {
        return centerX;
    }

    public double centerY() {
        return centerY;
    }

    public double centerZ() {
        return centerZ;
    }

    public int radius() {
        return radius;
    }

    public int baseY() {
        return baseY;
    }

    public int magicBlockX() {
        return (int) Math.floor(centerX);
    }

    public int magicBlockZ() {
        return (int) Math.floor(centerZ);
    }

    public int magicY() {
        return magicY;
    }

    public void setMagicY(int magicY) {
        this.magicY = magicY;
    }

    public int spawnCount() {
        return spawnCount;
    }

    public void setSpawnCount(int spawnCount) {
        this.spawnCount = Math.max(0, spawnCount);
    }

    public void incrementSpawnCount() {
        spawnCount++;
    }

    public int postElevateCount() {
        return postElevateCount;
    }

    public void setPostElevateCount(int postElevateCount) {
        this.postElevateCount = Math.max(0, postElevateCount);
    }

    public void incrementPostElevateCount() {
        postElevateCount++;
    }

    public boolean portalRoomPlaced() {
        return portalRoomPlaced;
    }

    public void setPortalRoomPlaced(boolean portalRoomPlaced) {
        this.portalRoomPlaced = portalRoomPlaced;
    }

    public int wardenSpawns() {
        return wardenSpawns;
    }

    public void setWardenSpawns(int n) {
        this.wardenSpawns = Math.max(0, n);
    }

    public void incrementWardenSpawns() {
        wardenSpawns++;
    }

    public int witherSpawns() {
        return witherSpawns;
    }

    public void setWitherSpawns(int n) {
        this.witherSpawns = Math.max(0, n);
    }

    public void incrementWitherSpawns() {
        witherSpawns++;
    }

    public int nextMobAtDig() {
        return nextMobAtDig;
    }

    public void setNextMobAtDig(int dig) {
        this.nextMobAtDig = Math.max(0, dig);
    }

    public boolean isElevated(int elevateAfter) {
        return elevateAfter > 0 && spawnCount >= elevateAfter;
    }

    public boolean hasElevatedPhysically() {
        return magicY != baseY;
    }

    public Location magicLocation() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world, magicBlockX(), magicY, magicBlockZ());
    }

    public boolean isMagicBlock(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return false;
        }
        if (!loc.getWorld().getName().equals(worldName)) {
            return false;
        }
        return loc.getBlockX() == magicBlockX()
                && loc.getBlockY() == magicY
                && loc.getBlockZ() == magicBlockZ();
    }

    public void resetProgress(int resetMagicY) {
        spawnCount = 0;
        postElevateCount = 0;
        portalRoomPlaced = false;
        wardenSpawns = 0;
        witherSpawns = 0;
        nextMobAtDig = 0;
        magicY = resetMagicY;
    }
}
