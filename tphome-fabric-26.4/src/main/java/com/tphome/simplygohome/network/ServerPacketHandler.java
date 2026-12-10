package com.tphome.simplygohome.network;

import com.tphome.simplygohome.acceleration.AccelerationManager;
import com.tphome.simplygohome.command.DeathCommands;
import com.tphome.simplygohome.cooldown.CooldownManager;
import com.tphome.simplygohome.data.DeathLocationManager;
import com.tphome.simplygohome.data.HomeLocation;
import com.tphome.simplygohome.data.HomeStorage;
import com.tphome.simplygohome.emergency.EmergencyTeleportHandler;
import com.tphome.simplygohome.playerteleport.PlayerTeleportManager;
import com.tphome.simplygohome.teleport.TeleportDelayManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class ServerPacketHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(ServerPacketHandler.class);

    private ServerPacketHandler() {
    }

    public static void handleHomeListRequest(HomeListRequestPacket packet, ServerPlayer player) {
        HomeStorage storage = HomeStorage.getInstance();
        Map<String, HomeLocation> homes = storage.getHomes(player.getUUID());
        List<HomeListResponsePacket.HomeData> homeDataList = new ArrayList<>();
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        int creationCooldownSeconds = com.tphome.simplygohome.Config.homeCreationCooldownSeconds.get();

        for (Map.Entry<String, HomeLocation> entry : homes.entrySet()) {
            String name = entry.getKey();
            HomeLocation loc = entry.getValue();
            homeDataList.add(new HomeListResponsePacket.HomeData(
                name,
                loc.levelKey().identifier().toString(),
                loc.blockPos().getX(),
                loc.blockPos().getY(),
                loc.blockPos().getZ(),
                cooldownMgr.getRemainingTicks(player.getUUID(), name),
                loc.getCreationRemainingTicks(creationCooldownSeconds)
            ));
        }

        FabricNetwork.sendToPlayer(player, new HomeListResponsePacket(homeDataList));
        long playerTeleportRemaining = cooldownMgr.getRemainingTicks(player.getUUID(), PlayerTeleportManager.PLAYER_TP_HOME_NAME);
        FabricNetwork.sendToPlayer(player, new PlayerTeleportCooldownPacket(playerTeleportRemaining));
        FabricNetwork.sendToPlayer(player, ModSettingsSyncPacket.fromConfig());
        LOGGER.debug("Sent home list to player {} ({} homes)", player.getName().getString(), homeDataList.size());
    }

    public static void handlePlayerTeleportCooldownRequest(PlayerTeleportCooldownRequestPacket packet, ServerPlayer player) {
        long remaining = CooldownManager.getInstance().getRemainingTicks(player.getUUID(), PlayerTeleportManager.PLAYER_TP_HOME_NAME);
        FabricNetwork.sendToPlayer(player, new PlayerTeleportCooldownPacket(remaining));
    }

    public static void handleTeleportRequest(TeleportRequestPacket packet, ServerPlayer player) {
        String homeName = packet.homeName();
        HomeStorage storage = HomeStorage.getInstance();
        HomeLocation location = storage.getHome(player.getUUID(), homeName);
        if (location == null) {
            player.sendSystemMessage(Component.literal("§cHome '" + homeName + "' not found!"));
            return;
        }

        MinecraftServer server = player.level().getServer();
        ServerLevel targetLevel = server.getLevel(location.levelKey());
        if (targetLevel == null) {
            player.sendSystemMessage(Component.literal("§cInvalid dimension!"));
            return;
        }

        if (packet.teleportType() == TeleportRequestPacket.TeleportType.NORMAL) {
            handleNormalTeleport(player, homeName, location, targetLevel);
        } else if (packet.teleportType() == TeleportRequestPacket.TeleportType.EMERGENCY) {
            handleEmergencyTeleport(player, homeName, location, targetLevel);
        }
    }

    private static void handleNormalTeleport(ServerPlayer player, String homeName, HomeLocation location, ServerLevel targetLevel) {
        int creationSeconds = com.tphome.simplygohome.Config.homeCreationCooldownSeconds.get();
        if (location.isCreationLocked(creationSeconds)) {
            long remainingCreation = location.getCreationRemainingTicks(creationSeconds);
            player.sendSystemMessage(Component.literal(
                "§cThis home was just created. Wait " + CooldownManager.getInstance().formatTime(remainingCreation) + " before teleporting."));
            return;
        }

        if (!com.tphome.simplygohome.util.DimensionRules.canTeleportToHomeFrom(player.level(), location)) {
            String msg = com.tphome.simplygohome.util.DimensionRules.isTheEnd(location)
                    && !com.tphome.simplygohome.Config.allowTeleportToHomesInEnd.get()
                    ? com.tphome.simplygohome.util.DimensionRules.endHomeBlockedMessage()
                    : com.tphome.simplygohome.util.DimensionRules.crossDimensionBlockedMessage();
            player.sendSystemMessage(Component.literal("§c" + msg));
            return;
        }

        CooldownManager cooldownMgr = CooldownManager.getInstance();
        if (cooldownMgr.isOnCooldown(player.getUUID(), homeName)) {
            player.sendSystemMessage(Component.literal("§cCooldown remaining: " + cooldownMgr.formatTime(cooldownMgr.getRemainingTicks(player.getUUID(), homeName))));
            return;
        }

        TeleportDelayManager.getInstance().startTeleport(player, homeName, () -> {
            player.teleportTo(targetLevel,
                location.blockPos().getX() + 0.5,
                location.blockPos().getY(),
                location.blockPos().getZ() + 0.5,
                Collections.emptySet(),
                location.yaw(),
                location.pitch(),
                false);
            cooldownMgr.startCooldown(player.getUUID(), homeName);
            player.sendSystemMessage(Component.literal("§aTeleported to home '" + homeName + "'."));
        });
    }

    private static void handleEmergencyTeleport(ServerPlayer player, String homeName, HomeLocation location, ServerLevel targetLevel) {
        if (!com.tphome.simplygohome.Config.enableEmergency.get()) {
            player.sendSystemMessage(Component.literal("§cEmergency teleport is disabled by the server."));
            return;
        }
        int creationSeconds = com.tphome.simplygohome.Config.homeCreationCooldownSeconds.get();
        if (location.isCreationLocked(creationSeconds)) {
            long remainingCreation = location.getCreationRemainingTicks(creationSeconds);
            player.sendSystemMessage(Component.literal(
                "§cThis home was just created. Wait " + CooldownManager.getInstance().formatTime(remainingCreation) + " before teleporting."));
            return;
        }
        if (!com.tphome.simplygohome.util.DimensionRules.canTeleportToHomeFrom(player.level(), location)) {
            String msg = com.tphome.simplygohome.util.DimensionRules.isTheEnd(location)
                    && !com.tphome.simplygohome.Config.allowTeleportToHomesInEnd.get()
                    ? com.tphome.simplygohome.util.DimensionRules.endHomeBlockedMessage()
                    : com.tphome.simplygohome.util.DimensionRules.crossDimensionBlockedMessage();
            player.sendSystemMessage(Component.literal("§c" + msg));
            return;
        }
        try {
            EmergencyTeleportHandler.EmergencyResult result =
                EmergencyTeleportHandler.getInstance().requestEmergency(player, homeName, location, targetLevel);

            if (result.needsConfirmation()) {
                if (result.shouldOpenGui()) {
                    FabricNetwork.sendToPlayer(player, new EmergencyTeleportConfirmPacket(
                        result.getHomeName(),
                        result.getItemName(),
                        result.getItemCount(),
                        result.getRemainingTicks(),
                        result.getDebuffDurationMinutes(),
                        result.getWeaknessAmplifier(),
                        result.getSlownessAmplifier()
                    ));
                } else {
                    sendEmergencyTeleportChatConfirmation(player, homeName, result);
                }
            } else if (!result.isSuccess()) {
                player.sendSystemMessage(Component.literal("§c" + result.getMessage()));
            }
        } catch (Exception e) {
            LOGGER.error("Error during emergency teleport", e);
            player.sendSystemMessage(Component.literal("§cEmergency teleport failed!"));
        }
    }

    public static void handleAccelerateRequest(AccelerateRequestPacket packet, ServerPlayer player) {
        AccelerationManager.AccelerationResult result =
            AccelerationManager.getInstance().accelerate(player, packet.homeName(), packet.recipeId());
        player.sendSystemMessage(Component.literal((result.isSuccess() ? "§a" : "§c") + result.getMessage()));
        if (result.isSuccess()) {
            handleHomeListRequest(new HomeListRequestPacket(), player);
        }
    }

    private static void sendEmergencyTeleportChatConfirmation(ServerPlayer player, String homeName,
                                                             EmergencyTeleportHandler.EmergencyResult result) {
        long remainingMinutes = result.getRemainingTicks() / 20 / 60;
        player.sendSystemMessage(Component.literal("§c⚠ EMERGENCY TELEPORT WARNING ⚠"));
        player.sendSystemMessage(Component.literal("§eTarget: §f" + homeName));
        player.sendSystemMessage(Component.literal("§eRequired: §f" + result.getItemCount() + " x " + result.getItemName()));
        if (remainingMinutes > 0) {
            player.sendSystemMessage(Component.literal("§eDebuffs: §cWeakness II for " + remainingMinutes + "m, Slowness I for " + (remainingMinutes / 2) + "m"));
        } else {
            player.sendSystemMessage(Component.literal("§eDebuffs: §aNone (no cooldown)"));
        }
        player.sendSystemMessage(Component.literal("§aType /confirmemergency to proceed"));
    }

    public static void handleEmergencyTeleportConfirmResponse(EmergencyTeleportConfirmResponsePacket packet, ServerPlayer player) {
        EmergencyTeleportHandler handler = EmergencyTeleportHandler.getInstance();
        if (packet.confirm()) {
            EmergencyTeleportHandler.EmergencyResult result = handler.confirmEmergency(player);
            player.sendSystemMessage(Component.literal((result.isSuccess() ? "§aEmergency teleport completed!" : "§c" + result.getMessage())));
            if (result.isSuccess()) {
                player.closeContainer();
            }
        } else {
            handler.cancelEmergency(player.getUUID());
            player.sendSystemMessage(Component.literal("§7Emergency teleport cancelled."));
        }
    }

    public static void handleDeathLocationRequest(DeathLocationRequestPacket packet, ServerPlayer player) {
        DeathLocationManager deathMgr = DeathLocationManager.get();
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        boolean hasDeathLocation = deathMgr.hasDeathLocation(player.getUUID());
        String dimensionKey = "";
        int x = 0;
        int y = 0;
        int z = 0;
        long remainingCooldownTicks = 0;

        if (hasDeathLocation) {
            HomeLocation deathLoc = deathMgr.getDeathLocation(player.getUUID());
            if (deathLoc != null) {
                dimensionKey = deathLoc.levelKey().identifier().toString();
                x = deathLoc.blockPos().getX();
                y = deathLoc.blockPos().getY();
                z = deathLoc.blockPos().getZ();
            }
            remainingCooldownTicks = cooldownMgr.getRemainingTicks(player.getUUID(), DeathCommands.DEATH_HOME_NAME);
        }

        FabricNetwork.sendToPlayer(player, new DeathLocationResponsePacket(hasDeathLocation, dimensionKey, x, y, z, remainingCooldownTicks));
    }
}
