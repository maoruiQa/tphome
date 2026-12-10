package com.tphome.simplygohome.playerteleport;

import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.cooldown.CooldownManager;
import com.tphome.simplygohome.data.HomeStorage;
import com.tphome.simplygohome.network.FabricNetwork;
import com.tphome.simplygohome.network.PlayerTeleportCooldownPacket;
import com.tphome.simplygohome.particles.TeleportParticleEffects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Manages player-to-player teleport requests and cooldowns.
 */
public class PlayerTeleportManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(PlayerTeleportManager.class);
    private static PlayerTeleportManager instance;

    public static final String PLAYER_TP_HOME_NAME = "_player_teleport_";
    private static final long REQUEST_TIMEOUT_TICKS = 20 * 120; // 120 seconds

    // Pending requests: target UUID -> TeleportRequest
    private final Map<UUID, TeleportRequest> pendingRequests = new HashMap<>();

    // Track timeout tasks for each request
    private final Map<UUID, Long> requestTimeouts = new HashMap<>();

    // Acceleration recipes for player teleport
    private final List<TpAccelerationRecipe> accelerationRecipes = new ArrayList<>();

    private PlayerTeleportManager() {
        initializeAccelerationRecipes();
    }

    public static PlayerTeleportManager getInstance() {
        if (instance == null) {
            instance = new PlayerTeleportManager();
        }
        return instance;
    }

    /**
     * Initialize acceleration recipes for player teleport.
     * Optimized for reasonable costs and time reduction.
     */
    private void initializeAccelerationRecipes() {
        accelerationRecipes.clear();

        // Ender Pearl: 4 -> 10 minutes (600 seconds)
        // Balanced cost - ender pearls are moderately rare
        accelerationRecipes.add(new TpAccelerationRecipe(
                "ender_pearl_tp_accel",
                "minecraft:ender_pearl",
                4,
                600
        ));

        // Gold Ingot: 8 -> 10 minutes
        // Gold is farmable but requires effort
        accelerationRecipes.add(new TpAccelerationRecipe(
                "gold_tp_accel",
                "minecraft:gold_ingot",
                8,
                600
        ));

        // Lapis Lazuli: 32 -> 10 minutes (600 seconds)
        // Changed from diamonds to lapis lazuli with higher count
        accelerationRecipes.add(new TpAccelerationRecipe(
                "lapis_lazuli_tp_accel",
                "minecraft:lapis_lazuli",
                32,
                600
        ));

        // Emerald: 6 -> 10 minutes
        // Alternative option using emeralds
        accelerationRecipes.add(new TpAccelerationRecipe(
                "emerald_tp_accel",
                "minecraft:emerald",
                6,
                600
        ));

        LOGGER.info("Loaded {} player teleport acceleration recipes", accelerationRecipes.size());
    }

    /**
     * Sends a teleport request from requester to target.
     */
    public TpResult sendRequest(ServerPlayer requester, ServerPlayer target) {
        UUID requesterUUID = requester.getUUID();
        UUID targetUUID = target.getUUID();

        // Check if requester can teleport (cooldown check)
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        if (cooldownMgr.isOnCooldown(requesterUUID, PLAYER_TP_HOME_NAME)) {
            long remainingTicks = cooldownMgr.getRemainingTicks(requesterUUID, PLAYER_TP_HOME_NAME);
            syncCooldownToPlayer(requester);
            return TpResult.onCooldown(remainingTicks);
        }

        if (!com.tphome.simplygohome.util.DimensionRules.canTpaBetween(requester.level(), target.level())) {
            if (!com.tphome.simplygohome.util.DimensionRules.canTpaToPlayerIn(target.level())) {
                return TpResult.failure("Teleport requests to players in The End are disabled by the server");
            }
            return TpResult.failure(com.tphome.simplygohome.util.DimensionRules.crossDimensionBlockedMessage());
        }

        // Check if target already has a pending request
        if (pendingRequests.containsKey(targetUUID)) {
            return TpResult.failure("Player " + target.getName().getString() + " already has a pending request");
        }

        // Create request
        TeleportRequest request = new TeleportRequest(
                requesterUUID,
                requester.getName().getString(),
                targetUUID,
                System.currentTimeMillis()
        );

        pendingRequests.put(targetUUID, request);

        // Track when this request should timeout (current time + timeout duration)
        requestTimeouts.put(targetUUID, System.currentTimeMillis() + (REQUEST_TIMEOUT_TICKS * 50));

        LOGGER.info("Player {} sent teleport request to {}", requester.getName().getString(), target.getName().getString());

        return TpResult.requestSent(target.getName().getString());
    }

    /**
     * Accepts a pending teleport request.
     */
    public TpResult acceptRequest(ServerPlayer acceptor, MinecraftServer server) {
        UUID acceptorUUID = acceptor.getUUID();
        TeleportRequest request = pendingRequests.remove(acceptorUUID);

        if (request == null) {
            return TpResult.failure("You have no pending teleport requests");
        }

        // Cancel the timeout since request is being accepted
        requestTimeouts.remove(acceptorUUID);

        // Check if request has expired
        long elapsedTicks = (System.currentTimeMillis() - request.timestamp) / 50; // Convert ms to ticks
        if (elapsedTicks > REQUEST_TIMEOUT_TICKS) {
            return TpResult.failure("The teleport request has expired");
        }

        // Get requester player
        ServerPlayer requester = server.getPlayerList().getPlayer(request.requesterUUID);
        if (requester == null) {
            return TpResult.failure("The requesting player is no longer online");
        }

        // Check cooldown again (in case it changed)
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        if (cooldownMgr.isOnCooldown(request.requesterUUID, PLAYER_TP_HOME_NAME)) {
            long remainingTicks = cooldownMgr.getRemainingTicks(request.requesterUUID, PLAYER_TP_HOME_NAME);
            syncCooldownToPlayer(requester);
            return TpResult.requesterOnCooldown(request.requesterName, remainingTicks);
        }

        // Re-check End + cross-dim rules at accept time (target may have moved)
        if (!com.tphome.simplygohome.util.DimensionRules.canTpaBetween(requester.level(), acceptor.level())) {
            if (!com.tphome.simplygohome.util.DimensionRules.canTpaToPlayerIn(acceptor.level())) {
                return TpResult.failure("Teleport requests to players in The End are disabled by the server");
            }
            return TpResult.failure(com.tphome.simplygohome.util.DimensionRules.crossDimensionBlockedMessage());
        }

        // Start teleport delay with particle effects
        boolean started = com.tphome.simplygohome.teleport.TeleportDelayManager.getInstance().startTeleport(requester, "Player Teleport", () -> {
            // This runnable executes after delay

            // Create departure effects
            TeleportParticleEffects.createPreTeleportEffect(requester.level(), requester.blockPosition());

            // Perform teleport
            requester.teleportTo(
                    (ServerLevel) acceptor.level(),
                    acceptor.getX(),
                    acceptor.getY(),
                    acceptor.getZ(),
                    Collections.emptySet(),
                    acceptor.getYRot(),
                    acceptor.getXRot(),
                    false
            );

            // Create arrival effects
            TeleportParticleEffects.createPostTeleportEffect(acceptor.level(), acceptor.blockPosition());

            // Start cooldown for requester (30 minutes = 1800 seconds)
            startPlayerTeleportCooldown(requester);

            LOGGER.info("Player {} teleported to {} via player teleport", request.requesterName, acceptor.getName().getString());
        });

        if (!started) {
            // Failed to start teleport (already in progress)
            return TpResult.failure("You already have a teleport in progress! Please wait or cancel the current one.");
        }

        return TpResult.teleportStarted(request.requesterName);
    }

    /**
     * Denies a pending teleport request.
     */
    public TpResult denyRequest(UUID targetUUID) {
        TeleportRequest request = pendingRequests.remove(targetUUID);

        if (request == null) {
            return TpResult.failure("You have no pending teleport requests");
        }

        // Cancel the timeout since request is being denied
        requestTimeouts.remove(targetUUID);

        LOGGER.info("Player {} denied teleport request from {}", targetUUID, request.requesterName);

        return TpResult.requestDenied(request.requesterName);
    }

    /**
     * Gets pending request for a target player.
     */
    public TeleportRequest getPendingRequest(UUID targetUUID) {
        return pendingRequests.get(targetUUID);
    }

    /**
     * Spawns particle effects at a location for player teleport.
     * Creates a circular portal-like effect with ender particles.
     */
    private void spawnTeleportParticles(ServerLevel level, double x, double y, double z) {
        // Spawn portal particles in a circular pattern
        int particleCount = 50;
        for (int i = 0; i < particleCount; i++) {
            double angle = (2 * Math.PI * i) / particleCount;
            double radius = 1.0;

            double offsetX = Math.cos(angle) * radius;
            double offsetZ = Math.sin(angle) * radius;
            double offsetY = Math.random() * 2.0; // 0 to 2 blocks height

            // Portal particles (purple)
            level.sendParticles(
                net.minecraft.core.particles.ParticleTypes.PORTAL,
                x + offsetX,
                y + offsetY,
                z + offsetZ,
                3, // count
                0.1, 0.1, 0.1, // delta
                0.5 // speed
            );
        }

        // Add some end rod particles for extra effect (white/yellow)
        for (int i = 0; i < 20; i++) {
            double offsetX = (Math.random() - 0.5) * 2.0;
            double offsetZ = (Math.random() - 0.5) * 2.0;
            double offsetY = Math.random() * 2.0;

            level.sendParticles(
                net.minecraft.core.particles.ParticleTypes.END_ROD,
                x + offsetX,
                y + offsetY,
                z + offsetZ,
                1,
                0, 0, 0,
                0.1
            );
        }
    }

    /**
     * Starts a player teleport cooldown with configurable duration.
     * This is separate from home teleport cooldown to allow independent balancing.
     */
    private void startPlayerTeleportCooldown(ServerPlayer player) {
        UUID playerUUID = player.getUUID();
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        // Use configurable cooldown duration from Config (default 30 minutes)
        long cooldownDuration = Config.playerTeleportCooldownSeconds.get() * 20L;

        // Create cooldown data manually
        com.tphome.simplygohome.data.HomeCooldownData cooldownData =
            new com.tphome.simplygohome.data.HomeCooldownData(cooldownDuration);

        com.tphome.simplygohome.data.HomeStorage.getInstance()
            .setCooldown(playerUUID, PLAYER_TP_HOME_NAME, cooldownData);

        LOGGER.debug("Started player teleport cooldown for {} with duration {} ticks ({} seconds)",
            playerUUID, cooldownDuration, Config.playerTeleportCooldownSeconds.get());

        syncCooldownToPlayer(player);
    }

    public void syncCooldownToPlayer(ServerPlayer player) {
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        long remaining = cooldownMgr.getRemainingTicks(player.getUUID(), PLAYER_TP_HOME_NAME);
        FabricNetwork.sendToPlayer(player, new PlayerTeleportCooldownPacket(remaining));
    }

    /**
     * Checks for expired requests and notifies both players.
     * Should be called periodically from server tick event.
     */
    public void checkExpiredRequests(MinecraftServer server) {
        long currentTime = System.currentTimeMillis();
        List<UUID> expiredTargets = new ArrayList<>();

        // Find all expired requests
        for (Map.Entry<UUID, Long> entry : requestTimeouts.entrySet()) {
            UUID targetUUID = entry.getKey();
            long timeoutTime = entry.getValue();

            if (currentTime >= timeoutTime) {
                expiredTargets.add(targetUUID);
            }
        }

        // Process expired requests
        for (UUID targetUUID : expiredTargets) {
            TeleportRequest request = pendingRequests.remove(targetUUID);
            requestTimeouts.remove(targetUUID);

            if (request != null) {
                // Notify both players about the timeout
                ServerPlayer requester = server.getPlayerList().getPlayer(request.requesterUUID);
                ServerPlayer target = server.getPlayerList().getPlayer(targetUUID);

                String targetName = target != null ? target.getName().getString() : targetUUID.toString();

                if (requester != null) {
                    requester.sendSystemMessage(
                        net.minecraft.network.chat.Component.literal(
                            "§cYour teleport request to " + targetName + " has expired."
                        )
                    );
                }

                if (target != null) {
                    target.sendSystemMessage(
                        net.minecraft.network.chat.Component.literal(
                            "§cTeleport request from " + request.requesterName + " has expired."
                        )
                    );
                }

                LOGGER.info("Teleport request from {} to {} expired after {} seconds",
                    request.requesterName, targetName, REQUEST_TIMEOUT_TICKS / 20);
            }
        }
    }

    /**
     * Clears expired requests (call periodically).
     * @deprecated Use checkExpiredRequests(MinecraftServer) instead for proper notifications
     */
    @Deprecated
    public void clearExpiredRequests() {
        long currentTime = System.currentTimeMillis();
        pendingRequests.entrySet().removeIf(entry -> {
            long elapsedTicks = (currentTime - entry.getValue().timestamp) / 50;
            return elapsedTicks > REQUEST_TIMEOUT_TICKS;
        });
    }

    /**
     * Gets available acceleration recipes.
     */
    public List<TpAccelerationRecipe> getAccelerationRecipes() {
        return new ArrayList<>(accelerationRecipes);
    }

    /**
     * Finds a recipe by ID.
     */
    public TpAccelerationRecipe getRecipe(String recipeId) {
        return accelerationRecipes.stream()
                .filter(r -> r.getId().equalsIgnoreCase(recipeId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Accelerates player teleport cooldown.
     */
    public TpResult accelerate(ServerPlayer player, String recipeId) {
        if (!Config.enableAcceleration.get()) {
            return TpResult.failure("Acceleration system is disabled by the server");
        }

        TpAccelerationRecipe recipe = getRecipe(recipeId);
        if (recipe == null) {
            return TpResult.failure("Invalid recipe ID: " + recipeId);
        }

        UUID playerUUID = player.getUUID();
        CooldownManager cooldownMgr = CooldownManager.getInstance();

        // Check if player has cooldown
        if (!cooldownMgr.isOnCooldown(playerUUID, PLAYER_TP_HOME_NAME)) {
            return TpResult.failure("You don't have an active player teleport cooldown");
        }

        // Check if player has required items
        if (!recipe.hasRequiredItems(player.getInventory())) {
            return TpResult.failure("You need " + recipe.getCount() + " x " + recipe.getDisplayName());
        }

        // Get remaining time before acceleration
        long remainingBefore = cooldownMgr.getRemainingTicks(playerUUID, PLAYER_TP_HOME_NAME);

        // Consume items
        if (!recipe.consumeItems(player.getInventory())) {
            return TpResult.failure("Failed to consume items");
        }

        // Apply acceleration
        cooldownMgr.accelerateCooldown(playerUUID, PLAYER_TP_HOME_NAME, recipe.getTimeReductionTicks());

        // Get remaining time after acceleration
        long remainingAfter = cooldownMgr.getRemainingTicks(playerUUID, PLAYER_TP_HOME_NAME);
        long actualReduction = remainingBefore - remainingAfter;

        LOGGER.info("Player {} accelerated player teleport cooldown using {} (reduced {} ticks)",
                player.getName().getString(), recipeId, actualReduction);

        syncCooldownToPlayer(player);

        return TpResult.accelerationSuccess(recipe, actualReduction, remainingAfter);
    }

    /**
     * Teleport request data.
     */
    public static class TeleportRequest {
        public final UUID requesterUUID;
        public final String requesterName;
        public final UUID targetUUID;
        public final long timestamp; // milliseconds

        public TeleportRequest(UUID requesterUUID, String requesterName, UUID targetUUID, long timestamp) {
            this.requesterUUID = requesterUUID;
            this.requesterName = requesterName;
            this.targetUUID = targetUUID;
            this.timestamp = timestamp;
        }
    }

    /**
     * Acceleration recipe for player teleport.
     */
    public static class TpAccelerationRecipe {
        private final String id;
        private final Item item;
        private final int count;
        private final long timeReductionTicks;
        private final String displayName;

        public TpAccelerationRecipe(String id, String itemId, int count, long timeReductionSeconds) {
            this.id = id;
            this.count = count;
            this.timeReductionTicks = timeReductionSeconds * 20L;

            Identifier itemLocation = Identifier.parse(itemId);
            this.item = BuiltInRegistries.ITEM.getOptional(itemLocation)
                    .orElseThrow(() -> new IllegalArgumentException("Invalid item: " + itemId));

            this.displayName = generateDisplayName();
        }

        private String generateDisplayName() {
            String itemName = BuiltInRegistries.ITEM.getKey(item).getPath();
            String[] parts = itemName.split("_");
            StringBuilder sb = new StringBuilder();
            for (String part : parts) {
                if (sb.length() > 0) sb.append(" ");
                sb.append(Character.toUpperCase(part.charAt(0)));
                sb.append(part.substring(1));
            }
            return sb.toString();
        }

        public String getId() {
            return id;
        }

        public int getCount() {
            return count;
        }

        public long getTimeReductionTicks() {
            return timeReductionTicks;
        }

        public String getDisplayName() {
            return displayName;
        }

        public boolean hasRequiredItems(Inventory inventory) {
            int totalCount = 0;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.getItem() == this.item) {
                    totalCount += stack.getCount();
                }
            }
            return totalCount >= this.count;
        }

        public boolean consumeItems(Inventory inventory) {
            if (!hasRequiredItems(inventory)) {
                return false;
            }

            int remaining = this.count;
            for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.getItem() == this.item && remaining > 0) {
                    int toRemove = Math.min(remaining, stack.getCount());
                    stack.shrink(toRemove);
                    remaining -= toRemove;
                }
            }
            return remaining == 0;
        }

        public String getDescription() {
            long seconds = timeReductionTicks / 20;
            long minutes = seconds / 60;
            return String.format("%d x %s -> Reduce %d minutes", count, displayName, minutes);
        }
    }

    /**
     * Result of teleport operation.
     */
    public static class TpResult {
        public enum Type {
            SUCCESS,
            FAILURE,
            ON_COOLDOWN,
            REQUEST_SENT,
            REQUEST_DENIED,
            TELEPORT_SUCCESS,
            TELEPORT_STARTED,
            REQUESTER_ON_COOLDOWN,
            ACCELERATION_SUCCESS
        }

        private final Type type;
        private final String message;
        private final long cooldownTicks;
        private final TpAccelerationRecipe recipe;
        private final long ticksReduced;
        private final long remainingTicks;

        private TpResult(Type type, String message, long cooldownTicks, TpAccelerationRecipe recipe,
                         long ticksReduced, long remainingTicks) {
            this.type = type;
            this.message = message;
            this.cooldownTicks = cooldownTicks;
            this.recipe = recipe;
            this.ticksReduced = ticksReduced;
            this.remainingTicks = remainingTicks;
        }

        public static TpResult failure(String reason) {
            return new TpResult(Type.FAILURE, reason, 0, null, 0, 0);
        }

        public static TpResult onCooldown(long remainingTicks) {
            return new TpResult(Type.ON_COOLDOWN, null, remainingTicks, null, 0, 0);
        }

        public static TpResult requestSent(String targetName) {
            return new TpResult(Type.REQUEST_SENT, targetName, 0, null, 0, 0);
        }

        public static TpResult requestDenied(String requesterName) {
            return new TpResult(Type.REQUEST_DENIED, requesterName, 0, null, 0, 0);
        }

        public static TpResult teleportSuccess(String requesterName) {
            return new TpResult(Type.TELEPORT_SUCCESS, requesterName, 0, null, 0, 0);
        }

        public static TpResult requesterOnCooldown(String requesterName, long remainingTicks) {
            return new TpResult(Type.REQUESTER_ON_COOLDOWN, requesterName, remainingTicks, null, 0, 0);
        }

        public static TpResult accelerationSuccess(TpAccelerationRecipe recipe, long ticksReduced, long remainingTicks) {
            return new TpResult(Type.ACCELERATION_SUCCESS, null, 0, recipe, ticksReduced, remainingTicks);
        }

        public static TpResult teleportStarted(String requesterName) {
            return new TpResult(Type.TELEPORT_STARTED, requesterName, 0, null, 0, 0);
        }

        public Type getType() {
            return type;
        }

        public String getMessage() {
            return message;
        }

        public long getCooldownTicks() {
            return cooldownTicks;
        }

        public TpAccelerationRecipe getRecipe() {
            return recipe;
        }

        public long getTicksReduced() {
            return ticksReduced;
        }

        public long getRemainingTicks() {
            return remainingTicks;
        }
    }

}
