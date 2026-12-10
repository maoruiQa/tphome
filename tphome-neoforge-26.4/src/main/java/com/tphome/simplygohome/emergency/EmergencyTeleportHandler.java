package com.tphome.simplygohome.emergency;

import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.cooldown.CooldownManager;
import com.tphome.simplygohome.data.HomeLocation;
import com.tphome.simplygohome.client.gui.EmergencyTeleportConfirmScreen;
import com.tphome.simplygohome.particles.TeleportParticleEffects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles emergency teleportation with resource cost and debuffs.
 */
public class EmergencyTeleportHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(EmergencyTeleportHandler.class);
    private static EmergencyTeleportHandler instance;

    // Track pending confirmations (UUID -> PendingEmergency)
    private final Map<UUID, PendingEmergency> pendingConfirmations = new HashMap<>();

    private EmergencyTeleportHandler() {
    }

    public static EmergencyTeleportHandler getInstance() {
        if (instance == null) {
            instance = new EmergencyTeleportHandler();
        }
        return instance;
    }

    /**
     * Initiates an emergency teleport request.
     * Stores the request and waits for confirmation.
     */
    public EmergencyResult requestEmergency(ServerPlayer player, String homeName, HomeLocation location, ServerLevel targetLevel) {
        if (!Config.enableEmergency.get()) {
            return EmergencyResult.failure("Emergency teleport is disabled");
        }

        UUID playerUUID = player.getUUID();
        CooldownManager cooldownMgr = CooldownManager.getInstance();

        // Get remaining cooldown ticks (0 if not on cooldown)
        long remainingTicks = cooldownMgr.getRemainingTicks(playerUUID, homeName);

        // Check if we always charge or only when on cooldown
        boolean alwaysCharge = Config.emergencyAlwaysCharge.get();
        if (!alwaysCharge && remainingTicks == 0) {
            // Calculate minimum cost even for no cooldown
            int minRequiredItems = Config.emergencyBaseItems.get();
            Item minRequiredItem = getEmergencyItem();

            return EmergencyResult.needsGuiConfirmation(
                homeName,
                getItemDisplayName(minRequiredItem),
                minRequiredItems,
                0, // 0 remaining ticks
                1, // 1 minute debuff minimum
                0, // Weakness I
                0  // Slowness I
            );
        }

        // Calculate resource cost (minimum base cost even if no cooldown)
        int requiredItems = calculateRequiredItems(remainingTicks);

        // Get configured item
        Item requiredItem = getEmergencyItem();
        if (requiredItem == null) {
            return EmergencyResult.failure("Emergency teleport item is not configured properly");
        }

        // Check if player has enough items
        if (!hasEnoughItems(player.getInventory(), requiredItem, requiredItems)) {
            String itemName = getItemDisplayName(requiredItem);
            return EmergencyResult.failure(
                    "You need " + requiredItems + " x " + itemName + " for emergency teleport"
            );
        }

        // Calculate debuff information
        long remainingMinutes = (remainingTicks / 20) / 60;
        int debuffDurationMinutes = calculateOptimizedDebuffDuration(remainingMinutes);
        int weaknessAmplifier = calculateDynamicAmplifier(remainingMinutes, Config.weaknessAmplifier.get());
        int slownessAmplifier = calculateDynamicAmplifier(remainingMinutes, Config.slownessAmplifier.get());

        // Store pending confirmation
        PendingEmergency pending = new PendingEmergency(
                homeName,
                location,
                targetLevel,
                requiredItem,
                requiredItems,
                remainingTicks
        );
        pendingConfirmations.put(playerUUID, pending);

        // Return info for GUI confirmation
        return EmergencyResult.needsGuiConfirmation(
                homeName,
                getItemDisplayName(requiredItem),
                requiredItems,
                remainingTicks,
                debuffDurationMinutes,
                weaknessAmplifier,
                slownessAmplifier
        );
    }

    /**
     * Confirms and executes the emergency teleport.
     */
    public EmergencyResult confirmEmergency(ServerPlayer player) {
        UUID playerUUID = player.getUUID();
        PendingEmergency pending = pendingConfirmations.remove(playerUUID);

        if (pending == null) {
            return EmergencyResult.failure("No pending emergency teleport request");
        }

        // Double-check resources (in case inventory changed)
        if (!hasEnoughItems(player.getInventory(), pending.requiredItem, pending.requiredCount)) {
            return EmergencyResult.failure("You no longer have enough items!");
        }

        // Consume items
        if (!consumeItems(player.getInventory(), pending.requiredItem, pending.requiredCount)) {
            return EmergencyResult.failure("Failed to consume items");
        }

        // Apply emergency teleport effects before teleport
        TeleportParticleEffects.createEmergencyTeleportEffect(player.level(), player.blockPosition());

        // Perform teleport
        player.teleportTo(
                pending.targetLevel,
                pending.location.blockPos().getX() + 0.5,
                (double) pending.location.blockPos().getY(),
                pending.location.blockPos().getZ() + 0.5,
                java.util.Collections.emptySet(),
                pending.location.yaw(),
                pending.location.pitch(),
                false
        );

        // Create arrival effects
        TeleportParticleEffects.createPostTeleportEffect(pending.targetLevel, pending.location.blockPos());

        // Apply debuffs
        applyDebuffs(player, pending.remainingTicks);

        // Set emergency teleport cooldown (same as normal teleport cooldown)
        CooldownManager cooldownMgr = CooldownManager.getInstance();
        cooldownMgr.startCooldown(playerUUID, pending.homeName);

        LOGGER.info("Player {} used emergency teleport to '{}' (consumed {} x {}, started emergency cooldown)",
                player.getName().getString(),
                pending.homeName,
                pending.requiredCount,
                getItemDisplayName(pending.requiredItem));

        return EmergencyResult.success(pending.homeName);
    }

    /**
     * Cancels a pending emergency teleport.
     */
    public boolean cancelEmergency(UUID playerUUID) {
        return pendingConfirmations.remove(playerUUID) != null;
    }

    /**
     * Checks if player has a pending emergency request.
     */
    public boolean hasPendingEmergency(UUID playerUUID) {
        return pendingConfirmations.containsKey(playerUUID);
    }

    /**
     * Calculates required items based on remaining cooldown.
     */
    private int calculateRequiredItems(long remainingTicks) {
        int baseItems = Config.emergencyBaseItems.get();
        double itemPerSecond = Config.emergencyItemPerSecond.get();
        long remainingSeconds = remainingTicks / 20;

        int extraItems = (int) Math.ceil(remainingSeconds * itemPerSecond);
        return baseItems + extraItems;
    }

    /**
     * Gets the configured emergency item.
     */
    private Item getEmergencyItem() {
        String itemType = Config.emergencyItemType.get();
        Identifier itemLocation = Identifier.parse(itemType);
        return BuiltInRegistries.ITEM.getOptional(itemLocation).orElse(null);
    }

    /**
     * Checks if player has enough of the required item.
     */
    private boolean hasEnoughItems(Inventory inventory, Item item, int required) {
        int totalCount = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() == item) {
                totalCount += stack.getCount();
            }
        }
        return totalCount >= required;
    }

    /**
     * Consumes items from inventory.
     */
    private boolean consumeItems(Inventory inventory, Item item, int required) {
        int remaining = required;
        for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() == item) {
                int toRemove = Math.min(remaining, stack.getCount());
                stack.shrink(toRemove);
                remaining -= toRemove;
            }
        }
        return remaining == 0;
    }

    /**
     * Applies weakness and slowness debuffs based on remaining cooldown.
     * Optimized for 1-8 minute duration with dynamic scaling.
     */
    private void applyDebuffs(ServerPlayer player, long remainingTicks) {
        long remainingMinutes = (remainingTicks / 20) / 60;

        // Calculate base debuff duration (1-8 minutes range)
        int baseDebuffMinutes = calculateOptimizedDebuffDuration(remainingMinutes);

        // Calculate debuff durations in ticks (1 second = 20 ticks)
        int weaknessDuration = baseDebuffMinutes * 20 * 60;  // Convert minutes to ticks
        int slownessDuration = baseDebuffMinutes * 20 * 60;

        // Dynamic amplifiers based on remaining cooldown (longer cooldown = stronger effects)
        int weaknessAmplifier = calculateDynamicAmplifier(remainingMinutes, Config.weaknessAmplifier.get());
        int slownessAmplifier = calculateDynamicAmplifier(remainingMinutes, Config.slownessAmplifier.get());

        // Apply effects
        if (weaknessDuration > 0) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.WEAKNESS,
                    weaknessDuration,
                    weaknessAmplifier,
                    false,  // Not ambient
                    true,   // Show particles
                    true    // Show icon
            ));
        }

        if (slownessDuration > 0) {
            // Use registry lookup for slowness effect (compatible across versions)
            Identifier slownessId = Identifier.withDefaultNamespace("slowness");
            BuiltInRegistries.MOB_EFFECT.getOptional(slownessId).ifPresent(effect -> {
                Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
                player.addEffect(new MobEffectInstance(
                        holder,
                        slownessDuration,
                        slownessAmplifier,
                        false,  // Not ambient
                        true,   // Show particles
                        true    // Show icon
                ));
            });
        }

        LOGGER.info("Applied optimized debuffs to {}: Weakness {} for {} minutes, Slowness {} for {} minutes (based on {} minute cooldown)",
                player.getName().getString(),
                weaknessAmplifier + 1,
                baseDebuffMinutes,
                slownessAmplifier + 1,
                baseDebuffMinutes,
                remainingMinutes);
    }

    /**
     * Calculates optimized debuff duration (1-8 minutes) based on remaining cooldown.
     * Uses non-linear scaling to make short cooldowns more forgiving and long cooldowns more punishing.
     */
    private int calculateOptimizedDebuffDuration(long remainingMinutes) {
        if (remainingMinutes <= 0) {
            return 1; // Minimum 1 minute even if no cooldown
        }

        // Non-linear scaling formula
        // Short cooldowns (0-15 min): Light punishment (1-3 minutes)
        // Medium cooldowns (15-45 min): Moderate punishment (3-6 minutes)
        // Long cooldowns (45+ min): Strong punishment (6-8 minutes)

        double duration;
        if (remainingMinutes <= 15) {
            // Light scaling: 1 + (remainingMinutes / 15) * 2 = 1-3 minutes
            duration = 1 + (remainingMinutes / 15.0) * 2;
        } else if (remainingMinutes <= 45) {
            // Medium scaling: 3 + ((remainingMinutes - 15) / 30) * 3 = 3-6 minutes
            duration = 3 + ((remainingMinutes - 15) / 30.0) * 3;
        } else {
            // Heavy scaling: 6 + ((remainingMinutes - 45) / 30) * 2 = 6-8 minutes (capped)
            duration = 6 + Math.min((remainingMinutes - 45) / 30.0, 2.0);
        }

        // Ensure duration is within 1-8 minute range
        return (int) Math.max(1, Math.min(8, Math.round(duration)));
    }

    /**
     * Calculates dynamic amplifier based on remaining cooldown.
     * Longer cooldowns result in stronger amplifiers.
     */
    private int calculateDynamicAmplifier(long remainingMinutes, int maxAmplifier) {
        if (remainingMinutes <= 0) {
            return 0; // No amplifier for zero cooldown
        }

        // Dynamic amplifier calculation
        // < 5 min: amplifier 0 (I)
        // 5-20 min: amplifier 1 (II)
        // > 20 min: amplifier 2 (III, or configured max)

        if (remainingMinutes < 5) {
            return 0;
        } else if (remainingMinutes < 20) {
            return Math.min(1, maxAmplifier);
        } else {
            return Math.min(2, maxAmplifier);
        }
    }

    /**
     * Gets display name for an item.
     */
    private String getItemDisplayName(Item item) {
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

    /**
     * Pending emergency teleport data.
     */
    private static class PendingEmergency {
        final String homeName;
        final HomeLocation location;
        final ServerLevel targetLevel;
        final Item requiredItem;
        final int requiredCount;
        final long remainingTicks;

        PendingEmergency(String homeName, HomeLocation location, ServerLevel targetLevel,
                         Item requiredItem, int requiredCount, long remainingTicks) {
            this.homeName = homeName;
            this.location = location;
            this.targetLevel = targetLevel;
            this.requiredItem = requiredItem;
            this.requiredCount = requiredCount;
            this.remainingTicks = remainingTicks;
        }
    }

    /**
     * Result of emergency teleport operation.
     */
    public static class EmergencyResult {
        private final boolean success;
        private final boolean needsConfirmation;
        private final boolean openGui;
        private final String message;
        private final String itemName;
        private final int itemCount;
        private final long remainingTicks;
        private final int debuffDurationMinutes;
        private final int weaknessAmplifier;
        private final int slownessAmplifier;
        private final String homeName;

        private EmergencyResult(boolean success, boolean needsConfirmation, boolean openGui,
                                String message, String itemName, int itemCount, long remainingTicks,
                                int debuffDurationMinutes, int weaknessAmplifier, int slownessAmplifier,
                                String homeName) {
            this.success = success;
            this.needsConfirmation = needsConfirmation;
            this.openGui = openGui;
            this.message = message;
            this.itemName = itemName;
            this.itemCount = itemCount;
            this.remainingTicks = remainingTicks;
            this.debuffDurationMinutes = debuffDurationMinutes;
            this.weaknessAmplifier = weaknessAmplifier;
            this.slownessAmplifier = slownessAmplifier;
            this.homeName = homeName;
        }

        public static EmergencyResult success(String homeName) {
            return new EmergencyResult(
                    true,
                    false,
                    false,
                    "Emergency teleport to '" + homeName + "' completed!",
                    null,
                    0,
                    0,
                    0,
                    0,
                    0,
                    homeName
            );
        }

        public static EmergencyResult failure(String reason) {
            return new EmergencyResult(false, false, false, reason, null, 0, 0, 0, 0, 0, null);
        }

        public static EmergencyResult needsGuiConfirmation(String homeName, String itemName, int itemCount,
                                                         long remainingTicks, int debuffDurationMinutes,
                                                         int weaknessAmplifier, int slownessAmplifier) {
            return new EmergencyResult(
                    false,
                    true,
                    true,
                    null,
                    itemName,
                    itemCount,
                    remainingTicks,
                    debuffDurationMinutes,
                    weaknessAmplifier,
                    slownessAmplifier,
                    homeName
            );
        }

        public boolean isSuccess() {
            return success;
        }

        public boolean needsConfirmation() {
            return needsConfirmation;
        }

        public boolean shouldOpenGui() {
            return openGui;
        }

        public String getMessage() {
            return message;
        }

        public String getItemName() {
            return itemName;
        }

        public int getItemCount() {
            return itemCount;
        }

        public long getRemainingTicks() {
            return remainingTicks;
        }

        public int getDebuffDurationMinutes() {
            return debuffDurationMinutes;
        }

        public int getWeaknessAmplifier() {
            return weaknessAmplifier;
        }

        public int getSlownessAmplifier() {
            return slownessAmplifier;
        }

        public String getHomeName() {
            return homeName;
        }
    }
}
