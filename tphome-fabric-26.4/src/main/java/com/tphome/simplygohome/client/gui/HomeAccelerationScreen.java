package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.network.HomeListRequestPacket;

/**
 * Screen for selecting an acceleration recipe for a specific home.
 * Item cost and time reduction are dynamic (match DeathAccelerationScreen / server).
 */
public class HomeAccelerationScreen extends Screen {

    private static final int BUTTON_HEIGHT = 22;
    private static final int TICK_RATE = 20;

    private final Screen parentScreen;
    private final String homeName;
    private long currentCooldownTicks;
    private int tickCounter = 0;

    public HomeAccelerationScreen(Screen parentScreen, String homeName, long currentCooldownTicks) {
        super(Component.literal("⏱ Accelerate Home"));
        this.parentScreen = parentScreen;
        this.homeName = homeName;
        this.currentCooldownTicks = currentCooldownTicks;
    }

    @Override
    protected void init() {
        super.init();
        ClientHomeDataManager.addUpdateListener(this::onHomesUpdated);
        requestHomeData();
        refreshButtons();
    }

    private void onHomesUpdated() {
        currentCooldownTicks = ClientHomeDataManager.getHomeCooldown(homeName);
        refreshButtons();
    }

    private void requestHomeData() {
        if (this.minecraft != null && this.minecraft.player != null) {
            ClientPlayNetworking.send(new HomeListRequestPacket());
        }
    }

    private void refreshButtons() {
        this.clearWidgets();

        int centerX = this.width / 2;
        int startY = 60;
        boolean accelerationEnabled = ClientHomeDataManager.isAccelerationEnabled();

        this.addRenderableWidget(Button.builder(
                Component.literal("Accelerate: " + homeName),
                button -> {}
            ).bounds(centerX - 100, startY - 30, 200, 22)
            .build());

        if (!accelerationEnabled) {
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.RED + "Acceleration disabled by server"),
                    button -> {}
                ).bounds(centerX - 140, startY + 20, 280, 22)
                .build());

            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GOLD + "← Back"),
                    button -> this.onClose()
                ).bounds(centerX - 50, this.height - 40, 100, 20)
                .build());
            return;
        }

        if (currentCooldownTicks <= 0) {
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GREEN + "No active cooldown"),
                    button -> {}
                ).bounds(centerX - 100, startY + 20, 200, 20)
                .build());

            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GRAY + "This home is ready for teleportation"),
                    button -> {}
                ).bounds(centerX - 120, startY + 50, 240, 20)
                .build());
        } else {
            String cooldownText = formatTime(currentCooldownTicks);
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.RED + "Current Cooldown: " + cooldownText),
                    button -> {}
                ).bounds(centerX - 120, startY, 240, BUTTON_HEIGHT)
                .build());

            long totalCooldownTicks = Config.defaultCooldownSeconds.get() * 20L;
            double ratio = totalCooldownTicks > 0 ? (double) currentCooldownTicks / totalCooldownTicks : 1.0;

            int enderPearlRequired = Math.max(1, (int) Math.ceil(Config.accelerationEnderPearlCount.get() * ratio));
            int goldRequired = Math.max(1, (int) Math.ceil(Config.accelerationGoldCount.get() * ratio));
            int amethystRequired = Math.max(1, (int) Math.ceil(Config.accelerationAmethystCount.get() * ratio));

            boolean hasEnderPearls = hasItem(Items.ENDER_PEARL, enderPearlRequired);
            boolean hasGold = hasItem(Items.GOLD_INGOT, goldRequired);
            boolean hasAmethyst = hasItem(Items.AMETHYST_SHARD, amethystRequired);

            long reductionTicks = currentCooldownTicks / 2;
            String reductionStr = formatTime(reductionTicks);
            long newCooldown = currentCooldownTicks - reductionTicks;
            String newCooldownStr = formatTime(newCooldown);

            int recipeY = startY + 35;

            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GRAY + "Each recipe reduces cooldown by " + ChatFormatting.YELLOW + "50%"),
                    button -> {}
                ).bounds(centerX - 150, recipeY, 300, 18)
                .build());

            recipeY += 28;

            Button recipe1 = Button.builder(
                    Component.literal((hasEnderPearls ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY) +
                        "" + enderPearlRequired + "x Ender Pearl " + ChatFormatting.GRAY + "→ " +
                        ChatFormatting.YELLOW + "-" + reductionStr + ChatFormatting.GRAY + " (New: " +
                        ChatFormatting.YELLOW + newCooldownStr + ChatFormatting.GRAY + ")" +
                        (hasEnderPearls ? ChatFormatting.GREEN + " [Click]" : ChatFormatting.RED + " [Not enough]")),
                    button -> useAcceleration("ender_pearl_accel")
                ).bounds(centerX - 180, recipeY, 360, BUTTON_HEIGHT)
                .build();
            recipe1.active = hasEnderPearls;
            this.addRenderableWidget(recipe1);

            Button recipe2 = Button.builder(
                    Component.literal((hasGold ? ChatFormatting.GOLD : ChatFormatting.GRAY) +
                        "" + goldRequired + "x Gold Ingot " + ChatFormatting.GRAY + "→ " +
                        ChatFormatting.YELLOW + "-" + reductionStr + ChatFormatting.GRAY + " (New: " +
                        ChatFormatting.YELLOW + newCooldownStr + ChatFormatting.GRAY + ")" +
                        (hasGold ? ChatFormatting.GREEN + " [Click]" : ChatFormatting.RED + " [Not enough]")),
                    button -> useAcceleration("gold_accel")
                ).bounds(centerX - 180, recipeY + 30, 360, BUTTON_HEIGHT)
                .build();
            recipe2.active = hasGold;
            this.addRenderableWidget(recipe2);

            Button recipe3 = Button.builder(
                    Component.literal((hasAmethyst ? ChatFormatting.DARK_PURPLE : ChatFormatting.GRAY) +
                        "" + amethystRequired + "x Amethyst Shard " + ChatFormatting.GRAY + "→ " +
                        ChatFormatting.YELLOW + "-" + reductionStr + ChatFormatting.GRAY + " (New: " +
                        ChatFormatting.YELLOW + newCooldownStr + ChatFormatting.GRAY + ")" +
                        (hasAmethyst ? ChatFormatting.GREEN + " [Click]" : ChatFormatting.RED + " [Not enough]")),
                    button -> useAcceleration("amethyst_accel")
                ).bounds(centerX - 180, recipeY + 60, 360, BUTTON_HEIGHT)
                .build();
            recipe3.active = hasAmethyst;
            this.addRenderableWidget(recipe3);
        }

        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back"),
                button -> this.onClose()
            ).bounds(centerX - 50, this.height - 40, 100, 20)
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
            this.minecraft.player.connection.sendCommand("acceleratehome " + homeName + " " + recipeId);
            requestHomeData();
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
                Component.literal(ChatFormatting.GRAY + "Item cost scales with remaining cooldown"),
                this.width / 2, 40, 0xFFAAAAAA);
        }
    }

    @Override
    public void tick() {
        super.tick();
        tickCounter++;
        if (tickCounter >= TICK_RATE) {
            tickCounter = 0;
            requestHomeData();
        }
    }

    @Override
    public void onClose() {
        ClientHomeDataManager.removeUpdateListener(this::onHomesUpdated);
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
