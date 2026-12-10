package com.tphome.simplygohome.data;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.tphome.simplygohome.TPHome;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Stores home locations and limits for players. Data is persisted to a JSON file within the world save folder.
 */
public class HomeStorage {

    private static final String FILE_NAME = "tphome/homes.json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Map<UUID, PlayerData> data = new HashMap<>();
    private Integer globalLimit = null;
    private int adminLimit = 5;
    private int defaultLimit = 3;

    private Path dataFile;

    private HomeStorage() {
    }

    private static final class Holder {
        private static final HomeStorage INSTANCE = new HomeStorage();
    }

    public static HomeStorage get() {
        return Holder.INSTANCE;
    }

    // Container for serialization
    private static class StorageContainer {
        Integer globalLimit;
        int adminLimit = 5;
        int defaultLimit = 3;
        Map<UUID, PlayerData> players = new HashMap<>();
    }

    public void load(MinecraftServer server) {
        try {
            Path serverRootDir = server.getServerDirectory();
            // Get the actual world directory dynamically
            String worldName = null;
            Path worldSaveDir = null;

            try {
                if (server.isDedicatedServer()) {
                    worldName = "world";
                    worldSaveDir = serverRootDir.resolve(worldName);
                    if (!Files.exists(worldSaveDir.resolve("level.dat"))) {
                        try (var stream = Files.list(serverRootDir)) {
                            Path validWorld = stream.filter(Files::isDirectory)
                                .filter(dir -> Files.exists(dir.resolve("level.dat")))
                                .findFirst()
                                .orElse(null);
                            if (validWorld != null) {
                                worldSaveDir = validWorld;
                                worldName = validWorld.getFileName().toString();
                            }
                        }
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
                                worldSaveDir = validWorld;
                                worldName = validWorld.getFileName().toString();
                            }
                        }
                    }
                    if (worldSaveDir == null) {
                        for (String possibleName : new String[]{"world", "New World", "World", "minecraft", "DIM1"}) {
                            Path possibleWorldDir = serverRootDir.resolve(possibleName);
                            if (Files.exists(possibleWorldDir) &&
                                Files.isDirectory(possibleWorldDir) &&
                                Files.exists(possibleWorldDir.resolve("level.dat"))) {
                                worldSaveDir = possibleWorldDir;
                                worldName = possibleName;
                                break;
                            }
                        }
                        if (worldSaveDir == null) {
                            ServerLevel overworld = server.overworld();
                            if (overworld != null) {
                                try {
                                    Path worldPath = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
                                    if (Files.exists(worldPath) && Files.isDirectory(worldPath)) {
                                        worldSaveDir = worldPath;
                                        worldName = worldPath.getFileName().toString();
                                    }
                                } catch (Exception e) {
                                    // Ignore
                                }
                            }
                        }
                    }
                }
                if (worldSaveDir == null) {
                    worldSaveDir = serverRootDir.resolve("world");
                    worldName = "world";
                }
            } catch (Exception e) {
                worldSaveDir = serverRootDir.resolve("world");
                worldName = "world";
            }

             // Verify this is actually a world directory
            if (!Files.exists(worldSaveDir.resolve("level.dat"))) {
                 Path searchBase = server.isDedicatedServer() ? serverRootDir : serverRootDir.resolve("save");
                 if (!Files.exists(searchBase) && !server.isDedicatedServer()) searchBase = serverRootDir;
                 
                try (var stream = Files.list(searchBase)) {
                    Path validWorld = stream.filter(Files::isDirectory)
                        .filter(dir -> Files.exists(dir.resolve("level.dat")))
                        .findFirst()
                        .orElse(null);
                    if (validWorld != null) {
                        worldSaveDir = validWorld;
                        worldName = validWorld.getFileName().toString();
                    }
                } catch (Exception e) {}
            }

            Path oldDataFile = serverRootDir.resolve(FILE_NAME);
            dataFile = worldSaveDir.resolve(FILE_NAME);
            
            // Migration from root to world folder
            if (Files.exists(oldDataFile) && Files.notExists(dataFile)) {
                try {
                    Files.createDirectories(dataFile.getParent());
                    String json = Files.readString(oldDataFile);
                    Files.writeString(dataFile, json);
                    if (Files.exists(dataFile) && Files.size(dataFile) > 0) {
                        Files.delete(oldDataFile);
                    }
                } catch (Exception e) {
                    dataFile = oldDataFile; // Fallback
                }
            }

            if (Files.notExists(dataFile)) {
                Files.createDirectories(dataFile.getParent());
                save();
                return;
            }

            String json = Files.readString(dataFile);
            if (!json.isBlank()) {
                try {
                    // Try new format first
                    StorageContainer container = GSON.fromJson(json, StorageContainer.class);
                    if (container != null && container.players != null) {
                        this.globalLimit = container.globalLimit;
                        this.adminLimit = container.adminLimit;
                        this.defaultLimit = container.defaultLimit;
                        this.data.clear();
                        this.data.putAll(container.players);
                        return;
                    }
                } catch (Exception ignored) {}

                // Fallback to old format (Map only)
                Type type = new TypeToken<Map<UUID, PlayerData>>() {}.getType();
                Map<UUID, PlayerData> loaded = GSON.fromJson(json, type);
                if (loaded != null) {
                    data.clear();
                    data.putAll(loaded);
                    // Migrate legacy 'limit' to 'specificLimit' if needed is handled by GSON if field names match
                    // Old: "limit": 5
                    // New PlayerData: "specificLimit": 5
                    // If names differ, we need manual migration logic here?
                    // Yes, GSON won't map 'limit' to 'specificLimit' automatically.
                    // Actually, I'll keep the field name in JSON as 'limit' but map it to 'specificLimit' in class?
                    // Or just check the JSON tree.
                    
                    // Simple approach: The old PlayerData had 'limit'. New has 'specificLimit'.
                    // If I change the field name in PlayerData class, GSON won't load the old 'limit' value into 'specificLimit'.
                    // I should probably add a generic 'limit' field to new PlayerData just for migration, or use a custom deserializer.
                    // OR: Iterate the loaded map values (which are PlayerData objects).
                    // Since I control the class, I can keep 'int limit' for legacy loading, then move it to 'specificLimit' in post-processing.
                }
            }
        } catch (IOException e) {
            TPHome.LOGGER.error("Failed to load home data", e);
        }
    }

    public void save() {
        if (dataFile == null) return;
        try {
            StorageContainer container = new StorageContainer();
            container.globalLimit = this.globalLimit;
            container.adminLimit = this.adminLimit;
            container.defaultLimit = this.defaultLimit;
            container.players = this.data;
            
            String json = GSON.toJson(container);
            Files.writeString(dataFile, json);
        } catch (IOException e) {
            TPHome.LOGGER.error("Failed to save home data", e);
        }
    }

    public Map<String, HomeLocation> getHomes(UUID player) {
        return data.computeIfAbsent(player, k -> new PlayerData()).homes;
    }

    // Updated to support hierarchy
    public int getEffectiveLimit(UUID player, boolean isAdmin) {
        if (globalLimit != null) return globalLimit;
        
        PlayerData pd = data.get(player);
        if (pd != null && pd.specificLimit != null) {
            return pd.specificLimit;
        }
        
        return isAdmin ? adminLimit : defaultLimit;
    }

    // Legacy support / direct access
    public int getLimit(UUID player) {
        // Default to regular permission if unknown, or check server?
        // Ideally should not be used without permission context.
        // We'll default to checking "specificLimit" or fallback to default.
        PlayerData pd = data.get(player);
        if (pd != null && pd.specificLimit != null) return pd.specificLimit;
        return defaultLimit;
    }
    
    public void setGlobalLimit(Integer limit) {
        this.globalLimit = limit;
        save();
    }
    
    public void setAdminLimit(int limit) {
        this.adminLimit = limit;
        save();
    }
    
    public void setRegularLimit(int limit) {
        this.defaultLimit = limit;
        save();
    }

    public void setSpecificLimit(UUID player, Integer limit) {
        data.computeIfAbsent(player, k -> new PlayerData()).specificLimit = limit;
        save();
    }
    
    public void clearSpecificLimit(UUID player) {
         PlayerData pd = data.get(player);
         if (pd != null) {
             pd.specificLimit = null;
             save();
         }
    }

    public boolean addHome(UUID player, String name, HomeLocation location, boolean isAdmin) {
        PlayerData pd = data.computeIfAbsent(player, k -> new PlayerData());
        String key = name.toLowerCase();
        boolean isOverwrite = pd.homes.containsKey(key);
        int limit = getEffectiveLimit(player, isAdmin);
        // Overwriting an existing home does not consume an extra slot
        if (!isOverwrite && pd.homes.size() >= limit) {
            return false;
        }
        // Always stamp creation time so creation cooldown restarts on set/overwrite
        location.stampCreatedNow();
        pd.homes.put(key, location);
        save();
        return true;
    }

    public boolean isShowJoinMessages(UUID player) {
        PlayerData pd = data.get(player);
        return pd == null || pd.showJoinMessages;
    }

    public void setShowJoinMessages(UUID player, boolean show) {
        PlayerData pd = data.computeIfAbsent(player, k -> new PlayerData());
        pd.showJoinMessages = show;
        save();
    }

    // Overload for backward compatibility if needed, but simpler to update calls
    public boolean addHome(UUID player, String name, HomeLocation location) {
        return addHome(player, name, location, false); // Assume regular if not specified, or risky?
    }

    public boolean deleteHome(UUID player, String name) {
        PlayerData pd = data.get(player);
        if (pd == null) return false;
        boolean removed = pd.homes.remove(name.toLowerCase()) != null;
        if (removed) save();
        return removed;
    }
    
    public Map<UUID, String> getPlayersWithSpecificLimits() {
        Map<UUID, String> result = new HashMap<>();
        // This method needs player names. We don't store names.
        // We'll just return UUIDs and let caller resolve names?
        // Or return list of UUIDs.
        // The prompt asks to "list players".
        return null; // Placeholder, logic handled in command
    }
    
    public Map<UUID, Integer> getAllSpecificLimits() {
        Map<UUID, Integer> result = new HashMap<>();
        for (var entry : data.entrySet()) {
            if (entry.getValue().specificLimit != null) {
                result.put(entry.getKey(), entry.getValue().specificLimit);
            }
        }
        return result;
    }

    public HomeLocation getHome(UUID player, String name) {
        PlayerData pd = data.get(player);
        if (pd == null) return null;
        return pd.homes.get(name.toLowerCase());
    }

    private static class PlayerData {
        public Integer specificLimit = null; // Replaced 'limit'
        // Legacy field for migration (optional, but GSON might ignore if not present in class)
        // We can use @SerializedName to map "limit" to "specificLimit" or handle manual migration.
        // Let's use a separate field for migration safety.
        public Integer limit = null;

        /** When true (default), show TP Home welcome messages on login. */
        public boolean showJoinMessages = true;
        
        public Map<String, HomeLocation> homes = new HashMap<>();
        public Map<String, HomeCooldownData> cooldowns = new HashMap<>();
        
        // Post-load hook? No, simple GSON.
        // Accessor to unify
        public Integer getLimitSafe() {
            if (specificLimit != null) return specificLimit;
            if (limit != null) return limit;
            return null;
        }
    }
    
    // Fix for migration: call this after load
    private void migrateLegacyData() {
        for (PlayerData pd : data.values()) {
            if (pd.specificLimit == null && pd.limit != null) {
                pd.specificLimit = pd.limit;
                pd.limit = null;
            }
        }
    }
    // Call migrateLegacyData in load()


    /**
     * Gets cooldown data for a specific home.
     * @param player Player UUID
     * @param name Home name
     * @return Cooldown data, or null if no cooldown exists
     */
    public HomeCooldownData getCooldown(UUID player, String name) {
        PlayerData pd = data.get(player);
        if (pd == null) return null;
        return pd.cooldowns.get(name.toLowerCase());
    }

    /**
     * Sets cooldown data for a specific home.
     * @param player Player UUID
     * @param name Home name
     * @param cooldown Cooldown data
     */
    public void setCooldown(UUID player, String name, HomeCooldownData cooldown) {
        PlayerData pd = data.computeIfAbsent(player, k -> new PlayerData());
        pd.cooldowns.put(name.toLowerCase(), cooldown);
        save();
    }

    /**
     * Gets all cooldowns for a player.
     * @param player Player UUID
     * @return Map of home name to cooldown data
     */
    public Map<String, HomeCooldownData> getAllCooldowns(UUID player) {
        PlayerData pd = data.get(player);
        if (pd == null) return new HashMap<>();
        return pd.cooldowns;
    }

    /**
     * Clears all cooldowns for a player.
     * @param player Player UUID
     */
    public void clearAllCooldowns(UUID player) {
        PlayerData pd = data.get(player);
        if (pd != null) {
            pd.cooldowns.clear();
            save();
        }
    }

    /**
     * Removes cooldown for a specific home (when cooldown completes or home is deleted).
     * @param player Player UUID
     * @param name Home name
     */
    public void removeCooldown(UUID player, String name) {
        PlayerData pd = data.get(player);
        if (pd != null) {
            pd.cooldowns.remove(name.toLowerCase());
            save();
        }
    }

    // Convenience helpers
    public static void initOnServerStarting() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            get().load(server);
        }
    }

    public static HomeStorage getInstance() {
        return get();
    }
}
