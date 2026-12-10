package com.tphome.simplygohome.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.acceleration.AccelerationManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;

/**
 * Administrative commands for managing cooldowns and acceleration settings.
 */
public class AdminCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // /setcooldown <home|player|death|delay> <seconds>
        dispatcher.register(Commands.literal("setcooldown")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("home")
                        .then(Commands.argument("seconds", IntegerArgument.integer(0, 86400))
                                .executes(ctx -> setCooldown(ctx, "home"))))
                .then(Commands.literal("player")
                        .then(Commands.argument("seconds", IntegerArgument.integer(0, 86400))
                                .executes(ctx -> setCooldown(ctx, "player"))))
                .then(Commands.literal("death")
                        .then(Commands.argument("seconds", IntegerArgument.integer(0, 86400))
                                .executes(ctx -> setCooldown(ctx, "death"))))
                .then(Commands.literal("delay")
                        .then(Commands.argument("seconds", IntegerArgument.integer(0, 60))
                                .executes(ctx -> setCooldown(ctx, "delay")))));

        // /setacceleration <material> <percentage>
        dispatcher.register(Commands.literal("setacceleration")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.argument("material", StringArgument.word())
                        .then(Commands.argument("percentage", DoubleArgument.doubleArg(0.0, 1.0))
                                .executes(AdminCommands::setAcceleration))));
    }

    private static boolean hasAdminPermission(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static int setCooldown(CommandContext<CommandSourceStack> ctx, String type) {
        CommandSourceStack source = ctx.getSource();
        int seconds = IntegerArgument.getInteger(ctx, "seconds");

        try {
            switch (type) {
                case "home":
                    Config.defaultCooldownSeconds.set(seconds);
                    source.sendSuccess(() -> Component.literal("Home cooldown set to " + seconds + " seconds")
                            .withStyle(ChatFormatting.GREEN), true);
                    break;

                case "player":
                    Config.playerTeleportCooldownSeconds.set(seconds);
                    source.sendSuccess(() -> Component.literal("Player teleport cooldown set to " + seconds + " seconds")
                            .withStyle(ChatFormatting.GREEN), true);
                    break;

                case "death":
                    Config.deathTeleportCooldownSeconds.set(seconds);
                    source.sendSuccess(() -> Component.literal("Death teleport cooldown set to " + seconds + " seconds")
                            .withStyle(ChatFormatting.GREEN), true);
                    break;

                case "delay":
                    Config.teleportDelaySeconds.set(seconds);
                    source.sendSuccess(() -> Component.literal("Teleport delay set to " + seconds + " seconds")
                            .withStyle(ChatFormatting.GREEN), true);
                    break;

                default:
                    source.sendFailure(Component.literal("Unknown cooldown type: " + type)
                            .withStyle(ChatFormatting.RED));
                    return 0;
            }

            Config.SPEC.save();
            return 1;
        } catch (Exception e) {
            source.sendFailure(Component.literal("Failed to set cooldown: " + e.getMessage())
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
    }

    private static int setAcceleration(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String material = StringArgument.getString(ctx, "material");
        double percentage = DoubleArgument.getDouble(ctx, "percentage");

        // Note: This is a placeholder implementation
        // In a full implementation, you would need to:
        // 1. Add per-recipe percentage configuration to Config.java
        // 2. Store the percentage value in the config
        // 3. Reload the AccelerationManager recipes

        source.sendFailure(Component.literal("Setting per-recipe acceleration percentage is not yet fully implemented. " +
                        "Currently all recipes use 50% reduction. To change this, modify the defaultPercentage value in AccelerationManager.java")
                .withStyle(ChatFormatting.YELLOW));

        // Future implementation would look like:
        // Config.setAccelerationPercentage(material, percentage);
        // Config.SPEC.save();
        // AccelerationManager.getInstance().reload();
        // source.sendSuccess(() -> Component.literal("Set " + material + " acceleration to " + (int)(percentage * 100) + "%")
        //         .withStyle(ChatFormatting.GREEN), true);

        return 0;
    }
}
