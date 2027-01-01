package com.neighborsbear.caughtoncamera;

import com.mojang.logging.LogUtils;
import com.neighborsbear.caughtoncamera.api.PhotoRecord;
import com.neighborsbear.caughtoncamera.compat.FieldGuideCompat;
import com.neighborsbear.caughtoncamera.compat.Mods;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(CaughtOnCamera.ID)
public final class CaughtOnCamera {
    public static final String ID = "caughtoncamera";
    public static final Logger LOG = LogUtils.getLogger();

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PhotoRecord>> RECORD = COMPONENTS.registerComponentType(
            "record", builder -> builder.persistent(PhotoRecord.CODEC).networkSynchronized(PhotoRecord.STREAM_CODEC).cacheEncoding());

    public CaughtOnCamera(IEventBus bus, ModContainer container) {
        COMPONENTS.register(bus);
        bus.addListener((RegisterPayloadHandlersEvent event) ->
                event.registrar("2").playToServer(SightingPayload.TYPE, SightingPayload.STREAM_CODEC, Darkroom::receive));
        container.registerConfig(ModConfig.Type.SERVER, Settings.SERVER);
        container.registerConfig(ModConfig.Type.CLIENT, Settings.CLIENT);
        if (ModList.get().isLoaded("fieldguide")) NeoForge.EVENT_BUS.addListener(FieldGuideCompat::photoTaken);
        if (!Mods.CAMERA && !Mods.CAMERAPTURE) LOG.warn("Neither Camera Mod nor Camerapture is installed. Photos will not be recorded.");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
