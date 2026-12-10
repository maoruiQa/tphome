package com.tphome.simplygohome.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.tphome.simplygohome.client.ClientHomeDataManager;
import com.tphome.simplygohome.network.HomeListRequestPacket;
import com.tphome.simplygohome.network.TeleportRequestPacket;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * Main home screen with complete GUI functionality.
 * Features home list, acceleration, scrolling, and interactive elements.
 * Updates every second to keep cooldown times current.
 */
public class HomeMenuScreen extends Screen {

    private static final int BUTTON_WIDTH = 300;
    private static final int BUTTON_HEIGHT = 22;
    private static final int ENTRY_HEIGHT = 26;
    private static final int SCROLLBAR_WIDTH = 8;
    private static final int TICK_RATE = 20; // Update every second (20 ticks)

    private final Screen parentScreen;
    private List<HomeEntry> homes = new ArrayList<>();
    private int scrollOffset = 0;
    private int maxScroll = 0;

    // Scrollbar dragging
    private boolean isDraggingScrollbar = false;
    private int scrollbarDragStartY = 0;
    private int scrollOffsetAtDragStart = 0;

    // Auto-refresh for real-time cooldown display
    private int tickCounter = 0;

    public HomeMenuScreen(Screen parentScreen) {
        super(Component.literal("⌂ My Homes"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();

        // Request home data
        if (this.minecraft != null && this.minecraft.player != null) {
            ClientPlayNetworking.send(new HomeListRequestPacket());
        }

        refreshButtons();

        // Add listener for home data updates
        ClientHomeDataManager.addUpdateListener(this::onHomesUpdated);
    }

    private void onHomesUpdated() {
        homes = ClientHomeDataManager.getHomes().stream()
            .map(HomeEntry::new)
            .toList();
        refreshButtons();
    }

    private void refreshButtons() {
        this.clearWidgets();

        int centerX = this.width / 2;
        int startY = 50;

        // Title
        this.addRenderableWidget(Button.builder(
                Component.literal("⌂ My Homes"),
                button -> {}
            ).bounds(centerX - 60, startY, 120, 20)
            .build());

        // Navigation buttons
        this.addRenderableWidget(Button.builder(
                Component.literal("✦ Player Teleport"),
                button -> this.minecraft.gui.setScreen(new PlayerTeleportMenuScreen(this))
            ).bounds(centerX - 180, startY + 25, 120, 18)
            .build());

        this.addRenderableWidget(Button.builder(
                Component.literal("☠ Death Location"),
                button -> this.minecraft.gui.setScreen(new DeathLocationScreen(this))
            ).bounds(centerX - 50, startY + 25, 120, 18)
            .build());

        // Home list area
        int listTop = startY + 55;
        int listBottom = this.height - 40;
        int availableHeight = listBottom - listTop;
        int maxVisible = Math.max(1, availableHeight / ENTRY_HEIGHT);

        maxScroll = Math.max(0, homes.size() - maxVisible);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        if (homes.isEmpty()) {
            // No homes message
            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GRAY + "No homes set yet"),
                    button -> {}
                ).bounds(centerX - 80, listTop + 50, 160, 20)
                .build());

            this.addRenderableWidget(Button.builder(
                    Component.literal(ChatFormatting.GREEN + "+ Create First Home"),
                    button -> this.minecraft.gui.setScreen(new SetHomeScreen(this))
                ).bounds(centerX - 80, listTop + 80, 160, 25)
                .build());
        } else {
            // Add home entries
            int startIndex = scrollOffset;
            int endIndex = Math.min(homes.size(), startIndex + maxVisible);
            int y = listTop;

            for (int i = startIndex; i < endIndex; i++) {
                HomeEntry home = homes.get(i);
                addHomeEntry(home, centerX, y);
                y += ENTRY_HEIGHT;
            }

            // Scroll indicator - moved up to avoid blocking buttons
            if (maxScroll > 0) {
                this.addRenderableWidget(Button.builder(
                        Component.literal(ChatFormatting.GRAY + "" + (startIndex + 1) + "-" + endIndex + " of " + homes.size()),
                        button -> {}
                    ).bounds(centerX - 60, listBottom - 20, 120, 15)
                .build());
            }
        }

        // Bottom action buttons
        int buttonY = this.height - 35;

        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.GREEN + "+ New Home"),
                button -> this.minecraft.gui.setScreen(new SetHomeScreen(this))
            ).bounds(centerX - 210, buttonY, 100, 20)
            .build());

        this.addRenderableWidget(Button.builder(
                Component.literal(ChatFormatting.RED + "- Delete Home"),
                button -> this.minecraft.gui.setScreen(new DeleteHomeScreen(this))
            ).bounds(centerX - 100, buttonY, 100, 20)
            .build());

        // Close button
        this.addRenderableWidget(Button.builder(
                Component.literal("Close"),
                button -> this.onClose()
            ).bounds(centerX + 10, buttonY, 90, 20)
            .build());
    }

    private void addHomeEntry(HomeEntry home, int centerX, int y) {
        String homeName = home.name;
        long cooldownTicks = home.cooldownTicks;
        long creationTicks = home.creationCooldownTicks;
        boolean creationLocked = creationTicks > 0;
        boolean emergencyEnabled = ClientHomeDataManager.isEmergencyEnabled();
        boolean accelerationEnabled = ClientHomeDataManager.isAccelerationEnabled();
        boolean endHomeBlocked = !ClientHomeDataManager.isAllowTeleportToHomesInEnd()
                && com.tphome.simplygohome.util.DimensionRules.isTheEndDimensionKey(home.dimensionKey);
        boolean crossDimBlocked = !ClientHomeDataManager.isAllowCrossDimensionHomeTeleport()
                && this.minecraft != null && this.minecraft.player != null
                && !com.tphome.simplygohome.util.DimensionRules.isSameDimension(
                        this.minecraft.player.level(), home.dimensionKey);
        boolean dimBlocked = endHomeBlocked || crossDimBlocked;

        String status;
        if (creationLocked) {
            status = ChatFormatting.GOLD + "[New: " + formatTime(creationTicks) + "]";
        } else if (endHomeBlocked) {
            status = ChatFormatting.DARK_GRAY + "[End blocked]";
        } else if (crossDimBlocked) {
            status = ChatFormatting.DARK_GRAY + "[Other dim]";
        } else if (cooldownTicks > 0) {
            status = ChatFormatting.RED + "[Cooldown: " + formatTime(cooldownTicks) + "]";
        } else {
            status = ChatFormatting.GREEN + "[Ready]";
        }

        // Home button
        Button homeButton = Button.builder(
                Component.literal("⌂ " + homeName + " " + status),
                button -> teleportToHome(homeName)
            ).bounds(centerX - 160, y, 200, BUTTON_HEIGHT)
            .build();
        homeButton.active = !creationLocked && !dimBlocked;
        this.addRenderableWidget(homeButton);

        // Emergency teleport button - wider
        Button emergencyButton = Button.builder(
                Component.literal(emergencyEnabled
                        ? ChatFormatting.RED + "◆ Emergency"
                        : ChatFormatting.DARK_GRAY + "◆ Emergency"),
                button -> emergencyTeleportToHome(homeName)
            ).bounds(centerX + 40, y, 75, BUTTON_HEIGHT)
            .build();
        emergencyButton.active = emergencyEnabled && !creationLocked && !dimBlocked;
        this.addRenderableWidget(emergencyButton);

        // Acceleration button - wider
        Button accelButton = Button.builder(
                Component.literal(accelerationEnabled
                        ? ChatFormatting.AQUA + "⏱ Accelerate"
                        : ChatFormatting.DARK_GRAY + "⏱ Accelerate"),
                button -> this.minecraft.gui.setScreen(new HomeAccelerationScreen(this, homeName, cooldownTicks))
            ).bounds(centerX + 120, y, 75, BUTTON_HEIGHT)
            .build();
        accelButton.active = accelerationEnabled && cooldownTicks > 0;
        this.addRenderableWidget(accelButton);
    }

    private void teleportToHome(String homeName) {
        this.minecraft.player.connection.sendCommand("gohome " + homeName);
        this.minecraft.gui.setScreen(null);
    }

    private void emergencyTeleportToHome(String homeName) {
        // Send network packet instead of command for proper UI handling
        ClientPacketListener connection = this.minecraft.getConnection();
        if (connection != null) {
            ClientPlayNetworking.send(new TeleportRequestPacket(homeName, TeleportRequestPacket.TeleportType.EMERGENCY));
        }
        // Don't close screen immediately - wait for server response
        // this.minecraft.gui.setScreen(null);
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

        // Subtitle
        String subtitle = homes.isEmpty() ? "No homes set yet" :
            homes.size() + " home" + (homes.size() != 1 ? "s" : "") + " available";
        graphics.centeredText(this.font, Component.literal(subtitle), this.width / 2, 35, 0xFFAAAAAA);

        // Instructions
        graphics.text(this.font,
            Component.literal(ChatFormatting.GRAY + "◆ Emergency = Instant teleport with diamonds | ⏱ Accelerate = Reduce cooldown"),
            10, this.height - 15, 0xFF888888);

        // Draw scrollbar if needed
        if (maxScroll > 0 && !homes.isEmpty()) {
            drawScrollbar(graphics, mouseX, mouseY);
        }
    }

    @Override
    public void tick() {
        super.tick();

        // Update GUI every second to refresh cooldown times
        tickCounter++;
        if (tickCounter >= TICK_RATE) {
            tickCounter = 0;
            // Request fresh cooldown data from server
            if (this.minecraft != null && this.minecraft.player != null) {
                ClientPlayNetworking.send(new HomeListRequestPacket());
            }
        }
    }

    private void drawScrollbar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int listTop = 105;
        int listBottom = this.height - 40;
        int scrollbarHeight = listBottom - listTop;
        int scrollbarX = this.width - 20;

        // Draw scrollbar track
        graphics.fill(scrollbarX, listTop, scrollbarX + SCROLLBAR_WIDTH, listBottom, 0xFF444444);

        // Calculate thumb size and position
        int maxVisible = Math.max(1, scrollbarHeight / ENTRY_HEIGHT);
        int thumbHeight = Math.max(20, (scrollbarHeight * maxVisible) / homes.size());
        int thumbY = listTop + (int) (((float) scrollOffset / maxScroll) * (scrollbarHeight - thumbHeight));

        // Determine thumb color based on interaction
        int thumbColor;
        if (isDraggingScrollbar) {
            thumbColor = 0xFF00AAFF; // Bright blue when dragging
        } else if (mouseX >= scrollbarX && mouseX <= scrollbarX + SCROLLBAR_WIDTH &&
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
        if (maxScroll > 0) {
            if (scrollY > 0) {
                scrollOffset = Math.max(0, scrollOffset - 1);
                refreshButtons();
                return true;
            } else if (scrollY < 0) {
                scrollOffset = Math.min(maxScroll, scrollOffset + 1);
                refreshButtons();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }


    @Override
    public void onClose() {
        ClientHomeDataManager.removeUpdateListener(this::onHomesUpdated);
        this.minecraft.gui.setScreen(parentScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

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

    private static class HomeEntry {
        final String name;
        final String dimensionKey;
        final long cooldownTicks;
        final long creationCooldownTicks;

        HomeEntry(com.tphome.simplygohome.network.HomeListResponsePacket.HomeData data) {
            this.name = data.name();
            this.dimensionKey = data.dimensionKey();
            this.cooldownTicks = data.remainingCooldownTicks();
            this.creationCooldownTicks = data.remainingCreationCooldownTicks();
        }
    }
}
