package com.neighborsbear.caughtoncamera.client;

import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = CaughtOnCamera.ID, dist = Dist.CLIENT)
public final class CaughtOnCameraClient {
    public CaughtOnCameraClient(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener((RegisterGuiLayersEvent event) -> event.registerAbove(VanillaGuiLayers.CROSSHAIR, CaughtOnCamera.id("frame_caption"), Captions::onFrame));
        NeoForge.EVENT_BUS.addListener(Captions::tooltip);
    }
}
