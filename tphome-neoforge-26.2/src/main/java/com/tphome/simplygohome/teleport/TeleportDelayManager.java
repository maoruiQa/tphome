package com.tphome.simplygohome.teleport;

import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.TPHome;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages teleport delays and position tracking.
 * Players must stand still for configured duration before teleport.
 */
public class TeleportDelayManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(TeleportDelayManager.class);
    private static TeleportDelayManager instance;

    private final Map<UUID, PendingTeleport> pendingTeleports = new HashMap<>();

    private TeleportDelayManager() {
    }

    public static TeleportDelayManager getInstance() {
        if (instance == null) {
            instance = new TeleportDelayManager();
        }
        return instance;
    }

    /**
     * Starts a teleport delay for a player.
     */
    public boolean startTeleport(ServerPlayer player, String homeName, Runnable onSuccess) {
        UUID playerUUID = player.getUUID();
        int delaySeconds = Config.teleportDelaySeconds.get();

        if (delaySeconds == 0) {
            // Instant teleport if delay is 0
            onSuccess.run();
            return true;
        }

        // Check if player already has a pending teleport
        if (hasPendingTeleport(playerUUID)) {
            player.sendSystemMessage(Component.literal("§cYou already have a teleport in progress! Please wait or cancel the current one."));
            return false;
        }

        // Create new pending teleport
        PendingTeleport pending = new PendingTeleport(
            player.blockPosition(),
            delaySeconds * 20, // Convert to ticks
            homeName,
            onSuccess
        );

        pendingTeleports.put(playerUUID, pending);

        player.sendSystemMessage(Component.literal(
            "§aTeleporting to '" + homeName + "' in " + delaySeconds + " seconds... §eDon't move!"
        ));

        LOGGER.debug("Started teleport delay for player {} to home {}", playerUUID, homeName);
        return true;
    }

    /**
     * Updates all pending teleports (called every tick).
     */
    public void tick(ServerPlayer player) {
        UUID playerUUID = player.getUUID();
        PendingTeleport pending = pendingTeleports.get(playerUUID);

        if (pending == null) {
            return;
        }

        // Check if player moved
        BlockPos currentPos = player.blockPosition();
        if (!currentPos.equals(pending.startPosition)) {
            cancelTeleport(playerUUID);
            player.sendSystemMessage(Component.literal("§cTeleport cancelled! You moved."));
            LOGGER.debug("Teleport cancelled for player {} - movement detected", playerUUID);
            return;
        }

        // Decrease remaining ticks
        pending.remainingTicks--;

        // Calculate progress (0.0 to 1.0, increases as time decreases)
        int totalTicks = Config.teleportDelaySeconds.get() * 20;
        double progress = 1.0 - ((double) pending.remainingTicks / totalTicks);

        // Spawn green particle effects
        // More particles as we get closer to teleport
        if (pending.remainingTicks % 2 == 0) { // Every 2 ticks for performance
            spawnTeleportParticles(player, progress);
        }

        // Send countdown messages at specific intervals
        int remainingSeconds = pending.remainingTicks / 20;
        if (pending.remainingTicks % 20 == 0 && (remainingSeconds == 5 || remainingSeconds == 3 || remainingSeconds == 1)) {
            player.sendSystemMessage(Component.literal("§e" + remainingSeconds + "..."));
        }

        // Execute teleport when time is up
        if (pending.remainingTicks <= 0) {
            pending.onSuccess.run();
            pendingTeleports.remove(playerUUID);
            LOGGER.debug("Teleport delay completed for player {} to home {}", playerUUID, pending.homeName);
        }
    }

    /**
     * Spawns particle effects around the player during teleport countdown.
     * More particles appear as the countdown progresses.
     */
    private void spawnTeleportParticles(ServerPlayer player, double progress) {
        ServerLevel level = (ServerLevel) player.level();
        double x = player.getX();
        double y = player.getY() + 0.5; // Center of player
        double z = player.getZ();

        // Number of particles increases with progress (5 to 30)
        int particleCount = (int) (5 + progress * 25);

        // Create circular particle effect
        for (int i = 0; i < particleCount; i++) {
            double angle = (2 * Math.PI * i) / particleCount;
            double radius = 0.8 + (Math.random() * 0.4); // 0.8-1.2 blocks radius

            double offsetX = Math.cos(angle) * radius;
            double offsetZ = Math.sin(angle) * radius;
            double offsetY = (Math.random() - 0.5) * 2.0; // Random height -1 to +1

            // Spawn happy villager particles (green)
            level.sendParticles(
                ParticleTypes.HAPPY_VILLAGER,
                x + offsetX,
                y + offsetY,
                z + offsetZ,
                1, // count
                0, 0, 0, // delta
                0.0 // speed
            );
        }
    }

    /**
     * Cancels a pending teleport.
     */
    public void cancelTeleport(UUID playerUUID) {
        pendingTeleports.remove(playerUUID);
    }

    /**
     * Checks if a player has a pending teleport.
     */
    public boolean hasPendingTeleport(UUID playerUUID) {
        return pendingTeleports.containsKey(playerUUID);
    }

    /**
     * Represents a pending teleport.
     */
    private static class PendingTeleport {
        final BlockPos startPosition;
        int remainingTicks;
        final String homeName;
        final Runnable onSuccess;

        PendingTeleport(BlockPos startPosition, int remainingTicks, String homeName, Runnable onSuccess) {
            this.startPosition = startPosition;
            this.remainingTicks = remainingTicks;
            this.homeName = homeName;
            this.onSuccess = onSuccess;
        }
    }
}
