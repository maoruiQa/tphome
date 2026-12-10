package com.tphome.simplygohome.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Packet sent from client to server requesting a teleport to a home.
 */
public record TeleportRequestPacket(String homeName, TeleportType teleportType) implements CustomPacketPayload {

    public static final Type<TeleportRequestPacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("tphome", "teleport_request"));

    public static final StreamCodec<FriendlyByteBuf, TeleportRequestPacket> STREAM_CODEC =
        StreamCodec.of(
            TeleportRequestPacket::write,
            TeleportRequestPacket::read
        );

    private static void write(FriendlyByteBuf buf, TeleportRequestPacket packet) {
        buf.writeUtf(packet.homeName);
        buf.writeEnum(packet.teleportType);
    }

    private static TeleportRequestPacket read(FriendlyByteBuf buf) {
        String homeName = buf.readUtf();
        TeleportType teleportType = buf.readEnum(TeleportType.class);
        return new TeleportRequestPacket(homeName, teleportType);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum TeleportType {
        NORMAL,      // Regular teleport with delay
        EMERGENCY    // Emergency teleport (instant, costs resources)
    }
}
