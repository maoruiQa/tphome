package com.tphome.simplygohome.network;

import com.tphome.simplygohome.TPHome;
import com.tphome.simplygohome.acceleration.AccelerationManager;
import com.tphome.simplygohome.command.DeathCommands;
import com.tphome.simplygohome.command.HomeCommands;
import com.tphome.simplygohome.cooldown.CooldownManager;
import com.tphome.simplygohome.data.DeathLocationManager;
import com.tphome.simplygohome.data.HomeLocation;
import com.tphome.simplygohome.data.HomeStorage;
import com.tphome.simplygohome.emergency.EmergencyTeleportHandler;
import com.tphome.simplygohome.playerteleport.PlayerTeleportManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Handles network packets on the server side.
 */
public class ServerPacketHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(ServerPacketHandler.class);

    /**
     * Handle home list request from client.
     */
    public static void handleHomeListRequest(HomeListRequestPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                HomeStorage storage = HomeStorage.getInstance();
                Map<String, HomeLocation> homes = storage.getHomes(serverPlayer.getUUID());

                List<HomeListResponsePacket.HomeData> homeDataList = new ArrayList<>();
                CooldownManager cooldownMgr = CooldownManager.getInstance();

                int creationCooldownSeconds = com.tphome.simplygohome.Config.homeCreationCooldownSeconds.get();
                for (Map.Entry<String, HomeLocation> entry : homes.entrySet()) {
                    String name = entry.getKey();
                    HomeLocation loc = entry.getValue();
                    long remainingTicks = cooldownMgr.getRemainingTicks(serverPlayer.getUUID(), name);
                    long remainingCreationTicks = loc.getCreationRemainingTicks(creationCooldownSeconds);

                    homeDataList.add(new HomeListResponsePacket.HomeData(
                        name,
                        loc.levelKey().identifier().toString(),
                        loc.blockPos().getX(),
                        loc.blockPos().getY(),
                        loc.blockPos().getZ(),
                        remainingTicks,
                        remainingCreationTicks
                    ));
                }

                HomeListResponsePacket response = new HomeListResponsePacket(homeDataList);
                context.reply(response);

                // Also push current player teleport cooldown so the GUI stays in sync
                long playerTeleportRemaining = cooldownMgr.getRemainingTicks(
                    serverPlayer.getUUID(), PlayerTeleportManager.PLAYER_TP_HOME_NAME);
                context.reply(new PlayerTeleportCooldownPacket(playerTeleportRemaining));
                context.reply(ModSettingsSyncPacket.fromConfig());

                LOGGER.debug("Sent home list to player {} ({} homes)",
                    serverPlayer.getName().getString(), homeDataList.size());
            }
        });
    }

    public static void handlePlayerTeleportCooldownRequest(PlayerTeleportCooldownRequestPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                CooldownManager cooldownMgr = CooldownManager.getInstance();
                long remaining = cooldownMgr.getRemainingTicks(
                    serverPlayer.getUUID(), PlayerTeleportManager.PLAYER_TP_HOME_NAME);
                context.reply(new PlayerTeleportCooldownPacket(remaining));
            }
        });
    }

    /**
     * Handle teleport request from client.
     */
    public static void handleTeleportRequest(TeleportRequestPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                String homeName = packet.homeName();

                if (packet.teleportType() == TeleportRequestPacket.TeleportType.NORMAL) {
                    // Normal teleport (use existing command logic)
                    HomeStorage storage = HomeStorage.getInstance();
                    HomeLocation location = storage.getHome(serverPlayer.getUUID(), homeName);

                    if (location == null) {
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§cHome '" + homeName + "' not found!"));
                        return;
                    }

                    // Use the existing goHome logic from HomeCommands
                    try {
                        // Get server from the player's level
                        ServerLevel currentLevel = (ServerLevel) serverPlayer.level();
                        net.minecraft.server.MinecraftServer server = currentLevel.getServer();

                        ServerLevel targetLevel = server.getLevel(location.levelKey());
                        if (targetLevel == null) {
                            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                "§cInvalid dimension!"));
                            return;
                        }

                        // Creation lock (cannot teleport until home matures)
                        int creationSeconds = com.tphome.simplygohome.Config.homeCreationCooldownSeconds.get();
                        if (location.isCreationLocked(creationSeconds)) {
                            long remainingCreation = location.getCreationRemainingTicks(creationSeconds);
                            String timeStr = CooldownManager.getInstance().formatTime(remainingCreation);
                            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                "§cThis home was just created. Wait " + timeStr + " before teleporting."));
                            return;
                        }

                        if (!com.tphome.simplygohome.util.DimensionRules.canTeleportToHomeFrom(serverPlayer.level(), location)) {
                            String msg = com.tphome.simplygohome.util.DimensionRules.isTheEnd(location)
                                    && !com.tphome.simplygohome.Config.allowTeleportToHomesInEnd.get()
                                    ? com.tphome.simplygohome.util.DimensionRules.endHomeBlockedMessage()
                                    : com.tphome.simplygohome.util.DimensionRules.crossDimensionBlockedMessage();
                            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c" + msg));
                            return;
                        }

                        // Start teleport delay (from HomeCommands logic)
                        CooldownManager cooldownMgr = CooldownManager.getInstance();
                        if (cooldownMgr.isOnCooldown(serverPlayer.getUUID(), homeName)) {
                            long remaining = cooldownMgr.getRemainingTicks(serverPlayer.getUUID(), homeName);
                            String timeStr = cooldownMgr.formatTime(remaining);
                            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                "§cCooldown remaining: " + timeStr));
                            return;
                        }

                        // Start teleport with delay
                        com.tphome.simplygohome.teleport.TeleportDelayManager.getInstance().startTeleport(
                            serverPlayer, homeName, () -> {
                                serverPlayer.teleportTo(targetLevel,
                                    location.blockPos().getX() + 0.5,
                                    (double) location.blockPos().getY(),
                                    location.blockPos().getZ() + 0.5,
                                    java.util.Collections.emptySet(),
                                    location.yaw(),
                                    location.pitch(),
                                    false);

                                cooldownMgr.startCooldown(serverPlayer.getUUID(), homeName);
                                serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                    "§aTeleported to home '" + homeName + "'."));
                            });

                    } catch (Exception e) {
                        LOGGER.error("Error during teleport", e);
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§cTeleport failed!"));
                    }

                } else if (packet.teleportType() == TeleportRequestPacket.TeleportType.EMERGENCY) {
                    // Emergency teleport - just initiate request
                    if (!com.tphome.simplygohome.Config.enableEmergency.get()) {
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§cEmergency teleport is disabled by the server."));
                        return;
                    }

                    HomeStorage storage = HomeStorage.getInstance();
                    HomeLocation location = storage.getHome(serverPlayer.getUUID(), homeName);

                    if (location == null) {
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§cHome '" + homeName + "' not found!"));
                        return;
                    }

                    int creationSeconds = com.tphome.simplygohome.Config.homeCreationCooldownSeconds.get();
                    if (location.isCreationLocked(creationSeconds)) {
                        long remainingCreation = location.getCreationRemainingTicks(creationSeconds);
                        String timeStr = CooldownManager.getInstance().formatTime(remainingCreation);
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§cThis home was just created. Wait " + timeStr + " before teleporting."));
                        return;
                    }

                    if (!com.tphome.simplygohome.util.DimensionRules.canTeleportToHomeFrom(serverPlayer.level(), location)) {
                        String msg = com.tphome.simplygohome.util.DimensionRules.isTheEnd(location)
                                && !com.tphome.simplygohome.Config.allowTeleportToHomesInEnd.get()
                                ? com.tphome.simplygohome.util.DimensionRules.endHomeBlockedMessage()
                                : com.tphome.simplygohome.util.DimensionRules.crossDimensionBlockedMessage();
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c" + msg));
                        return;
                    }

                    try {
                        // Get server from the player's level
                        ServerLevel currentLevel = (ServerLevel) serverPlayer.level();
                        net.minecraft.server.MinecraftServer server = currentLevel.getServer();

                        ServerLevel targetLevel = server.getLevel(location.levelKey());
                        if (targetLevel == null) {
                            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                "§cInvalid dimension!"));
                            return;
                        }

                        // Request emergency teleport
                        EmergencyTeleportHandler.EmergencyResult result =
                            EmergencyTeleportHandler.getInstance().requestEmergency(
                                serverPlayer, homeName, location, targetLevel);

                        if (result.needsConfirmation()) {
                            // Debug logging
                            LOGGER.info("Emergency teleport needs confirmation - shouldOpenGui: {}, itemCount: {}", result.shouldOpenGui(), result.getItemCount());

                            if (result.shouldOpenGui()) {
                                // Send packet to client to open GUI
                                EmergencyTeleportConfirmPacket confirmPacket = new EmergencyTeleportConfirmPacket(
                                    result.getHomeName(),
                                    result.getItemName(),
                                    result.getItemCount(),
                                    result.getRemainingTicks(),
                                    result.getDebuffDurationMinutes(),
                                    result.getWeaknessAmplifier(),
                                    result.getSlownessAmplifier()
                                );

                                LOGGER.info("Sending emergency teleport GUI packet to client for home: {}", result.getHomeName());
                                context.reply(confirmPacket);
                            } else {
                                // Fallback to chat-based confirmation
                                LOGGER.info("Using fallback chat confirmation for emergency teleport");
                                sendEmergencyTeleportChatConfirmation(serverPlayer, homeName, result);
                            }
                        } else if (!result.isSuccess()) {
                            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                "§c" + result.getMessage()));
                        }

                    } catch (Exception e) {
                        LOGGER.error("Error during emergency teleport", e);
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§cEmergency teleport failed!"));
                    }
                }
            }
        });
    }

    /**
     * Handle acceleration request from client.
     */
    public static void handleAccelerateRequest(AccelerateRequestPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                AccelerationManager accelMgr = AccelerationManager.getInstance();
                AccelerationManager.AccelerationResult result = accelMgr.accelerate(
                    serverPlayer, packet.homeName(), packet.recipeId());

                if (result.isSuccess()) {
                    serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "§a" + result.getMessage()));

                    // Send updated home list
                    handleHomeListRequest(new HomeListRequestPacket(), context);
                } else {
                    serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "§c" + result.getMessage()));
                }
            }
        });
    }

    /**
     * Sends emergency teleport confirmation via chat (fallback method).
     */
    private static void sendEmergencyTeleportChatConfirmation(ServerPlayer serverPlayer, String homeName,
                                                          com.tphome.simplygohome.emergency.EmergencyTeleportHandler.EmergencyResult result) {
        long remainingSeconds = result.getRemainingTicks() / 20;
        long remainingMinutes = remainingSeconds / 60;

        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
            "§c⚠ EMERGENCY TELEPORT WARNING ⚠"));
        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
            "§eTarget: §f" + homeName));
        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
            "§eRequired: §f" + result.getItemCount() + " x " + result.getItemName()));

        if (remainingMinutes > 0) {
            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "§eDebuffs: §cWeakness II for " + remainingMinutes + "m, Slowness I for " + (remainingMinutes/2) + "m"));
        } else {
            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "§eDebuffs: §aNone (no cooldown)"));
        }

        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
            "§aType /confirmemergency to proceed"));
    }

    /**
     * Handle emergency teleport confirmation response from client.
     */
    public static void handleEmergencyTeleportConfirmResponse(EmergencyTeleportConfirmResponsePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                EmergencyTeleportHandler handler = EmergencyTeleportHandler.getInstance();

                if (packet.confirm()) {
                    // Player confirmed emergency teleport
                    EmergencyTeleportHandler.EmergencyResult result = handler.confirmEmergency(serverPlayer);

                    if (result.isSuccess()) {
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§aEmergency teleport completed!"));

                        // Close all UI screens and inventory
                        serverPlayer.closeContainer();
                    } else {
                        serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§c" + result.getMessage()));
                    }
                } else {
                    // Player cancelled emergency teleport
                    handler.cancelEmergency(serverPlayer.getUUID());
                    serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "§7Emergency teleport cancelled."));
                }

                LOGGER.debug("Emergency teleport {} by player {}",
                    packet.confirm() ? "confirmed" : "cancelled",
                    serverPlayer.getName().getString());
            }
        });
    }

    /**
     * Handle death location request from client.
     */
    public static void handleDeathLocationRequest(DeathLocationRequestPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                DeathLocationManager deathMgr = DeathLocationManager.get();
                CooldownManager cooldownMgr = CooldownManager.getInstance();

                boolean hasDeathLocation = deathMgr.hasDeathLocation(serverPlayer.getUUID());
                String dimensionKey = "";
                int x = 0, y = 0, z = 0;
                long remainingCooldownTicks = 0;

                if (hasDeathLocation) {
                    HomeLocation deathLoc = deathMgr.getDeathLocation(serverPlayer.getUUID());
                    if (deathLoc != null) {
                        dimensionKey = deathLoc.levelKey().identifier().toString();
                        x = deathLoc.blockPos().getX();
                        y = deathLoc.blockPos().getY();
                        z = deathLoc.blockPos().getZ();
                    }
                    remainingCooldownTicks = cooldownMgr.getRemainingTicks(
                        serverPlayer.getUUID(), DeathCommands.DEATH_HOME_NAME);
                }

                DeathLocationResponsePacket response = new DeathLocationResponsePacket(
                    hasDeathLocation, dimensionKey, x, y, z, remainingCooldownTicks);
                context.reply(response);

                LOGGER.debug("Sent death location data to player {} (hasLocation: {}, cooldown: {} ticks)",
                    serverPlayer.getName().getString(), hasDeathLocation, remainingCooldownTicks);
            }
        });
    }

}
