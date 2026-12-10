package com.tphome.simplygohome;

import com.mojang.logging.LogUtils;
import com.tphome.simplygohome.command.AdminCommands;
import com.tphome.simplygohome.command.DeathCommands;
import com.tphome.simplygohome.command.HomeCommands;
import com.tphome.simplygohome.cooldown.CooldownManager;
import com.tphome.simplygohome.data.DeathLocationManager;
import com.tphome.simplygohome.data.HomeLocation;
import com.tphome.simplygohome.data.HomeStorage;
import com.tphome.simplygohome.network.FabricNetwork;
import com.tphome.simplygohome.network.ModSettingsSyncPacket;
import com.tphome.simplygohome.playerteleport.PlayerTeleportManager;
import com.tphome.simplygohome.teleport.TeleportDelayManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import org.slf4j.Logger;

public class TPHome implements ModInitializer {
    public static final String MODID = "tphome";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static MinecraftServer currentServer;

    @Override
    public void onInitialize() {
        Config.load();
        FabricNetwork.registerPayloads();
        FabricNetwork.registerServerReceivers();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            HomeCommands.register(dispatcher);
            DeathCommands.register(dispatcher);
            AdminCommands.register(dispatcher);
            LOGGER.info("TP Home: Registered commands");
        });

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            currentServer = server;
            HomeStorage.get().load(server);
            DeathLocationManager.get().load(server);
            LOGGER.info("TP Home: Server starting - loaded home data and death locations");
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            HomeStorage.get().save();
            DeathLocationManager.get().save();
            currentServer = null;
            LOGGER.info("TP Home: Server stopping - saved home data and death locations");
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.tickCount % 20 == 0) {
                    CooldownManager.getInstance().updatePlayerCooldowns(player);
                    PlayerTeleportManager.getInstance().checkExpiredRequests(server);
                }
                TeleportDelayManager.getInstance().tick(player);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.player;
            TeleportDelayManager.getInstance().cancelTeleport(player.getUUID());
            HomeStorage.get().save();
            DeathLocationManager.get().save();
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            syncSettingsToPlayer(handler.player);
            PlayerTeleportManager.getInstance().syncCooldownToPlayer(handler.player);
            sendWelcome(handler.player);
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player) {
                HomeLocation deathLoc = new HomeLocation(
                    player.level().dimension(),
                    player.blockPosition(),
                    player.getYHeadRot(),
                    player.getXRot()
                );
                DeathLocationManager.get().recordDeathLocation(player.getUUID(), deathLoc);
                player.sendSystemMessage(Component.literal("§7Your death location has been recorded. Use §6/godeath§7 to return.").withStyle(ChatFormatting.GRAY));
                LOGGER.info("Recorded death location for player: {}", player.getName().getString());
            }
        });

        LOGGER.info("TP Home Fabric initialized");
    }

    public static MinecraftServer getCurrentServer() {
        return currentServer;
    }

    public static void saveConfig() {
        Config.save();
    }

    public static void syncSettingsToAllPlayers() {
        if (currentServer == null) {
            return;
        }
        ModSettingsSyncPacket packet = ModSettingsSyncPacket.fromConfig();
        for (ServerPlayer player : currentServer.getPlayerList().getPlayers()) {
            FabricNetwork.sendToPlayer(player, packet);
        }
    }

    public static void syncSettingsToPlayer(ServerPlayer player) {
        if (player != null) {
            FabricNetwork.sendToPlayer(player, ModSettingsSyncPacket.fromConfig());
        }
    }

    private static void sendWelcome(ServerPlayer player) {
        if (!HomeStorage.get().isShowJoinMessages(player.getUUID())) {
            return;
        }

        player.sendSystemMessage(Component.literal("§a=== TP Home Mod ==="));
        player.sendSystemMessage(Component.literal("§eUse commands: §6/sethome§e, §6/gohome§e, §6/deletehome§e, §6/homelist"));
        player.sendSystemMessage(Component.literal("§eType §6/tpa <player>§e to teleport to other players"));
        player.sendSystemMessage(Component.literal("§eType §6/godeath§e to return to your last death location"));
        player.sendSystemMessage(Component.literal("§7Visit homes to start your cooldown, accelerate with items, or use emergency teleport!"));
        player.sendSystemMessage(Component.literal("§7Disable these tips anytime with §6/tphomemsg off"));

        if (player.createCommandSourceStack().permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            player.sendSystemMessage(Component.literal(""));
            player.sendSystemMessage(Component.literal("§6=== Admin Commands ==="));
            player.sendSystemMessage(Component.literal("§e• §6/setcooldown home|player|death|delay|creation <seconds>"));
            player.sendSystemMessage(Component.literal("§e  Creation: §f" + Config.homeCreationCooldownSeconds.get() + "s | Delay: §f"
                + Config.teleportDelaySeconds.get() + "s"));
            player.sendSystemMessage(Component.literal("§e• §6/setfeature acceleration|emergency|death <true|false>"));
            player.sendSystemMessage(Component.literal("§e• §6/setendrule tpa|sethome|death|crossdim|tphome <true|false>"));
            player.sendSystemMessage(Component.literal("§e• §6/setemergency baseitems|rate ..."));
            player.sendSystemMessage(Component.literal("§e• §6/resetallconfigs §7- Reset all configurations to defaults"));
        }
    }
}
