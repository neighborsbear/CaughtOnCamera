package com.neighborsbear.caughtoncamera.mixin.camerapture;

import com.neighborsbear.caughtoncamera.client.CameraptureClientCompat;
import me.chrr.camerapture.gui.PictureScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = PictureScreen.class, remap = false)
abstract class PictureScreenMixin {
    @Shadow
    private List<ItemStack> pictures;

    @Shadow
    private int index;

    @Inject(method = "render", at = @At("TAIL"))
    private void caughtoncamera$caption(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (this.pictures == null || this.index < 0 || this.index >= this.pictures.size()) return;
        ItemStack photo = this.pictures.get(this.index);
        if (photo != null && !photo.isEmpty()) CameraptureClientCompat.caption(graphics, photo);
    }
}
