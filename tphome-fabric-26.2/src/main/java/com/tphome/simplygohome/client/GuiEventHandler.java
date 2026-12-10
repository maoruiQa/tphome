package com.tphome.simplygohome.client;

import com.tphome.simplygohome.TPHome;
import com.tphome.simplygohome.client.gui.HomeMenuScreen;
import com.tphome.simplygohome.client.gui.InventoryGuideScreen;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.RecipeBookType;

public final class GuiEventHandler {
    private static final int BUTTON_WIDTH = 80;
    private static final int BUTTON_HEIGHT = 20;

    private GuiEventHandler() {
    }

    public static void register() {
        ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof InventoryScreen && client.player != null) {
                client.player.getRecipeBook().setOpen(RecipeBookType.CRAFTING, false);
            }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof InventoryScreen) {
                int x = 10;
                int y = screen.height / 2 - BUTTON_HEIGHT / 2;
                Button homeButton = Button.builder(
                        Component.literal("TP Home"),
                        button -> client.gui.setScreen(new HomeMenuScreen(screen)))
                    .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
                Screens.getWidgets(screen).add(homeButton);
                TPHome.LOGGER.debug("Added TP Home button to inventory screen");
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.gui.screen() instanceof InventoryScreen inventory && InventoryGuideScreen.shouldShow(client)) {
                client.gui.setScreen(new InventoryGuideScreen(inventory));
            }
        });
    }
}
