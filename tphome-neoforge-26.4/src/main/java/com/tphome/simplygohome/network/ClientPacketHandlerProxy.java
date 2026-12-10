package com.tphome.simplygohome.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Proxy class for client packet handlers that is safe to load on the server.
 * Uses reflection to avoid loading client-only classes at class-load time.
 * The client handler is only resolved when the packet is actually received (client-side only).
 */
public class ClientPacketHandlerProxy {

    public static void handleHomeListResponse(HomeListResponsePacket packet, IPayloadContext context) {
        // Use reflection to avoid loading ClientPacketHandler class on the server
        // This method is only called when a client receives the packet
        try {
            Class<?> handlerClass = Class.forName("com.tphome.simplygohome.network.ClientPacketHandler");
            java.lang.reflect.Method method = handlerClass.getMethod("handleHomeListResponse",
                HomeListResponsePacket.class, IPayloadContext.class);
            method.invoke(null, packet, context);
        } catch (Exception e) {
            throw new RuntimeException("Failed to handle HomeListResponsePacket", e);
        }
    }

    public static void handlePlayerTeleportCooldown(PlayerTeleportCooldownPacket packet, IPayloadContext context) {
        try {
            Class<?> handlerClass = Class.forName("com.tphome.simplygohome.network.ClientPacketHandler");
            java.lang.reflect.Method method = handlerClass.getMethod("handlePlayerTeleportCooldown",
                PlayerTeleportCooldownPacket.class, IPayloadContext.class);
            method.invoke(null, packet, context);
        } catch (Exception e) {
            throw new RuntimeException("Failed to handle PlayerTeleportCooldownPacket", e);
        }
    }

    public static void handleEmergencyTeleportConfirm(EmergencyTeleportConfirmPacket packet, IPayloadContext context) {
        try {
            Class<?> handlerClass = Class.forName("com.tphome.simplygohome.network.ClientPacketHandler");
            java.lang.reflect.Method method = handlerClass.getMethod("handleEmergencyTeleportConfirm",
                EmergencyTeleportConfirmPacket.class, IPayloadContext.class);
            method.invoke(null, packet, context);
        } catch (Exception e) {
            throw new RuntimeException("Failed to handle EmergencyTeleportConfirmPacket", e);
        }
    }

    public static void handleDeathLocationResponse(DeathLocationResponsePacket packet, IPayloadContext context) {
        try {
            Class<?> handlerClass = Class.forName("com.tphome.simplygohome.network.ClientPacketHandler");
            java.lang.reflect.Method method = handlerClass.getMethod("handleDeathLocationResponse",
                DeathLocationResponsePacket.class, IPayloadContext.class);
            method.invoke(null, packet, context);
        } catch (Exception e) {
            throw new RuntimeException("Failed to handle DeathLocationResponsePacket", e);
        }
    }

    public static void handleModSettingsSync(ModSettingsSyncPacket packet, IPayloadContext context) {
        try {
            Class<?> handlerClass = Class.forName("com.tphome.simplygohome.network.ClientPacketHandler");
            java.lang.reflect.Method method = handlerClass.getMethod("handleModSettingsSync",
                ModSettingsSyncPacket.class, IPayloadContext.class);
            method.invoke(null, packet, context);
        } catch (Exception e) {
            throw new RuntimeException("Failed to handle ModSettingsSyncPacket", e);
        }
    }
}
