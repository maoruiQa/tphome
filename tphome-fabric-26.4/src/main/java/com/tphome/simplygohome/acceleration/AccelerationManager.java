package com.tphome.simplygohome.acceleration;

import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.cooldown.CooldownManager;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Manages acceleration recipes and handles cooldown acceleration.
 */
public class AccelerationManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(AccelerationManager.class);
    private static AccelerationManager instance;

    private final List<AccelerationRecipe> recipes = new ArrayList<>();

    private AccelerationManager() {
        initializeRecipes();
    }

    public static AccelerationManager getInstance() {
        if (instance == null) {
            instance = new AccelerationManager();
        }
        return instance;
    }

    /**
     * Initialize default acceleration recipes.
     * Uses percentage-based reduction with dynamic pricing.
     */
    private void initializeRecipes() {
        recipes.clear();

        if (!Config.enableAcceleration.get()) {
            return;
        }

        // Default percentage: 50% reduction
        double defaultPercentage = 0.5;

        // Recipe 1: Ender Pearls -> 50% reduction
        recipes.add(new AccelerationRecipe(
                "ender_pearl_accel",
                "minecraft:ender_pearl",
                Config.accelerationEnderPearlCount.get(),
                defaultPercentage
        ));

        // Recipe 2: Gold Ingots -> 50% reduction
        recipes.add(new AccelerationRecipe(
                "gold_accel",
                "minecraft:gold_ingot",
                Config.accelerationGoldCount.get(),
                defaultPercentage
        ));

        // Recipe 3: Amethyst Shard -> 50% reduction
        recipes.add(new AccelerationRecipe(
                "amethyst_accel",
                "minecraft:amethyst_shard",
                Config.accelerationAmethystCount.get(),
                defaultPercentage
        ));

        LOGGER.info("Loaded {} acceleration recipes ({}% reduction each)", recipes.size(), (int)(defaultPercentage * 100));
    }

    /**
     * Gets all available recipes.
     * @return List of recipes
     */
    public List<AccelerationRecipe> getRecipes() {
        return new ArrayList<>(recipes);
    }

    /**
     * Gets a recipe by ID.
     * @param id Recipe ID
     * @return Recipe, or null if not found
     */
    public AccelerationRecipe getRecipe(String id) {
        return recipes.stream()
                .filter(r -> r.getId().equalsIgnoreCase(id))
                .findFirst()
                .orElse(null);
    }

    /**
     * Calculates required items based on remaining cooldown time.
     * Uses linear proportion: items = baseCount × (remainingTime / totalCooldown)
     * @param recipe Recipe to use
     * @param remainingTicks Remaining cooldown ticks
     * @param totalCooldownTicks Total cooldown duration ticks
     * @return Required item count (minimum 1)
     */
    public int calculateRequiredItems(AccelerationRecipe recipe, long remainingTicks, long totalCooldownTicks) {
        if (totalCooldownTicks <= 0) {
            return recipe.getBaseItemCount();
        }
        double ratio = (double) remainingTicks / totalCooldownTicks;
        int required = (int) Math.ceil(recipe.getBaseItemCount() * ratio);
        return Math.max(1, required);
    }

    /**
     * Attempts to accelerate a home cooldown using a recipe.
     * @param player Player performing acceleration
     * @param homeName Home to accelerate
     * @param recipeId Recipe to use
     * @return Result of acceleration attempt
     */
    public AccelerationResult accelerate(ServerPlayer player, String homeName, String recipeId) {
        if (!Config.enableAcceleration.get()) {
            return AccelerationResult.failure("Acceleration system is disabled");
        }

        // Find recipe
        AccelerationRecipe recipe = getRecipe(recipeId);
        if (recipe == null) {
            return AccelerationResult.failure("Invalid recipe ID: " + recipeId);
        }

        // Check if home is on cooldown
        UUID playerUUID = player.getUUID();
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        if (!cooldownMgr.isOnCooldown(playerUUID, homeName)) {
            return AccelerationResult.failure("Home '" + homeName + "' is not on cooldown");
        }

        // Get remaining time and calculate dynamic cost
        long remainingBefore = cooldownMgr.getRemainingTicks(playerUUID, homeName);
        long totalCooldown = Config.defaultCooldownSeconds.get() * 20L;
        int requiredCount = calculateRequiredItems(recipe, remainingBefore, totalCooldown);

        // Check if player has required items
        if (!recipe.hasRequiredItems(player.getInventory(), requiredCount)) {
            return AccelerationResult.failure(
                    "You need " + requiredCount + " x " + recipe.getDisplayName()
            );
        }

        // Consume items
        if (!recipe.consumeItems(player.getInventory(), requiredCount)) {
            return AccelerationResult.failure("Failed to consume items");
        }

        // Apply acceleration using percentage reduction
        boolean success = cooldownMgr.accelerateCooldownByPercentage(
                playerUUID,
                homeName,
                recipe.getReductionPercentage()
        );

        if (!success) {
            return AccelerationResult.failure("Failed to accelerate cooldown");
        }

        // Get remaining time after acceleration
        long remainingAfter = cooldownMgr.getRemainingTicks(playerUUID, homeName);
        long actualReduction = remainingBefore - remainingAfter;

        LOGGER.info("Player {} accelerated home '{}' using {} x {} (reduced {} ticks)",
                player.getName().getString(), homeName, requiredCount, recipeId, actualReduction);

        return AccelerationResult.success(
                recipe,
                requiredCount,
                actualReduction,
                remainingAfter
        );
    }

    /**
     * Result of an acceleration attempt.
     */
    public static class AccelerationResult {
        private final boolean success;
        private final String message;
        private final AccelerationRecipe recipe;
        private final long ticksReduced;
        private final long remainingTicks;

        private AccelerationResult(boolean success, String message, AccelerationRecipe recipe,
                                   long ticksReduced, long remainingTicks) {
            this.success = success;
            this.message = message;
            this.recipe = recipe;
            this.ticksReduced = ticksReduced;
            this.remainingTicks = remainingTicks;
        }

        public static AccelerationResult success(AccelerationRecipe recipe, int itemsConsumed, long ticksReduced, long remainingTicks) {
            String timeReduced = CooldownManager.getInstance().formatTime(ticksReduced);
            String timeRemaining = remainingTicks > 0
                    ? CooldownManager.getInstance().formatTime(remainingTicks)
                    : "None";

            int percentage = (int)(recipe.getReductionPercentage() * 100);
            String message = String.format(
                    "Consumed %d x %s. Reduced cooldown by %d%% (%s). Remaining: %s",
                    itemsConsumed, recipe.getDisplayName(), percentage, timeReduced, timeRemaining
            );

            return new AccelerationResult(true, message, recipe, ticksReduced, remainingTicks);
        }

        public static AccelerationResult failure(String reason) {
            return new AccelerationResult(false, reason, null, 0, 0);
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public AccelerationRecipe getRecipe() {
            return recipe;
        }

        public long getTicksReduced() {
            return ticksReduced;
        }

        public long getRemainingTicks() {
            return remainingTicks;
        }
    }

    /**
     * Reloads recipes (useful for config reload).
     */
    public void reload() {
        initializeRecipes();
    }
}
