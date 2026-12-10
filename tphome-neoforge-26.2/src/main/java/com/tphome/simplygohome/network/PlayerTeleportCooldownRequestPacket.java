package com.tphome.simplygohome.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server packet requesting the current player teleport cooldown.
 */
public record PlayerTeleportCooldownRequestPacket() implements CustomPacketPayload {

    public static final Type<PlayerTeleportCooldownRequestPacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("tphome", "player_teleport_cooldown_request"));

    public static final StreamCodec<FriendlyByteBuf, PlayerTeleportCooldownRequestPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> {}, buf -> new PlayerTeleportCooldownRequestPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
