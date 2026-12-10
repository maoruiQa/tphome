package com.tphome.simplygohome;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuration for TP Home mod.
 * Manages cooldown, acceleration, and emergency teleport settings.
 */
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // ========== Cooldown System ==========
    public static final ModConfigSpec.BooleanValue enableCooldownSystem;
    public static final ModConfigSpec.IntValue defaultCooldownSeconds;
    public static final ModConfigSpec.IntValue playerTeleportCooldownSeconds;
    public static final ModConfigSpec.IntValue deathTeleportCooldownSeconds;
    public static final ModConfigSpec.IntValue homeCreationCooldownSeconds;
    public static final ModConfigSpec.BooleanValue allowListDuringCooldown;
    public static final ModConfigSpec.BooleanValue showCooldownMessages;
    public static final ModConfigSpec.IntValue teleportDelaySeconds;

    // ========== Acceleration System ==========
    public static final ModConfigSpec.BooleanValue enableAcceleration;
    public static final ModConfigSpec.IntValue accelerationReductionMinutes;
    public static final ModConfigSpec.IntValue accelerationEnderPearlCount;
    public static final ModConfigSpec.IntValue accelerationGoldCount;
    public static final ModConfigSpec.IntValue accelerationAmethystCount;

    // ========== Emergency Teleport ==========
    public static final ModConfigSpec.BooleanValue enableEmergency;
    public static final ModConfigSpec.ConfigValue<String> emergencyItemType;
    public static final ModConfigSpec.IntValue emergencyBaseItems;
    public static final ModConfigSpec.DoubleValue emergencyItemPerSecond;
    public static final ModConfigSpec.BooleanValue emergencyAlwaysCharge;
    public static final ModConfigSpec.IntValue weaknessDurationPerMinute;
    public static final ModConfigSpec.IntValue slownessDurationPerMinute;
    public static final ModConfigSpec.IntValue weaknessAmplifier;
    public static final ModConfigSpec.IntValue slownessAmplifier;

    // ========== Death Teleport ==========
    public static final ModConfigSpec.BooleanValue enableDeathTeleport;

    // ========== End Dimension Restrictions ==========
    public static final ModConfigSpec.BooleanValue allowTpaToPlayersInEnd;
    public static final ModConfigSpec.BooleanValue allowSetHomeInEnd;
    public static final ModConfigSpec.BooleanValue allowDeathTeleportInEnd;
    public static final ModConfigSpec.BooleanValue allowCrossDimensionHomeTeleport;
    public static final ModConfigSpec.BooleanValue allowTeleportToHomesInEnd;

    public static final ModConfigSpec SPEC;

    static {
        BUILDER.comment("Cooldown System Settings").push("cooldown");

        enableCooldownSystem = BUILDER
                .comment("Enable the entire cooldown system")
                .define("enableCooldownSystem", true);

        defaultCooldownSeconds = BUILDER
                .comment("Default cooldown duration in seconds for home teleport (1500 = 25 minutes)")
                .defineInRange("defaultCooldownSeconds", 1500, 0, 86400); // 25 minutes, max 24 hours

        playerTeleportCooldownSeconds = BUILDER
                .comment("Player teleport cooldown duration in seconds (1200 = 20 minutes)")
                .defineInRange("playerTeleportCooldownSeconds", 1200, 0, 86400); // 20 minutes, max 24 hours

        deathTeleportCooldownSeconds = BUILDER
                .comment("Death teleport cooldown duration in seconds (1500 = 25 minutes)")
                .defineInRange("deathTeleportCooldownSeconds", 1500, 0, 86400); // 25 minutes, max 24 hours

        homeCreationCooldownSeconds = BUILDER
                .comment("Cooldown after creating/overwriting a home before it can be teleported to (300 = 5 minutes). 0 disables.")
                .defineInRange("homeCreationCooldownSeconds", 300, 0, 86400);

        allowListDuringCooldown = BUILDER
                .comment("Allow viewing home list during cooldown")
                .define("allowListDuringCooldown", true);

        showCooldownMessages = BUILDER
                .comment("Show cooldown messages in chat")
                .define("showCooldownMessages", true);

        teleportDelaySeconds = BUILDER
                .comment("Delay in seconds before teleport executes (player must stand still)")
                .defineInRange("teleportDelaySeconds", 10, 0, 60);

        BUILDER.pop();

        // ========== Acceleration System ==========
        BUILDER.comment("Acceleration System Settings",
                        "Acceleration now uses percentage-based reduction",
                        "Each recipe reduces remaining cooldown by its percentage (default 50%)",
                        "Item cost scales with remaining cooldown time").push("acceleration");

        enableAcceleration = BUILDER
                .comment("Enable acceleration system")
                .define("enabled", true);

        accelerationReductionMinutes = BUILDER
                .comment("DEPRECATED: This setting is no longer used. Percentage is now per-recipe (default 50%)")
                .defineInRange("reductionMinutes", 15, 1, 180);

        accelerationEnderPearlCount = BUILDER
                .comment("Base ender pearls required for acceleration (scales with remaining cooldown)")
                .defineInRange("enderPearlCount", 8, 1, 64);

        accelerationGoldCount = BUILDER
                .comment("Base gold ingots required for acceleration (scales with remaining cooldown)")
                .defineInRange("goldCount", 8, 1, 64);

        accelerationAmethystCount = BUILDER
                .comment("Base amethyst shards required for acceleration (scales with remaining cooldown)")
                .defineInRange("amethystCount", 16, 1, 64);

        BUILDER.pop();

        // ========== Emergency Teleport ==========
        BUILDER.comment("Emergency Teleport Settings").push("emergency");

        enableEmergency = BUILDER
                .comment("Enable emergency teleport")
                .define("enabled", true);

        emergencyItemType = BUILDER
                .comment("Item type for emergency teleport (minecraft:diamond or minecraft:netherite_ingot)")
                .define("itemType", "minecraft:diamond", Config::validateItemName);

        emergencyBaseItems = BUILDER
                .comment("Base item consumption for emergency teleport (applied even with no cooldown)")
                .defineInRange("baseItems", 1, 1, 64);

        emergencyItemPerSecond = BUILDER
                .comment("Extra item consumption per second of remaining cooldown",
                         "For 45 minutes (2700s) cooldown to cost 5 total diamonds: (5-1)/2700 = 0.00148",
                         "For 30 minutes (1800s) cooldown to cost 4 total diamonds: (4-1)/1800 = 0.00167")
                .defineInRange("itemPerSecond", 0.00148, 0.0, 1.0);

        emergencyAlwaysCharge = BUILDER
                .comment("Always charge for emergency teleport even when cooldown is complete")
                .define("alwaysCharge", true);

        weaknessDurationPerMinute = BUILDER
                .comment("Weakness duration (ticks) per minute of remaining cooldown")
                .defineInRange("weaknessDurationPerMinute", 1200, 0, 6000);

        slownessDurationPerMinute = BUILDER
                .comment("Slowness duration (ticks) per minute of remaining cooldown")
                .defineInRange("slownessDurationPerMinute", 600, 0, 6000);

        weaknessAmplifier = BUILDER
                .comment("Weakness effect amplifier (0 = Weakness I, 1 = Weakness II)")
                .defineInRange("weaknessAmplifier", 1, 0, 3);

        slownessAmplifier = BUILDER
                .comment("Slowness effect amplifier (0 = Slowness I, 1 = Slowness II)")
                .defineInRange("slownessAmplifier", 0, 0, 3);

        BUILDER.pop();

        // ========== Death Teleport ==========
        BUILDER.comment("Death Teleport Settings").push("death");

        enableDeathTeleport = BUILDER
                .comment("Enable death location teleport system (godeath / death GUI). Death location is still recorded when disabled.")
                .define("enabled", true);

        BUILDER.pop();

        // ========== End Dimension Restrictions ==========
        BUILDER.comment("The End dimension restrictions").push("end");

        allowTpaToPlayersInEnd = BUILDER
                .comment("Allow players to request teleport to targets currently in The End")
                .define("allowTpaToPlayersInEnd", true);

        allowSetHomeInEnd = BUILDER
                .comment("Allow players to set homes while in The End")
                .define("allowSetHomeInEnd", true);

        allowDeathTeleportInEnd = BUILDER
                .comment("Allow death teleport when the recorded death location is in The End")
                .define("allowDeathTeleportInEnd", true);

        allowCrossDimensionHomeTeleport = BUILDER
                .comment("Allow ANY mod teleport that changes dimension: home, emergency, TPA, death (default true).",
                        "Mapped to /setendrule crossdim")
                .define("allowCrossDimensionHomeTeleport", true);

        allowTeleportToHomesInEnd = BUILDER
                .comment("Allow teleporting to homes located in The End via gohome/emergency (default true).",
                        "Mapped to /setendrule tphome. Independent of sethome-in-End.")
                .define("allowTeleportToHomesInEnd", true);

        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private static boolean validateItemName(final Object obj) {
        return obj instanceof String itemName && BuiltInRegistries.ITEM.containsKey(Identifier.parse(itemName));
    }
}


