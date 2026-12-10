package com.tphome.simplygohome.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Screen for emergency teleport.
 */
public class EmergencyTeleportScreen extends Screen {

    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;

    private final Screen parentScreen;
    private EditBox homeNameInput;

    public EmergencyTeleportScreen(Screen parentScreen) {
        super(Component.literal("◆ Emergency Teleport"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;
        int centerY = this.height / 2;

        // Home name input
        this.homeNameInput = new EditBox(
            this.font,
            centerX - BUTTON_WIDTH / 2,
            centerY - 30,
            BUTTON_WIDTH,
            BUTTON_HEIGHT,
            Component.literal("Home Name")
        );
        this.homeNameInput.setHint(Component.literal("Enter home name..."));
        this.homeNameInput.setMaxLength(32);
        this.addRenderableWidget(this.homeNameInput);

        // Emergency button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.RED + "◆ Request Emergency Teleport"),
                button -> {
                    String homeName = this.homeNameInput.getValue().trim();
                    if (!homeName.isEmpty()) {
                        executeCommand("/emergencyhome " + homeName);
                        this.onClose();
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, centerY + 10, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Back button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back"),
                button -> this.onClose()
        ).bounds(centerX - BUTTON_WIDTH / 2, centerY + 40, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        super.extractRenderState(graphics);

        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFF5555);

        int y = 50;
        graphics.centeredText(this.font,
            Component.literal(ChatFormatting.GOLD + "⚠ WARNING: High resource cost!"),
            this.width / 2, y, 0xFFFFAA00);
        y += 15;
        graphics.centeredText(this.font,
            Component.literal(ChatFormatting.RED + "⚠ You will receive debuffs!"),
            this.width / 2, y, 0xFFFFAA00);
        y += 20;
        graphics.centeredText(this.font,
            Component.literal("Enter home name to see costs"),
            this.width / 2, y, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parentScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void executeCommand(String command) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand(command.substring(1));
        }
    }
}
