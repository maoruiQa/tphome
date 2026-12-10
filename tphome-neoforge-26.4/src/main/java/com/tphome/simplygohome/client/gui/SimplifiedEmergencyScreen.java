package com.tphome.simplygohome.client.gui;

import com.tphome.simplygohome.Config;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Simplified emergency teleport screen.
 * Shows list of homes with emergency teleport cost for each.
 * 3-click process: Open GUI -> Click Emergency -> Click home -> Done
 */
public class SimplifiedEmergencyScreen extends Screen {

    private static final int BUTTON_WIDTH = 250;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_SPACING = 25;

    private final Screen parentScreen;

    public SimplifiedEmergencyScreen(Screen parentScreen) {
        super(Component.literal("Emergency Teleport"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;
        int startY = 80;

        // Info message
        // Note: In real implementation, we'd get actual home list from server
        // For now, we show a text input option

        // Quick teleport button with example text
        this.addRenderableWidget(Button.builder(
                Component.literal("View Homes (use /homelist)"),
                button -> {
                    executeCommand("/homelist");
                    this.onClose();
                }
        ).bounds(centerX - BUTTON_WIDTH / 2, startY, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        // Instructions
        int y = startY + BUTTON_SPACING + 20;

        // Back button
        this.addRenderableWidget(Button.builder(
                Component.literal("Back"),
                button -> this.onClose()
        ).bounds(centerX - BUTTON_WIDTH / 2, this.height - 30, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        super.extractRenderState(graphics);

        // Title
        graphics.centeredText(this.font,
            Component.literal("[!] EMERGENCY TELEPORT [!]"),
            this.width / 2, 20, 0xFFFF5555);

        // Warning
        graphics.centeredText(this.font,
            Component.literal("Instant teleport - High cost!"),
            this.width / 2, 40, 0xFFFFAA00);

        // Instructions
        int y = 140;
        graphics.centeredText(this.font,
            Component.literal("Use command to emergency teleport:"),
            this.width / 2, y, 0xFFAAAAAA);
        y += 15;
        graphics.centeredText(this.font,
            Component.literal("/emergencyhome <home_name>"),
            this.width / 2, y, 0xFFFFFF55);
        y += 20;
        graphics.centeredText(this.font,
            Component.literal("Then confirm with /confirmemergency"),
            this.width / 2, y, 0xFFAAAAAA);
        y += 20;

        // Cost info
        String itemName = Config.emergencyItemType.get().replace("minecraft:", "");
        int baseItems = Config.emergencyBaseItems.get();
        graphics.centeredText(this.font,
            Component.literal("Base cost: " + baseItems + " " + itemName),
            this.width / 2, y, 0xFFFF55FF);
        y += 15;
        graphics.centeredText(this.font,
            Component.literal("+ extra based on cooldown remaining"),
            this.width / 2, y, 0xFFFF55FF);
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
