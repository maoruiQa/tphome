package com.tphome.simplygohome.network;

import com.tphome.simplygohome.client.ClientHomeDataManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Network packet to sync player teleport cooldown data to client.
 */
public record PlayerTeleportCooldownPacket(long cooldownTicks) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PlayerTeleportCooldownPacket> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("tphome", "player_teleport_cooldown"));

    public static final StreamCodec<FriendlyByteBuf, PlayerTeleportCooldownPacket> CODEC =
        CustomPacketPayload.codec(PlayerTeleportCooldownPacket::write, PlayerTeleportCooldownPacket::new);

    public PlayerTeleportCooldownPacket(FriendlyByteBuf buf) {
        this(buf.readLong());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeLong(cooldownTicks);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Handle the packet on client side.
     */
    public void handle() {
        // This will be called from the client packet handler
        ClientHomeDataManager.setPlayerTeleportCooldown(cooldownTicks);
    }
}
