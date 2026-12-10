package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.network.PlayerTeleportCooldownRequestPacket;

/**
 * Screen for player teleport requests.
 * Updates cooldown display in real-time.
 */
public class PlayerTeleportScreen extends Screen {

    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;
    private static final int TICK_RATE = 20; // Update every second (20 ticks)

    private final Screen parentScreen;
    private EditBox playerNameInput;
    private int tickCounter = 0;

    public PlayerTeleportScreen(Screen parentScreen) {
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
                        executeCommand("/tpa " + playerName);
                        this.onClose();
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 30, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Manage requests button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.YELLOW + "☰ Manage Requests"),
                button -> {
                    this.minecraft.gui.setScreen(new TeleportRequestScreen(this));
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 60, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Check cooldown button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "⌛ Check Cooldown Status"),
                button -> {
                    executeCommand("/tpacooldown");
                    this.onClose();
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 120, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // List accelerations button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.LIGHT_PURPLE + "⏱ View Acceleration Recipes"),
                button -> {
                    executeCommand("/listptpaccelerations");
                    this.onClose();
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY + 150, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Back button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back"),
                button -> this.onClose()
        ).bounds(centerX - BUTTON_WIDTH / 2, this.height - 30, BUTTON_WIDTH, BUTTON_HEIGHT).build());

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

        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
        graphics.centeredText(this.font,
            Component.literal("Teleport to other players"),
            this.width / 2, 40, 0xFFAAAAAA);

        // Show actual cooldown status
        long cooldownTicks = ClientHomeDataManager.getPlayerTeleportCooldown();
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

    private void executeCommand(String command) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand(command.substring(1));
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
