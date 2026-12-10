package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.network.DeathLocationRequestPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/**
 * Sub-menu screen for death location acceleration recipes.
 * Allows players to use items to reduce death teleport cooldown.
 */
public class DeathAccelerationScreen extends Screen {

    private static final int BUTTON_HEIGHT = 22;
    private static final int TICK_RATE = 20; // Update every second (20 ticks)

    private final Screen parentScreen;
    private long cooldownTicks;
    private int tickCounter = 0;

    public DeathAccelerationScreen(Screen parentScreen, long cooldownTicks) {
        super(Component.literal("⏱ Death Location Acceleration"));
        this.parentScreen = parentScreen;
        this.cooldownTicks = cooldownTicks;
    }

    @Override
    protected void init() {
        super.init();

        // Add listener for death location data updates
        ClientHomeDataManager.addDeathLocationUpdateListener(this::onDeathLocationUpdated);

        // Request fresh data
        requestDeathLocationData();

        refreshButtons();
    }

    private void onDeathLocationUpdated() {
        // Update cooldown from server data
        cooldownTicks = ClientHomeDataManager.getDeathCooldownTicks();
        refreshButtons();
    }

    private void requestDeathLocationData() {
        if (this.minecraft != null && this.minecraft.player != null) {
            ClientPlayNetworking.send(new DeathLocationRequestPacket());
        }
    }

    private void refreshButtons() {
        this.clearWidgets();

        int centerX = this.width / 2;
        int startY = 60;

        if (!ClientHomeDataManager.isAccelerationEnabled() || !ClientHomeDataManager.isDeathTeleportEnabled()) {
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.RED + "Acceleration/death teleport disabled by server"),
                    button -> {}
                ).bounds(centerX - 160, startY + 40, 320, BUTTON_HEIGHT)
                .build());

            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GOLD + "← Back"),
                    button -> this.onClose()
                ).bounds(centerX - 80, this.height - 35, 160, 20)
                .build());
            return;
        }

        // If no cooldown, show message and back button
        if (cooldownTicks <= 0) {
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GREEN + "No cooldown active!"),
                    button -> {}
                ).bounds(centerX - 100, startY + 50, 200, BUTTON_HEIGHT)
                .build());

            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GOLD + "← Back"),
                    button -> this.onClose()
                ).bounds(centerX - 80, this.height - 35, 160, 20)
                .build());
            return;
        }

        // Current cooldown status
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.RED + "Current Cooldown: " + formatTime(cooldownTicks)),
                button -> {}
            ).bounds(centerX - 120, startY, 240, BUTTON_HEIGHT)
            .build());

        // Calculate dynamic costs
        long totalCooldownTicks = Config.deathTeleportCooldownSeconds.get() * 20L;
        double ratio = totalCooldownTicks > 0 ? (double) cooldownTicks / totalCooldownTicks : 1.0;

        int enderPearlBase = Config.accelerationEnderPearlCount.get();
        int goldBase = Config.accelerationGoldCount.get();
        int amethystBase = Config.accelerationAmethystCount.get();

        int enderPearlRequired = Math.max(1, (int) Math.ceil(enderPearlBase * ratio));
        int goldRequired = Math.max(1, (int) Math.ceil(goldBase * ratio));
        int amethystRequired = Math.max(1, (int) Math.ceil(amethystBase * ratio));

        // Check player inventory
        boolean hasEnderPearls = hasItem(Items.ENDER_PEARL, enderPearlRequired);
        boolean hasGold = hasItem(Items.GOLD_INGOT, goldRequired);
        boolean hasAmethyst = hasItem(Items.AMETHYST_SHARD, amethystRequired);

        // Calculate reduction (50% of remaining)
        long reductionTicks = cooldownTicks / 2;
        String reductionStr = formatTime(reductionTicks);
        long newCooldown = cooldownTicks - reductionTicks;
        String newCooldownStr = formatTime(newCooldown);

        int recipeY = startY + 40;

        // Header
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GRAY + "Each recipe reduces cooldown by " + ChatFormatting.YELLOW + "50%"),
                button -> {}
            ).bounds(centerX - 150, recipeY, 300, 18)
            .build());

        recipeY += 30;

        // Recipe 1: Ender Pearls
        Button recipe1 = Button.builder(
                Component.literal((hasEnderPearls ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY) +
                    "" + enderPearlRequired + "x Ender Pearl " + ChatFormatting.GRAY + "→ " +
                    ChatFormatting.YELLOW + "-" + reductionStr + ChatFormatting.GRAY + " (New: " +
                    ChatFormatting.YELLOW + newCooldownStr + ChatFormatting.GRAY + ")" +
                    (hasEnderPearls ? ChatFormatting.GREEN + " [Click]" : ChatFormatting.RED + " [Not enough]")),
                button -> useAcceleration("ender_pearl_accel")
            ).bounds(centerX - 180, recipeY, 360, BUTTON_HEIGHT)
            .build();
        if (!hasEnderPearls) recipe1.active = false;
        this.addRenderableWidget(recipe1);

        // Recipe 2: Gold Ingots
        Button recipe2 = Button.builder(
                Component.literal((hasGold ? ChatFormatting.GOLD : ChatFormatting.GRAY) +
                    "" + goldRequired + "x Gold Ingot " + ChatFormatting.GRAY + "→ " +
                    ChatFormatting.YELLOW + "-" + reductionStr + ChatFormatting.GRAY + " (New: " +
                    ChatFormatting.YELLOW + newCooldownStr + ChatFormatting.GRAY + ")" +
                    (hasGold ? ChatFormatting.GREEN + " [Click]" : ChatFormatting.RED + " [Not enough]")),
                button -> useAcceleration("gold_accel")
            ).bounds(centerX - 180, recipeY + 30, 360, BUTTON_HEIGHT)
            .build();
        if (!hasGold) recipe2.active = false;
        this.addRenderableWidget(recipe2);

        // Recipe 3: Amethyst Shard
        Button recipe3 = Button.builder(
                Component.literal((hasAmethyst ? ChatFormatting.DARK_PURPLE : ChatFormatting.GRAY) +
                    "" + amethystRequired + "x Amethyst Shard " + ChatFormatting.GRAY + "→ " +
                    ChatFormatting.YELLOW + "-" + reductionStr + ChatFormatting.GRAY + " (New: " +
                    ChatFormatting.YELLOW + newCooldownStr + ChatFormatting.GRAY + ")" +
                    (hasAmethyst ? ChatFormatting.GREEN + " [Click]" : ChatFormatting.RED + " [Not enough]")),
                button -> useAcceleration("amethyst_accel")
            ).bounds(centerX - 180, recipeY + 60, 360, BUTTON_HEIGHT)
            .build();
        if (!hasAmethyst) recipe3.active = false;
        this.addRenderableWidget(recipe3);

        // Back button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back to Death Location"),
                button -> this.onClose()
            ).bounds(centerX - 100, this.height - 35, 200, 20)
            .build());
    }

    private boolean hasItem(net.minecraft.world.item.Item item, int count) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return false;
        }

        int totalCount = 0;
        for (int i = 0; i < this.minecraft.player.getInventory().getContainerSize(); i++) {
            var stack = this.minecraft.player.getInventory().getItem(i);
            if (stack.getItem() == item) {
                totalCount += stack.getCount();
                if (totalCount >= count) {
                    return true;
                }
            }
        }
        return false;
    }

    private void useAcceleration(String recipeId) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand("acceleratedeath " + recipeId);
            // Request updated data after acceleration
            requestDeathLocationData();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        super.extractRenderState(graphics);

        // Title
        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);

        // Subtitle
        graphics.centeredText(this.font,
            Component.literal("Use items to reduce death teleport cooldown"),
            this.width / 2, 35, 0xFFAAAAAA);

        // Instructions at bottom
        graphics.text(this.font,
            Component.literal(ChatFormatting.GRAY + "Item cost scales with remaining cooldown time"),
            10, this.height - 15, 0xFF888888);
    }

    @Override
    public void tick() {
        super.tick();

        // Update GUI every second to refresh cooldown times
        tickCounter++;
        if (tickCounter >= TICK_RATE) {
            tickCounter = 0;
            requestDeathLocationData();
        }
    }

    @Override
    public void onClose() {
        // Remove listener to prevent memory leaks
        ClientHomeDataManager.removeDeathLocationUpdateListener(this::onDeathLocationUpdated);
        this.minecraft.gui.setScreen(parentScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private String formatTime(long ticks) {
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
}
