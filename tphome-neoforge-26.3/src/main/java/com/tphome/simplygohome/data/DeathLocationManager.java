package com.tphome.simplygohome.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.tphome.simplygohome.TPHome;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages death location storage and teleportation.
 * Allows players to return to their last death point with cooldown and delay.
 */
public class DeathLocationManager {

    private static final String FILE_NAME = "tphome/death_locations.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Death location data: playerUUID -> location
    private final Map<UUID, HomeLocation> deathLocations = new HashMap<>();

    // Cooldown data: playerUUID -> expiry time (in milliseconds)
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    private Path dataFile;

    private DeathLocationManager() {
    }

    private static final class Holder {
        private static final DeathLocationManager INSTANCE = new DeathLocationManager();
    }

    public static DeathLocationManager get() {
        return Holder.INSTANCE;
    }

    /**
     * Record a player's death location
     */
    public void recordDeathLocation(UUID playerUUID, HomeLocation location) {
        deathLocations.put(playerUUID, location);
        save();
    }

    /**
     * Check if player has a recorded death location
     */
    public boolean hasDeathLocation(UUID playerUUID) {
        return deathLocations.containsKey(playerUUID);
    }

    /**
     * Get player's death location
     */
    public HomeLocation getDeathLocation(UUID playerUUID) {
        return deathLocations.get(playerUUID);
    }

    /**
     * Check if player is on death teleport cooldown
     */
    public boolean isOnCooldown(UUID playerUUID) {
        Long expiry = cooldowns.get(playerUUID);
        if (expiry == null) return false;
        if (System.currentTimeMillis() >= expiry) {
            cooldowns.remove(playerUUID);
            return false;
        }
        return true;
    }

    /**
     * Get remaining cooldown in ticks (20 ticks = 1 second)
     */
    public long getRemainingTicks(UUID playerUUID) {
        Long expiry = cooldowns.get(playerUUID);
        if (expiry == null) return 0;
        long remainingMillis = expiry - System.currentTimeMillis();
        if (remainingMillis <= 0) {
            cooldowns.remove(playerUUID);
            return 0;
        }
        // Convert milliseconds to ticks (1 tick = 50ms)
        return (remainingMillis / 50);
    }

    /**
     * Get remaining cooldown seconds
     */
    public long getRemainingCooldownSeconds(UUID playerUUID) {
        return getRemainingTicks(playerUUID) / 20;
    }

    /**
     * Start cooldown for death teleport
     */
    public void startCooldown(UUID playerUUID, int cooldownSeconds) {
        long expiryTime = System.currentTimeMillis() + (cooldownSeconds * 1000L);
        cooldowns.put(playerUUID, expiryTime);
    }

    /**
     * Accelerate death teleport cooldown
     * @return ticks actually reduced
     */
    public long accelerateCooldown(UUID playerUUID, long ticksToReduce) {
        Long expiry = cooldowns.get(playerUUID);
        if (expiry == null) return 0;

        long currentRemainingTicks = getRemainingTicks(playerUUID);
        long actualReduction = Math.min(ticksToReduce, currentRemainingTicks);

        if (actualReduction > 0) {
            long millisToReduce = actualReduction * 50; // Convert ticks to milliseconds
            long newExpiry = expiry - millisToReduce;
            if (newExpiry <= System.currentTimeMillis()) {
                cooldowns.remove(playerUUID);
            } else {
                cooldowns.put(playerUUID, newExpiry);
            }
        }

        return actualReduction;
    }

    /**
     * Clear death location (after successful teleport or manual clear)
     */
    public void clearDeathLocation(UUID playerUUID) {
        deathLocations.remove(playerUUID);
        save();
    }

    /**
     * Load data from file
     */
    public void load(MinecraftServer server) {
        try {
            Path serverRootDir = server.getServerDirectory();
            Path worldSaveDir = getWorldSaveDir(server, serverRootDir);

            dataFile = worldSaveDir.resolve(FILE_NAME);

            if (Files.notExists(dataFile)) {
                Files.createDirectories(dataFile.getParent());
                save();
                return;
            }

            String json = Files.readString(dataFile);
            if (!json.isBlank()) {
                Type type = new TypeToken<DeathData>() {}.getType();
                DeathData data = GSON.fromJson(json, type);
                if (data != null) {
                    this.deathLocations.clear();
                    this.deathLocations.putAll(data.locations != null ? data.locations : new HashMap<>());
                    this.cooldowns.clear();
                    this.cooldowns.putAll(data.cooldowns != null ? data.cooldowns : new HashMap<>());
                }
            }
        } catch (IOException e) {
            TPHome.LOGGER.error("Failed to load death locations", e);
        }
    }

    /**
     * Save data to file
     */
    public void save() {
        if (dataFile == null) return;
        try {
            DeathData data = new DeathData();
            data.locations = deathLocations;
            data.cooldowns = cooldowns;

            String json = GSON.toJson(data);
            Files.writeString(dataFile, json);
        } catch (IOException e) {
            TPHome.LOGGER.error("Failed to save death locations", e);
        }
    }

    /**
     * Get world save directory (similar to HomeStorage logic)
     */
    private Path getWorldSaveDir(MinecraftServer server, Path serverRootDir) {
        try {
            if (server.isDedicatedServer()) {
                Path worldSaveDir = serverRootDir.resolve("world");
                if (Files.exists(worldSaveDir.resolve("level.dat"))) {
                    return worldSaveDir;
                }
            } else {
                Path saveDir = serverRootDir.resolve("save");
                if (Files.exists(saveDir) && Files.isDirectory(saveDir)) {
                    try (var stream = Files.list(saveDir)) {
                        Path validWorld = stream.filter(Files::isDirectory)
                            .filter(dir -> Files.exists(dir.resolve("level.dat")))
                            .findFirst()
                            .orElse(null);
                        if (validWorld != null) {
                            return validWorld;
                        }
                    }
                }
            }
            return serverRootDir.resolve("world");
        } catch (Exception e) {
            return serverRootDir.resolve("world");
        }
    }

    /**
     * Data class for JSON serialization
     */
    private static class DeathData {
        Map<UUID, HomeLocation> locations;
        Map<UUID, Long> cooldowns;
    }

    // Convenience helpers
    public static void initOnServerStarting() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            get().load(server);
        }
    }

    public static DeathLocationManager getInstance() {
        return get();
    }
}
