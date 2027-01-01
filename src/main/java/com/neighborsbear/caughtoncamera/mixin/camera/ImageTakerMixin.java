package com.neighborsbear.caughtoncamera.mixin.camera;

import com.neighborsbear.caughtoncamera.client.Viewfinder;
import de.maxhenkel.camera.ImageTaker;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(value = ImageTaker.class, remap = false)
abstract class ImageTakerMixin {
    @Shadow
    private static UUID uuid;

    @Inject(method = "onRenderTickEnd", at = @At(value = "INVOKE", target = "Lde/maxhenkel/camera/ImageProcessor;sendScreenshotThreaded(Ljava/util/UUID;Lcom/mojang/blaze3d/platform/NativeImage;)V"))
    private static void caughtoncamera$shutter(RenderFrameEvent.Post event, CallbackInfo ci) {
        Viewfinder.shutter(uuid);
    }
}
