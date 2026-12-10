package com.tphome.simplygohome.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Packet sent from server to client to open emergency teleport confirmation GUI.
 */
public record EmergencyTeleportConfirmPacket(
    String homeName,
    String itemName,
    int itemCount,
    long remainingCooldownTicks,
    int debuffDurationMinutes,
    int weaknessAmplifier,
    int slownessAmplifier
) implements CustomPacketPayload {

    public static final Type<EmergencyTeleportConfirmPacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("tphome", "emergency_confirm"));

    public static final StreamCodec<FriendlyByteBuf, EmergencyTeleportConfirmPacket> STREAM_CODEC =
        StreamCodec.of(
            EmergencyTeleportConfirmPacket::write,
            EmergencyTeleportConfirmPacket::read
        );

    private static void write(FriendlyByteBuf buf, EmergencyTeleportConfirmPacket packet) {
        buf.writeUtf(packet.homeName());
        buf.writeUtf(packet.itemName());
        buf.writeInt(packet.itemCount());
        buf.writeLong(packet.remainingCooldownTicks());
        buf.writeInt(packet.debuffDurationMinutes());
        buf.writeInt(packet.weaknessAmplifier());
        buf.writeInt(packet.slownessAmplifier());
    }

    private static EmergencyTeleportConfirmPacket read(FriendlyByteBuf buf) {
        return new EmergencyTeleportConfirmPacket(
            buf.readUtf(),
            buf.readUtf(),
            buf.readInt(),
            buf.readLong(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
