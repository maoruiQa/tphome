package com.tphome.simplygohome.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.acceleration.AccelerationManager;
import com.tphome.simplygohome.acceleration.AccelerationRecipe;
import com.tphome.simplygohome.cooldown.CooldownManager;
import com.tphome.simplygohome.data.DeathLocationManager;
import com.tphome.simplygohome.data.HomeLocation;
import com.tphome.simplygohome.teleport.TeleportDelayManager;
import com.tphome.simplygohome.util.DimensionRules;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Commands for death location teleportation
 */
public class DeathCommands {

    public static final String DEATH_HOME_NAME = "__death_location__";

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // /godeath - Teleport to death location
        dispatcher.register(Commands.literal("godeath")
            .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
            .executes(DeathCommands::handleGoDeath));

        // /deathcooldown - Check death teleport cooldown
        dispatcher.register(Commands.literal("deathcooldown")
            .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
            .executes(DeathCommands::handleDeathCooldown));

        // /acceleratedeath <recipeId> - Accelerate death cooldown
        dispatcher.register(Commands.literal("acceleratedeath")
            .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
            .then(Commands.argument("recipeId", StringArgument.word())
                .executes(DeathCommands::handleAccelerateDeath)));

        // /cleardeath - Clear death location
        dispatcher.register(Commands.literal("cleardeath")
            .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL))
            .executes(DeathCommands::handleClearDeath));
    }

    private static int handleGoDeath(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        DeathLocationManager deathMgr = DeathLocationManager.get();

        if (!Config.enableDeathTeleport.get()) {
            ctx.getSource().sendFailure(Component.literal("Death teleport is disabled by the server.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }

        // Check if death location exists
        if (!deathMgr.hasDeathLocation(player.getUUID())) {
            ctx.getSource().sendFailure(Component.literal("You don't have a recorded death location!").withStyle(ChatFormatting.RED));
            return 0;
        }

        // Check cooldown
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        if (cooldownMgr.isOnCooldown(player.getUUID(), DEATH_HOME_NAME)) {
            long remainingTicks = cooldownMgr.getRemainingTicks(player.getUUID(), DEATH_HOME_NAME);
            cooldownMgr.sendCooldownMessage(player, "death location", remainingTicks);
            ctx.getSource().sendSuccess(() ->
                Component.literal("Use /acceleratedeath <recipe> to reduce cooldown").withStyle(ChatFormatting.YELLOW),
                false);
            return 0;
        }

        HomeLocation deathLoc = deathMgr.getDeathLocation(player.getUUID());
        if (!DimensionRules.canDeathTeleportFrom(player.level(), deathLoc)) {
            String msg;
            if (!DimensionRules.canDeathTeleportTo(deathLoc)) {
                msg = "Death teleport to The End is disabled by the server.";
            } else {
                msg = DimensionRules.crossDimensionBlockedMessage();
            }
            ctx.getSource().sendFailure(Component.literal(msg).withStyle(ChatFormatting.RED));
            return 0;
        }

        ServerLevel targetLevel = ctx.getSource().getServer().getLevel(deathLoc.levelKey());

        if (targetLevel == null) {
            ctx.getSource().sendFailure(Component.literal("Invalid death location (world may not exist)").withStyle(ChatFormatting.RED));
            return 0;
        }

        // Start teleport delay
        boolean started = TeleportDelayManager.getInstance().startTeleport(player, "death-location", () -> {
            // Perform teleport after delay
            player.teleportTo(targetLevel,
                deathLoc.blockPos().getX() + 0.5,
                (double) deathLoc.blockPos().getY(),
                deathLoc.blockPos().getZ() + 0.5,
                java.util.Collections.emptySet(),
                deathLoc.yaw(),
                deathLoc.pitch(),
                false);

            // Start cooldown after successful teleport using CooldownManager
            cooldownMgr.startCooldown(player.getUUID(), DEATH_HOME_NAME);

            player.sendSystemMessage(Component.literal("Teleported to your death location!").withStyle(ChatFormatting.GREEN));
        });

        if (!started) {
            return 0; // Failed to start teleport (already in progress)
        }

        return 1;
    }

    private static int handleDeathCooldown(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        DeathLocationManager deathMgr = DeathLocationManager.get();

        if (!deathMgr.hasDeathLocation(player.getUUID())) {
            ctx.getSource().sendSuccess(() ->
                Component.literal("You don't have a recorded death location").withStyle(ChatFormatting.YELLOW),
                false);
            return 1;
        }

        CooldownManager cooldownMgr = CooldownManager.getInstance();
        if (cooldownMgr.isOnCooldown(player.getUUID(), DEATH_HOME_NAME)) {
            long remainingTicks = cooldownMgr.getRemainingTicks(player.getUUID(), DEATH_HOME_NAME);
            String timeStr = cooldownMgr.formatTime(remainingTicks);
            ctx.getSource().sendSuccess(() ->
                Component.literal("Death teleport cooldown: " + timeStr).withStyle(ChatFormatting.YELLOW),
                false);
        } else {
            ctx.getSource().sendSuccess(() ->
                Component.literal("Death teleport is ready!").withStyle(ChatFormatting.GREEN),
                false);
        }

        return 1;
    }

    private static int handleAccelerateDeath(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String recipeId = StringArgument.getString(ctx, "recipeId");

        if (!Config.enableAcceleration.get()) {
            ctx.getSource().sendFailure(Component.literal("Acceleration system is disabled by the server.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        if (!Config.enableDeathTeleport.get()) {
            ctx.getSource().sendFailure(Component.literal("Death teleport is disabled by the server.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }

        DeathLocationManager deathMgr = DeathLocationManager.get();
        CooldownManager cooldownMgr = CooldownManager.getInstance();

        // Check if on cooldown
        if (!cooldownMgr.isOnCooldown(player.getUUID(), DEATH_HOME_NAME)) {
            ctx.getSource().sendFailure(Component.literal("You are not on death teleport cooldown").withStyle(ChatFormatting.RED));
            return 0;
        }

        // Find recipe
        AccelerationManager accelMgr = AccelerationManager.getInstance();
        AccelerationRecipe recipe = accelMgr.getRecipes().stream()
            .filter(r -> r.getId().equalsIgnoreCase(recipeId))
            .findFirst()
            .orElse(null);

        if (recipe == null) {
            ctx.getSource().sendFailure(Component.literal("Unknown recipe: " + recipeId).withStyle(ChatFormatting.RED));
            ctx.getSource().sendSuccess(() ->
                Component.literal("Use /listaccelerations to see available recipes").withStyle(ChatFormatting.YELLOW),
                false);
            return 0;
        }

        // Calculate dynamic cost
        long remainingBefore = cooldownMgr.getRemainingTicks(player.getUUID(), DEATH_HOME_NAME);
        long totalCooldown = Config.deathTeleportCooldownSeconds.get() * 20L;
        int required = accelMgr.calculateRequiredItems(recipe, remainingBefore, totalCooldown);

        // Check if player has enough items
        Item material = recipe.getItem();
        int playerHas = countItems(player, material);

        if (playerHas < required) {
            ctx.getSource().sendFailure(
                Component.literal("Not enough items! Need " + required + " " + recipe.getDisplayName() + " (you have " + playerHas + ")")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }

        // Remove items
        removeItems(player, material, required);

        // Apply acceleration using percentage reduction
        cooldownMgr.accelerateCooldownByPercentage(player.getUUID(), DEATH_HOME_NAME, recipe.getReductionPercentage());
        long remainingTicks = cooldownMgr.getRemainingTicks(player.getUUID(), DEATH_HOME_NAME);
        long ticksReduced = remainingBefore - remainingTicks;

        String reducedStr = cooldownMgr.formatTime(ticksReduced);
        ctx.getSource().sendSuccess(() ->
            Component.literal("Cooldown reduced by " + reducedStr + "!").withStyle(ChatFormatting.GREEN),
            false);

        if (remainingTicks > 0) {
            String remainingStr = cooldownMgr.formatTime(remainingTicks);
            ctx.getSource().sendSuccess(() ->
                Component.literal("Remaining cooldown: " + remainingStr).withStyle(ChatFormatting.YELLOW),
                false);
        } else {
            ctx.getSource().sendSuccess(() ->
                Component.literal("Death teleport is now ready!").withStyle(ChatFormatting.GREEN),
                false);
        }

        return 1;
    }

    private static int handleClearDeath(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        DeathLocationManager deathMgr = DeathLocationManager.get();

        if (!deathMgr.hasDeathLocation(player.getUUID())) {
            ctx.getSource().sendFailure(Component.literal("You don't have a recorded death location").withStyle(ChatFormatting.RED));
            return 0;
        }

        deathMgr.clearDeathLocation(player.getUUID());
        ctx.getSource().sendSuccess(() ->
            Component.literal("Death location cleared!").withStyle(ChatFormatting.GREEN),
            false);
        return 1;
    }

    private static int countItems(ServerPlayer player, Item material) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item.getItem() == material) {
                count += item.getCount();
            }
        }
        return count;
    }

    private static void removeItems(ServerPlayer player, Item material, int amount) {
        int remaining = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item.getItem() == material) {
                int take = Math.min(remaining, item.getCount());
                item.shrink(take);
                remaining -= take;
            }
        }
    }
}
