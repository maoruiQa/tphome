package com.tphome.simplygohome;

import com.tphome.simplygohome.client.GuiEventHandler;
import com.tphome.simplygohome.network.FabricNetwork;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;

public class TPHomeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricNetwork.registerClientReceivers();
        GuiEventHandler.register();
        TPHome.LOGGER.info("TP Home client initialized for {}", Minecraft.getInstance().getUser().getName());
    }
}
