package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.network.HomeListRequestPacket;
import com.tphome.simplygohome.network.HomeListResponsePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Screen for selecting a home to delete.
 */
public class DeleteHomeScreen extends Screen {

    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_SPACING = 4;
    private static final int VISIBLE_BUTTONS = 4; // Reduced to make room for delete button
    private static final int SCROLLBAR_WIDTH = 8;

    private final Screen parentScreen;
    private List<String> homeNames = new ArrayList<>();
    private String selectedHome = null;

    private int scrollOffset = 0;
    private int maxScroll = 0;

    private Button confirmButton;

    public DeleteHomeScreen(Screen parentScreen) {
        super(Component.literal("✖ Delete Home"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();

        // Register as listener and request home data
        ClientHomeDataManager.addUpdateListener(this::onHomeDataUpdated);
        if (this.minecraft != null && this.minecraft.player != null) {
            ClientPlayNetworking.send(new HomeListRequestPacket());
        }

        rebuildGui();
    }

    private void rebuildGui() {
        this.clearWidgets();

        int centerX = this.width / 2;
        int startY = 65;

        // Calculate scroll
        maxScroll = Math.max(0, homeNames.size() - VISIBLE_BUTTONS);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        if (homeNames.isEmpty()) {
            // No homes message
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GRAY + "No homes to delete"),
                    button -> {}
                ).bounds(centerX - 100, startY + 50, 200, 20)
                .build());

            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GREEN + "+ Create a Home First"),
                    button -> {
                        this.minecraft.gui.setScreen(new SetHomeScreen(this.parentScreen));
                    }
                ).bounds(centerX - 100, startY + 80, 200, 25)
                .build());
        } else {
            // Add home selection buttons
            int visibleCount = Math.min(VISIBLE_BUTTONS, homeNames.size());
            for (int i = 0; i < visibleCount; i++) {
                int index = i + scrollOffset;
                if (index >= homeNames.size()) break;

                String homeName = homeNames.get(index);
                int y = startY + i * (BUTTON_HEIGHT + BUTTON_SPACING);

                boolean isSelected = homeName.equals(selectedHome);
                String displayText = isSelected
                    ? ChatFormatting.RED + "✖ " + homeName
                    : "⌂ " + homeName;

                this.addRenderableWidget(Button.builder(
                        Component.literal(displayText),
                        button -> {
                            if (selectedHome != null && selectedHome.equals(homeName)) {
                                selectedHome = null; // Deselect
                            } else {
                                selectedHome = homeName; // Select
                            }
                            rebuildGui();
                        }
                    ).bounds(centerX - 120, y, 240, BUTTON_HEIGHT)
                    .build());
            }

            // Scroll indicator if needed - moved up to avoid blocking delete button
            if (maxScroll > 0) {
                int startIndex = scrollOffset;
                int endIndex = Math.min(homeNames.size(), startIndex + VISIBLE_BUTTONS);
                this.addRenderableWidget(Button.builder(
                        Component.literal(ChatFormatting.GRAY + "" + (startIndex + 1) + "-" + endIndex + " of " + homeNames.size()),
                        button -> {}
                    ).bounds(centerX - 60, startY + VISIBLE_BUTTONS * (BUTTON_HEIGHT + BUTTON_SPACING) - 1, 120, 15)
                    .build());
            }
        }

        // Confirm delete button - moved higher to be visible
        int confirmY = startY + VISIBLE_BUTTONS * (BUTTON_HEIGHT + BUTTON_SPACING) + 15;
        confirmButton = this.addRenderableWidget(Button.builder(
                Component.literal(selectedHome != null
                    ? ChatFormatting.RED + "✖ Delete \"" + selectedHome + "\""
                    : ChatFormatting.GRAY + "Select a home to delete"),
                button -> {
                    if (selectedHome != null) {
                        deleteHome(selectedHome);
                    }
                }
            ).bounds(centerX - 150, confirmY, 290, 30)
            .build());

        // Back/Return button - right next to delete button
        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GOLD + "← Back"),
                button -> this.onClose()
            ).bounds(centerX - 145, confirmY + 35, 70, 20)
            .build());
    }

    private void deleteHome(String homeName) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand("deletehome " + homeName);
            this.onClose();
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

        // Instructions
        graphics.centeredText(this.font,
            Component.literal(ChatFormatting.GRAY + "Click on a home to select it for deletion"),
            this.width / 2, 40, 0xFFAAAAAA);

        // Draw scrollbar if needed
        if (homeNames.size() > VISIBLE_BUTTONS) {
            drawScrollbar(graphics, mouseX, mouseY);
        }
    }

    private void drawScrollbar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int centerX = this.width / 2;
        int startY = 65;
        int scrollbarX = centerX + 130;
        int scrollbarHeight = VISIBLE_BUTTONS * (BUTTON_HEIGHT + BUTTON_SPACING) - BUTTON_SPACING;

        // Draw scrollbar track
        graphics.fill(scrollbarX, startY, scrollbarX + SCROLLBAR_WIDTH, startY + scrollbarHeight, 0xFF444444);

        // Calculate thumb size and position
        int thumbHeight = Math.max(20, (scrollbarHeight * VISIBLE_BUTTONS) / homeNames.size());
        int thumbY = startY + (int) (((float) scrollOffset / maxScroll) * (scrollbarHeight - thumbHeight));

        // Determine thumb color based on interaction
        int thumbColor;
        if (mouseX >= scrollbarX && mouseX <= scrollbarX + SCROLLBAR_WIDTH &&
            mouseY >= thumbY && mouseY <= thumbY + thumbHeight) {
            thumbColor = 0xFF888888; // Light gray on hover
        } else {
            thumbColor = 0xFF666666; // Dark gray default
        }

        // Draw scrollbar thumb
        graphics.fill(scrollbarX, thumbY, scrollbarX + SCROLLBAR_WIDTH, thumbY + thumbHeight, thumbColor);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (homeNames.size() > VISIBLE_BUTTONS) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) scrollY));
            rebuildGui();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        ClientHomeDataManager.removeUpdateListener(this::onHomeDataUpdated);
        this.minecraft.gui.setScreen(parentScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void onHomeDataUpdated() {
        List<HomeListResponsePacket.HomeData> homes = ClientHomeDataManager.getHomes();
        homeNames.clear();
        for (HomeListResponsePacket.HomeData home : homes) {
            homeNames.add(home.name());
        }

        // Reset selection if the selected home no longer exists
        if (selectedHome != null && !homeNames.contains(selectedHome)) {
            selectedHome = null;
        }

        rebuildGui();
    }
}
