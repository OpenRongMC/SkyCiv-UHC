package top.rongmc.skyciv.hud;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import top.rongmc.skyciv.SkyCivPlugin;
import top.rongmc.skyciv.phase.PhaseDefinition;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Boss bar = current event phase. Screen title on day/phase change;
 * offline players see the same title once when they next join.
 */
public final class PhaseHudService implements Listener {
    private final SkyCivPlugin plugin;
    private BossBar bossBar;
    private String announcedPhaseId;
    private String announceTitle = "";
    private String announceSubtitle = "";
    private final Set<UUID> seenAnnounce = new HashSet<>();
    private File stateFile;

    public PhaseHudService(SkyCivPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stateFile = new File(plugin.getDataFolder(), "announce-state.yml");
        loadAnnounceState();
        ensureBossBar();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showBossBar(bossBar);
        }
        plugin.getPhaseManager().currentPhase().ifPresent(this::refreshBossBar);
    }

    public void stop() {
        if (bossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.hideBossBar(bossBar);
            }
        }
        saveAnnounceState();
    }

    /** Called from PhaseManager whenever a phase is applied. */
    public void onPhaseApplied(PhaseDefinition phase, boolean announce, double borderSize) {
        refreshBossBar(phase);
        if (!announce) {
            return;
        }
        String title = "进入 " + phase.name();
        String subtitle = phase.broadcast().isBlank()
                ? defaultChanges(phase, borderSize)
                : stripColors(phase.broadcast()) + "  ·  " + defaultChanges(phase, borderSize);
        announcedPhaseId = phase.id();
        announceTitle = title;
        announceSubtitle = subtitle;
        seenAnnounce.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            showDayTitle(player, title, subtitle);
            seenAnnounce.add(player.getUniqueId());
        }
        saveAnnounceState();
    }

    public void refreshBossBar(PhaseDefinition phase) {
        ensureBossBar();
        String loot = phase.lootTier() == null || phase.lootTier().isBlank() ? "—" : phase.lootTier();
        Component name = Component.text()
                .append(Component.text("阶段 ", NamedTextColor.GRAY))
                .append(Component.text(phase.name(), NamedTextColor.GOLD, TextDecoration.BOLD))
                .append(Component.text("  ·  ", NamedTextColor.DARK_GRAY))
                .append(Component.text(phase.pvp() ? "PvP开" : "PvP关",
                        phase.pvp() ? NamedTextColor.RED : NamedTextColor.GREEN))
                .append(Component.text("  ·  ", NamedTextColor.DARK_GRAY))
                .append(Component.text(phase.barriers() ? "屏障" : "无屏障",
                        phase.barriers() ? NamedTextColor.AQUA : NamedTextColor.YELLOW))
                .append(Component.text("  ·  ", NamedTextColor.DARK_GRAY))
                .append(Component.text(loot, NamedTextColor.WHITE))
                .build();
        bossBar.name(name);
        bossBar.progress(progressFor(phase));
        bossBar.color(phase.pvp() ? BossBar.Color.RED : BossBar.Color.BLUE);
        bossBar.overlay(BossBar.Overlay.NOTCHED_6);
    }

    private float progressFor(PhaseDefinition phase) {
        List<PhaseDefinition> all = plugin.getPhaseManager().phases();
        if (all.isEmpty()) {
            return 1f;
        }
        int idx = 0;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id().equals(phase.id())) {
                idx = i;
                break;
            }
        }
        return Math.min(1f, (idx + 1f) / all.size());
    }

    private void ensureBossBar() {
        if (bossBar == null) {
            bossBar = BossBar.bossBar(
                    Component.text("SkyCiv", NamedTextColor.GOLD),
                    1f,
                    BossBar.Color.BLUE,
                    BossBar.Overlay.PROGRESS
            );
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        ensureBossBar();
        player.showBossBar(bossBar);
        Bukkit.getScheduler().runTaskLater(plugin, () -> tryCatchUpAnnounce(player), 40L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (bossBar != null) {
            event.getPlayer().hideBossBar(bossBar);
        }
    }

    private void tryCatchUpAnnounce(Player player) {
        if (!player.isOnline()) {
            return;
        }
        if (announcedPhaseId == null || announcedPhaseId.isBlank()) {
            return;
        }
        if (seenAnnounce.contains(player.getUniqueId())) {
            return;
        }
        showDayTitle(player, announceTitle, announceSubtitle);
        seenAnnounce.add(player.getUniqueId());
        saveAnnounceState();
    }

    private void showDayTitle(Player player, String title, String subtitle) {
        player.showTitle(Title.title(
                Component.text(title, NamedTextColor.GOLD, TextDecoration.BOLD),
                Component.text(subtitle == null ? "" : subtitle, NamedTextColor.YELLOW),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(6), Duration.ofSeconds(1))
        ));
        player.sendMessage("§6§l[日程] §e" + title);
        if (subtitle != null && !subtitle.isBlank()) {
            player.sendMessage("§7" + subtitle);
        }
    }

    private static String defaultChanges(PhaseDefinition phase, double borderSize) {
        return String.format(
                Locale.ROOT,
                "PvP:%s 难度:%s 屏障:%s 边界:%.0f",
                phase.pvp() ? "开" : "关",
                phase.difficulty().name(),
                phase.barriers() ? "开" : "关",
                borderSize
        );
    }

    private static String stripColors(String raw) {
        return raw == null ? "" : raw.replaceAll("§[0-9a-fk-orA-FK-OR]", "");
    }

    private void loadAnnounceState() {
        seenAnnounce.clear();
        announcedPhaseId = null;
        announceTitle = "";
        announceSubtitle = "";
        if (stateFile == null || !stateFile.exists()) {
            return;
        }
        FileConfiguration yaml = YamlConfiguration.loadConfiguration(stateFile);
        announcedPhaseId = yaml.getString("phase-id");
        announceTitle = yaml.getString("title", "");
        announceSubtitle = yaml.getString("subtitle", "");
        for (String s : yaml.getStringList("seen")) {
            try {
                seenAnnounce.add(UUID.fromString(s));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void saveAnnounceState() {
        if (stateFile == null) {
            return;
        }
        FileConfiguration yaml = new YamlConfiguration();
        yaml.set("phase-id", announcedPhaseId);
        yaml.set("title", announceTitle);
        yaml.set("subtitle", announceSubtitle);
        yaml.set("seen", seenAnnounce.stream().map(UUID::toString).toList());
        try {
            yaml.save(stateFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Failed saving announce-state.yml", e);
        }
    }
}
