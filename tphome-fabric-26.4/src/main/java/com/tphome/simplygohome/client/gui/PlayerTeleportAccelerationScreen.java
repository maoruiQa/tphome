package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.network.PlayerTeleportCooldownRequestPacket;

/**
 * Screen for selecting an acceleration recipe for player teleport cooldown.
 * Labels match server fixed recipes (cost + time reduction).
 */
public class PlayerTeleportAccelerationScreen extends Screen {

    private static final int BUTTON_HEIGHT = 22;
    private static final int TICK_RATE = 20;

    private final Screen parentScreen;
    private long currentCooldownTicks;
    private int tickCounter = 0;

    public PlayerTeleportAccelerationScreen(Screen parentScreen, long currentCooldownTicks) {
        super(Component.literal("⏱ Accelerate Player Teleport"));
        this.parentScreen = parentScreen;
        this.currentCooldownTicks = currentCooldownTicks;
    }

    @Override
    protected void init() {
        super.init();
        ClientHomeDataManager.addCooldownUpdateListener(this::onCooldownUpdate);
        requestCooldown();
        refreshButtons();
    }

    private void onCooldownUpdate() {
        currentCooldownTicks = ClientHomeDataManager.getPlayerTeleportCooldown();
        refreshButtons();
    }

    private void requestCooldown() {
        if (this.minecraft != null && this.minecraft.player != null) {
            ClientPlayNetworking.send(new PlayerTeleportCooldownRequestPacket());
        }
    }

    private void refreshButtons() {
        this.clearWidgets();

        int centerX = this.width / 2;
        int startY = this.height / 2 - 90;
        boolean accelerationEnabled = ClientHomeDataManager.isAccelerationEnabled();

        this.addRenderableWidget(Button.builder(
                Component.literal("Accelerate Player Teleport Cooldown"),
                button -> {}
            ).bounds(centerX - 140, startY, 280, 25)
            .build());

        if (!accelerationEnabled) {
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.RED + "Acceleration disabled by server"),
                    button -> {}
                ).bounds(centerX - 140, startY + 40, 280, 22)
                .build());
            addBackButton(centerX);
            return;
        }

        if (currentCooldownTicks <= 0) {
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GREEN + "No active cooldown"),
                    button -> {}
                ).bounds(centerX - 100, startY + 40, 200, 20)
                .build());

            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GRAY + "Player teleport is ready"),
                    button -> {}
                ).bounds(centerX - 100, startY + 70, 200, 20)
                .build());
        } else {
            String cooldownText = formatTime(currentCooldownTicks);
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.RED + "Current Cooldown: " + cooldownText),
                    button -> {}
                ).bounds(centerX - 120, startY + 35, 240, 20)
                .build());

            // Server recipes (PlayerTeleportManager): fixed cost + fixed 10 min (600s) reduction
            int recipeY = startY + 70;
            addRecipeButton(centerX, recipeY, Items.ENDER_PEARL, 4, 600,
                    ChatFormatting.LIGHT_PURPLE, "Ender Pearl", "ender_pearl_tp_accel");
            addRecipeButton(centerX, recipeY + 28, Items.GOLD_INGOT, 8, 600,
                    ChatFormatting.GOLD, "Gold Ingot", "gold_tp_accel");
            addRecipeButton(centerX, recipeY + 56, Items.LAPIS_LAZULI, 32, 600,
                    ChatFormatting.BLUE, "Lapis Lazuli", "lapis_lazuli_tp_accel");
            addRecipeButton(centerX, recipeY + 84, Items.EMERALD, 6, 600,
                    ChatFormatting.GREEN, "Emerald", "emerald_tp_accel");
        }

        addBackButton(centerX);
    }

    private void addRecipeButton(int centerX, int y, Item item, int count, int reductionSeconds,
                                 ChatFormatting color, String itemName, String recipeId) {
        boolean hasItems = hasItem(item, count);
        long reductionTicks = Math.min(currentCooldownTicks, reductionSeconds * 20L);
        String reductionStr = formatTime(reductionTicks);
        long newCooldown = Math.max(0, currentCooldownTicks - reductionTicks);
        String newCooldownStr = formatTime(newCooldown);

        Button button = Button.builder(
                Component.literal((hasItems ? color : ChatFormatting.GRAY) +
                    "" + count + "x " + itemName + " " + ChatFormatting.GRAY + "→ " +
                    ChatFormatting.YELLOW + "-" + reductionStr + ChatFormatting.GRAY + " (New: " +
                    ChatFormatting.YELLOW + newCooldownStr + ChatFormatting.GRAY + ")" +
                    (hasItems ? ChatFormatting.GREEN + " [Click]" : ChatFormatting.RED + " [Not enough]")),
                b -> useAcceleration(recipeId)
            ).bounds(centerX - 180, y, 360, BUTTON_HEIGHT)
            .build();
        button.active = hasItems;
        this.addRenderableWidget(button);
    }

    private void addBackButton(int centerX) {
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back"),
                button -> this.onClose()
            ).bounds(centerX - 50, this.height - 40, 100, 20)
            .build());
    }

    private boolean hasItem(Item item, int count) {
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
            this.minecraft.player.connection.sendCommand("acceleratetpa " + recipeId);
            requestCooldown();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        super.extractRenderState(graphics);
        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);

        if (currentCooldownTicks > 0 && ClientHomeDataManager.isAccelerationEnabled()) {
            graphics.centeredText(this.font,
                Component.literal(ChatFormatting.GRAY + "Each recipe reduces a fixed amount of cooldown"),
                this.width / 2, 40, 0xFFAAAAAA);
        }
    }

    @Override
    public void tick() {
        super.tick();
        tickCounter++;
        if (tickCounter >= TICK_RATE) {
            tickCounter = 0;
            requestCooldown();
        }
    }

    @Override
    public void onClose() {
        ClientHomeDataManager.removeCooldownUpdateListener(this::onCooldownUpdate);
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
