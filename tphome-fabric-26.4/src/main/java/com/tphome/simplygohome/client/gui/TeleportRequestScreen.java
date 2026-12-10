package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.network.PlayerTeleportCooldownRequestPacket;

/**
 * GUI screen for managing teleport requests.
 * Shows pending requests and allows accepting/denying them.
 */
public class TeleportRequestScreen extends Screen {

    private static final int BUTTON_WIDTH = 250;
    private static final int BUTTON_HEIGHT = 20;

    private final Screen parentScreen;
    private String pendingRequester = null; // Will be updated when we have network sync

    public TeleportRequestScreen(Screen parentScreen) {
        super(Component.literal("☰ Teleport Requests"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;
        int startY = this.height / 3;

        // Check for pending requests button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.YELLOW + "Check for Pending Requests"),
                button -> {
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.connection.sendCommand("tpaccept");
                        // In a real implementation, this would check first and show options
                        this.minecraft.player.sendSystemMessage(
                            Component.literal(ChatFormatting.GRAY + "Checking for pending teleport requests..."));
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Accept request button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GREEN + "✓ Accept Request"),
                button -> {
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.connection.sendCommand("tpaccept");
                        this.onClose();
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 30, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Deny request button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.RED + "✖ Deny Request"),
                button -> {
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.connection.sendCommand("tpdeny");
                        this.onClose();
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 60, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Cooldown status button
        this.addRenderableWidget(Button.builder(
                Component.literal("Check Cooldown Status"),
                button -> {
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.connection.sendCommand("tpacooldown");
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 90, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Back button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back"),
                button -> this.onClose()
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 130, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        if (this.minecraft != null && this.minecraft.player != null) {
            ClientPlayNetworking.send(new PlayerTeleportCooldownRequestPacket());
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
            Component.literal("Manage Teleport Requests"),
            this.width / 2, 35, 0xFFAAAAAA);

        // Show cooldown status
        long cooldownTicks = ClientHomeDataManager.getPlayerTeleportCooldown();
        if (cooldownTicks > 0) {
            String cooldownText = formatTime(cooldownTicks);
            graphics.centeredText(this.font,
                Component.literal(ChatFormatting.RED + "You are on cooldown: " + ChatFormatting.YELLOW + cooldownText),
                this.width / 2, 50, 0xFFFF5555);
        } else {
            graphics.centeredText(this.font,
                Component.literal(ChatFormatting.GREEN + "You are ready to teleport!"),
                this.width / 2, 50, 0xFF55FF55);
        }

        // Instructions
        if (pendingRequester != null) {
            graphics.centeredText(this.font,
                Component.literal(ChatFormatting.YELLOW + "Pending request from: " + ChatFormatting.GREEN + pendingRequester),
                this.width / 2, 65, 0xFF5555FF);
        } else {
            graphics.centeredText(this.font,
                Component.literal(ChatFormatting.GRAY + "No pending requests detected"),
                this.width / 2, 65, 0xFF888888);
            graphics.centeredText(this.font,
                Component.literal(ChatFormatting.GRAY + "Use commands above or check chat"),
                this.width / 2, 77, 0xFF888888);
        }
    }

    /**
     * Sets the pending requester name.
     * This would be called when network packets update the client.
     */
    public void setPendingRequester(String requesterName) {
        this.pendingRequester = requesterName;
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parentScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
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
