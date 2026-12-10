package com.tphome.simplygohome.network;

import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.client.gui.EmergencyTeleportConfirmScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ClientPacketHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClientPacketHandler.class);

    private ClientPacketHandler() {
    }

    public static void handleHomeListResponse(HomeListResponsePacket packet) {
        ClientHomeDataManager.setHomes(packet.homes());
        for (HomeListResponsePacket.HomeData home : packet.homes()) {
            ClientHomeDataManager.setHomeCooldown(home.name(), home.remainingCooldownTicks());
            ClientHomeDataManager.setHomeCreationCooldown(home.name(), home.remainingCreationCooldownTicks());
        }
        LOGGER.debug("Received home list: {} homes", packet.homes().size());
    }

    public static void handlePlayerTeleportCooldown(PlayerTeleportCooldownPacket packet) {
        ClientHomeDataManager.setPlayerTeleportCooldown(packet.cooldownTicks());
        LOGGER.debug("Received player teleport cooldown: {} ticks", packet.cooldownTicks());
    }

    public static void handleEmergencyTeleportConfirm(EmergencyTeleportConfirmPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        Screen currentScreen = minecraft.gui.screen();
        minecraft.gui.setScreen(new EmergencyTeleportConfirmScreen(
            currentScreen,
            packet.homeName(),
            packet.itemName(),
            packet.itemCount(),
            packet.remainingCooldownTicks(),
            packet.debuffDurationMinutes(),
            packet.weaknessAmplifier(),
            packet.slownessAmplifier()
        ));
        LOGGER.info("Opened emergency teleport confirmation screen for home: {}", packet.homeName());
    }

    public static void handleDeathLocationResponse(DeathLocationResponsePacket packet) {
        ClientHomeDataManager.setDeathLocationData(
            packet.hasDeathLocation(),
            packet.dimensionKey(),
            packet.x(),
            packet.y(),
            packet.z(),
            packet.remainingCooldownTicks()
        );
        LOGGER.debug("Received death location data: hasLocation={}, cooldown={} ticks",
            packet.hasDeathLocation(), packet.remainingCooldownTicks());
    }

    public static void handleModSettingsSync(ModSettingsSyncPacket packet) {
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
    }
}
