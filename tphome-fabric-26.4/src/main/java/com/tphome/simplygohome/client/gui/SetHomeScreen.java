package com.tphome.simplygohome.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Screen for entering a name when creating a new home.
 */
public class SetHomeScreen extends Screen {

    private final Screen parentScreen;
    private EditBox nameInput;
    private String errorMessage = "";
    private Button createButton;

    public SetHomeScreen(Screen parentScreen) {
        super(Component.literal("✓ Create New Home"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;
        int centerY = this.height / 2;

        // Name input field - larger and more prominent
        this.nameInput = new EditBox(
            this.font,
            centerX - 150,
            centerY - 10,
            300,
            25,
            Component.literal("Home name")
        );
        this.nameInput.setMaxLength(32);
        this.nameInput.setHint(Component.literal("Enter home name..."));
        this.addRenderableWidget(this.nameInput);
        this.setInitialFocus(this.nameInput);

        // Create button - larger and centered
        boolean canSetHome = com.tphome.simplygohome.client.ClientHomeDataManager.isAllowSetHomeInEnd()
                || (this.minecraft != null && this.minecraft.player != null
                && !com.tphome.simplygohome.util.DimensionRules.isTheEnd(this.minecraft.player.level()));
        createButton = this.addRenderableWidget(Button.builder(
                Component.literal(canSetHome
                        ? ChatFormatting.GREEN + "✓ Create Home"
                        : ChatFormatting.DARK_GRAY + "✓ Create Home (End blocked)"),
                button -> createHome()
            ).bounds(centerX - 100, centerY + 35, 200, 25)
            .build());
        createButton.active = canSetHome;

        // Cancel button - below create button
        this.addRenderableWidget(Button.builder(
                Component.literal("Cancel"),
                button -> this.onClose()
            ).bounds(centerX - 60, centerY + 70, 120, 20)
            .build());
    }

    private void createHome() {
        String homeName = this.nameInput.getValue().trim();

        // Validate input
        if (homeName.isEmpty()) {
            errorMessage = ChatFormatting.RED + "Please enter a home name";
            return;
        }

        if (homeName.contains(" ")) {
            errorMessage = ChatFormatting.RED + "Home name cannot contain spaces";
            return;
        }

        if (homeName.length() < 2) {
            errorMessage = ChatFormatting.RED + "Home name must be at least 2 characters";
            return;
        }

        // Check for invalid characters
        if (!homeName.matches("[a-zA-Z0-9_-]+")) {
            errorMessage = ChatFormatting.RED + "Only letters, numbers, _ and - allowed";
            return;
        }

        // Send command to server
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand("sethome " + homeName);
            this.onClose();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        super.extractRenderState(graphics);

        int centerY = this.height / 2;

        // Title - large and centered
        graphics.centeredText(this.font, this.title, this.width / 2, centerY - 60, 0xFFFFFFFF);

        // Instructions
        graphics.centeredText(this.font,
            Component.literal(ChatFormatting.GRAY + "Choose a unique name for your new home"),
            this.width / 2, centerY - 45, 0xFFAAAAAA);

        // Input label
        graphics.text(this.font,
            Component.literal(ChatFormatting.WHITE + "Home Name:"),
            this.width / 2 - 150, centerY - 25, 0xFFFFFFFF);

        // Validation rules
        graphics.centeredText(this.font,
            Component.literal(ChatFormatting.DARK_GRAY + "2-32 characters | Letters, numbers, _ and -"),
            this.width / 2, centerY + 17, 0xFF888888);

        // Error message - prominent and centered
        if (!errorMessage.isEmpty()) {
            graphics.centeredText(this.font,
                Component.literal(errorMessage),
                this.width / 2, centerY - 40, 0xFFFF5555);

            // Clear error after a short time
            errorMessage = "";
        }

        // Current input info
        String currentName = this.nameInput.getValue();
        if (!currentName.isEmpty()) {
            int charCount = currentName.length();
            String countText = ChatFormatting.GRAY + "" + charCount + "/32 characters";
            graphics.text(this.font,
                Component.literal(countText),
                this.width / 2 + 155, centerY - 5, 0xFF888888);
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
}
