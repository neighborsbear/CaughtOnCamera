package com.neighborsbear.caughtoncamera.mixin.camerapture;

import com.neighborsbear.caughtoncamera.compat.CameraptureCompat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Camerapture가 업로드를 마치고 사진을 인벤토리에 넣기 직전에 서버 메인 스레드에서 기록을 붙인다. */
@Mixin(value = Inventory.class, remap = false)
abstract class CameraptureInventoryMixin {
    @Shadow
    @Final
    public Player player;

    @Inject(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"))
    private void caughtoncamera$attach(ItemStack stack, CallbackInfo ci) {
        if (this.player instanceof ServerPlayer) CameraptureCompat.attachOnPlace(stack);
    }
}
