package top.rongmc.skybeacon.beacon;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import top.rongmc.skybeacon.SkyCivBeaconPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;

/**
 * Full 4-tier netherite beacon per team. Layers broken bottom-up (9→7→5→3 then beacon).
 */
public final class BeaconManager {
    /** Layer index 0 = bottom 9x9, 3 = top 3x3 under beacon. */
    public static final int[] LAYER_SIZE = {9, 7, 5, 3};

    private final SkyCivBeaconPlugin plugin;
    private final Map<String, TeamBeacon> beacons = new LinkedHashMap<>();
    private Material pyramidMaterial = Material.NETHERITE_BLOCK;
    private File stateFile;

    public BeaconManager(SkyCivBeaconPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        beacons.clear();
        pyramidMaterial = Material.matchMaterial(plugin.getConfig().getString("pyramid-material", "NETHERITE_BLOCK"));
        if (pyramidMaterial == null || !pyramidMaterial.isBlock()) {
            pyramidMaterial = Material.NETHERITE_BLOCK;
        }
        String worldName = plugin.getConfig().getString("world", "world");
        int offsetY = plugin.getConfig().getInt("offset-y", 0);
        ConfigurationSection root = plugin.getConfig().getConfigurationSection("islands");
        if (root == null) {
            plugin.getLogger().warning("No islands in config");
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection sec = root.getConfigurationSection(id);
            if (sec == null) {
                continue;
            }
            int x = sec.getInt("center.x", 0);
            int y = sec.getInt("center.y", 64) + offsetY;
            int z = sec.getInt("center.z", 0);
            beacons.put(id.toLowerCase(Locale.ROOT), new TeamBeacon(id.toLowerCase(Locale.ROOT), worldName, x, y, z));
            ensureScoreboardTeam(id.toLowerCase(Locale.ROOT));
        }
        stateFile = new File(plugin.getDataFolder(), "beacon-state.yml");
        loadState();
        plugin.getLogger().info("Loaded " + beacons.size() + " team beacon slots");
    }

    private void ensureScoreboardTeam(String id) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = board.getTeam(id);
        if (team == null) {
            team = board.registerNewTeam(id);
        }
        team.setAllowFriendlyFire(false);
        team.setCanSeeFriendlyInvisibles(true);
        switch (id) {
            case "red" -> {
                team.setColor(org.bukkit.ChatColor.RED);
                team.setPrefix("§c[红] ");
            }
            case "blue" -> {
                team.setColor(org.bukkit.ChatColor.BLUE);
                team.setPrefix("§9[蓝] ");
            }
            case "green" -> {
                team.setColor(org.bukkit.ChatColor.GREEN);
                team.setPrefix("§a[绿] ");
            }
            case "yellow" -> {
                team.setColor(org.bukkit.ChatColor.YELLOW);
                team.setPrefix("§e[黄] ");
            }
            default -> {
            }
        }
    }

    private void loadState() {
        if (stateFile == null || !stateFile.exists()) {
            return;
        }
        FileConfiguration state = YamlConfiguration.loadConfiguration(stateFile);
        for (TeamBeacon b : beacons.values()) {
            ConfigurationSection sec = state.getConfigurationSection(b.id());
            if (sec == null) {
                continue;
            }
            b.setSpawned(sec.getBoolean("spawned", false));
            b.setDestroyed(sec.getBoolean("destroyed", false));
            b.setLowestIntactLayer(sec.getInt("lowest-intact-layer", 0));
        }
    }

    public void save() {
        if (stateFile == null) {
            stateFile = new File(plugin.getDataFolder(), "beacon-state.yml");
        }
        FileConfiguration state = new YamlConfiguration();
        for (TeamBeacon b : beacons.values()) {
            state.set(b.id() + ".spawned", b.spawned());
            state.set(b.id() + ".destroyed", b.destroyed());
            state.set(b.id() + ".lowest-intact-layer", b.lowestIntactLayer());
        }
        try {
            state.save(stateFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save beacon-state.yml", e);
        }
    }

    public Collection<TeamBeacon> all() {
        return beacons.values();
    }

    public Optional<TeamBeacon> get(String id) {
        return Optional.ofNullable(beacons.get(id.toLowerCase(Locale.ROOT)));
    }

    public void spawnAll() {
        for (TeamBeacon b : beacons.values()) {
            if (!b.destroyed()) {
                spawnOne(b);
            }
        }
        save();
        Bukkit.broadcastMessage("§6[SkyCivBeacon] §f四队满级下界合金信标已生成。自下而上拆除！");
    }

    public void spawnOne(TeamBeacon beacon) {
        World world = Bukkit.getWorld(beacon.worldName());
        if (world == null) {
            plugin.getLogger().warning("World missing for beacon " + beacon.id());
            return;
        }
        int cx = beacon.centerX();
        int baseY = beacon.baseY();
        int cz = beacon.centerZ();

        // Clear volume then build 4 layers + beacon
        for (int layer = 0; layer < 4; layer++) {
            int size = LAYER_SIZE[layer];
            int half = size / 2;
            int y = baseY + layer;
            for (int x = cx - half; x <= cx + half; x++) {
                for (int z = cz - half; z <= cz + half; z++) {
                    world.getBlockAt(x, y, z).setType(pyramidMaterial, false);
                }
            }
        }
        // Beacon on top of layer 3 (y = baseY+3), center
        world.getBlockAt(cx, baseY + 4, cz).setType(Material.BEACON, false);
        // Clear air above a bit
        for (int y = baseY + 5; y <= baseY + 8; y++) {
            world.getBlockAt(cx, y, cz).setType(Material.AIR, false);
        }

        beacon.setSpawned(true);
        beacon.setDestroyed(false);
        beacon.setLowestIntactLayer(0);
        plugin.getLogger().info("Spawned beacon for " + beacon.id() + " at " + cx + "," + baseY + "," + cz);
    }

    public Optional<TeamBeacon> findByBlock(Location loc) {
        if (loc == null) {
            return Optional.empty();
        }
        for (TeamBeacon b : beacons.values()) {
            if (!b.spawned() || b.destroyed()) {
                continue;
            }
            if (!loc.getWorld().getName().equals(b.worldName())) {
                continue;
            }
            if (isPartOfBeacon(b, loc.getBlockX(), loc.getBlockY(), loc.getBlockZ())) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }

    public boolean isPartOfBeacon(TeamBeacon b, int x, int y, int z) {
        int cx = b.centerX();
        int cz = b.centerZ();
        int baseY = b.baseY();
        // Beacon block
        if (x == cx && z == cz && y == baseY + 4) {
            return true;
        }
        for (int layer = 0; layer < 4; layer++) {
            int size = LAYER_SIZE[layer];
            int half = size / 2;
            int ly = baseY + layer;
            if (y != ly) {
                continue;
            }
            if (x >= cx - half && x <= cx + half && z >= cz - half && z <= cz + half) {
                return true;
            }
        }
        return false;
    }

    public int layerOf(TeamBeacon b, int x, int y, int z) {
        int baseY = b.baseY();
        if (y == baseY + 4 && x == b.centerX() && z == b.centerZ()) {
            return 4; // beacon itself
        }
        int layer = y - baseY;
        if (layer >= 0 && layer <= 3) {
            return layer;
        }
        return -1;
    }

    public String teamOf(Player player) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = board.getPlayerTeam(player);
        if (team != null && beacons.containsKey(team.getName().toLowerCase(Locale.ROOT))) {
            return team.getName().toLowerCase(Locale.ROOT);
        }
        return null;
    }

    public void assignTeam(Player player, String teamId) {
        String id = teamId.toLowerCase(Locale.ROOT);
        if (!beacons.containsKey(id)) {
            throw new IllegalArgumentException("unknown team");
        }
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team t : board.getTeams()) {
            t.removePlayer(player);
        }
        ensureScoreboardTeam(id);
        board.getTeam(id).addPlayer(player);
    }

    /**
     * @return null if allowed; otherwise cancel reason
     */
    public String canBreak(Player player, TeamBeacon beacon, Block block) {
        if (beacon.destroyed()) {
            return "§c该队信标已摧毁";
        }
        String playerTeam = teamOf(player);
        if (playerTeam != null && playerTeam.equals(beacon.id())) {
            return "§c不能破坏己方信标/金字塔（可修补）";
        }
        int layer = layerOf(beacon, block.getX(), block.getY(), block.getZ());
        if (layer < 0) {
            return null;
        }
        if (layer == 4) {
            // beacon only after all four layers have been "opened" (one block each)
            if (beacon.lowestIntactLayer() <= 3) {
                return "§c必须先自下而上各层至少拆一块，才能破坏信标";
            }
            return null;
        }
        // Must break current lowest intact layer only
        int lowest = beacon.lowestIntactLayer();
        if (layer > lowest) {
            return "§c必须从最底层开始拆（当前应拆第 " + (lowest + 1) + " 层 / 共4层）";
        }
        if (layer < lowest) {
            return "§c该层已可忽略";
        }
        return null;
    }

    public void onBroken(TeamBeacon beacon, Block block) {
        int layer = layerOf(beacon, block.getX(), block.getY(), block.getZ());
        if (layer == 4) {
            destroyBeacon(beacon);
            return;
        }
        if (layer >= 0 && layer <= 3) {
            // One block broken on the active layer is enough to unlock the next
            int next = layer + 1;
            beacon.setLowestIntactLayer(Math.max(beacon.lowestIntactLayer(), next));
            if (next > 3) {
                Bukkit.broadcastMessage("§6[SkyCivBeacon] §e" + beacon.id()
                        + " §f已拆穿四层底座，可以摧毁信标本体！");
            } else {
                Bukkit.broadcastMessage("§6[SkyCivBeacon] §e" + beacon.id()
                        + " §f第 " + (layer + 1) + " 层已开洞，可拆上一层。");
            }
            save();
        }
    }

    private boolean layerHasBlocks(TeamBeacon b, int layer) {
        World world = Bukkit.getWorld(b.worldName());
        if (world == null) {
            return false;
        }
        int size = LAYER_SIZE[layer];
        int half = size / 2;
        int y = b.baseY() + layer;
        int cx = b.centerX();
        int cz = b.centerZ();
        for (int x = cx - half; x <= cx + half; x++) {
            for (int z = cz - half; z <= cz + half; z++) {
                Material t = world.getBlockAt(x, y, z).getType();
                if (t == pyramidMaterial || isBeaconBase(t)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasAnyPyramidLeft(TeamBeacon b) {
        for (int i = 0; i < 4; i++) {
            if (layerHasBlocks(b, i)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBeaconBase(Material t) {
        return t == Material.IRON_BLOCK || t == Material.GOLD_BLOCK
                || t == Material.DIAMOND_BLOCK || t == Material.EMERALD_BLOCK
                || t == Material.NETHERITE_BLOCK;
    }

    public boolean isRepairMaterial(Material t) {
        return isBeaconBase(t);
    }

    public void destroyBeacon(TeamBeacon beacon) {
        if (beacon.destroyed()) {
            return;
        }
        beacon.setDestroyed(true);
        World world = Bukkit.getWorld(beacon.worldName());
        if (world != null) {
            world.getBlockAt(beacon.centerX(), beacon.baseY() + 4, beacon.centerZ())
                    .setType(Material.AIR, false);
        }
        Bukkit.broadcastMessage("§c[SkyCivBeacon] §e" + beacon.id() + " §c队信标已被摧毁！该队进入极限模式。");
        save();
        if (allDestroyed()) {
            triggerEndgame();
        }
    }

    public boolean allDestroyed() {
        if (beacons.isEmpty()) {
            return false;
        }
        for (TeamBeacon b : beacons.values()) {
            if (!b.destroyed()) {
                return false;
            }
        }
        return true;
    }

    private void triggerEndgame() {
        Bukkit.broadcastMessage("§4[SkyCiv] §c四座信标全部摧毁——进入 D5 终局缩圈！");
        org.bukkit.plugin.Plugin schedule = Bukkit.getPluginManager().getPlugin("SkyCivSchedule");
        if (schedule == null || !schedule.isEnabled()) {
            return;
        }
        try {
            Object pm = schedule.getClass().getMethod("getPhaseManager").invoke(schedule);
            pm.getClass().getMethod("forcePhase", String.class).invoke(pm, "day5_endgame");
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().warning("Failed to trigger endgame: " + e.getMessage());
        }
    }

    public String statusText() {
        StringBuilder sb = new StringBuilder("§6=== SkyCivBeacon ===\n");
        for (TeamBeacon b : beacons.values()) {
            sb.append("§8· §f").append(b.id());
            if (!b.spawned()) {
                sb.append(" §7未生成\n");
            } else if (b.destroyed()) {
                sb.append(" §c已摧毁\n");
            } else {
                sb.append(" §a存活 §7底层进度=L").append(b.lowestIntactLayer() + 1)
                        .append(" @ ").append(b.centerX()).append(',')
                        .append(b.baseY()).append(',').append(b.centerZ()).append('\n');
            }
        }
        return sb.toString().trim();
    }

    public List<String> teamIds() {
        return new ArrayList<>(beacons.keySet());
    }
}
