package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.tphome.simplygohome.network.PlayerTeleportCooldownRequestPacket;

/**
 * Simple player teleport screen without network packets.
 * Uses commands for cooldown management.
 * Updates cooldown display in real-time.
 */
public class PlayerTeleportScreenSimple extends Screen {

    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;
    private static final int TICK_RATE = 20; // Update every second (20 ticks)

    private final Screen parentScreen;
    private EditBox playerNameInput;
    private int tickCounter = 0;

    public PlayerTeleportScreenSimple(Screen parentScreen) {
        super(Component.literal("✦ Player Teleport"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;
        int startY = this.height / 3;

        // Player name input
        this.playerNameInput = new EditBox(
            this.font,
            centerX - BUTTON_WIDTH / 2,
            startY,
            BUTTON_WIDTH,
            BUTTON_HEIGHT,
            Component.literal("Player Name")
        );
        this.playerNameInput.setHint(Component.literal("Enter player name..."));
        this.playerNameInput.setMaxLength(16);
        this.addRenderableWidget(this.playerNameInput);

        // Send request button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.AQUA + "✦ Send Teleport Request"),
                button -> {
                    String playerName = this.playerNameInput.getValue().trim();
                    if (!playerName.isEmpty()) {
                        this.minecraft.player.connection.sendCommand("tpa " + playerName);
                        // Don't close GUI - let user send more requests
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 30, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Accept button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GREEN + "✓ Accept Request"),
                button -> {
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.connection.sendCommand("tpaccept");
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 60, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Deny button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.RED + "✖ Deny Request"),
                button -> {
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.connection.sendCommand("tpdeny");
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 90, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // View cooldown button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "⌛ View Cooldown"),
                button -> {
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.connection.sendCommand("tpacooldown");
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 120, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Back button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back"),
                button -> this.onClose()
        ).bounds(centerX - BUTTON_WIDTH / 2, this.height - 30, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        super.extractRenderState(graphics);

        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
        graphics.centeredText(this.font,
            Component.literal("Teleport to other players"),
            this.width / 2, 40, 0xFFAAAAAA);

        // Show actual cooldown status using client data
        long cooldownTicks = com.tphome.simplygohome.client.ClientHomeDataManager.getPlayerTeleportCooldown();
        if (cooldownTicks > 0) {
            String cooldownText = formatTime(cooldownTicks);
            graphics.centeredText(this.font,
                Component.literal(ChatFormatting.RED + "Cooldown: " + ChatFormatting.YELLOW + cooldownText),
                this.width / 2, 52, 0xFFFF5555);
        } else {
            graphics.centeredText(this.font,
                Component.literal(ChatFormatting.GREEN + "Ready to teleport! " + ChatFormatting.GRAY + "(No cooldown)"),
                this.width / 2, 52, 0xFF55FF55);
        }
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parentScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();

        // Update GUI every second to refresh cooldown times
        tickCounter++;
        if (tickCounter >= TICK_RATE) {
            tickCounter = 0;
            // Request updated cooldown data from server using network packet
            if (this.minecraft != null && this.minecraft.player != null) {
                ClientPlayNetworking.send(new PlayerTeleportCooldownRequestPacket());
            }
        }
    }

    /**
     * Formats cooldown ticks into readable time string.
     */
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
