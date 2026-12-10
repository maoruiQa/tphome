package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.network.PlayerTeleportCooldownRequestPacket;

import java.util.ArrayList;
import java.util.List;

/**
 * GUI screen for player-to-player teleport requests.
 * Shows online players and allows sending teleport requests.
 */
public class PlayerTeleportMenuScreen extends Screen {

    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_SPACING = 4;
    private static final int VISIBLE_BUTTONS = 6;

    private final Screen parentScreen;
    private List<PlayerInfo> onlinePlayers = new ArrayList<>();
    private int scrollOffset = 0;
    private int maxScroll = 0;

    public PlayerTeleportMenuScreen(Screen parentScreen) {
        super(Component.literal("✦ Player Teleport"));
        this.parentScreen = parentScreen;

        // Add cooldown update listener
        ClientHomeDataManager.addCooldownUpdateListener(this::onCooldownUpdate);
    }

    @Override
    protected void init() {
        super.init();

        // Get online players from connection
        if (this.minecraft != null && this.minecraft.getConnection() != null) {
            this.onlinePlayers = new ArrayList<>(this.minecraft.getConnection().getOnlinePlayers());
            // Remove self from list
            if (this.minecraft.player != null) {
                String selfName = this.minecraft.player.getName().getString();
                this.onlinePlayers.removeIf(p -> p.getProfile().name().equals(selfName));

                // Request up-to-date cooldown information from the server
                ClientPlayNetworking.send(new PlayerTeleportCooldownRequestPacket());
            }
        }

        rebuildGui();
    }

    private void rebuildGui() {
        this.clearWidgets();

        int centerX = this.width / 2;
        int startY = 60;

        // Calculate scroll
        maxScroll = Math.max(0, onlinePlayers.size() - VISIBLE_BUTTONS);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        // Show cooldown status and acceleration button at top
        long cooldownTicks = ClientHomeDataManager.getPlayerTeleportCooldown();
        String cooldownStatus = cooldownTicks > 0 ?
            ChatFormatting.RED + "[Cooldown: " + formatTime(cooldownTicks) + "]" :
            ChatFormatting.GREEN + "[Ready]";

        this.addRenderableWidget(Button.builder(
                Component.literal("Player Teleport " + cooldownStatus),
                button -> {}
            ).bounds(centerX - 120, startY - 25, 180, 20)
            .build());

        // Acceleration button next to status
        boolean accelerationEnabled = ClientHomeDataManager.isAccelerationEnabled();
        Button accelButton = Button.builder(
                Component.literal(accelerationEnabled
                        ? ChatFormatting.AQUA + "⏱ Accelerate"
                        : ChatFormatting.DARK_GRAY + "⏱ Accelerate"),
                button -> this.minecraft.gui.setScreen(new PlayerTeleportAccelerationScreen(this, cooldownTicks))
            ).bounds(centerX + 65, startY - 25, 95, 20)
            .build();
        accelButton.active = accelerationEnabled && cooldownTicks > 0;
        this.addRenderableWidget(accelButton);

        if (onlinePlayers.isEmpty()) {
            // No players message
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GRAY + "No other players online"),
                    button -> {}
                ).bounds(centerX - 100, startY + 50, 200, 20)
                .build());
        } else {
            // Add player entries
            int visibleCount = Math.min(VISIBLE_BUTTONS, onlinePlayers.size());
            for (int i = 0; i < visibleCount; i++) {
                int index = i + scrollOffset;
                if (index >= onlinePlayers.size()) break;

                PlayerInfo playerInfo = onlinePlayers.get(index);
                int y = startY + i * (BUTTON_HEIGHT + BUTTON_SPACING);
                addPlayerEntry(playerInfo, centerX, y, cooldownTicks);
            }
        }

        // Back button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back"),
                button -> this.onClose()
            ).bounds(centerX - 50, this.height - 40, 100, 20)
            .build());
    }

    private void addPlayerEntry(PlayerInfo playerInfo, int centerX, int y, long cooldownTicks) {
        String playerName = playerInfo.getProfile().name();
        boolean hasCooldown = cooldownTicks > 0;

        // Player teleport button
        String buttonText = hasCooldown ?
            ChatFormatting.GRAY + "✦ " + playerName + " " + ChatFormatting.RED + "(On Cooldown)" :
            ChatFormatting.GREEN + "✦ " + playerName + " " + ChatFormatting.GRAY + "- Click to request";

        this.addRenderableWidget(Button.builder(
                Component.literal(buttonText),
                button -> {
                    if (!hasCooldown) {
                        teleportToPlayer(playerName);
                    }
                }
            ).bounds(centerX - 120, y, 240, BUTTON_HEIGHT)
            .build());
    }

    private void teleportToPlayer(String playerName) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand("tpa " + playerName);
            this.minecraft.gui.setScreen(null);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        // No background rendering
        super.extractRenderState(graphics);

        // Title
        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);

        // Player count
        String subtitle = onlinePlayers.isEmpty() ? "No players online" :
            onlinePlayers.size() + " player" + (onlinePlayers.size() != 1 ? "s" : "") + " online";
        graphics.centeredText(this.font, Component.literal(subtitle), this.width / 2, 35, 0xFFAAAAAA);

        // Instructions
        graphics.text(this.font, Component.literal(ChatFormatting.GRAY + "⏱ Accelerate = Reduce player teleport cooldown"), 10, this.height - 15, 0xFF888888);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (onlinePlayers.size() > VISIBLE_BUTTONS) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) scrollY));
            rebuildGui();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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

    /**
     * Called when cooldown data is updated.
     */
    private void onCooldownUpdate() {
        rebuildGui();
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
