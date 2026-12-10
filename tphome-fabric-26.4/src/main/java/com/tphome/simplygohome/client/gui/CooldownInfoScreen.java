package com.tphome.simplygohome.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Screen for checking cooldown information.
 */
public class CooldownInfoScreen extends Screen {

    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;

    private final Screen parentScreen;
    private EditBox homeNameInput;

    public CooldownInfoScreen(Screen parentScreen) {
        super(Component.literal("⌛ Check Cooldown"));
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

        // Check home cooldown button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.AQUA + "⌛ Check Home Cooldown"),
                button -> {
                    String homeName = this.homeNameInput.getValue().trim();
                    if (!homeName.isEmpty()) {
                        executeCommand("/cooldowninfo " + homeName);
                        this.onClose();
                    }
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, centerY + 10, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Check player teleport cooldown button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.YELLOW + "⌛ Check Player Teleport Cooldown"),
                button -> {
                    executeCommand("/tpacooldown");
                    this.onClose();
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, centerY + 40, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Back button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back"),
                button -> this.onClose()
        ).bounds(centerX - BUTTON_WIDTH / 2, centerY + 70, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        super.extractRenderState(graphics);
        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
        graphics.centeredText(this.font,
            Component.literal("Enter the home name to check its cooldown"),
            this.width / 2, 40, 0xFFAAAAAA);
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
