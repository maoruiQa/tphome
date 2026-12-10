package com.tphome.simplygohome;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.tphome.simplygohome.cooldown.CooldownManager;
import com.tphome.simplygohome.data.HomeStorage;
import com.tphome.simplygohome.data.DeathLocationManager;
import com.tphome.simplygohome.data.HomeLocation;
import com.tphome.simplygohome.command.HomeCommands;
import com.tphome.simplygohome.command.DeathCommands;
import com.tphome.simplygohome.command.AdminCommands;
import com.tphome.simplygohome.playerteleport.PlayerTeleportManager;
import com.tphome.simplygohome.teleport.TeleportDelayManager;
import com.tphome.simplygohome.network.*;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.minecraft.ChatFormatting;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(TPHome.MODID)
public class TPHome {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "tphome";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();

    // Store mod container for config access
    private static ModContainer modContainer;

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public TPHome(IEventBus modEventBus, ModContainer modContainer) {
        // Store mod container for config access
        TPHome.modContainer = modContainer;

        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register network packets
        modEventBus.addListener(this::registerNetworkPackets);

        // Register ourselves for server and other game events we are interested in.
        NeoForge.EVENT_BUS.register(this);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.LOCAL, Config.SPEC, "tphome-common.toml");
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("TP Home mod initializing...");
        // Note: Configuration is auto-managed by NeoForge's ModConfigSpec system
        // Users can edit config/tphome-common.toml manually or use admin commands
    }

    /**
     * Saves the current configuration to file immediately.
     * This method forces the config to be written to disk.
     *
     * Note: NeoForge's ModConfigSpec automatically manages config file I/O.
     * When config values are changed via .set(), they update in memory.
     * The config file is automatically saved by NeoForge's config system,
     * but this method provides explicit save functionality.
     */
    public static void saveConfig() {
        try {
            LOGGER.info("Saving TP Home configuration...");

            // Get config file path
            java.nio.file.Path configPath = java.nio.file.Paths.get("config", "tphome-common.toml");

            if (java.nio.file.Files.exists(configPath)) {
                // Use NightConfig's CommentedFileConfig to save
                com.electronwill.nightconfig.core.file.CommentedFileConfig fileConfig =
                    com.electronwill.nightconfig.core.file.CommentedFileConfig.builder(configPath)
                        .sync()
                        .autosave()
                        .build();

                fileConfig.load();

                // Update values in the file config
                fileConfig.set("cooldown.defaultCooldownSeconds", Config.defaultCooldownSeconds.get());
                fileConfig.set("cooldown.playerTeleportCooldownSeconds", Config.playerTeleportCooldownSeconds.get());
                fileConfig.set("cooldown.deathTeleportCooldownSeconds", Config.deathTeleportCooldownSeconds.get());
                fileConfig.set("cooldown.homeCreationCooldownSeconds", Config.homeCreationCooldownSeconds.get());
                fileConfig.set("cooldown.teleportDelaySeconds", Config.teleportDelaySeconds.get());
                fileConfig.set("acceleration.enabled", Config.enableAcceleration.get());
                fileConfig.set("emergency.enabled", Config.enableEmergency.get());
                fileConfig.set("emergency.baseItems", Config.emergencyBaseItems.get());
                fileConfig.set("emergency.itemPerSecond", Config.emergencyItemPerSecond.get());
                fileConfig.set("death.enabled", Config.enableDeathTeleport.get());
                fileConfig.set("end.allowTpaToPlayersInEnd", Config.allowTpaToPlayersInEnd.get());
                fileConfig.set("end.allowSetHomeInEnd", Config.allowSetHomeInEnd.get());
                fileConfig.set("end.allowDeathTeleportInEnd", Config.allowDeathTeleportInEnd.get());
                fileConfig.set("end.allowCrossDimensionHomeTeleport", Config.allowCrossDimensionHomeTeleport.get());
                fileConfig.set("end.allowTeleportToHomesInEnd", Config.allowTeleportToHomesInEnd.get());

                // Save to disk
                fileConfig.save();
                fileConfig.close();

                LOGGER.info("TP Home configuration saved successfully to {}", configPath.toAbsolutePath());
            } else {
                LOGGER.warn("Config file does not exist at: {}", configPath.toAbsolutePath());
            }
        } catch (Exception e) {
            LOGGER.error("Failed to save TP Home configuration", e);
        }
    }

    /**
     * Push current feature flags / end rules to all online players for GUI state.
     */
    public static void syncSettingsToAllPlayers() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        ModSettingsSyncPacket packet = ModSettingsSyncPacket.fromConfig();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.connection.send(packet);
        }
    }

    public static void syncSettingsToPlayer(ServerPlayer player) {
        if (player != null) {
            player.connection.send(ModSettingsSyncPacket.fromConfig());
        }
    }

    private void registerNetworkPackets(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(MODID);

        // Client to Server packets
        registrar.playToServer(
            HomeListRequestPacket.TYPE,
            HomeListRequestPacket.STREAM_CODEC,
            ServerPacketHandler::handleHomeListRequest
        );

        registrar.playToServer(
            TeleportRequestPacket.TYPE,
            TeleportRequestPacket.STREAM_CODEC,
            ServerPacketHandler::handleTeleportRequest
        );

        registrar.playToServer(
            AccelerateRequestPacket.TYPE,
            AccelerateRequestPacket.STREAM_CODEC,
            ServerPacketHandler::handleAccelerateRequest
        );

        registrar.playToServer(
            PlayerTeleportCooldownRequestPacket.TYPE,
            PlayerTeleportCooldownRequestPacket.STREAM_CODEC,
            ServerPacketHandler::handlePlayerTeleportCooldownRequest
        );

        registrar.playToServer(
            EmergencyTeleportConfirmResponsePacket.TYPE,
            EmergencyTeleportConfirmResponsePacket.STREAM_CODEC,
            ServerPacketHandler::handleEmergencyTeleportConfirmResponse
        );

        registrar.playToServer(
            DeathLocationRequestPacket.TYPE,
            DeathLocationRequestPacket.STREAM_CODEC,
            ServerPacketHandler::handleDeathLocationRequest
        );

        // Server to Client packets - use proxy to avoid loading client classes on server
        registrar.playToClient(
            HomeListResponsePacket.TYPE,
            HomeListResponsePacket.STREAM_CODEC,
            ClientPacketHandlerProxy::handleHomeListResponse
        );

        registrar.playToClient(
            PlayerTeleportCooldownPacket.TYPE,
            PlayerTeleportCooldownPacket.CODEC,
            ClientPacketHandlerProxy::handlePlayerTeleportCooldown
        );

        registrar.playToClient(
            EmergencyTeleportConfirmPacket.TYPE,
            EmergencyTeleportConfirmPacket.STREAM_CODEC,
            ClientPacketHandlerProxy::handleEmergencyTeleportConfirm
        );

        registrar.playToClient(
            DeathLocationResponsePacket.TYPE,
            DeathLocationResponsePacket.STREAM_CODEC,
            ClientPacketHandlerProxy::handleDeathLocationResponse
        );

        registrar.playToClient(
            ModSettingsSyncPacket.TYPE,
            ModSettingsSyncPacket.STREAM_CODEC,
            ClientPacketHandlerProxy::handleModSettingsSync
        );

        LOGGER.info("TP Home: Registered network packets");
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        HomeStorage.initOnServerStarting();
        DeathLocationManager.initOnServerStarting();
        LOGGER.info("TP Home: Server starting - loaded home data and death locations");
    }

    // Register commands
    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        HomeCommands.register(event.getDispatcher());
        DeathCommands.register(event.getDispatcher());
        AdminCommands.register(event.getDispatcher());
        LOGGER.info("TP Home: Registered commands");
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        HomeStorage.get().save();
        DeathLocationManager.get().save();
        LOGGER.info("TP Home: Server stopping - saved home data and death locations");
    }

    // Update cooldowns for online players every tick
    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            // Only update every 20 ticks (1 second) to reduce performance impact
            if (serverPlayer.tickCount % 20 == 0) {
                CooldownManager.getInstance().updatePlayerCooldowns(serverPlayer);

                // Check for expired teleport requests every second (20 ticks)
                // This ensures timely notifications when requests expire
                PlayerTeleportManager.getInstance().checkExpiredRequests(ServerLifecycleHooks.getCurrentServer());
            }

            // Update teleport delays every tick
            TeleportDelayManager.getInstance().tick(serverPlayer);
        }
    }

    // Save player data when they log off
    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TeleportDelayManager.getInstance().cancelTeleport(player.getUUID());
        }
        HomeStorage.get().save();
        DeathLocationManager.get().save();
    }

    // Record death location when player dies
    @SubscribeEvent
    public void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Record death location
            HomeLocation deathLoc = new HomeLocation(
                player.level().dimension(),
                player.blockPosition(),
                player.getYHeadRot(),
                player.getXRot()
            );
            DeathLocationManager.get().recordDeathLocation(player.getUUID(), deathLoc);

            // Notify player
            player.sendSystemMessage(Component.literal("§7Your death location has been recorded. Use §6/godeath§7 to return.").withStyle(ChatFormatting.GRAY));
            LOGGER.info("Recorded death location for player: " + player.getName().getString());
        }
    }

    // Send welcome message to new players
    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Always sync settings / cooldowns for GUI
            syncSettingsToPlayer(player);
            PlayerTeleportManager.getInstance().syncCooldownToPlayer(player);

            if (!HomeStorage.get().isShowJoinMessages(player.getUUID())) {
                return;
            }

            // Send welcome message directly
            player.sendSystemMessage(Component.literal("§a=== TP Home Mod ==="));
            player.sendSystemMessage(Component.literal("§eUse commands: §6/sethome§e, §6/gohome§e, §6/deletehome§e, §6/homelist"));
            player.sendSystemMessage(Component.literal("§eType §6/tpa <player>§e to teleport to other players"));
            player.sendSystemMessage(Component.literal("§eType §6/godeath§e to return to your last death location"));
            player.sendSystemMessage(Component.literal("§7Visit homes to start your cooldown, accelerate with items, or use emergency teleport!"));
            player.sendSystemMessage(Component.literal("§7Disable these tips anytime with §6/tphomemsg off"));

            // Show OP cooldown commands if player has permission
            if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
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
}
