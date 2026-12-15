package top.rongmc.skystream.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Client helper: keep Minecraft's native spectator camera glued to the
 * server-chosen player (Shift / free-cam cannot leave).
 */
public final class SkyCivStreamLockClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("skycivstreamlock");
    private static final UUID NIL = new UUID(0L, 0L);

    private static UUID lockedTargetId;

    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.playS2C().register(LockPayload.ID, LockPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(LockPayload.ID, (payload, context) -> {
            context.client().execute(() -> applyLock(payload.target()));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> lockedTargetId = null);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        LOGGER.info("SkyCivStreamLock ready — native spectator camera hard-lock");
    }

    public static boolean isLocked() {
        return lockedTargetId != null;
    }

    public static UUID lockedTarget() {
        return lockedTargetId;
    }

    /** Used by mixin: refuse switching camera back to self while locked. */
    public static boolean shouldBlockCameraChange(Entity next) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (lockedTargetId == null || client.player == null) {
            return false;
        }
        return next == client.player;
    }

    private static void applyLock(UUID target) {
        if (target == null || NIL.equals(target)) {
            lockedTargetId = null;
            return;
        }
        lockedTargetId = target;
        reassertCamera(MinecraftClient.getInstance());
    }

    private void tick(MinecraftClient client) {
        if (lockedTargetId == null || client.player == null || client.world == null) {
            return;
        }
        if (!client.player.isSpectator()) {
            return;
        }
        reassertCamera(client);
    }

    private static void reassertCamera(MinecraftClient client) {
        if (lockedTargetId == null || client.world == null || client.player == null) {
            return;
        }
        Entity current = client.getCameraEntity();
        if (current != null && lockedTargetId.equals(current.getUuid())) {
            return;
        }
        PlayerEntity found = null;
        for (PlayerEntity p : client.world.getPlayers()) {
            if (lockedTargetId.equals(p.getUuid())) {
                found = p;
                break;
            }
        }
        if (found != null && client.getCameraEntity() != found) {
            // Bypass our mixin guard by temporarily clearing? No — setCameraEntity to target is allowed
            client.setCameraEntity(found);
        }
    }
}
