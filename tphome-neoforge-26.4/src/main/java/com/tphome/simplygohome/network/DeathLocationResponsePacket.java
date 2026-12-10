package com.tphome.simplygohome.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Packet sent from server to client containing the player's death location data.
 */
public record DeathLocationResponsePacket(
    boolean hasDeathLocation,
    String dimensionKey,
    int x,
    int y,
    int z,
    long remainingCooldownTicks
) implements CustomPacketPayload {

    public static final Type<DeathLocationResponsePacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("tphome", "death_location_response"));

    public static final StreamCodec<FriendlyByteBuf, DeathLocationResponsePacket> STREAM_CODEC =
        StreamCodec.of(
            DeathLocationResponsePacket::write,
            DeathLocationResponsePacket::read
        );

    private static void write(FriendlyByteBuf buf, DeathLocationResponsePacket packet) {
        buf.writeBoolean(packet.hasDeathLocation);
        buf.writeUtf(packet.dimensionKey);
        buf.writeInt(packet.x);
        buf.writeInt(packet.y);
        buf.writeInt(packet.z);
        buf.writeLong(packet.remainingCooldownTicks);
    }

    private static DeathLocationResponsePacket read(FriendlyByteBuf buf) {
        boolean hasDeathLocation = buf.readBoolean();
        String dimensionKey = buf.readUtf();
        int x = buf.readInt();
        int y = buf.readInt();
        int z = buf.readInt();
        long remainingCooldownTicks = buf.readLong();
        return new DeathLocationResponsePacket(hasDeathLocation, dimensionKey, x, y, z, remainingCooldownTicks);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
