package com.tphome.simplygohome.acceleration;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Represents a recipe for accelerating home cooldowns.
 * Each recipe defines required items and percentage-based time reduction.
 */
public class AccelerationRecipe {
    private final String id;
    private final Item item;
    private final int baseItemCount;
    private final double reductionPercentage;
    private final String displayName;

    public AccelerationRecipe(String id, String itemId, int baseCount, double percentage) {
        this.id = id;
        this.baseItemCount = baseCount;
        this.reductionPercentage = percentage;

        // Parse item from registry
        Identifier itemLocation = Identifier.parse(itemId);
        this.item = BuiltInRegistries.ITEM.getOptional(itemLocation)
                .orElseThrow(() -> new IllegalArgumentException("Invalid item: " + itemId));

        // Generate display name
        this.displayName = generateDisplayName();
    }

    private String generateDisplayName() {
        String itemName = BuiltInRegistries.ITEM.getKey(item).getPath();
        // Convert minecraft:ender_pearl -> Ender Pearl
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

    public Item getItem() {
        return item;
    }

    public int getBaseItemCount() {
        return baseItemCount;
    }

    public double getReductionPercentage() {
        return reductionPercentage;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Checks if player has required items in inventory.
     * @param inventory Player inventory
     * @param requiredCount Required item count
     * @return true if player has enough items
     */
    public boolean hasRequiredItems(Inventory inventory, int requiredCount) {
        int totalCount = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() == this.item) {
                totalCount += stack.getCount();
            }
        }
        return totalCount >= requiredCount;
    }

    /**
     * Consumes required items from inventory.
     * @param inventory Player inventory
     * @param requiredCount Required item count
     * @return true if items were consumed successfully
     */
    public boolean consumeItems(Inventory inventory, int requiredCount) {
        if (!hasRequiredItems(inventory, requiredCount)) {
            return false;
        }

        int remaining = requiredCount;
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

    /**
     * Gets a formatted description of this recipe.
     * @return Description string
     */
    public String getDescription() {
        int percentage = (int)(reductionPercentage * 100);
        return String.format("%s (base: %d, reduces %d%%)", displayName, baseItemCount, percentage);
    }
}
