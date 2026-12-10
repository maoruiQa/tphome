package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.network.DeathLocationRequestPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * GUI for death location teleportation with cooldown and acceleration.
 * Integrates acceleration recipe selection directly into the interface.
 */
public class DeathLocationScreen extends Screen {

    private static final int BUTTON_HEIGHT = 22;
    private static final int TICK_RATE = 20; // Update every second (20 ticks)

    private final Screen parentScreen;
    private int tickCounter = 0;

    // Death location data (populated from server via ClientHomeDataManager)
    private boolean hasDeathLocation = false;
    private String deathDimension = "";
    private String deathCoords = "";
    private long cooldownTicks = 0;

    public DeathLocationScreen(Screen parentScreen) {
        super(Component.literal("☠ Death Location"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();

        // Request death location data from server
        requestDeathLocationData();

        // Add listener for death location data updates
        ClientHomeDataManager.addDeathLocationUpdateListener(this::onDeathLocationUpdated);

        refreshButtons();
    }

    private void onDeathLocationUpdated() {
        // Update local data from ClientHomeDataManager
        hasDeathLocation = ClientHomeDataManager.hasDeathLocation();
        deathDimension = formatDimensionName(ClientHomeDataManager.getDeathDimensionKey());
        deathCoords = ClientHomeDataManager.getDeathCoords();
        cooldownTicks = ClientHomeDataManager.getDeathCooldownTicks();
        refreshButtons();
    }

    private String formatDimensionName(String dimensionKey) {
        if (dimensionKey == null || dimensionKey.isEmpty()) {
            return "Unknown";
        }
        // Convert "minecraft:overworld" to "Overworld"
        String name = dimensionKey;
        if (name.contains(":")) {
            name = name.substring(name.indexOf(":") + 1);
        }
        // Capitalize first letter and replace underscores
        name = name.replace("_", " ");
        if (!name.isEmpty()) {
            name = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        }
        return name;
    }

    private void requestDeathLocationData() {
        // Send network packet to request death location data
        if (this.minecraft != null && this.minecraft.player != null) {
            ClientPlayNetworking.send(new DeathLocationRequestPacket());
        }
    }

    private void refreshButtons() {
        this.clearWidgets();

        int centerX = this.width / 2;
        int startY = 50;

        // Title area
        this.addRenderableWidget(Button.builder(
                Component.literal("☠ Death Location"),
                button -> {}
            ).bounds(centerX - 70, startY, 140, 20)
            .build());

        if (!hasDeathLocation) {
            // No death location message
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GRAY + "No death location recorded"),
                    button -> {}
                ).bounds(centerX - 100, startY + 50, 200, 20)
                .build());

            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GRAY + "You haven't died yet!"),
                    button -> {}
                ).bounds(centerX - 100, startY + 80, 200, 20)
                .build());
        } else {
            // Death location info row
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GRAY + "World: " + ChatFormatting.YELLOW + deathDimension +
                        ChatFormatting.GRAY + " | Location: " + ChatFormatting.YELLOW + deathCoords),
                    button -> {}
                ).bounds(centerX - 180, startY + 30, 360, 18)
                .build());

            // Main action row
            int actionY = startY + 55;

            boolean deathEnabled = ClientHomeDataManager.isDeathTeleportEnabled();
            boolean endBlocked = !ClientHomeDataManager.isAllowDeathTeleportInEnd()
                    && com.tphome.simplygohome.util.DimensionRules.isTheEndDimensionKey(
                    ClientHomeDataManager.getDeathDimensionKey());
            boolean crossDimBlocked = !ClientHomeDataManager.isAllowCrossDimensionHomeTeleport()
                    && this.minecraft != null && this.minecraft.player != null
                    && !com.tphome.simplygohome.util.DimensionRules.isSameDimension(
                    this.minecraft.player.level(), ClientHomeDataManager.getDeathDimensionKey());
            boolean accelerationEnabled = ClientHomeDataManager.isAccelerationEnabled();

            String statusText;
            if (!deathEnabled) {
                statusText = ChatFormatting.DARK_GRAY + "[Disabled]";
            } else if (endBlocked) {
                statusText = ChatFormatting.DARK_GRAY + "[End blocked]";
            } else if (crossDimBlocked) {
                statusText = ChatFormatting.DARK_GRAY + "[Other dim]";
            } else if (cooldownTicks > 0) {
                statusText = ChatFormatting.RED + "[Cooldown: " + formatTime(cooldownTicks) + "]";
            } else {
                statusText = ChatFormatting.GREEN + "[Ready]";
            }

            // Teleport button
            Button deathTpButton = Button.builder(
                    Component.literal("☠ Teleport to Death Point " + statusText),
                    button -> teleportToDeath()
                ).bounds(centerX - 180, actionY, 240, BUTTON_HEIGHT)
                .build();
            deathTpButton.active = deathEnabled && !endBlocked && !crossDimBlocked && cooldownTicks <= 0;
            this.addRenderableWidget(deathTpButton);

            // Clear location button
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.RED + "✖ Clear"),
                    button -> clearDeathLocation()
                ).bounds(centerX + 65, actionY, 75, BUTTON_HEIGHT)
                .build());

            // Acceleration button (if on cooldown) - opens sub-menu
            if (cooldownTicks > 0) {
                int accelY = actionY + 30;

                Button accelButton = Button.builder(
                        Component.literal((accelerationEnabled && deathEnabled
                                ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY) + "⏱ Acceleration Options " +
                            ChatFormatting.GRAY + "(Reduce cooldown with items)"),
                        button -> this.minecraft.gui.setScreen(new DeathAccelerationScreen(this, cooldownTicks))
                    ).bounds(centerX - 180, accelY, 360, BUTTON_HEIGHT)
                    .build();
                accelButton.active = accelerationEnabled && deathEnabled;
                this.addRenderableWidget(accelButton);
            }
        }

        // Back button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "⌂ Back to Main Menu"),
                button -> this.onClose()
            ).bounds(centerX - 80, this.height - 35, 160, 20)
            .build());
    }

    private void teleportToDeath() {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand("godeath");
            this.minecraft.gui.setScreen(null);
        }
    }

    private void clearDeathLocation() {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand("cleardeath");
            this.minecraft.gui.setScreen(parentScreen);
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
        String subtitle = hasDeathLocation ?
            "Return to where you died" :
            "No death location available";
        graphics.centeredText(this.font, Component.literal(subtitle), this.width / 2, 35, 0xFFAAAAAA);

        // Instructions at bottom
        graphics.text(this.font, Component.literal(ChatFormatting.GRAY + "⏱ Use Acceleration Options to reduce cooldown with items"),
            10, this.height - 15, 0xFF888888);
    }

    @Override
    public void tick() {
        super.tick();

        // Update GUI every second to refresh cooldown times
        tickCounter++;
        if (tickCounter >= TICK_RATE) {
            tickCounter = 0;
            // Request fresh data from server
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
