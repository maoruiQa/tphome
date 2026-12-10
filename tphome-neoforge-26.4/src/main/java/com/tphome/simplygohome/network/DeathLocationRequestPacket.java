package com.tphome.simplygohome.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Packet sent from client to server requesting the player's death location data.
 */
public record DeathLocationRequestPacket() implements CustomPacketPayload {

    public static final Type<DeathLocationRequestPacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("tphome", "death_location_request"));

    public static final StreamCodec<FriendlyByteBuf, DeathLocationRequestPacket> STREAM_CODEC =
        StreamCodec.of(
            (buf, packet) -> {}, // No data to write
            (buf) -> new DeathLocationRequestPacket() // No data to read
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
