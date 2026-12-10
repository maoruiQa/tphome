package com.tphome.simplygohome.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class FabricNetwork {
    private FabricNetwork() {
    }

    public static void registerPayloads() {
        PayloadTypeRegistry.serverboundPlay().register(HomeListRequestPacket.TYPE, HomeListRequestPacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(TeleportRequestPacket.TYPE, TeleportRequestPacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AccelerateRequestPacket.TYPE, AccelerateRequestPacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PlayerTeleportCooldownRequestPacket.TYPE, PlayerTeleportCooldownRequestPacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(EmergencyTeleportConfirmResponsePacket.TYPE, EmergencyTeleportConfirmResponsePacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DeathLocationRequestPacket.TYPE, DeathLocationRequestPacket.STREAM_CODEC);

        PayloadTypeRegistry.clientboundPlay().register(HomeListResponsePacket.TYPE, HomeListResponsePacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerTeleportCooldownPacket.TYPE, PlayerTeleportCooldownPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(EmergencyTeleportConfirmPacket.TYPE, EmergencyTeleportConfirmPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(DeathLocationResponsePacket.TYPE, DeathLocationResponsePacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ModSettingsSyncPacket.TYPE, ModSettingsSyncPacket.STREAM_CODEC);
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(HomeListRequestPacket.TYPE,
            (packet, context) -> context.server().execute(() -> ServerPacketHandler.handleHomeListRequest(packet, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(TeleportRequestPacket.TYPE,
            (packet, context) -> context.server().execute(() -> ServerPacketHandler.handleTeleportRequest(packet, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(AccelerateRequestPacket.TYPE,
            (packet, context) -> context.server().execute(() -> ServerPacketHandler.handleAccelerateRequest(packet, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(PlayerTeleportCooldownRequestPacket.TYPE,
            (packet, context) -> context.server().execute(() -> ServerPacketHandler.handlePlayerTeleportCooldownRequest(packet, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(EmergencyTeleportConfirmResponsePacket.TYPE,
            (packet, context) -> context.server().execute(() -> ServerPacketHandler.handleEmergencyTeleportConfirmResponse(packet, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(DeathLocationRequestPacket.TYPE,
            (packet, context) -> context.server().execute(() -> ServerPacketHandler.handleDeathLocationRequest(packet, context.player())));
    }

    public static void registerClientReceivers() {
        ClientPlayNetworking.registerGlobalReceiver(HomeListResponsePacket.TYPE,
            (packet, context) -> context.client().execute(() -> ClientPacketHandler.handleHomeListResponse(packet)));
        ClientPlayNetworking.registerGlobalReceiver(PlayerTeleportCooldownPacket.TYPE,
            (packet, context) -> context.client().execute(() -> ClientPacketHandler.handlePlayerTeleportCooldown(packet)));
        ClientPlayNetworking.registerGlobalReceiver(EmergencyTeleportConfirmPacket.TYPE,
            (packet, context) -> context.client().execute(() -> ClientPacketHandler.handleEmergencyTeleportConfirm(packet)));
        ClientPlayNetworking.registerGlobalReceiver(DeathLocationResponsePacket.TYPE,
            (packet, context) -> context.client().execute(() -> ClientPacketHandler.handleDeathLocationResponse(packet)));
        ClientPlayNetworking.registerGlobalReceiver(ModSettingsSyncPacket.TYPE,
            (packet, context) -> context.client().execute(() -> ClientPacketHandler.handleModSettingsSync(packet)));
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload packet) {
        ServerPlayNetworking.send(player, packet);
    }
}
