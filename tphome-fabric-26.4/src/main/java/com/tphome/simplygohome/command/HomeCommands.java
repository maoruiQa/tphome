package com.tphome.simplygohome.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.TPHome;
import com.tphome.simplygohome.cooldown.CooldownManager;
import com.tphome.simplygohome.data.HomeCooldownData;
import com.tphome.simplygohome.data.HomeLocation;
import com.tphome.simplygohome.data.HomeStorage;
import com.tphome.simplygohome.acceleration.AccelerationManager;
import com.tphome.simplygohome.acceleration.AccelerationRecipe;
import com.tphome.simplygohome.emergency.EmergencyTeleportHandler;
import com.tphome.simplygohome.playerteleport.PlayerTeleportManager;
import com.tphome.simplygohome.teleport.TeleportDelayManager;
import com.tphome.simplygohome.util.DimensionRules;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.UUID;
import com.tphome.simplygohome.network.FabricNetwork;
import com.tphome.simplygohome.network.PlayerTeleportCooldownPacket;

/**
 * Brigadier commands for the TPHome mod.
 */
public class HomeCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("sethome").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .then(Commands.argument("name", StringArgument.word()).executes(HomeCommands::setHome));
        dispatcher.register(root);

        dispatcher.register(Commands.literal("deletehome").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .then(Commands.argument("name", StringArgument.word()).executes(HomeCommands::deleteHome)));

        dispatcher.register(Commands.literal("gohome").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .then(Commands.argument("name", StringArgument.word()).executes(HomeCommands::goHome)));

        dispatcher.register(Commands.literal("homelist").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL)).executes(HomeCommands::homeList));

        // Updated sethomelimit command
        dispatcher.register(Commands.literal("sethomelimit").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.argument("limit", IntegerArgument.integer(1, 100))
                        .then(Commands.literal("admins").executes(HomeCommands::setLimitAdmins))
                        .then(Commands.literal("regulars").executes(HomeCommands::setLimitRegulars))
                        .then(Commands.argument("player", StringArgument.word()).executes(HomeCommands::setLimitPlayer))
                ));

        // Manage custom limits
        dispatcher.register(Commands.literal("listcustomlimits").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("count").executes(HomeCommands::countCustomLimits))
                .then(Commands.literal("view")
                        .then(Commands.argument("start", IntegerArgument.integer(1))
                                .then(Commands.argument("end", IntegerArgument.integer(1))
                                        .executes(HomeCommands::viewCustomLimits))))
                .then(Commands.literal("clear")
                        .then(Commands.argument("player", StringArgument.word())
                                .executes(HomeCommands::clearCustomLimit)))
                .then(Commands.literal("clearrange")
                        .then(Commands.argument("start", IntegerArgument.integer(1))
                                .then(Commands.argument("end", IntegerArgument.integer(1))
                                        .executes(HomeCommands::clearCustomLimitRange))))
        );

        // ===== Player Teleport (TPA) Commands =====
        // /tpa <player> - Request to teleport to another player
        dispatcher.register(Commands.literal("tpa").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(HomeCommands::tpa)));

        // /tpaccept - Accept a teleport request
        dispatcher.register(Commands.literal("tpaccept").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .executes(HomeCommands::tpaccept));

        // /tpdeny - Deny a teleport request
        dispatcher.register(Commands.literal("tpdeny").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .executes(HomeCommands::tpdeny));

        // /tpacooldown - Check player teleport cooldown status
        dispatcher.register(Commands.literal("tpacooldown").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .executes(HomeCommands::tpaCooldown));

        // /acceleratetpa <recipeId> - Accelerate player teleport cooldown
        dispatcher.register(Commands.literal("acceleratetpa").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .then(Commands.argument("recipeId", StringArgument.word())
                        .executes(HomeCommands::accelerateTpa)));

        // /listptpaccelerations - List player teleport acceleration recipes
        dispatcher.register(Commands.literal("listptpaccelerations").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .executes(HomeCommands::listPtpAccelerations));

        // ===== Home Cooldown & Acceleration Commands =====
        // /cooldowninfo <home> - Show cooldown info for a home
        dispatcher.register(Commands.literal("cooldowninfo").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .then(Commands.argument("name", StringArgument.word())
                        .executes(HomeCommands::cooldownInfo)));

        // /acceleratehome <home> <recipeId> - Accelerate home cooldown
        dispatcher.register(Commands.literal("acceleratehome").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .then(Commands.argument("name", StringArgument.word())
                        .then(Commands.argument("recipeId", StringArgument.word())
                                .executes(HomeCommands::accelerateHome))));

        // /listaccelerations - List home acceleration recipes
        dispatcher.register(Commands.literal("listaccelerations").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .executes(HomeCommands::listAccelerations));

        // ===== Emergency Teleport Commands =====
        // /emergencyhome <home> - Emergency teleport to home (bypasses cooldown with cost)
        dispatcher.register(Commands.literal("emergencyhome").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .then(Commands.argument("name", StringArgument.word())
                        .executes(HomeCommands::emergencyHome)));

        // /confirmemergency - Confirm emergency teleport
        dispatcher.register(Commands.literal("confirmemergency").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .executes(HomeCommands::confirmEmergency));

        // /cancelemergency - Cancel emergency teleport
        dispatcher.register(Commands.literal("cancelemergency").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .executes(HomeCommands::cancelEmergency));

        // ===== Admin Configuration Commands =====
        // /setcooldown home|player|death|delay|creation <seconds>
        dispatcher.register(Commands.literal("setcooldown").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("home")
                        .then(Commands.argument("seconds", IntegerArgument.integer(0, 86400))
                                .executes(HomeCommands::setHomeCooldownDuration)))
                .then(Commands.literal("player")
                        .then(Commands.argument("seconds", IntegerArgument.integer(0, 86400))
                                .executes(HomeCommands::setPlayerCooldownDuration)))
                .then(Commands.literal("death")
                        .then(Commands.argument("seconds", IntegerArgument.integer(0, 86400))
                                .executes(HomeCommands::setDeathCooldownDuration)))
                .then(Commands.literal("delay")
                        .then(Commands.argument("seconds", IntegerArgument.integer(0, 60))
                                .executes(HomeCommands::setTeleportDelayDuration)))
                .then(Commands.literal("creation")
                        .then(Commands.argument("seconds", IntegerArgument.integer(0, 86400))
                                .executes(HomeCommands::setHomeCreationCooldownDuration))));

        // /setemergency baseitems <items> - Set emergency teleport base item cost
        dispatcher.register(Commands.literal("setemergency").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("baseitems")
                        .then(Commands.argument("items", IntegerArgument.integer(0, 64))
                                .executes(HomeCommands::setEmergencyBaseItems)))
                .then(Commands.literal("rate")
                        .then(Commands.argument("rate", DoubleArgument.doubleArg(0.0, 1.0))
                                .executes(HomeCommands::setEmergencyRate))));

        // /setfeature acceleration|emergency|death <true|false>
        dispatcher.register(Commands.literal("setfeature").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .executes(HomeCommands::showFeatureStatus)
                .then(Commands.literal("acceleration")
                        .then(Commands.argument("enabled", BooleanArgument.bool())
                                .executes(ctx -> setFeatureFlag(ctx, "acceleration"))))
                .then(Commands.literal("emergency")
                        .then(Commands.argument("enabled", BooleanArgument.bool())
                                .executes(ctx -> setFeatureFlag(ctx, "emergency"))))
                .then(Commands.literal("death")
                        .then(Commands.argument("enabled", BooleanArgument.bool())
                                .executes(ctx -> setFeatureFlag(ctx, "death")))));

        // /setendrule tpa|sethome|death|crossdim|tphome <true|false>
        dispatcher.register(Commands.literal("setendrule").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .executes(HomeCommands::showEndRuleStatus)
                .then(Commands.literal("tpa")
                        .then(Commands.argument("allowed", BooleanArgument.bool())
                                .executes(ctx -> setEndRule(ctx, "tpa"))))
                .then(Commands.literal("sethome")
                        .then(Commands.argument("allowed", BooleanArgument.bool())
                                .executes(ctx -> setEndRule(ctx, "sethome"))))
                .then(Commands.literal("death")
                        .then(Commands.argument("allowed", BooleanArgument.bool())
                                .executes(ctx -> setEndRule(ctx, "death"))))
                .then(Commands.literal("crossdim")
                        .then(Commands.argument("allowed", BooleanArgument.bool())
                                .executes(ctx -> setEndRule(ctx, "crossdim"))))
                .then(Commands.literal("tphome")
                        .then(Commands.argument("allowed", BooleanArgument.bool())
                                .executes(ctx -> setEndRule(ctx, "tphome")))));

        // /tphomemsg on|off|status — per-player join message preference (not OP)
        dispatcher.register(Commands.literal("tphomemsg").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
                .then(Commands.literal("on").executes(ctx -> setJoinMessages(ctx, true)))
                .then(Commands.literal("off").executes(ctx -> setJoinMessages(ctx, false)))
                .then(Commands.literal("status").executes(HomeCommands::joinMessageStatus))
                .executes(HomeCommands::joinMessageStatus));

        // /resetallconfigs - Reset all configurations to default
        dispatcher.register(Commands.literal("resetallconfigs").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .executes(HomeCommands::resetAllConfigs));
    }

    private static int setHome(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgument.getString(ctx, "name");

        if (!DimensionRules.canSetHomeIn(player.level())) {
            ctx.getSource().sendFailure(Component.literal(
                    "Setting homes in The End is disabled by the server.").withStyle(ChatFormatting.RED));
            return 0;
        }

        HomeStorage storage = HomeStorage.get();
        // Check admin status for limit calculation
        boolean isAdmin = player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        boolean ok = storage.addHome(player.getUUID(), name,
                new HomeLocation(player.level().dimension(), player.blockPosition(), player.getYHeadRot(), player.getXRot()), isAdmin);
        if (ok) {
            int creationSeconds = Config.homeCreationCooldownSeconds.get();
            if (creationSeconds > 0) {
                ctx.getSource().sendSuccess(() -> Component.literal(
                        "Home '" + name + "' set. You can teleport to it after "
                                + formatTime(creationSeconds * 20L) + ".")
                        .withStyle(ChatFormatting.GREEN), false);
            } else {
                ctx.getSource().sendSuccess(() -> Component.literal("Home '" + name + "' set.")
                        .withStyle(ChatFormatting.GREEN), false);
            }
            return 1;
        } else {
            int limit = storage.getEffectiveLimit(player.getUUID(), isAdmin);
            ctx.getSource().sendFailure(Component.literal("Home limit reached (" + limit + ")!").withStyle(ChatFormatting.RED));
            return 0;
        }
    }

    private static int deleteHome(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgument.getString(ctx, "name");
        HomeStorage storage = HomeStorage.get();
        if (storage.deleteHome(player.getUUID(), name)) {
            // Also remove cooldown data for this home
            storage.removeCooldown(player.getUUID(), name);
            ctx.getSource().sendSuccess(() -> Component.literal("Home '" + name + "' deleted.").withStyle(ChatFormatting.GREEN), false);
            return 1;
        }
        ctx.getSource().sendFailure(Component.literal("Home not found.").withStyle(ChatFormatting.RED));
        return 0;
    }

    private static int goHome(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgument.getString(ctx, "name");
        HomeStorage storage = HomeStorage.get();
        HomeLocation loc = storage.getHome(player.getUUID(), name);

        if (loc == null) {
            ctx.getSource().sendFailure(Component.literal("Home not found.").withStyle(ChatFormatting.RED));
            return 0;
        }

        // Creation lock — must wait after setting a home before first teleport
        int creationSeconds = Config.homeCreationCooldownSeconds.get();
        if (loc.isCreationLocked(creationSeconds)) {
            long remainingCreation = loc.getCreationRemainingTicks(creationSeconds);
            String timeStr = CooldownManager.getInstance().formatTime(remainingCreation);
            ctx.getSource().sendFailure(Component.literal(
                    "This home was just created. Wait " + timeStr + " before teleporting.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }

        if (!DimensionRules.canTeleportToHomeFrom(player.level(), loc)) {
            String msg = DimensionRules.isTheEnd(loc) && !Config.allowTeleportToHomesInEnd.get()
                    ? DimensionRules.endHomeBlockedMessage()
                    : DimensionRules.crossDimensionBlockedMessage();
            ctx.getSource().sendFailure(Component.literal(msg).withStyle(ChatFormatting.RED));
            return 0;
        }

        // Check cooldown
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        if (cooldownMgr.isOnCooldown(player.getUUID(), name)) {
            long remainingTicks = cooldownMgr.getRemainingTicks(player.getUUID(), name);
            cooldownMgr.sendCooldownMessage(player, name, remainingTicks);
            return 0;
        }

        ServerLevel targetLevel = ctx.getSource().getServer().getLevel(loc.levelKey());
        if (targetLevel == null) {
            ctx.getSource().sendFailure(Component.literal("Invalid dimension for home.").withStyle(ChatFormatting.RED));
            return 0;
        }

        // Start teleport delay
        boolean started = TeleportDelayManager.getInstance().startTeleport(player, name, () -> {
            // Perform teleport after delay
            player.teleportTo(targetLevel,
                    loc.blockPos().getX() + 0.5,
                    (double) loc.blockPos().getY(),
                    loc.blockPos().getZ() + 0.5,
                    java.util.Collections.emptySet(),
                    loc.yaw(),
                    loc.pitch(),
                    false);

            // Start cooldown after successful teleport
            cooldownMgr.startCooldown(player.getUUID(), name);

            player.sendSystemMessage(Component.literal("Teleported to home '" + name + "'.").withStyle(ChatFormatting.GREEN));
        });

        if (!started) {
            return 0; // Failed to start teleport (already in progress)
        }

        return 1;
    }

    private static int homeList(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        HomeStorage storage = HomeStorage.get();
        var homes = storage.getHomes(player.getUUID());
        // Update to use effective limit
        int limit = storage.getEffectiveLimit(player.getUUID(), player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));

        if (homes.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("You have no homes set. Use /sethome <name> to create one.").withStyle(ChatFormatting.YELLOW), false);
            return 1;
        }

        ctx.getSource().sendSuccess(() -> Component.literal("=== Your Homes (" + homes.size() + "/" + limit + ") ===").withStyle(ChatFormatting.AQUA), false);

        CooldownManager cooldownMgr = CooldownManager.getInstance();
        for (String homeName : homes.keySet()) {
            StringBuilder sb = new StringBuilder();
            sb.append("  ").append(homeName);

            if (Config.enableCooldownSystem.get() && cooldownMgr.isOnCooldown(player.getUUID(), homeName)) {
                long remainingTicks = cooldownMgr.getRemainingTicks(player.getUUID(), homeName);
                String timeStr = cooldownMgr.formatTime(remainingTicks);
                sb.append(" §e[Cooldown: ").append(timeStr).append("]");
            } else {
                sb.append(" §a[Available]");
            }

            ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        }

        return 1;
    }

    // --- New Limit Command Handlers ---

    private static void sendLimitHelp(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("§6Limit Priority: §eSpecific Player §6> §aRole (Admins/Regulars)"), false);
    }

    private static int setLimitAdmins(CommandContext<CommandSourceStack> ctx) {
        int limit = IntegerArgument.getInteger(ctx, "limit");
        HomeStorage.get().setAdminLimit(limit);
        
        // Calculate how many players have specific limits and might not be affected
        long ignoredCount = HomeStorage.get().getAllSpecificLimits().size();
        
        sendLimitHelp(ctx.getSource());
        ctx.getSource().sendSuccess(() -> Component.literal("Set default ADMIN home limit to " + limit + ".").withStyle(ChatFormatting.GREEN), true);
        if (ignoredCount > 0) {
            ctx.getSource().sendSuccess(() -> Component.literal("§eNote: " + ignoredCount + " players have specific limits set and may not be affected.").withStyle(ChatFormatting.YELLOW), false);
        }
        return 1;
    }

    private static int setLimitRegulars(CommandContext<CommandSourceStack> ctx) {
        int limit = IntegerArgument.getInteger(ctx, "limit");
        HomeStorage.get().setRegularLimit(limit);
        
        long ignoredCount = HomeStorage.get().getAllSpecificLimits().size();

        sendLimitHelp(ctx.getSource());
        ctx.getSource().sendSuccess(() -> Component.literal("Set default REGULAR home limit to " + limit + ".").withStyle(ChatFormatting.GREEN), true);
        if (ignoredCount > 0) {
            ctx.getSource().sendSuccess(() -> Component.literal("§eNote: " + ignoredCount + " players have specific limits set and may not be affected.").withStyle(ChatFormatting.YELLOW), false);
        }
        return 1;
    }

    private static int setLimitPlayer(CommandContext<CommandSourceStack> ctx) {
        int limit = IntegerArgument.getInteger(ctx, "limit");
        String playerName = StringArgument.getString(ctx, "player");
        
        // Lookup profile (Online players only for now due to API changes)
        ServerPlayer player = ctx.getSource().getServer().getPlayerList().getPlayerByName(playerName);
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Player '" + playerName + "' is not online. (Offline support unavailable)").withStyle(ChatFormatting.RED));
            return 0;
        }
        
        HomeStorage.get().setSpecificLimit(player.getUUID(), limit);
        sendLimitHelp(ctx.getSource());
        ctx.getSource().sendSuccess(() -> Component.literal("Set specific home limit for " + playerName + " to " + limit + ". (Priority > Role Defaults)").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int countCustomLimits(CommandContext<CommandSourceStack> ctx) {
        int count = HomeStorage.get().getAllSpecificLimits().size();
        ctx.getSource().sendSuccess(() -> Component.literal("Total players with specific limits: " + count).withStyle(ChatFormatting.AQUA), false);
        return count;
    }

    private static int viewCustomLimits(CommandContext<CommandSourceStack> ctx) {
        int start = IntegerArgument.getInteger(ctx, "start");
        int end = IntegerArgument.getInteger(ctx, "end");
        var limits = HomeStorage.get().getAllSpecificLimits();
        
        if (start > end || start < 1) {
             ctx.getSource().sendFailure(Component.literal("Invalid range.").withStyle(ChatFormatting.RED));
             return 0;
        }
        
        int idx = 0;
        int shown = 0;
        ctx.getSource().sendSuccess(() -> Component.literal("--- Custom Limits (" + start + " to " + end + ") ---").withStyle(ChatFormatting.GOLD), false);
        
        for (Map.Entry<UUID, Integer> entry : limits.entrySet()) {
            idx++;
            if (idx >= start && idx <= end) {
                // Try to resolve name and role
                ServerPlayer onlinePlayer = ctx.getSource().getServer().getPlayerList().getPlayer(entry.getKey());
                
                String name;
                String role;
                
                if (onlinePlayer != null) {
                    name = onlinePlayer.getName().getString();
                    role = onlinePlayer.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) ? "Admin" : "Regular";
                } else {
                    name = entry.getKey().toString();
                    role = "Unknown (Offline)";
                }
                        
                int l = entry.getValue();
                final int finalIdx = idx;
                final String finalName = name;
                final String finalRole = role;
                ctx.getSource().sendSuccess(() -> Component.literal("#" + finalIdx + " " + finalName + " [" + finalRole + "]: " + l).withStyle(ChatFormatting.YELLOW), false);
                shown++;
            }
            if (idx > end) break;
        }
        
        if (shown == 0) {
            ctx.getSource().sendSuccess(() -> Component.literal("No players found in range.").withStyle(ChatFormatting.GRAY), false);
        }
        
        return shown;
    }

    private static int clearCustomLimit(CommandContext<CommandSourceStack> ctx) {
        String playerName = StringArgument.getString(ctx, "player");
        ServerPlayer player = ctx.getSource().getServer().getPlayerList().getPlayerByName(playerName);
        
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Player '" + playerName + "' is not online.").withStyle(ChatFormatting.RED));
            return 0;
        }
        
        HomeStorage.get().clearSpecificLimit(player.getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal("Cleared specific limit for " + playerName + ".").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int clearCustomLimitRange(CommandContext<CommandSourceStack> ctx) {
        int start = IntegerArgument.getInteger(ctx, "start");
        int end = IntegerArgument.getInteger(ctx, "end");
        var limits = HomeStorage.get().getAllSpecificLimits();
        
        if (start > end || start < 1) {
             ctx.getSource().sendFailure(Component.literal("Invalid range.").withStyle(ChatFormatting.RED));
             return 0;
        }
        
        java.util.List<UUID> toRemove = new java.util.ArrayList<>();
        int idx = 0;
        for (UUID uuid : limits.keySet()) {
            idx++;
            if (idx >= start && idx <= end) {
                toRemove.add(uuid);
            }
        }
        
        for (UUID uuid : toRemove) {
            HomeStorage.get().clearSpecificLimit(uuid);
        }
        
        ctx.getSource().sendSuccess(() -> Component.literal("Cleared specific limits for " + toRemove.size() + " players.").withStyle(ChatFormatting.GREEN), true);
        return toRemove.size();
    }

    private static int setCooldownDuration(CommandContext<CommandSourceStack> ctx) {
        int seconds = IntegerArgument.getInteger(ctx, "seconds");
        // Note: This changes the config value at runtime, but doesn't persist across restarts
        // To persist, would need to modify the config file
        Config.defaultCooldownSeconds.set(seconds);
        ctx.getSource().sendSuccess(() -> Component.literal("Default cooldown duration set to " + seconds + " seconds (" + formatTime(seconds * 20L) + ").").withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int cooldownInfo(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgument.getString(ctx, "name");

        if (!HomeStorage.get().getHomes(player.getUUID()).containsKey(name)) {
            ctx.getSource().sendFailure(Component.literal("Home '" + name + "' not found.").withStyle(ChatFormatting.RED));
            return 0;
        }

        CooldownManager cooldownMgr = CooldownManager.getInstance();
        if (!cooldownMgr.isOnCooldown(player.getUUID(), name)) {
            ctx.getSource().sendSuccess(() -> Component.literal("Home '" + name + "' is §aavailable§r (no cooldown).").withStyle(ChatFormatting.WHITE), false);
            return 1;
        }

        long remainingTicks = cooldownMgr.getRemainingTicks(player.getUUID(), name);
        String timeStr = cooldownMgr.formatTime(remainingTicks);
        ctx.getSource().sendSuccess(() -> Component.literal("Home '" + name + "' is on cooldown. Remaining: §e" + timeStr).withStyle(ChatFormatting.WHITE), false);
        return 1;
    }

    private static String formatTime(long ticks) {
        return CooldownManager.getInstance().formatTime(ticks);
    }

    private static String getRomanNumerals(int number) {
        return switch (number) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> String.valueOf(number);
        };
    }

    private static int accelerateHome(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgument.getString(ctx, "name");
        String recipeId = StringArgument.getString(ctx, "recipeId");

        // Check if home exists
        if (!HomeStorage.get().getHomes(player.getUUID()).containsKey(name)) {
            ctx.getSource().sendFailure(Component.literal("Home '" + name + "' not found.").withStyle(ChatFormatting.RED));
            return 0;
        }

        // Attempt acceleration
        AccelerationManager accelMgr = AccelerationManager.getInstance();
        AccelerationManager.AccelerationResult result = accelMgr.accelerate(player, name, recipeId);

        if (result.isSuccess()) {
            ctx.getSource().sendSuccess(() ->
                Component.literal(result.getMessage()).withStyle(ChatFormatting.GREEN),
                false
            );
            return 1;
        } else {
            ctx.getSource().sendFailure(
                Component.literal(result.getMessage()).withStyle(ChatFormatting.RED)
            );
            return 0;
        }
    }

    private static int listAccelerations(CommandContext<CommandSourceStack> ctx) {
        if (!Config.enableAcceleration.get()) {
            ctx.getSource().sendFailure(
                Component.literal("Acceleration system is disabled.").withStyle(ChatFormatting.RED)
            );
            return 0;
        }

        AccelerationManager accelMgr = AccelerationManager.getInstance();
        var recipes = accelMgr.getRecipes();

        if (recipes.isEmpty()) {
            ctx.getSource().sendSuccess(() ->
                Component.literal("No acceleration recipes available.").withStyle(ChatFormatting.YELLOW),
                false
            );
            return 1;
        }

        ctx.getSource().sendSuccess(() ->
            Component.literal("=== Available Acceleration Recipes ===").withStyle(ChatFormatting.AQUA),
            false
        );

        for (AccelerationRecipe recipe : recipes) {
            String description = recipe.getDescription();
            String usageHint = "  Use: /acceleratehome <home> " + recipe.getId();

            ctx.getSource().sendSuccess(() ->
                Component.literal("§e" + description),
                false
            );
            ctx.getSource().sendSuccess(() ->
                Component.literal("§7" + usageHint),
                false
            );
        }

        return 1;
    }

    private static int emergencyHome(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgument.getString(ctx, "name");

        if (!Config.enableEmergency.get()) {
            ctx.getSource().sendFailure(Component.literal("Emergency teleport is disabled by the server.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }

        // Check if home exists
        HomeStorage storage = HomeStorage.get();
        HomeLocation loc = storage.getHome(player.getUUID(), name);

        if (loc == null) {
            ctx.getSource().sendFailure(Component.literal("Home '" + name + "' not found.").withStyle(ChatFormatting.RED));
            return 0;
        }

        int creationSeconds = Config.homeCreationCooldownSeconds.get();
        if (loc.isCreationLocked(creationSeconds)) {
            long remainingCreation = loc.getCreationRemainingTicks(creationSeconds);
            String timeStr = CooldownManager.getInstance().formatTime(remainingCreation);
            ctx.getSource().sendFailure(Component.literal(
                    "This home was just created. Wait " + timeStr + " before teleporting.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }

        if (!DimensionRules.canTeleportToHomeFrom(player.level(), loc)) {
            String msg = DimensionRules.isTheEnd(loc) && !Config.allowTeleportToHomesInEnd.get()
                    ? DimensionRules.endHomeBlockedMessage()
                    : DimensionRules.crossDimensionBlockedMessage();
            ctx.getSource().sendFailure(Component.literal(msg).withStyle(ChatFormatting.RED));
            return 0;
        }

        // Get target level
        ServerLevel targetLevel = ctx.getSource().getServer().getLevel(loc.levelKey());
        if (targetLevel == null) {
            ctx.getSource().sendFailure(Component.literal("Invalid dimension for home.").withStyle(ChatFormatting.RED));
            return 0;
        }

        // Request emergency teleport
        EmergencyTeleportHandler handler = EmergencyTeleportHandler.getInstance();
        EmergencyTeleportHandler.EmergencyResult result = handler.requestEmergency(player, name, loc, targetLevel);

        if (result.isSuccess()) {
            ctx.getSource().sendSuccess(() ->
                Component.literal(result.getMessage()).withStyle(ChatFormatting.GREEN),
                false
            );
            return 1;
        } else if (result.needsConfirmation()) {
            if (result.shouldOpenGui()) {
                // Open GUI confirmation screen instead of chat messages
                // Note: In server context, we can't directly open GUI. This is handled by client-side logic.
                // For now, we still send the traditional chat message as fallback.

                String timeStr = CooldownManager.getInstance().formatTime(result.getRemainingTicks());
                long remainingMinutes = (result.getRemainingTicks() / 20) / 60;

                ctx.getSource().sendSuccess(() ->
                    Component.literal("§c=== EMERGENCY TELEPORT WARNING ===").withStyle(ChatFormatting.RED),
                    false
                );
                ctx.getSource().sendSuccess(() ->
                    Component.literal("§eThis will consume §c" + result.getItemCount() + " x " + result.getItemName()),
                    false
                );
                ctx.getSource().sendSuccess(() ->
                    Component.literal("§eYou will receive debuffs:"),
                    false
                );

                // Show optimized debuff info
                String weaknessLevel = getRomanNumerals(result.getWeaknessAmplifier() + 1);
                String slownessLevel = getRomanNumerals(result.getSlownessAmplifier() + 1);

                ctx.getSource().sendSuccess(() ->
                    Component.literal("  §7- Weakness " + weaknessLevel + " for " + result.getDebuffDurationMinutes() + " minutes"),
                    false
                );
                ctx.getSource().sendSuccess(() ->
                    Component.literal("  §7- Slowness " + slownessLevel + " for " + result.getDebuffDurationMinutes() + " minutes"),
                    false
                );

                ctx.getSource().sendSuccess(() ->
                    Component.literal("§eRemaining cooldown: §c" + timeStr),
                    false
                );
                ctx.getSource().sendSuccess(() ->
                    Component.literal("§aType §6/confirmemergency§a to proceed or §6/cancelemergency§a to cancel"),
                    false
                );
            } else {
                // Fallback to old chat-based confirmation
                String timeStr = CooldownManager.getInstance().formatTime(result.getRemainingTicks());
                long remainingMinutes = (result.getRemainingTicks() / 20) / 60;

                ctx.getSource().sendSuccess(() ->
                    Component.literal("§c=== EMERGENCY TELEPORT WARNING ===").withStyle(ChatFormatting.RED),
                    false
                );
                ctx.getSource().sendSuccess(() ->
                    Component.literal("§eThis will consume §c" + result.getItemCount() + " x " + result.getItemName()),
                    false
                );
                ctx.getSource().sendSuccess(() ->
                    Component.literal("§eYou will receive debuffs:"),
                    false
                );

                // Calculate and show debuff info
                int weaknessDuration = (int) (remainingMinutes * Config.weaknessDurationPerMinute.get());
                int slownessDuration = (int) (remainingMinutes * Config.slownessDurationPerMinute.get());
                int weaknessAmplifier = Config.weaknessAmplifier.get();
                int slownessAmplifier = Config.slownessAmplifier.get();

                String weaknessLevel = weaknessAmplifier == 0 ? "I" : (weaknessAmplifier == 1 ? "II" : "III");
                String slownessLevel = slownessAmplifier == 0 ? "I" : (slownessAmplifier == 1 ? "II" : "III");

                if (weaknessDuration > 0) {
                    ctx.getSource().sendSuccess(() ->
                        Component.literal("  §7- Weakness " + weaknessLevel + " for " + formatTime(weaknessDuration)),
                        false
                    );
                }

                if (slownessDuration > 0) {
                    ctx.getSource().sendSuccess(() ->
                        Component.literal("  §7- Slowness " + slownessLevel + " for " + formatTime(slownessDuration)),
                        false
                    );
                }

                ctx.getSource().sendSuccess(() ->
                    Component.literal("§eRemaining cooldown: §c" + timeStr),
                    false
                );
                ctx.getSource().sendSuccess(() ->
                    Component.literal("§aType §6/confirmemergency§a to proceed or §6/cancelemergency§a to cancel"),
                    false
                );
            }

            return 1;
        } else {
            ctx.getSource().sendFailure(
                Component.literal(result.getMessage()).withStyle(ChatFormatting.RED)
            );
            return 0;
        }
    }

    private static int confirmEmergency(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();

        EmergencyTeleportHandler handler = EmergencyTeleportHandler.getInstance();
        EmergencyTeleportHandler.EmergencyResult result = handler.confirmEmergency(player);

        if (result.isSuccess()) {
            ctx.getSource().sendSuccess(() ->
                Component.literal(result.getMessage()).withStyle(ChatFormatting.GREEN),
                false
            );
            return 1;
        } else {
            ctx.getSource().sendFailure(
                Component.literal(result.getMessage()).withStyle(ChatFormatting.RED)
            );
            return 0;
        }
    }

    private static int cancelEmergency(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();

        EmergencyTeleportHandler handler = EmergencyTeleportHandler.getInstance();
        if (handler.cancelEmergency(player.getUUID())) {
            ctx.getSource().sendSuccess(() ->
                Component.literal("Emergency teleport cancelled.").withStyle(ChatFormatting.YELLOW),
                false
            );
            return 1;
        } else {
            ctx.getSource().sendFailure(
                Component.literal("No pending emergency teleport request.").withStyle(ChatFormatting.RED)
            );
            return 0;
        }
    }

    private static int tpa(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer requester = ctx.getSource().getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");

        // Can't teleport to yourself
        if (requester.getUUID().equals(target.getUUID())) {
            ctx.getSource().sendFailure(
                Component.literal("You cannot teleport to yourself!").withStyle(ChatFormatting.RED)
            );
            return 0;
        }

        PlayerTeleportManager manager = PlayerTeleportManager.getInstance();
        PlayerTeleportManager.TpResult result = manager.sendRequest(requester, target);

        switch (result.getType()) {
            case REQUEST_SENT:
                // Notify requester
                ctx.getSource().sendSuccess(() ->
                    Component.literal("Teleport request sent to " + result.getMessage() + ".").withStyle(ChatFormatting.GREEN),
                    false
                );

                // Notify target
                target.sendSystemMessage(Component.literal(
                    "§e" + requester.getName().getString() + " §awants to teleport to you. " +
                    "§6/tpaccept§a to accept or §6/tpdeny§a to deny."
                ));

                return 1;

            case ON_COOLDOWN:
                String timeStr = CooldownManager.getInstance().formatTime(result.getCooldownTicks());
                ctx.getSource().sendFailure(
                    Component.literal("§cYou are on cooldown for player teleport. Remaining: §e" + timeStr +
                        "\n§7Use §6/acceleratetpa <recipe>§7 to reduce cooldown or §6/tpacooldown§7 to check status").withStyle(ChatFormatting.RED)
                );
                return 0;

            case FAILURE:
            default:
                ctx.getSource().sendFailure(
                    Component.literal(result.getMessage()).withStyle(ChatFormatting.RED)
                );
                return 0;
        }
    }

    private static int tpaccept(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer acceptor = ctx.getSource().getPlayerOrException();

        PlayerTeleportManager manager = PlayerTeleportManager.getInstance();

        // Get pending request info before accepting (it will be removed during accept)
        PlayerTeleportManager.TeleportRequest pendingRequest = manager.getPendingRequest(acceptor.getUUID());

        PlayerTeleportManager.TpResult result = manager.acceptRequest(acceptor, ctx.getSource().getServer());

        switch (result.getType()) {
            case TELEPORT_STARTED:
                // Notify acceptor that teleport is starting
                ctx.getSource().sendSuccess(() ->
                    Component.literal("§a" + result.getMessage() + " is teleporting to you... Please wait 10 seconds!").withStyle(ChatFormatting.GREEN),
                    false
                );

                // Notify requester that teleport is starting
                if (pendingRequest != null) {
                    ServerPlayer requester = ctx.getSource().getServer().getPlayerList().getPlayer(pendingRequest.requesterUUID);
                    if (requester != null) {
                        requester.sendSystemMessage(
                            Component.literal("§aTeleporting to " + acceptor.getName().getString() + " in 10 seconds... §eDon't move!")
                        );
                    }
                }

                return 1;

            case TELEPORT_SUCCESS:
                // This case might not be used anymore since we use TELEPORT_STARTED
                // but keeping it for compatibility
                ctx.getSource().sendSuccess(() ->
                    Component.literal(result.getMessage() + " has been teleported to you.").withStyle(ChatFormatting.GREEN),
                    false
                );

                // Notify requester
                if (pendingRequest != null) {
                    ServerPlayer requester = ctx.getSource().getServer().getPlayerList().getPlayer(pendingRequest.requesterUUID);
                    if (requester != null) {
                        requester.sendSystemMessage(
                            Component.literal("§aTeleported to " + acceptor.getName().getString() + "!")
                        );
                    }
                }

                return 1;

            case REQUESTER_ON_COOLDOWN:
                String timeStr = CooldownManager.getInstance().formatTime(result.getCooldownTicks());
                ctx.getSource().sendFailure(
                    Component.literal(result.getMessage() + " is now on cooldown (" + timeStr + " remaining).").withStyle(ChatFormatting.RED)
                );
                return 0;

            case FAILURE:
            default:
                ctx.getSource().sendFailure(
                    Component.literal(result.getMessage()).withStyle(ChatFormatting.RED)
                );
                return 0;
        }
    }

    private static int tpdeny(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer denier = ctx.getSource().getPlayerOrException();

        PlayerTeleportManager manager = PlayerTeleportManager.getInstance();
        PlayerTeleportManager.TpResult result = manager.denyRequest(denier.getUUID());

        switch (result.getType()) {
            case REQUEST_DENIED:
                ctx.getSource().sendSuccess(() ->
                    Component.literal("Teleport request from " + result.getMessage() + " denied.").withStyle(ChatFormatting.YELLOW),
                    false
                );

                // Notify requester
                ServerPlayer requester = ctx.getSource().getServer().getPlayerList().getPlayerByName(result.getMessage());
                if (requester != null) {
                    requester.sendSystemMessage(
                        Component.literal("§c" + denier.getName().getString() + " denied your teleport request.")
                    );
                }

                return 1;

            case FAILURE:
            default:
                ctx.getSource().sendFailure(
                    Component.literal(result.getMessage()).withStyle(ChatFormatting.RED)
                );
                return 0;
        }
    }

    private static int accelerateTpa(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String recipeId = StringArgument.getString(ctx, "recipeId");

        PlayerTeleportManager manager = PlayerTeleportManager.getInstance();
        PlayerTeleportManager.TpResult result = manager.accelerate(player, recipeId);

        switch (result.getType()) {
            case ACCELERATION_SUCCESS:
                String timeReduced = CooldownManager.getInstance().formatTime(result.getTicksReduced());
                String timeRemaining = result.getRemainingTicks() > 0
                        ? CooldownManager.getInstance().formatTime(result.getRemainingTicks())
                        : "None";

                ctx.getSource().sendSuccess(() ->
                    Component.literal(String.format(
                        "Consumed %d x %s. Reduced cooldown by %s. Remaining: %s",
                        result.getRecipe().getCount(),
                        result.getRecipe().getDisplayName(),
                        timeReduced,
                        timeRemaining
                    )).withStyle(ChatFormatting.GREEN),
                    false
                );
                return 1;

            case FAILURE:
            default:
                ctx.getSource().sendFailure(
                    Component.literal(result.getMessage()).withStyle(ChatFormatting.RED)
                );
                return 0;
        }
    }

    private static int listPtpAccelerations(CommandContext<CommandSourceStack> ctx) {
        PlayerTeleportManager manager = PlayerTeleportManager.getInstance();
        var recipes = manager.getAccelerationRecipes();

        if (recipes.isEmpty()) {
            ctx.getSource().sendSuccess(() ->
                Component.literal("No player teleport acceleration recipes available.").withStyle(ChatFormatting.YELLOW),
                false
            );
            return 1;
        }

        ctx.getSource().sendSuccess(() ->
            Component.literal("=== Player Teleport Acceleration Recipes ===").withStyle(ChatFormatting.AQUA),
            false
        );

        for (PlayerTeleportManager.TpAccelerationRecipe recipe : recipes) {
            String description = recipe.getDescription();
            String usageHint = "  Use: /acceleratetpa " + recipe.getId();

            ctx.getSource().sendSuccess(() ->
                Component.literal("§e" + description),
                false
            );
            ctx.getSource().sendSuccess(() ->
                Component.literal("§7" + usageHint),
                false
            );
        }

        return 1;
    }

    private static int tpaCooldown(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        UUID playerUUID = player.getUUID();

        CooldownManager cooldownMgr = CooldownManager.getInstance();
        long remainingTicks = 0;
        boolean hasCooldown = cooldownMgr.isOnCooldown(playerUUID, PlayerTeleportManager.PLAYER_TP_HOME_NAME);

        if (hasCooldown) {
            remainingTicks = cooldownMgr.getRemainingTicks(playerUUID, PlayerTeleportManager.PLAYER_TP_HOME_NAME);
        }

        // Send cooldown data to client
        PlayerTeleportCooldownPacket packet = new PlayerTeleportCooldownPacket(remainingTicks);
        FabricNetwork.sendToPlayer(player, packet);

        if (!hasCooldown) {
            ctx.getSource().sendSuccess(() ->
                Component.literal("§aYou can teleport to other players! (No cooldown)").withStyle(ChatFormatting.GREEN),
                false
            );
        } else {
            String timeStr = cooldownMgr.formatTime(remainingTicks);
            ctx.getSource().sendSuccess(() ->
                Component.literal("§ePlayer teleport cooldown: §c" + timeStr + " §eremaining").withStyle(ChatFormatting.WHITE),
                false
            );
        }

        return 1;
    }

    private static int setHomeCooldownDuration(CommandContext<CommandSourceStack> ctx) {
        int seconds = IntegerArgument.getInteger(ctx, "seconds");
        // Update config value at runtime
        Config.defaultCooldownSeconds.set(seconds);

        // Save configuration to file
        TPHome.saveConfig();

        ctx.getSource().sendSuccess(() ->
            Component.literal("§aHome teleport cooldown set to " + seconds + " seconds (" + formatTime(seconds * 20L) + "). Configuration saved.").withStyle(ChatFormatting.GREEN),
            false
        );
        return 1;
    }

    private static int setPlayerCooldownDuration(CommandContext<CommandSourceStack> ctx) {
        int seconds = IntegerArgument.getInteger(ctx, "seconds");
        // Update config value at runtime
        Config.playerTeleportCooldownSeconds.set(seconds);

        // Save configuration to file
        TPHome.saveConfig();

        ctx.getSource().sendSuccess(() ->
            Component.literal("§aPlayer teleport cooldown set to " + seconds + " seconds (" + formatTime(seconds * 20L) + "). Configuration saved.").withStyle(ChatFormatting.GREEN),
            false
        );
        return 1;
    }

    private static int setDeathCooldownDuration(CommandContext<CommandSourceStack> ctx) {
        int seconds = IntegerArgument.getInteger(ctx, "seconds");
        Config.deathTeleportCooldownSeconds.set(seconds);
        TPHome.saveConfig();
        ctx.getSource().sendSuccess(() ->
            Component.literal("§aDeath teleport cooldown set to " + seconds + " seconds (" + formatTime(seconds * 20L) + "). Configuration saved.")
                    .withStyle(ChatFormatting.GREEN),
            false
        );
        return 1;
    }

    private static int setHomeCreationCooldownDuration(CommandContext<CommandSourceStack> ctx) {
        int seconds = IntegerArgument.getInteger(ctx, "seconds");
        Config.homeCreationCooldownSeconds.set(seconds);
        TPHome.saveConfig();
        TPHome.syncSettingsToAllPlayers();
        ctx.getSource().sendSuccess(() ->
            Component.literal("§aHome creation cooldown set to " + seconds + " seconds (" + formatTime(seconds * 20L) + "). Configuration saved.")
                    .withStyle(ChatFormatting.GREEN),
            false
        );
        return 1;
    }

    private static int setTeleportDelayDuration(CommandContext<CommandSourceStack> ctx) {
        int seconds = IntegerArgument.getInteger(ctx, "seconds");
        // Update config value at runtime
        Config.teleportDelaySeconds.set(seconds);

        // Save configuration to file
        TPHome.saveConfig();

        ctx.getSource().sendSuccess(() ->
            Component.literal("§aTeleport delay set to " + seconds + " seconds. Configuration saved.").withStyle(ChatFormatting.GREEN),
            false
        );
        return 1;
    }

    private static int setEmergencyBaseItems(CommandContext<CommandSourceStack> ctx) {
        int items = IntegerArgument.getInteger(ctx, "items");
        // Update config value at runtime and save to file
        Config.emergencyBaseItems.set(items);

        // Save configuration to file
        TPHome.saveConfig();

        ctx.getSource().sendSuccess(() ->
            Component.literal("§aEmergency teleport base items set to " + items + " items. Configuration saved.").withStyle(ChatFormatting.GREEN),
            false
        );
        return 1;
    }

    private static int setEmergencyRate(CommandContext<CommandSourceStack> ctx) {
        double rate = DoubleArgument.getDouble(ctx, "rate");
        // Update config value at runtime and save to file
        Config.emergencyItemPerSecond.set(rate);

        // Save configuration to file
        TPHome.saveConfig();

        ctx.getSource().sendSuccess(() ->
            Component.literal("§aEmergency teleport item rate set to " + String.format("%.4f", rate) + " per second. Configuration saved.").withStyle(ChatFormatting.GREEN),
            false
        );
        return 1;
    }

    private static int showFeatureStatus(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.literal("=== Feature Flags ===").withStyle(ChatFormatting.AQUA), false);
        ctx.getSource().sendSuccess(() -> Component.literal("acceleration: " + Config.enableAcceleration.get()), false);
        ctx.getSource().sendSuccess(() -> Component.literal("emergency: " + Config.enableEmergency.get()), false);
        ctx.getSource().sendSuccess(() -> Component.literal("death: " + Config.enableDeathTeleport.get()), false);
        return 1;
    }

    private static int setFeatureFlag(CommandContext<CommandSourceStack> ctx, String feature) {
        boolean enabled = BooleanArgument.getBool(ctx, "enabled");
        switch (feature) {
            case "acceleration" -> Config.enableAcceleration.set(enabled);
            case "emergency" -> Config.enableEmergency.set(enabled);
            case "death" -> Config.enableDeathTeleport.set(enabled);
            default -> {
                ctx.getSource().sendFailure(Component.literal("Unknown feature: " + feature).withStyle(ChatFormatting.RED));
                return 0;
            }
        }
        TPHome.saveConfig();
        TPHome.syncSettingsToAllPlayers();
        ctx.getSource().sendSuccess(() ->
                Component.literal("§aFeature '" + feature + "' set to " + enabled + ". Configuration saved.")
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int showEndRuleStatus(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.literal("=== Dimension / End Rules ===").withStyle(ChatFormatting.AQUA), false);
        ctx.getSource().sendSuccess(() -> Component.literal("tpa: " + Config.allowTpaToPlayersInEnd.get()
                + " §7(TPA to players in The End)"), false);
        ctx.getSource().sendSuccess(() -> Component.literal("sethome: " + Config.allowSetHomeInEnd.get()
                + " §7(set home while in The End)"), false);
        ctx.getSource().sendSuccess(() -> Component.literal("death: " + Config.allowDeathTeleportInEnd.get()
                + " §7(death TP when death is in The End)"), false);
        ctx.getSource().sendSuccess(() -> Component.literal("crossdim: " + Config.allowCrossDimensionHomeTeleport.get()
                + " §7(any mod TP that changes dimension: home/emergency/TPA/death)"), false);
        ctx.getSource().sendSuccess(() -> Component.literal("tphome: " + Config.allowTeleportToHomesInEnd.get()
                + " §7(teleport to homes located in The End)"), false);
        return 1;
    }

    private static int setEndRule(CommandContext<CommandSourceStack> ctx, String rule) {
        boolean allowed = BooleanArgument.getBool(ctx, "allowed");
        switch (rule) {
            case "tpa" -> Config.allowTpaToPlayersInEnd.set(allowed);
            case "sethome" -> Config.allowSetHomeInEnd.set(allowed);
            case "death" -> Config.allowDeathTeleportInEnd.set(allowed);
            case "crossdim" -> Config.allowCrossDimensionHomeTeleport.set(allowed);
            case "tphome" -> Config.allowTeleportToHomesInEnd.set(allowed);
            default -> {
                ctx.getSource().sendFailure(Component.literal("Unknown end rule: " + rule).withStyle(ChatFormatting.RED));
                return 0;
            }
        }
        TPHome.saveConfig();
        TPHome.syncSettingsToAllPlayers();
        ctx.getSource().sendSuccess(() ->
                Component.literal("§aEnd rule '" + rule + "' set to " + allowed + ". Configuration saved.")
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int setJoinMessages(CommandContext<CommandSourceStack> ctx, boolean show)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        HomeStorage.get().setShowJoinMessages(player.getUUID(), show);
        ctx.getSource().sendSuccess(() ->
                Component.literal(show
                                ? "§aTP Home join messages enabled for you."
                                : "§aTP Home join messages disabled for you. Use /tphomemsg on to re-enable.")
                        .withStyle(ChatFormatting.GREEN),
                false);
        return 1;
    }

    private static int joinMessageStatus(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        boolean show = HomeStorage.get().isShowJoinMessages(player.getUUID());
        ctx.getSource().sendSuccess(() ->
                Component.literal("Join messages: " + (show ? "§aON" : "§cOFF")
                        + "§r. Use /tphomemsg on|off to change."),
                false);
        return 1;
    }

    private static int resetAllConfigs(CommandContext<CommandSourceStack> ctx) {
        // Reset all values to defaults
        Config.defaultCooldownSeconds.set(1500);
        Config.playerTeleportCooldownSeconds.set(1200);
        Config.deathTeleportCooldownSeconds.set(1500);
        Config.homeCreationCooldownSeconds.set(300);
        Config.teleportDelaySeconds.set(10);
        Config.emergencyBaseItems.set(1);
        Config.emergencyItemPerSecond.set(0.00148);
        Config.enableAcceleration.set(true);
        Config.enableEmergency.set(true);
        Config.enableDeathTeleport.set(true);
        Config.allowTpaToPlayersInEnd.set(true);
        Config.allowSetHomeInEnd.set(true);
        Config.allowDeathTeleportInEnd.set(true);
        Config.allowCrossDimensionHomeTeleport.set(true);
        Config.allowTeleportToHomesInEnd.set(true);

        // Save configuration to file
        TPHome.saveConfig();
        TPHome.syncSettingsToAllPlayers();

        ctx.getSource().sendSuccess(() ->
            Component.literal("§aAll configurations reset to defaults and saved.").withStyle(ChatFormatting.GREEN),
            false
        );

        ctx.getSource().sendSuccess(() ->
            Component.literal("§7Home cooldown: 25m, Player: 20m, Death: 25m, Creation: 5m, Delay: 10s, features/end/crossdim rules: enabled")
                    .withStyle(ChatFormatting.GRAY),
            false
        );

        return 1;
    }

    private static boolean hasAdminPermission(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
}
