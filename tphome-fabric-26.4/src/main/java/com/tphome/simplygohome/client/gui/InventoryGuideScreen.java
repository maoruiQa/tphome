package com.tphome.simplygohome.client.gui;

import com.tphome.simplygohome.TPHome;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class InventoryGuideScreen extends Screen {
    private static final Identifier GUIDE_IMAGE = Identifier.fromNamespaceAndPath(TPHome.MODID, "textures/gui/inventory_guide.png");
    private static boolean seenThisSession;
    private final Screen inventory;

    public InventoryGuideScreen(Screen inventory) {
        super(Component.literal("TP Home guide"));
        this.inventory = inventory;
    }

    private static Path marker(Minecraft client) {
        return client.gameDirectory.toPath().resolve("config/tphome-inventory-guide.seen");
    }

    public static boolean shouldShow(Minecraft client) {
        return !seenThisSession && !Files.exists(marker(client));
    }

    private void markShown() {
        seenThisSession = true;
        try {
            Path path = marker(this.minecraft);
            Files.createDirectories(path.getParent());
            Files.writeString(path, "shown");
        } catch (IOException e) {
            TPHome.LOGGER.warn("Could not save the TP Home inventory guide state", e);
        }
    }

    @Override
    protected void init() {
        int w = Math.min(340, this.width - 16);
        int x = (this.width - w) / 2;
        int h = Math.min(174, this.height - 12);
        int y = (this.height - h) / 2;
        this.addRenderableWidget(Button.builder(Component.literal("Open TP Home"), button -> {
            markShown();
            this.minecraft.gui.setScreen(new HomeMenuScreen(inventory));
        }).bounds(x + 16, y + h - 27, w - 32, 20).build());
    }

    @Override
    public void onClose() {
        markShown();
        this.minecraft.gui.setScreen(inventory);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        int w = Math.min(340, this.width - 16);
        int x = (this.width - w) / 2;
        int h = Math.min(174, this.height - 12);
        int y = (this.height - h) / 2;
        graphics.fill(0, 0, this.width, this.height, 0xB0000000);
        graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF55C7AE);
        graphics.fill(x, y, x + w, y + h, 0xFF17232A);
        graphics.fill(x, y, x + 4, y + h, 0xFF55C7AE);
        graphics.text(this.font, Component.literal("TP HOME"), x + 16, y + 10, 0xFFFFFFFF);
        graphics.text(this.font, Component.literal("Press E for your inventory"), x + 16, y + 24, 0xFFAAC4C5);
        int photoWidth = Math.min(300, w - 32);
        int photoHeight = photoWidth / 4;
        int photoX = x + (w - photoWidth) / 2;
        graphics.fill(photoX - 1, y + 38, photoX + photoWidth + 1, y + 40 + photoHeight, 0xFF55C7AE);
        graphics.blit(GUIDE_IMAGE, photoX, y + 39, photoX + photoWidth, y + 39 + photoHeight, 0.0F, 1.0F, 0.0F, 1.0F);
        graphics.text(this.font, Component.literal("TP Home is on the left."), x + 16, y + 45 + photoHeight, 0xFFFFFFFF);
        graphics.text(this.font, Component.literal("Recipe book reopens anytime."), x + 16, y + 58 + photoHeight, 0xFFAAC4C5);
        super.extractRenderState(graphics);
    }
}
