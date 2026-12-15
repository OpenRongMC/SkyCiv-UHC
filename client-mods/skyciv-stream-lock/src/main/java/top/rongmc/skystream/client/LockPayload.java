package top.rongmc.skystream.client;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

import java.util.UUID;

public record LockPayload(UUID target) implements CustomPayload {
    public static final Id<LockPayload> ID = new Id<>(Identifier.of("skycivstream", "lock"));
    public static final PacketCodec<RegistryByteBuf, LockPayload> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC,
            LockPayload::target,
            LockPayload::new
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
