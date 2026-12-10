package com.tphome.simplygohome.client;

import com.tphome.simplygohome.TPHome;
import com.tphome.simplygohome.client.gui.HomeMenuScreen;
import com.tphome.simplygohome.client.gui.InventoryGuideScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.RecipeBookType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Client-side event handlers for adding GUI buttons.
 */
@EventBusSubscriber(modid = TPHome.MODID, value = Dist.CLIENT)
public class GuiEventHandler {

    private static final int BUTTON_WIDTH = 80;
    private static final int BUTTON_HEIGHT = 20;

    @SubscribeEvent
    public static void onScreenInitPre(ScreenEvent.Init.Pre event) {
        if (event.getScreen() instanceof InventoryScreen && Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.getRecipeBook().setOpen(RecipeBookType.CRAFTING, false);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.gui.screen() instanceof InventoryScreen inventory && InventoryGuideScreen.shouldShow(client)) {
            client.gui.setScreen(new InventoryGuideScreen(inventory));
        }
    }

    /**
     * Adds a button to the inventory screen to open TP Home GUI.
     */
    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        // Only add button to inventory screen
        if (event.getScreen() instanceof InventoryScreen) {
            // Position button on the left side of the screen
            int x = 10; // 10 pixels from left edge
            int y = event.getScreen().height / 2 - BUTTON_HEIGHT / 2; // Vertically centered

            // Create button that opens our GUI
            Button homeButton = Button.builder(
                    Component.literal("TP Home"),
                    button -> {
                        // Open our new home list screen
                        Minecraft.getInstance().gui.setScreen(new HomeMenuScreen(event.getScreen()));
                    }
            ).bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build();

            // Add button to screen
            event.addListener(homeButton);

            TPHome.LOGGER.debug("Added TP Home button to inventory screen");
        }
    }
}
