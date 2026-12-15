package top.rongmc.skystream;

import org.bukkit.plugin.java.JavaPlugin;
import top.rongmc.skystream.command.SkyStreamCommand;
import top.rongmc.skystream.net.StreamLockChannel;
import top.rongmc.skystream.overlay.StreamOverlayService;

public final class SkyCivStreamPlugin extends JavaPlugin {
    private StreamOverlayService overlay;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        StreamLockChannel.register(this);
        overlay = new StreamOverlayService(this);
        getServer().getPluginManager().registerEvents(overlay, this);
        var cmd = getCommand("skystream");
        if (cmd != null) {
            var ex = new SkyStreamCommand(this, overlay);
            cmd.setExecutor(ex);
            cmd.setTabCompleter(ex);
        }
        overlay.start();
        getLogger().info("SkyCivStream enabled — /skystream on for livestream overlay");
    }

    @Override
    public void onDisable() {
        if (overlay != null) {
            overlay.stop();
        }
        StreamLockChannel.unregister(this);
    }

    public StreamOverlayService overlay() {
        return overlay;
    }

    /** Called reflectively by SkyCivSchedule. */
    public boolean isObserver(org.bukkit.entity.Player player) {
        return overlay != null && overlay.isObserver(player);
    }

    public void reloadAll() {
        reloadConfig();
        if (overlay != null) {
            overlay.reload();
        }
    }
}
