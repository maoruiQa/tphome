package com.tphome.simplygohome.client.gui;

import com.tphome.simplygohome.client.ClientHomeDataManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Legacy entry point — redirects to {@link HomeAccelerationScreen} which shows
 * dynamic item costs and time reduction matching the server.
 */
public class AccelerationSelectionScreen extends Screen {

    private final Screen parentScreen;
    private final String homeName;

    public AccelerationSelectionScreen(Screen parentScreen, String homeName) {
        super(Component.literal("⏱ Accelerate: " + homeName));
        this.parentScreen = parentScreen;
        this.homeName = homeName;
    }

    @Override
    protected void init() {
        super.init();
        long cooldownTicks = ClientHomeDataManager.getHomeCooldown(homeName);
        this.minecraft.gui.setScreen(new HomeAccelerationScreen(parentScreen, homeName, cooldownTicks));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Redirect happens in init(); nothing to draw.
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
