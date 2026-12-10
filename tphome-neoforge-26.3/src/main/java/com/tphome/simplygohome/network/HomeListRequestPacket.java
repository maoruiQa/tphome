package com.tphome.simplygohome.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Packet sent from client to server requesting the player's home list.
 */
public record HomeListRequestPacket() implements CustomPacketPayload {

    public static final Type<HomeListRequestPacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("tphome", "home_list_request"));

    public static final StreamCodec<FriendlyByteBuf, HomeListRequestPacket> STREAM_CODEC =
        StreamCodec.of(
            (buf, packet) -> {}, // No data to write
            (buf) -> new HomeListRequestPacket() // No data to read
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
