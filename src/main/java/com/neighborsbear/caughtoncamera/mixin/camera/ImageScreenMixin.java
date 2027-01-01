package com.neighborsbear.caughtoncamera.mixin.camera;

import com.neighborsbear.caughtoncamera.api.PhotoRecords;
import com.neighborsbear.caughtoncamera.client.Captions;
import de.maxhenkel.camera.ImageData;
import de.maxhenkel.camera.gui.ImageScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;

@Mixin(value = ImageScreen.class, remap = false)
abstract class ImageScreenMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void caughtoncamera$remember(ItemStack photo, CallbackInfo ci) {
        ImageData data = ImageData.fromStack(photo);
        if (data != null) PhotoRecords.get(photo).ifPresent(record -> Captions.remember(Map.of(data.getId(), record)));
    }

    @Inject(method = "drawImage", at = @At("TAIL"))
    private static void caughtoncamera$caption(GuiGraphics graphics, Minecraft minecraft, int width, int height, float z, UUID photo, CallbackInfo ci) {
        Captions.underPhoto(graphics, width, height, z, photo);
    }
}
