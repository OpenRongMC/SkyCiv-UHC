package top.rongmc.skybeacon;

import org.bukkit.plugin.java.JavaPlugin;
import top.rongmc.skybeacon.beacon.BeaconListener;
import top.rongmc.skybeacon.beacon.BeaconManager;
import top.rongmc.skybeacon.command.SkyBeaconCommand;

public final class SkyCivBeaconPlugin extends JavaPlugin {
    private BeaconManager beaconManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        beaconManager = new BeaconManager(this);
        beaconManager.load();

        getServer().getPluginManager().registerEvents(new BeaconListener(this, beaconManager), this);

        var cmd = getCommand("skybeacon");
        if (cmd != null) {
            var ex = new SkyBeaconCommand(this, beaconManager);
            cmd.setExecutor(ex);
            cmd.setTabCompleter(ex);
        }
        getLogger().info("SkyCivBeacon enabled");
    }

    @Override
    public void onDisable() {
        if (beaconManager != null) {
            beaconManager.save();
        }
    }

    public BeaconManager beacons() {
        return beaconManager;
    }

    /** Called by SkyCivSchedule via reflection on D4. */
    public void spawnAllTeamBeacons() {
        beaconManager.spawnAll();
    }

    public void reloadAll() {
        reloadConfig();
        beaconManager.load();
    }
}
