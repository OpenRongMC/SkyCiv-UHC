package top.rongmc.skyciv.phase;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import top.rongmc.skyciv.SkyCivPlugin;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.logging.Level;

public final class PhaseManager {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final SkyCivPlugin plugin;
    private final List<PhaseDefinition> phases = new ArrayList<>();
    private ZoneId zoneId = ZoneId.of("Asia/Shanghai");
    private String worldName = "world";
    private String netherWorldName = "world_nether";
    private boolean borderUsesDiameter = true;
    private LocalDateTime eventStart;
    private String currentPhaseId;
    private File stateFile;

    public PhaseManager(SkyCivPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        phases.clear();
        File phasesFile = new File(plugin.getDataFolder(), "phases.yml");
        FileConfiguration yaml = YamlConfiguration.loadConfiguration(phasesFile);

        zoneId = ZoneId.of(yaml.getString("timezone", "Asia/Shanghai"));
        worldName = yaml.getString("world", plugin.getConfig().getString("world", "world"));
        netherWorldName = yaml.getString("nether-world",
                plugin.getConfig().getString("nether-world", "world_nether"));
        // Vanilla /worldborder set uses diameter. We expose radius in YAML and convert.
        borderUsesDiameter = yaml.getBoolean("border-is-diameter", false);

        List<java.util.Map<?, ?>> raw = yaml.getMapList("phases");
        if (raw.isEmpty()) {
            plugin.getLogger().warning("phases.yml has no phases list");
            return;
        }

        for (java.util.Map<?, ?> map : raw) {
            String id = stringVal(map.get("id"), null);
            if (id == null || id.isBlank()) {
                plugin.getLogger().warning("Skipping phase without id");
                continue;
            }
            String name = stringVal(map.get("name"), id);
            int day = intVal(map.get("day"), 0);
            LocalTime time = LocalTime.parse(stringVal(map.get("time"), "20:00"), TIME_FMT);
            boolean pvp = boolVal(map.get("pvp"), false);
            double borderRadius = doubleVal(map.get("border-radius"), 2000);
            Integer borderSeconds = map.containsKey("border-seconds")
                    ? intVal(map.get("border-seconds"), 0)
                    : null;
            String broadcast = stringVal(map.get("broadcast"), "");
            // Default ON — this event is not classic no-regen UHC
            boolean naturalRegen = boolVal(map.get("natural-regen"), true);
            boolean clockTriggered = boolVal(map.get("clock-triggered"), true);
            String lootTier = stringVal(map.get("loot-tier"), null);
            Integer elevateAfter = map.containsKey("elevate-after-spawns")
                    ? intVal(map.get("elevate-after-spawns"), 100)
                    : null;
            Integer elevateY = map.containsKey("elevate-y-offset")
                    ? intVal(map.get("elevate-y-offset"), 40)
                    : null;
            boolean elevateEnabled = boolVal(map.get("elevate-per-island"), false);
            // D1 NORMAL, D2+ HARD by default if omitted
            Difficulty difficulty = parseDifficulty(stringVal(map.get("difficulty"), null), day);
            boolean spawnBeacons = boolVal(map.get("spawn-team-beacons"), false);
            boolean barriers = boolVal(map.get("barriers"), true);

            phases.add(new PhaseDefinition(
                    id, name, day, time, pvp, borderRadius, borderSeconds, broadcast, naturalRegen, clockTriggered,
                    lootTier, elevateAfter, elevateY, elevateEnabled, difficulty, spawnBeacons, barriers
            ));
        }

        phases.sort((a, b) -> {
            int c = Integer.compare(a.dayOffset(), b.dayOffset());
            if (c != 0) {
                return c;
            }
            return a.time().compareTo(b.time());
        });

        stateFile = new File(plugin.getDataFolder(), "state.yml");
        loadState();
        plugin.getLogger().info("Loaded " + phases.size() + " phases (tz=" + zoneId + ")");
    }

    private void loadState() {
        eventStart = null;
        currentPhaseId = null;
        if (stateFile == null || !stateFile.exists()) {
            return;
        }
        FileConfiguration state = YamlConfiguration.loadConfiguration(stateFile);
        String start = state.getString("event-start");
        if (start != null && !start.isBlank()) {
            eventStart = LocalDateTime.parse(start);
        }
        currentPhaseId = state.getString("current-phase-id");
    }

    public void saveState() {
        if (stateFile == null) {
            stateFile = new File(plugin.getDataFolder(), "state.yml");
        }
        FileConfiguration state = new YamlConfiguration();
        if (eventStart != null) {
            state.set("event-start", eventStart.toString());
        }
        if (currentPhaseId != null) {
            state.set("current-phase-id", currentPhaseId);
        }
        try {
            state.save(stateFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save state.yml", e);
        }
    }

    public List<PhaseDefinition> phases() {
        return Collections.unmodifiableList(phases);
    }

    public ZoneId zoneId() {
        return zoneId;
    }

    public Optional<LocalDateTime> eventStart() {
        return Optional.ofNullable(eventStart);
    }

    public Optional<String> currentPhaseId() {
        return Optional.ofNullable(currentPhaseId);
    }

    public Optional<PhaseDefinition> currentPhase() {
        if (currentPhaseId == null) {
            return Optional.empty();
        }
        return phases.stream().filter(p -> p.id().equals(currentPhaseId)).findFirst();
    }

    public boolean hasStarted() {
        return eventStart != null;
    }

    public void startEvent(LocalDateTime startAt) {
        this.eventStart = startAt;
        this.currentPhaseId = null;
        saveState();
        applyDuePhases(true);
    }

    public void startEventNow() {
        startEvent(LocalDateTime.now(zoneId));
    }

    public LocalDateTime phaseInstant(PhaseDefinition phase) {
        if (eventStart == null) {
            throw new IllegalStateException("Event not started");
        }
        LocalDate date = eventStart.toLocalDate().plusDays(phase.dayOffset());
        return LocalDateTime.of(date, phase.time());
    }

    public Optional<PhaseDefinition> nextPhase() {
        int start = currentPhaseId == null ? -1 : indexOf(currentPhaseId);
        for (int i = start + 1; i < phases.size(); i++) {
            PhaseDefinition p = phases.get(i);
            if (p.clockTriggered()) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    public Optional<PhaseDefinition> upcomingPhase() {
        if (eventStart == null) {
            return Optional.empty();
        }
        LocalDateTime now = LocalDateTime.now(zoneId);
        for (PhaseDefinition phase : phases) {
            if (!phase.clockTriggered()) {
                continue;
            }
            if (phaseInstant(phase).isAfter(now)) {
                return Optional.of(phase);
            }
        }
        return Optional.empty();
    }

    private int indexOf(String id) {
        for (int i = 0; i < phases.size(); i++) {
            if (phases.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Re-apply the saved current phase after worlds/plugins are ready (no chat spam).
     * Then catch up any newer due phases.
     */
    public void restoreAfterBoot() {
        if (eventStart == null) {
            return;
        }
        currentPhase().ifPresent(phase -> {
            plugin.getLogger().info("Restoring phase " + phase.id() + " after boot");
            applyPhase(phase, false);
        });
        applyDuePhases(true);
    }

    /**
     * Apply every phase whose scheduled time is due and after the current one.
     */
    public void applyDuePhases(boolean announceCatchUp) {
        if (eventStart == null || phases.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(zoneId);
        int from = currentPhaseId == null ? -1 : indexOf(currentPhaseId);
        for (int i = 0; i < phases.size(); i++) {
            PhaseDefinition phase = phases.get(i);
            if (!phase.clockTriggered()) {
                continue;
            }
            if (!phaseInstant(phase).isAfter(now) && i > from) {
                applyPhase(phase, announceCatchUp || i == from + 1);
                from = i;
            }
        }
    }

    public boolean forcePhase(String id) {
        Optional<PhaseDefinition> opt = phases.stream().filter(p -> p.id().equalsIgnoreCase(id)).findFirst();
        if (opt.isEmpty()) {
            return false;
        }
        if (eventStart == null) {
            eventStart = LocalDateTime.now(zoneId);
        }
        applyPhase(opt.get(), true);
        return true;
    }

    /**
     * Resolve operator shortcuts: 1/d1/day1 → day1_basic, …, 5 → day5_war, end → day5_endgame.
     */
    public Optional<String> resolveDayAlias(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String key = raw.trim().toLowerCase(Locale.ROOT);
        // Exact phase id
        for (PhaseDefinition p : phases) {
            if (p.id().equalsIgnoreCase(key)) {
                return Optional.of(p.id());
            }
        }
        return switch (key) {
            case "1", "d1", "day1", "day1_basic", "basic" -> findIdStartingWith("day1");
            case "2", "d2", "day2", "day2_deep", "deep" -> findIdStartingWith("day2");
            case "3", "d3", "day3", "day3_climb", "day3_elevated", "climb", "elevated" ->
                    findIdStartingWith("day3");
            case "4", "d4", "day4", "day4_war", "war" -> findIdStartingWith("day4");
            case "5", "d5", "day5", "end", "endgame", "d5+", "day5_endgame" ->
                    findIdStartingWith("day5");
            default -> Optional.empty();
        };
    }

    private Optional<String> findIdStartingWith(String prefix) {
        for (PhaseDefinition p : phases) {
            if (p.id().toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) {
                return Optional.of(p.id());
            }
        }
        return Optional.empty();
    }

    /** Jump to a flow day for testing. Optionally notify Spawner to reset dig counts. */
    public boolean setDay(String alias, boolean resetSpawner) {
        Optional<String> id = resolveDayAlias(alias);
        if (id.isEmpty()) {
            return false;
        }
        boolean ok = forcePhase(id.get());
        if (ok && resetSpawner) {
            notifySpawnerReset();
        }
        return ok;
    }

    private void notifySpawnerReset() {
        org.bukkit.plugin.Plugin spawner = Bukkit.getPluginManager().getPlugin("SkyCivSpawner");
        if (spawner == null || !spawner.isEnabled()) {
            return;
        }
        try {
            Object svc = spawner.getClass().getMethod("spawner").invoke(spawner);
            svc.getClass().getMethod("resetAllProgress").invoke(svc);
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().warning("Failed to reset SkyCivSpawner: " + e.getMessage());
        }
    }

    public boolean forceNext() {
        Optional<PhaseDefinition> next = nextPhase();
        if (next.isEmpty()) {
            return false;
        }
        if (eventStart == null) {
            eventStart = LocalDateTime.now(zoneId);
        }
        applyPhase(next.get(), true);
        return true;
    }

    @SuppressWarnings("removal")
    public void applyPhase(PhaseDefinition phase, boolean announce) {
        World world = Bukkit.getWorld(worldName);
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().getFirst();
            plugin.getLogger().warning("World '" + worldName + "' missing; using " + world.getName());
        }
        if (world == null) {
            plugin.getLogger().severe("No world available to apply phase " + phase.id());
            return;
        }

        world.setPVP(phase.pvp());
        world.setGameRule(GameRule.NATURAL_REGENERATION, phase.naturalRegen());
        world.setDifficulty(phase.difficulty());
        World nether = Bukkit.getWorld(netherWorldName);
        if (nether != null) {
            nether.setDifficulty(phase.difficulty());
        }

        WorldBorder border = world.getWorldBorder();
        border.setCenter(0.0, 0.0);
        double size = borderUsesDiameter ? phase.borderRadius() : phase.borderRadius() * 2.0;
        int seconds = phase.borderSeconds() == null
                ? plugin.getConfig().getInt("default-border-seconds", 0)
                : phase.borderSeconds();
        if (seconds > 0) {
            border.setSize(size, (long) seconds);
        } else {
            border.setSize(size);
        }

        plugin.barriers().setEnabled(phase.barriers());

        currentPhaseId = phase.id();
        saveState();

        String msg = phase.broadcast().isBlank()
                ? "§6[SkyCiv] §f进入阶段 §e" + phase.name()
                : "§6[SkyCiv] §f" + phase.broadcast();
        if (announce) {
            Bukkit.broadcastMessage(msg);
            Bukkit.broadcastMessage(String.format(
                    Locale.ROOT,
                    "§7PvP: %s §8| §7难度: §f%s §8| §7屏障: %s §8| §7世界边界: §f%.0f §8| §7自然回血: %s",
                    phase.pvp() ? "§a开" : "§c关",
                    difficultyLabel(phase.difficulty()),
                    phase.barriers() ? "§a开" : "§c关",
                    size,
                    phase.naturalRegen() ? "§a开" : "§c关"
            ));
        }

        if (plugin.phaseHud() != null) {
            plugin.phaseHud().onPhaseApplied(phase, announce, size);
        }

        plugin.getLogger().info("Applied phase " + phase.id() + " (" + phase.name() + ")");
        notifySpawner(phase, announce);
        if (phase.spawnTeamBeacons()) {
            notifyBeaconSpawn();
        }
    }

    private void notifyBeaconSpawn() {
        org.bukkit.plugin.Plugin beacon = Bukkit.getPluginManager().getPlugin("SkyCivBeacon");
        if (beacon == null || !beacon.isEnabled()) {
            plugin.getLogger().warning("SkyCivBeacon not loaded — cannot spawn team beacons");
            return;
        }
        try {
            beacon.getClass().getMethod("spawnAllTeamBeacons").invoke(beacon);
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().warning("Failed to spawn beacons: " + e.getMessage());
        }
    }

    private void notifySpawner(PhaseDefinition phase, boolean announce) {
        org.bukkit.plugin.Plugin spawner = Bukkit.getPluginManager().getPlugin("SkyCivSpawner");
        if (spawner == null || !spawner.isEnabled()) {
            return;
        }
        try {
            try {
                spawner.getClass()
                        .getMethod("applyScheduleHints", String.class, Integer.class, Integer.class, Boolean.class, boolean.class)
                        .invoke(
                                spawner,
                                phase.lootTier(),
                                phase.elevateAfterSpawns(),
                                phase.elevateYOffset(),
                                phase.elevateEnabled(),
                                announce
                        );
            } catch (NoSuchMethodException e) {
                spawner.getClass()
                        .getMethod("applyScheduleHints", String.class, Integer.class, Integer.class, Boolean.class)
                        .invoke(
                                spawner,
                                phase.lootTier(),
                                phase.elevateAfterSpawns(),
                                phase.elevateYOffset(),
                                phase.elevateEnabled()
                        );
            }
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().warning("Failed to notify SkyCivSpawner: " + e.getMessage());
        }
    }

    private static Difficulty parseDifficulty(String raw, int dayOffset) {
        if (raw != null && !raw.isBlank()) {
            try {
                return Difficulty.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // fall through to day default
            }
        }
        // Rule: D1 (dayOffset 0) NORMAL; D2+ HARD
        return dayOffset <= 0 ? Difficulty.NORMAL : Difficulty.HARD;
    }

    private static String difficultyLabel(Difficulty d) {
        return switch (d) {
            case PEACEFUL -> "和平";
            case EASY -> "简单";
            case NORMAL -> "普通";
            case HARD -> "困难";
        };
    }

    private static String stringVal(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }

    private static int intVal(Object o, int def) {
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

    private static double doubleVal(Object o, double def) {
        if (o instanceof Number n) {
            return n.doubleValue();
        }
        if (o == null) {
            return def;
        }
        try {
            return Double.parseDouble(String.valueOf(o));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static boolean boolVal(Object o, boolean def) {
        if (o instanceof Boolean b) {
            return b;
        }
        if (o == null) {
            return def;
        }
        return Boolean.parseBoolean(String.valueOf(o));
    }

    public String statusText() {
        StringBuilder sb = new StringBuilder();
        sb.append("§6=== SkyCiv Status ===\n");
        sb.append("§7时区: §f").append(zoneId).append('\n');
        if (eventStart == null) {
            sb.append("§c活动未开始 §7— 使用 §e/skyciv start\n");
        } else {
            sb.append("§7开局时间: §f").append(eventStart).append('\n');
            sb.append("§7当前阶段: §f")
                    .append(currentPhase().map(PhaseDefinition::name).orElse("无"))
                    .append('\n');
            upcomingPhase().ifPresent(p -> sb.append("§7下一阶段: §f")
                    .append(p.name())
                    .append(" §8@ §f")
                    .append(phaseInstant(p))
                    .append('\n'));
        }
        sb.append("§7阶段列表:\n");
        for (PhaseDefinition p : phases) {
            String mark = p.id().equals(currentPhaseId) ? "§a▶ " : "§8· ";
            sb.append(mark).append("§f").append(p.id())
                    .append(" §7D").append(p.dayOffset())
                    .append(' ').append(p.time())
                    .append(" §8— §f").append(p.name())
                    .append('\n');
        }
        return sb.toString().trim();
    }
}
