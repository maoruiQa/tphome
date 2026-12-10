package com.tphome.simplygohome;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.function.Function;

public final class Config {
    private static final Path CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("tphome.properties");
    private static final Map<String, ConfigValue<?>> VALUES = new LinkedHashMap<>();

    public static final ConfigValue<Boolean> enableCooldownSystem = bool("cooldown.enableCooldownSystem", true);
    public static final ConfigValue<Integer> defaultCooldownSeconds = integer("cooldown.defaultCooldownSeconds", 1500, 0, 86400);
    public static final ConfigValue<Integer> playerTeleportCooldownSeconds = integer("cooldown.playerTeleportCooldownSeconds", 1200, 0, 86400);
    public static final ConfigValue<Integer> deathTeleportCooldownSeconds = integer("cooldown.deathTeleportCooldownSeconds", 1500, 0, 86400);
    public static final ConfigValue<Integer> homeCreationCooldownSeconds = integer("cooldown.homeCreationCooldownSeconds", 300, 0, 86400);
    public static final ConfigValue<Boolean> allowListDuringCooldown = bool("cooldown.allowListDuringCooldown", true);
    public static final ConfigValue<Boolean> showCooldownMessages = bool("cooldown.showCooldownMessages", true);
    public static final ConfigValue<Integer> teleportDelaySeconds = integer("cooldown.teleportDelaySeconds", 10, 0, 60);

    public static final ConfigValue<Boolean> enableAcceleration = bool("acceleration.enabled", true);
    public static final ConfigValue<Integer> accelerationReductionMinutes = integer("acceleration.reductionMinutes", 15, 1, 180);
    public static final ConfigValue<Integer> accelerationEnderPearlCount = integer("acceleration.enderPearlCount", 8, 1, 64);
    public static final ConfigValue<Integer> accelerationGoldCount = integer("acceleration.goldCount", 8, 1, 64);
    public static final ConfigValue<Integer> accelerationAmethystCount = integer("acceleration.amethystCount", 16, 1, 64);

    public static final ConfigValue<Boolean> enableEmergency = bool("emergency.enabled", true);
    public static final ConfigValue<String> emergencyItemType = string("emergency.itemType", "minecraft:diamond", Config::validItemOrDefault);
    public static final ConfigValue<Integer> emergencyBaseItems = integer("emergency.baseItems", 1, 1, 64);
    public static final ConfigValue<Double> emergencyItemPerSecond = decimal("emergency.itemPerSecond", 0.00148, 0.0, 1.0);
    public static final ConfigValue<Boolean> emergencyAlwaysCharge = bool("emergency.alwaysCharge", true);
    public static final ConfigValue<Integer> weaknessDurationPerMinute = integer("emergency.weaknessDurationPerMinute", 1200, 0, 6000);
    public static final ConfigValue<Integer> slownessDurationPerMinute = integer("emergency.slownessDurationPerMinute", 600, 0, 6000);
    public static final ConfigValue<Integer> weaknessAmplifier = integer("emergency.weaknessAmplifier", 1, 0, 3);
    public static final ConfigValue<Integer> slownessAmplifier = integer("emergency.slownessAmplifier", 0, 0, 3);

    public static final ConfigValue<Boolean> enableDeathTeleport = bool("death.enabled", true);

    public static final ConfigValue<Boolean> allowTpaToPlayersInEnd = bool("end.allowTpaToPlayersInEnd", true);
    public static final ConfigValue<Boolean> allowSetHomeInEnd = bool("end.allowSetHomeInEnd", true);
    public static final ConfigValue<Boolean> allowDeathTeleportInEnd = bool("end.allowDeathTeleportInEnd", true);
    public static final ConfigValue<Boolean> allowCrossDimensionHomeTeleport = bool("end.allowCrossDimensionHomeTeleport", true);
    public static final ConfigValue<Boolean> allowTeleportToHomesInEnd = bool("end.allowTeleportToHomesInEnd", true);

    public static final ConfigSpec SPEC = new ConfigSpec();

    private Config() {
    }

    public static void load() {
        Properties properties = new Properties();
        if (Files.exists(CONFIG_FILE)) {
            try (var reader = Files.newBufferedReader(CONFIG_FILE)) {
                properties.load(reader);
            } catch (IOException e) {
                TPHome.LOGGER.error("Failed to read TP Home config", e);
            }
        }

        VALUES.values().forEach(value -> value.load(properties));
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_FILE.getParent());
            Properties properties = new Properties();
            VALUES.values().forEach(value -> properties.setProperty(value.key, value.serialize()));
            try (var writer = Files.newBufferedWriter(CONFIG_FILE)) {
                properties.store(writer, "TP Home Fabric configuration");
            }
        } catch (IOException e) {
            TPHome.LOGGER.error("Failed to save TP Home config", e);
        }
    }

    private static ConfigValue<Boolean> bool(String key, boolean defaultValue) {
        return register(new ConfigValue<>(key, defaultValue, Boolean::parseBoolean, value -> Boolean.toString(value)));
    }

    private static ConfigValue<Integer> integer(String key, int defaultValue, int min, int max) {
        return register(new ConfigValue<>(key, defaultValue, raw -> {
            try {
                return Math.max(min, Math.min(max, Integer.parseInt(raw.trim())));
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }, String::valueOf));
    }

    private static ConfigValue<Double> decimal(String key, double defaultValue, double min, double max) {
        return register(new ConfigValue<>(key, defaultValue, raw -> {
            try {
                return Math.max(min, Math.min(max, Double.parseDouble(raw.trim())));
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }, String::valueOf));
    }

    private static ConfigValue<String> string(String key, String defaultValue, Function<String, String> parser) {
        return register(new ConfigValue<>(key, defaultValue, parser, Function.identity()));
    }

    private static <T> ConfigValue<T> register(ConfigValue<T> value) {
        VALUES.put(value.key, value);
        return value;
    }

    private static String validItemOrDefault(String itemName) {
        try {
            Identifier id = Identifier.parse(itemName);
            return BuiltInRegistries.ITEM.containsKey(id) ? itemName : "minecraft:diamond";
        } catch (Exception e) {
            return "minecraft:diamond";
        }
    }

    public static final class ConfigValue<T> {
        private final String key;
        private final T defaultValue;
        private final Function<String, T> parser;
        private final Function<T, String> serializer;
        private T value;

        private ConfigValue(String key, T defaultValue, Function<String, T> parser, Function<T, String> serializer) {
            this.key = key;
            this.defaultValue = defaultValue;
            this.parser = parser;
            this.serializer = serializer;
            this.value = defaultValue;
        }

        public T get() {
            return value;
        }

        public void set(T value) {
            this.value = value;
        }

        private void load(Properties properties) {
            this.value = properties.containsKey(key) ? parser.apply(properties.getProperty(key)) : defaultValue;
        }

        private String serialize() {
            return serializer.apply(value);
        }
    }

    public static final class ConfigSpec {
        public void save() {
            Config.save();
        }
    }
}
