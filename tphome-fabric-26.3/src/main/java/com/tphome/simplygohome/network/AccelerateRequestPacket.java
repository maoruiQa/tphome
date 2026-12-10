package com.tphome.simplygohome.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Packet sent from client to server requesting cooldown acceleration.
 */
public record AccelerateRequestPacket(String homeName, String recipeId) implements CustomPacketPayload {

    public static final Type<AccelerateRequestPacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("tphome", "accelerate_request"));

    public static final StreamCodec<FriendlyByteBuf, AccelerateRequestPacket> STREAM_CODEC =
        StreamCodec.of(
            AccelerateRequestPacket::write,
            AccelerateRequestPacket::read
        );

    private static void write(FriendlyByteBuf buf, AccelerateRequestPacket packet) {
        buf.writeUtf(packet.homeName);
        buf.writeUtf(packet.recipeId);
    }

    private static AccelerateRequestPacket read(FriendlyByteBuf buf) {
        String homeName = buf.readUtf();
        String recipeId = buf.readUtf();
        return new AccelerateRequestPacket(homeName, recipeId);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
