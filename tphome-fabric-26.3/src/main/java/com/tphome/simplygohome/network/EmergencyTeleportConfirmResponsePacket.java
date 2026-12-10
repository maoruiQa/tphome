package com.tphome.simplygohome.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Packet sent from client to server to confirm emergency teleport.
 */
public record EmergencyTeleportConfirmResponsePacket(boolean confirm) implements CustomPacketPayload {

    public static final Type<EmergencyTeleportConfirmResponsePacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("tphome", "emergency_confirm_response"));

    public static final StreamCodec<FriendlyByteBuf, EmergencyTeleportConfirmResponsePacket> STREAM_CODEC =
        StreamCodec.of(
            EmergencyTeleportConfirmResponsePacket::write,
            EmergencyTeleportConfirmResponsePacket::read
        );

    private static void write(FriendlyByteBuf buf, EmergencyTeleportConfirmResponsePacket packet) {
        buf.writeBoolean(packet.confirm());
    }

    private static EmergencyTeleportConfirmResponsePacket read(FriendlyByteBuf buf) {
        return new EmergencyTeleportConfirmResponsePacket(buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}