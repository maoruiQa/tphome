package com.tphome.simplygohome.network;

import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.client.gui.EmergencyTeleportConfirmScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles network packets on the client side.
 */
public class ClientPacketHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClientPacketHandler.class);

    /**
     * Handle home list response from server.
     */
    public static void handleHomeListResponse(HomeListResponsePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            ClientHomeDataManager.setHomes(packet.homes());

            // Update home cooldown cache for each home
            for (HomeListResponsePacket.HomeData home : packet.homes()) {
                ClientHomeDataManager.setHomeCooldown(home.name(), home.remainingCooldownTicks());
                ClientHomeDataManager.setHomeCreationCooldown(home.name(), home.remainingCreationCooldownTicks());
            }

            LOGGER.debug("Received home list: {} homes", packet.homes().size());
        });
    }

    public static void handlePlayerTeleportCooldown(PlayerTeleportCooldownPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            ClientHomeDataManager.setPlayerTeleportCooldown(packet.cooldownTicks());
            LOGGER.debug("Received player teleport cooldown: {} ticks", packet.cooldownTicks());
        });
    }

    public static void handleEmergencyTeleportConfirm(EmergencyTeleportConfirmPacket packet, IPayloadContext context) {
        LOGGER.info("Received emergency teleport confirmation packet on client for home: {}", packet.homeName());
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            Screen currentScreen = minecraft.gui.screen();

            LOGGER.info("Opening emergency teleport confirmation GUI - Current screen: {}",
                currentScreen != null ? currentScreen.getClass().getSimpleName() : "null");

            // Open the emergency teleport confirmation screen
            EmergencyTeleportConfirmScreen confirmScreen = new EmergencyTeleportConfirmScreen(
                currentScreen,
                packet.homeName(),
                packet.itemName(),
                packet.itemCount(),
                packet.remainingCooldownTicks(),
                packet.debuffDurationMinutes(),
                packet.weaknessAmplifier(),
                packet.slownessAmplifier()
            );

            minecraft.gui.setScreen(confirmScreen);
            LOGGER.info("Set emergency teleport confirmation screen as active screen for home: {}", packet.homeName());
        });
    }

    /**
     * Handle death location response from server.
     */
    public static void handleDeathLocationResponse(DeathLocationResponsePacket packet, IPayloadContext context) {
        LOGGER.debug("Received death location data: hasLocation={}, cooldown={} ticks",
            packet.hasDeathLocation(), packet.remainingCooldownTicks());
        context.enqueueWork(() -> {
            // Store death location data in client manager
            ClientHomeDataManager.setDeathLocationData(
                packet.hasDeathLocation(),
                packet.dimensionKey(),
                packet.x(),
                packet.y(),
                packet.z(),
                packet.remainingCooldownTicks()
            );
        });
    }

    public static void handleModSettingsSync(ModSettingsSyncPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            ClientHomeDataManager.applyModSettings(
                    packet.enableAcceleration(),
                    packet.enableEmergency(),
                    packet.enableDeathTeleport(),
                    packet.allowTpaToPlayersInEnd(),
                    packet.allowSetHomeInEnd(),
                    packet.allowDeathTeleportInEnd(),
                    packet.allowCrossDimensionHomeTeleport(),
                    packet.allowTeleportToHomesInEnd(),
                    packet.homeCreationCooldownSeconds()
            );
            LOGGER.debug("Received mod settings sync");
        });
    }
}
