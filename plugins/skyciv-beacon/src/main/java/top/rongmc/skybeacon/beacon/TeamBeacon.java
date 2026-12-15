package top.rongmc.skybeacon.beacon;

public final class TeamBeacon {
    private final String id;
    private final String worldName;
    private final int centerX;
    private final int baseY;
    private final int centerZ;
    private boolean spawned;
    private boolean destroyed;
    /** 0..3 = which pyramid layer must be broken next; 4 means only beacon left. */
    private int lowestIntactLayer;

    public TeamBeacon(String id, String worldName, int centerX, int baseY, int centerZ) {
        this.id = id;
        this.worldName = worldName;
        this.centerX = centerX;
        this.baseY = baseY;
        this.centerZ = centerZ;
    }

    public String id() {
        return id;
    }

    public String worldName() {
        return worldName;
    }

    public int centerX() {
        return centerX;
    }

    public int baseY() {
        return baseY;
    }

    public int centerZ() {
        return centerZ;
    }

    public boolean spawned() {
        return spawned;
    }

    public void setSpawned(boolean spawned) {
        this.spawned = spawned;
    }

    public boolean destroyed() {
        return destroyed;
    }

    public void setDestroyed(boolean destroyed) {
        this.destroyed = destroyed;
    }

    public int lowestIntactLayer() {
        return lowestIntactLayer;
    }

    public void setLowestIntactLayer(int lowestIntactLayer) {
        this.lowestIntactLayer = Math.max(0, Math.min(4, lowestIntactLayer));
    }
}
