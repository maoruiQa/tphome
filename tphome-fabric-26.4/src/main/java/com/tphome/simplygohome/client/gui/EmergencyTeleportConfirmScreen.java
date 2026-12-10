package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.tphome.simplygohome.network.EmergencyTeleportConfirmResponsePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

/**
 * Emergency teleport confirmation screen.
 * Shows debuff information and allows player to confirm or cancel.
 */
public class EmergencyTeleportConfirmScreen extends Screen {

    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 25;
    private static final int WARNING_WIDTH = 300;
    private static final int WARNING_HEIGHT = 80; // Further reduced to avoid covering buttons

    private final Screen parentScreen;
    private final String homeName;
    private final String itemName;
    private final int itemCount;
    private final long remainingCooldownTicks;
    private final int debuffDurationMinutes;
    private final int weaknessAmplifier;
    private final int slownessAmplifier;

    public EmergencyTeleportConfirmScreen(Screen parentScreen, String homeName, String itemName,
                                       int itemCount, long remainingCooldownTicks,
                                       int debuffDurationMinutes, int weaknessAmplifier, int slownessAmplifier) {
        super(Component.literal("Emergency Teleport Confirmation"));
        this.parentScreen = parentScreen;
        this.homeName = homeName;
        this.itemName = itemName;
        this.itemCount = itemCount;
        this.remainingCooldownTicks = remainingCooldownTicks;
        this.debuffDurationMinutes = Math.min(8, Math.max(1, debuffDurationMinutes)); // Clamp to 1-8 minutes
        this.weaknessAmplifier = Math.min(2, Math.max(0, weaknessAmplifier)); // Clamp to 0-2 (I to III)
        this.slownessAmplifier = Math.min(2, Math.max(0, slownessAmplifier));   // Clamp to 0-2 (I to III)
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int infoWidth = 280;
        int infoHeight = 18;

        // Target home info button (disabled, just for display) - moved up
        Button targetButton = Button.builder(
                Component.literal(ChatFormatting.GOLD + "> " + ChatFormatting.YELLOW + "Target: " + ChatFormatting.WHITE + homeName),
                button -> {}
        ).bounds(centerX - infoWidth / 2, centerY - 90, infoWidth, infoHeight).build();
        targetButton.active = false;
        this.addRenderableWidget(targetButton);

        // Cost info button (disabled, just for display) - moved up
        Button costButton = Button.builder(
                Component.literal(ChatFormatting.GOLD + "> " + ChatFormatting.RED + "Cost: " + ChatFormatting.WHITE + itemCount + " x " + itemName),
                button -> {}
        ).bounds(centerX - infoWidth / 2, centerY - 68, infoWidth, infoHeight).build();
        costButton.active = false;
        this.addRenderableWidget(costButton);

        // Debuff info button (disabled, just for display) - moved up
        String weaknessLevel = getRomanNumerals(weaknessAmplifier + 1);
        String slownessLevel = getRomanNumerals(slownessAmplifier + 1);
        Button debuffButton = Button.builder(
                Component.literal(ChatFormatting.GOLD + "> " + ChatFormatting.DARK_RED + "Weakness " + weaknessLevel +
                               " + " + ChatFormatting.BLUE + "Slowness " + slownessLevel +
                               ChatFormatting.GRAY + " for " + ChatFormatting.GREEN + debuffDurationMinutes + " minutes"),
                button -> {}
        ).bounds(centerX - infoWidth / 2, centerY - 46, infoWidth, infoHeight).build();
        debuffButton.active = false;
        this.addRenderableWidget(debuffButton);

        // Diamond cost info button (disabled, just for display) - moved up
        String diamondCostText;
        if (remainingCooldownTicks > 0) {
            long remainingMinutes = remainingCooldownTicks / 20 / 60;
            diamondCostText = ChatFormatting.GREEN + "Clears cooldown (" + remainingMinutes + "m) - " + ChatFormatting.YELLOW + "No extra diamonds";
        } else {
            diamondCostText = ChatFormatting.RED + "Low cooldown penalty - " + ChatFormatting.YELLOW + "Requires " + (itemCount - 1) + " extra diamonds";
        }
        Button diamondCostButton = Button.builder(
                Component.literal(ChatFormatting.GOLD + "> " + diamondCostText),
                button -> {}
        ).bounds(centerX - infoWidth / 2, centerY - 24, infoWidth, infoHeight).build();
        diamondCostButton.active = false;
        this.addRenderableWidget(diamondCostButton);

        // Warning info button (disabled, just for display) - moved up
        Button warningButton = Button.builder(
                Component.literal(ChatFormatting.LIGHT_PURPLE + "! " + ChatFormatting.RED + ChatFormatting.BOLD + "This action cannot be undone!" + ChatFormatting.RED + " !"),
                button -> {}
        ).bounds(centerX - infoWidth / 2, centerY + 5, infoWidth, infoHeight).build();
        warningButton.active = false;
        this.addRenderableWidget(warningButton);

        int bottomY = this.height - 40;

        // Confirm button (red with warning symbols) - moved down
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.DARK_RED + "" + ChatFormatting.BOLD + "[!] " + ChatFormatting.RED + "START EMERGENCY TELEPORT" + ChatFormatting.DARK_RED + " [!]"),
                button -> {
                    sendConfirmResponse(true);
                    this.onClose();
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, bottomY - 25, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Cancel button (gray with cancel symbols) - moved down
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.DARK_GRAY + "" + ChatFormatting.BOLD + "[X] " + ChatFormatting.GRAY + "CANCEL" + ChatFormatting.DARK_GRAY + " [X]"),
                button -> {
                    sendConfirmResponse(false);
                    this.onClose();
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, bottomY - 55, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        // Don't call renderBackground to avoid "blur once per frame" error
        // Instead, manually draw a simple background
        graphics.fillGradient(0, 0, this.width, this.height, 0x80505050, 0x80303030);
        int x = this.width / 2 - 137;
        int y = this.height / 2 - 95; // Moved up to align with repositioned info buttons
        graphics.fill(x, y, x + 274, y + 150, 0xC0000000);

        int centerX = this.width / 2;
        int centerY = this.height / 2;

        // Title
        graphics.centeredText(this.font,
            Component.literal("[!] EMERGENCY TELEPORT [!]"),
            centerX, centerY - 80, 0xFFFF0000);

        // Render widgets (all the info buttons and action buttons) last
        super.extractRenderState(graphics);
    }

    private void drawWarningBackground(GuiGraphicsExtractor graphics, int centerX, int centerY) {
        // Draw a subtle warning background - moved up to avoid covering buttons
        int startX = centerX - WARNING_WIDTH / 2;
        int startY = centerY - WARNING_HEIGHT / 2 - 20; // Move up by 20 pixels

        // Dark background with slight transparency
        graphics.fill(startX, startY, startX + WARNING_WIDTH, startY + WARNING_HEIGHT, 0xA0000000);
    }

    private String getRomanNumerals(int number) {
        return switch (number) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> String.valueOf(number);
        };
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parentScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void sendConfirmResponse(boolean confirm) {
        if (this.minecraft != null) {
            ClientPacketListener connection = this.minecraft.getConnection();
            if (connection != null) {
                ClientPlayNetworking.send(new EmergencyTeleportConfirmResponsePacket(confirm));
            }
        }
    }
}
