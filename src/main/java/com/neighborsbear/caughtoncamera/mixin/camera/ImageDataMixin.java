package com.neighborsbear.caughtoncamera.mixin.camera;

import com.neighborsbear.caughtoncamera.Darkroom;
import de.maxhenkel.camera.ImageData;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ImageData.class, remap = false)
abstract class ImageDataMixin {
    @Inject(method = "addToImage", at = @At("TAIL"))
    private void caughtoncamera$attach(ItemStack stack, CallbackInfo ci) {
        Darkroom.attach(((ImageData) (Object) this).getId(), stack);
    }
}
