package top.rongmc.skyciv.phase;

import org.bukkit.Difficulty;

import java.time.LocalTime;
import java.util.Objects;

public final class PhaseDefinition {
    private final String id;
    private final String name;
    private final int dayOffset;
    private final LocalTime time;
    private final boolean pvp;
    private final double borderRadius;
    private final Integer borderSeconds;
    private final String broadcast;
    private final boolean naturalRegen;
    private final boolean clockTriggered;
    private final String lootTier;
    private final Integer elevateAfterSpawns;
    private final Integer elevateYOffset;
    private final boolean elevateEnabled;
    private final Difficulty difficulty;
    private final boolean spawnTeamBeacons;
    private final boolean barriers;

    public PhaseDefinition(
            String id,
            String name,
            int dayOffset,
            LocalTime time,
            boolean pvp,
            double borderRadius,
            Integer borderSeconds,
            String broadcast,
            boolean naturalRegen,
            boolean clockTriggered,
            String lootTier,
            Integer elevateAfterSpawns,
            Integer elevateYOffset,
            boolean elevateEnabled,
            Difficulty difficulty,
            boolean spawnTeamBeacons,
            boolean barriers
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.dayOffset = dayOffset;
        this.time = Objects.requireNonNull(time, "time");
        this.pvp = pvp;
        this.borderRadius = borderRadius;
        this.borderSeconds = borderSeconds;
        this.broadcast = broadcast == null ? "" : broadcast;
        this.naturalRegen = naturalRegen;
        this.clockTriggered = clockTriggered;
        this.lootTier = lootTier;
        this.elevateAfterSpawns = elevateAfterSpawns;
        this.elevateYOffset = elevateYOffset;
        this.elevateEnabled = elevateEnabled;
        this.difficulty = difficulty == null ? Difficulty.NORMAL : difficulty;
        this.spawnTeamBeacons = spawnTeamBeacons;
        this.barriers = barriers;
    }

    public String id() { return id; }
    public String name() { return name; }
    public int dayOffset() { return dayOffset; }
    public LocalTime time() { return time; }
    public boolean pvp() { return pvp; }
    public double borderRadius() { return borderRadius; }
    public Integer borderSeconds() { return borderSeconds; }
    public String broadcast() { return broadcast; }
    public boolean naturalRegen() { return naturalRegen; }
    public boolean clockTriggered() { return clockTriggered; }
    public String lootTier() { return lootTier; }
    public Integer elevateAfterSpawns() { return elevateAfterSpawns; }
    public Integer elevateYOffset() { return elevateYOffset; }
    public boolean elevateEnabled() { return elevateEnabled; }
    public Difficulty difficulty() { return difficulty; }
    public boolean spawnTeamBeacons() { return spawnTeamBeacons; }
    public boolean barriers() { return barriers; }
}
