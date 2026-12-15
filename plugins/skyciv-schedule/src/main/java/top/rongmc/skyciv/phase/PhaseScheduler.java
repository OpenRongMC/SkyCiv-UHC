package top.rongmc.skyciv.phase;

import org.bukkit.scheduler.BukkitTask;
import top.rongmc.skyciv.SkyCivPlugin;

public final class PhaseScheduler {
    private final SkyCivPlugin plugin;
    private final PhaseManager phaseManager;
    private BukkitTask task;

    public PhaseScheduler(SkyCivPlugin plugin, PhaseManager phaseManager) {
        this.plugin = plugin;
        this.phaseManager = phaseManager;
    }

    public void start() {
        stop();
        long periodTicks = 20L * 30L; // every 30s
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (phaseManager.hasStarted()) {
                phaseManager.applyDuePhases(true);
            }
        }, periodTicks, periodTicks);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }
}
