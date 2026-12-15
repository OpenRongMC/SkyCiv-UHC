package top.rongmc.skystream.net;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.ByteBuffer;
import java.util.UUID;

/**
 * S2C lock target for the Fabric client mod (SkyCivStreamLock).
 * Payload: 16-byte UUID (MSB, LSB). All-zero clears the lock.
 */
public final class StreamLockChannel {
    public static final String CHANNEL = "skycivstream:lock";

    private StreamLockChannel() {
    }

    public static void register(JavaPlugin plugin) {
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
    }

    public static void unregister(JavaPlugin plugin) {
        plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(plugin, CHANNEL);
    }

    public static void send(JavaPlugin plugin, Player player, UUID targetOrNull) {
        if (player == null || !player.isOnline()) {
            return;
        }
        UUID id = targetOrNull == null ? new UUID(0L, 0L) : targetOrNull;
        ByteBuffer buf = ByteBuffer.allocate(16);
        buf.putLong(id.getMostSignificantBits());
        buf.putLong(id.getLeastSignificantBits());
        player.sendPluginMessage(plugin, CHANNEL, buf.array());
    }
}
