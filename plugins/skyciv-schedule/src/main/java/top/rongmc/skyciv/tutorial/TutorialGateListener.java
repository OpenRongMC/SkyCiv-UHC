package top.rongmc.skyciv.tutorial;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import top.rongmc.skyciv.SkyCivPlugin;

/**
 * Lightweight listener for tutorial gate (book UI; confirm via /skytutorial confirm).
 */
public final class TutorialGateListener implements Listener {
    private final TutorialService tutorial;

    public TutorialGateListener(SkyCivPlugin plugin, TutorialService tutorial) {
        this.tutorial = tutorial;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        tutorial.clearGateReading(event.getPlayer());
    }
}
