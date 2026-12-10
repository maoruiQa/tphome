package com.tphome.simplygohome.cooldown;

import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.data.HomeCooldownData;
import com.tphome.simplygohome.data.HomeStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages home teleport cooldowns for all players.
 * Handles cooldown creation, updates, and checks.
 */
public class CooldownManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(CooldownManager.class);
    private static CooldownManager instance;

    // Track players who have active cooldowns for efficient tick updates
    private final Map<UUID, Boolean> playersWithCooldowns = new HashMap<>();
    private int ticksSinceLastSave = 0;
    private static final int SAVE_INTERVAL = 1200; // Save every 60 seconds (1200 ticks)

    private CooldownManager() {
    }

    /**
     * Gets the singleton instance.
     */
    public static CooldownManager getInstance() {
        if (instance == null) {
            instance = new CooldownManager();
        }
        return instance;
    }

    /**
     * Starts a cooldown for a specific home.
     * @param playerUUID Player UUID
     * @param homeName Home name
     */
    public void startCooldown(UUID playerUUID, String homeName) {
        if (!Config.enableCooldownSystem.get()) {
            return;
        }

        // Determine cooldown duration based on home name
        long cooldownDuration;
        if (homeName.equals("__death_location__")) {
            cooldownDuration = Config.deathTeleportCooldownSeconds.get() * 20L;
        } else {
            cooldownDuration = Config.defaultCooldownSeconds.get() * 20L;
        }

        HomeCooldownData cooldownData = new HomeCooldownData(cooldownDuration);

        HomeStorage.getInstance().setCooldown(playerUUID, homeName, cooldownData);
        playersWithCooldowns.put(playerUUID, true);

        LOGGER.debug("Started cooldown for player {} home {} with duration {} ticks",
            playerUUID, homeName, cooldownDuration);
    }

    /**
     * Starts a cooldown with a specific duration.
     * @param playerUUID Player UUID
     * @param homeName Home name
     * @param cooldownSeconds Cooldown duration in seconds
     */
    public void startCooldown(UUID playerUUID, String homeName, int cooldownSeconds) {
        if (!Config.enableCooldownSystem.get()) {
            return;
        }

        long cooldownDuration = cooldownSeconds * 20L; // Convert to ticks
        HomeCooldownData cooldownData = new HomeCooldownData(cooldownDuration);

        HomeStorage.getInstance().setCooldown(playerUUID, homeName, cooldownData);
        playersWithCooldowns.put(playerUUID, true);

        LOGGER.debug("Started cooldown for player {} home {} with duration {} ticks",
            playerUUID, homeName, cooldownDuration);
    }

    /**
     * Checks if a home is on cooldown.
     * @param playerUUID Player UUID
     * @param homeName Home name
     * @return true if on cooldown
     */
    public boolean isOnCooldown(UUID playerUUID, String homeName) {
        if (!Config.enableCooldownSystem.get()) {
            return false;
        }

        HomeCooldownData cooldown = HomeStorage.getInstance().getCooldown(playerUUID, homeName);
        return cooldown != null && !cooldown.isComplete();
    }

    /**
     * Gets remaining cooldown time in ticks.
     * @param playerUUID Player UUID
     * @param homeName Home name
     * @return Remaining ticks, or 0 if not on cooldown
     */
    public long getRemainingTicks(UUID playerUUID, String homeName) {
        HomeCooldownData cooldown = HomeStorage.getInstance().getCooldown(playerUUID, homeName);
        if (cooldown == null) {
            return 0;
        }
        return cooldown.getRemainingTicks();
    }

    /**
     * Gets remaining cooldown time as formatted string.
     * @param ticks Remaining ticks
     * @return Formatted time string (e.g., "1h 23m 45s")
     */
    public String formatTime(long ticks) {
        long seconds = ticks / 20;
        long minutes = seconds / 60;
        long hours = minutes / 60;

        if (hours > 0) {
            minutes = minutes % 60;
            seconds = seconds % 60;
            return String.format("%dh %dm %ds", hours, minutes, seconds);
        } else if (minutes > 0) {
            seconds = seconds % 60;
            return String.format("%dm %ds", minutes, seconds);
        } else {
            return String.format("%ds", seconds);
        }
    }

    /**
     * Updates cooldowns for a player (called every 20 ticks = 1 second).
     * @param player Player to update
     */
    public void updatePlayerCooldowns(ServerPlayer player) {
        if (!Config.enableCooldownSystem.get()) {
            return;
        }

        UUID playerUUID = player.getUUID();

        // Get all cooldowns for this player
        Map<String, HomeCooldownData> cooldowns = HomeStorage.getInstance().getAllCooldowns(playerUUID);
        if (cooldowns == null || cooldowns.isEmpty()) {
            playersWithCooldowns.remove(playerUUID);
            return;
        }

        boolean hasActiveCooldowns = false;
        boolean dataChanged = false;
        for (Map.Entry<String, HomeCooldownData> entry : cooldowns.entrySet()) {
            HomeCooldownData cooldown = entry.getValue();
            if (!cooldown.isComplete()) {
                cooldown.addOnlineTime(20); // Add 20 ticks (1 second)
                hasActiveCooldowns = true;
                dataChanged = true;
            }
        }

        // Update tracking map
        if (hasActiveCooldowns) {
            playersWithCooldowns.put(playerUUID, true);
        } else {
            playersWithCooldowns.remove(playerUUID);
        }

        // Periodically save cooldown progress (every 60 seconds)
        if (dataChanged) {
            ticksSinceLastSave += 20;
            if (ticksSinceLastSave >= SAVE_INTERVAL) {
                HomeStorage.getInstance().save();
                ticksSinceLastSave = 0;
                LOGGER.debug("Saved cooldown progress to disk");
            }
        }
    }

    /**
     * Accelerates a home cooldown by consuming items.
     * @param playerUUID Player UUID
     * @param homeName Home name
     * @param reductionTicks Amount to reduce in ticks
     * @return true if successful
     */
    public boolean accelerateCooldown(UUID playerUUID, String homeName, long reductionTicks) {
        HomeCooldownData cooldown = HomeStorage.getInstance().getCooldown(playerUUID, homeName);
        if (cooldown == null) {
            return false;
        }

        cooldown.reduceBy(reductionTicks);
        LOGGER.debug("Accelerated cooldown for player {} home {} by {} ticks",
            playerUUID, homeName, reductionTicks);
        return true;
    }

    /**
     * Accelerates a home cooldown by percentage.
     * @param playerUUID Player UUID
     * @param homeName Home name
     * @param percentage Percentage to reduce (0.0-1.0)
     * @return true if successful
     */
    public boolean accelerateCooldownByPercentage(UUID playerUUID, String homeName, double percentage) {
        long remainingTicks = getRemainingTicks(playerUUID, homeName);
        if (remainingTicks <= 0) {
            return false;
        }
        long reductionTicks = (long)(remainingTicks * percentage);
        return accelerateCooldown(playerUUID, homeName, reductionTicks);
    }

    /**
     * Clears all cooldowns for a player (admin command).
     * @param playerUUID Player UUID
     */
    public void clearAllCooldowns(UUID playerUUID) {
        HomeStorage.getInstance().clearAllCooldowns(playerUUID);
        playersWithCooldowns.remove(playerUUID);
        LOGGER.info("Cleared all cooldowns for player {}", playerUUID);
    }

    /**
     * Sends cooldown message to player.
     * @param player Player to notify
     * @param homeName Home name
     * @param remainingTicks Remaining cooldown ticks
     */
    public void sendCooldownMessage(ServerPlayer player, String homeName, long remainingTicks) {
        if (!Config.showCooldownMessages.get()) {
            return;
        }

        String timeStr = formatTime(remainingTicks);
        player.sendSystemMessage(Component.literal(
            "§cHome '" + homeName + "' is on cooldown. Remaining time: §e" + timeStr
        ));
    }
}
